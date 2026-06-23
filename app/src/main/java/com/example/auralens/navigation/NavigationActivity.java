package com.example.auralens.navigation;

import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.ar.ARCoreManager;
import com.example.auralens.data.AuthManager;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.example.auralens.ar.CameraBackgroundRenderer;
import com.example.auralens.data.Route;
import com.example.auralens.data.RouteAnchor;
import com.example.auralens.data.RouteDatabase;
import com.google.ar.core.Anchor;
import com.google.ar.core.Frame;
import com.google.ar.core.Pose;
import java.util.List;
import java.util.Locale;

public class NavigationActivity extends AppCompatActivity {
    private static final String TAG = "NavigationActivity";
    private static final float ARRIVAL_RADIUS     = 1.5f;
    private static final float ANNOUNCE_AT_4M     = 4.0f;
    private static final float ANNOUNCE_AT_2M     = 2.0f;
    private static final long  MIN_SPEAK_INTERVAL = 4000;
    private static final long  UI_REFRESH_MS      = 150;
    // How long tracking must be stable before we attempt to resolve (ms)
    private static final long  TRACKING_STABLE_MS = 2000;

    private GLSurfaceView surfaceView;
    private ImageView     arrowView;
    private TextView      instructionText, distanceText, progressText, statusText;
    private Button        stopNavButton;

    private ARCoreManager arCore;
    private boolean       arInitialized = false;
    private final CameraBackgroundRenderer bgRenderer = new CameraBackgroundRenderer();

    private Anchor  originAnchor        = null;
    private boolean cloudResolved       = false;
    private boolean resolvingInProgress = false;
    // Timestamp when tracking first became stable in this session
    private long    trackingStableSince = 0;

    private Route             route;
    private List<RouteAnchor> anchors;
    private int               currentIndex = 1;
    private boolean           navActive    = false;
    private boolean announced4m = false, announced2m = false;
    private long    lastSpeakTime = 0, lastUiUpdate = 0;

    private VoiceManager  voiceManager;
    private HapticManager hapticManager;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_navigation);
        voiceManager  = VoiceManager.getInstance(this);
        hapticManager = HapticManager.getInstance(this);
        surfaceView     = findViewById(R.id.navSurfaceView);
        arrowView       = findViewById(R.id.arrowView);
        instructionText = findViewById(R.id.instructionText);
        distanceText    = findViewById(R.id.distanceText);
        progressText    = findViewById(R.id.progressText);
        statusText      = findViewById(R.id.navStatusText);
        stopNavButton   = findViewById(R.id.stopNavButton);
        stopNavButton.setOnClickListener(v -> finishNavigation());
        String routeId = getIntent().getStringExtra("route_id");
        if (routeId == null) { finish(); return; }
        loadRoute(routeId);
    }

    private void loadRoute(String routeId) {
        route = RouteDatabase.getInstance(this).routeDao().getRouteById(routeId);
        if (route == null || route.getAnchors() == null || route.getAnchors().size() < 2) {
            Toast.makeText(this, "Route has no waypoints", Toast.LENGTH_LONG).show();
            finish(); return;
        }
        anchors = route.getAnchors();
        if (!route.hasCloudAnchor()) {
            Toast.makeText(this, "Old route — re-record for accuracy.", Toast.LENGTH_LONG).show();
            speakNow("This route has no cloud anchor and may be inaccurate. Please re-record it.");
            cloudResolved = true;
        }
        initARCore();
    }

    private void initARCore() {
        arCore = new ARCoreManager(this);
        if (!arCore.initialize()) { finish(); return; }
        surfaceView.setPreserveEGLContextOnPause(true);
        surfaceView.setEGLContextClientVersion(2);
        surfaceView.setRenderer(new GLSurfaceView.Renderer() {
            @Override public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl, javax.microedition.khronos.egl.EGLConfig config) {
                bgRenderer.createOnGlThread();
                arCore.setCameraTextureName(bgRenderer.getTextureId());
            }
            @Override public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl, int w, int h) {
                android.opengl.GLES20.glViewport(0, 0, w, h);
                if (arCore.getSession() != null) arCore.getSession().setDisplayGeometry(0, w, h);
            }
            @Override public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl) {
                android.opengl.GLES20.glClear(android.opengl.GLES20.GL_COLOR_BUFFER_BIT | android.opengl.GLES20.GL_DEPTH_BUFFER_BIT);
                if (!arInitialized || arCore == null || arCore.getSession() == null || arCore.isSessionPaused()) return;
                try {
                    Frame frame = arCore.update();
                    if (frame != null) {
                        bgRenderer.draw(frame);

                        // Track how long we've been tracking stably
                        if (arCore.isTracking()) {
                            if (trackingStableSince == 0)
                                trackingStableSince = System.currentTimeMillis();
                        } else {
                            trackingStableSince = 0; // reset if tracking lost
                        }

                        boolean trackingStable = trackingStableSince > 0 &&
                                (System.currentTimeMillis() - trackingStableSince) >= TRACKING_STABLE_MS;

                        if (!cloudResolved && !resolvingInProgress
                                && trackingStable && route.hasCloudAnchor()) {
                            triggerResolve();
                        }
                        if (navActive && cloudResolved) tickNavigation();
                    }
                } catch (com.google.ar.core.exceptions.TextureNotSetException e) {
                    Log.w(TAG, "Texture not set");
                } catch (com.google.ar.core.exceptions.SessionPausedException e) {
                    Log.w(TAG, "Session paused");
                }
            }
        });
        surfaceView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        arInitialized = true; navActive = true;
        speakNow("Route: " + route.getName() + ". " + (anchors.size()-1) + " waypoints. Stand at start and look around slowly.");
        uiHandler.post(() -> statusText.setText("Localizing… look around slowly"));
    }

    private void triggerResolve() {
        resolvingInProgress = true;
        uiHandler.post(() -> statusText.setText("Recognizing location…"));
        arCore.resolveCloudAnchor(route.getCloudAnchorId(), (anchor, success) -> {
            resolvingInProgress = false;
            if (success) {
                originAnchor = anchor; cloudResolved = true;
                statusText.setText("Location found! Follow the arrow.");
                speakNow("Location confirmed. " + anchors.get(currentIndex).getInstruction());
                hapticManager.vibrateSuccess();
            } else {
                statusText.setText("Location failed — check internet. Retrying…");
                speakNow("Could not find location. Make sure you are at the start point. Retrying.");
            }
        });
    }

    private void tickNavigation() {
        if (currentIndex >= anchors.size()) return;
        Pose cameraPose = arCore.getCurrentPose();
        if (cameraPose == null || !arCore.isTracking()) return;
        RouteAnchor target = anchors.get(currentIndex);

        float targetX, targetZ;
        if (originAnchor != null) {
            Pose originPose = originAnchor.getPose();
            float[] relPos = { target.getPosX() - anchors.get(0).getPosX(),
                    target.getPosY() - anchors.get(0).getPosY(),
                    target.getPosZ() - anchors.get(0).getPosZ() };
            float[] worldPos = originPose.transformPoint(relPos);
            targetX = worldPos[0]; targetZ = worldPos[2];
        } else {
            targetX = target.getPosX(); targetZ = target.getPosZ();
        }

        float dx = targetX - cameraPose.tx(), dz = targetZ - cameraPose.tz();
        float dist = (float) Math.sqrt(dx*dx + dz*dz);
        float bearing = (float) Math.toDegrees(Math.atan2(dx, -dz)) - getYawDegrees(cameraPose);
        while (bearing > 180) bearing -= 360; while (bearing < -180) bearing += 360;

        long now = System.currentTimeMillis();
        if (now - lastUiUpdate < UI_REFRESH_MS) return;
        lastUiUpdate = now;

        if (dist < ARRIVAL_RADIUS) { uiHandler.post(() -> onAnchorArrived(target)); return; }

        if (dist <= ANNOUNCE_AT_2M && !announced2m) {
            announced2m = true;
            speakThrottled(getBearingDescription(bearing) + ". " + target.getInstruction());
            hapticManager.vibratePattern(new long[]{0,80,60,80});
        } else if (dist <= ANNOUNCE_AT_4M && !announced4m) {
            announced4m = true;
            speakThrottled("In " + Math.round(dist) + " metres, " + getBearingDescription(bearing) + ". " + target.getInstruction());
        }

        final float fb = bearing, fd = dist;
        final int idx = currentIndex, total = anchors.size()-1;
        uiHandler.post(() -> {
            arrowView.setRotation(fb); arrowView.setVisibility(View.VISIBLE);
            distanceText.setText(String.format(Locale.US, "%.1f m", fd));
            instructionText.setText(target.getInstruction());
            progressText.setText("Waypoint " + idx + " of " + total);
        });
    }

    private void onAnchorArrived(RouteAnchor arrived) {
        if (currentIndex >= anchors.size()-1) { onDestinationReached(); return; }
        currentIndex++; announced4m = false; announced2m = false;
        hapticManager.vibrateSuccess();
        RouteAnchor next = anchors.get(currentIndex);
        int remaining = anchors.size()-1-currentIndex;
        String msg = "Waypoint reached. " + next.getInstruction();
        if (remaining > 0) msg += ". " + remaining + " more to go.";
        speakThrottled(msg);
        uiHandler.post(() -> instructionText.setText(next.getInstruction()));
    }

    private void onDestinationReached() {
        navActive = false;
        uiHandler.post(() -> { arrowView.setVisibility(View.INVISIBLE); statusText.setText("Destination reached!"); instructionText.setText("You have arrived"); distanceText.setText("0.0 m"); });
        speakNow("You have arrived at your destination.");
        hapticManager.vibratePattern(new long[]{0,200,100,200,100,400});
        uiHandler.postDelayed(this::finishNavigation, 4000);
    }

    private void finishNavigation() {
        navActive = false;
        speakNow("Navigation ended.");
        incrementIndoorNavCount();
        finish();
    }

    private void incrementIndoorNavCount() {
        String uid = AuthManager.getInstance().getCurrentUserId();
        if (uid == null) return;
        FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .update(
                "navigationCount", FieldValue.increment(1),
                "indoorNavCount",  FieldValue.increment(1)
            )
            .addOnFailureListener(e ->
                android.util.Log.w("NavigationActivity", "Counter update failed: " + e.getMessage()));
    }

    private float getYawDegrees(Pose pose) {
        float qx=pose.qx(),qy=pose.qy(),qz=pose.qz(),qw=pose.qw();
        return (float)Math.toDegrees(Math.atan2(2f*(qw*qy+qx*qz), 1f-2f*(qy*qy+qz*qz)));
    }

    private String getBearingDescription(float b) {
        float a=Math.abs(b);
        if(a<20)  return "Continue straight";
        if(a<60)  return b>0?"Bear right":"Bear left";
        if(a<120) return b>0?"Turn right":"Turn left";
        return b>0?"Turn sharply right":"Turn sharply left";
    }

    private void speakNow(String t) { lastSpeakTime=System.currentTimeMillis(); if(voiceManager!=null)voiceManager.speak(t); }
    private void speakThrottled(String t) { long n=System.currentTimeMillis(); if(n-lastSpeakTime>=MIN_SPEAK_INTERVAL){lastSpeakTime=n;if(voiceManager!=null)voiceManager.speak(t);} }

    @Override protected void onResume()  { super.onResume();  if(arCore!=null)arCore.resume();  if(surfaceView!=null)surfaceView.onResume(); }
    @Override protected void onPause()   { super.onPause();   if(arCore!=null)arCore.pause();   if(surfaceView!=null)surfaceView.onPause(); }
    @Override protected void onDestroy() { super.onDestroy(); navActive=false; if(arCore!=null)arCore.destroy(); }
}