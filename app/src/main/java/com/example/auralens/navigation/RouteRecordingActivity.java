package com.example.auralens.navigation;

import android.Manifest;
import android.content.pm.PackageManager;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.ar.ARCoreManager;
import com.example.auralens.ar.CameraBackgroundRenderer;
import com.example.auralens.ar.RouteRecorder;
import com.example.auralens.data.Route;
import com.example.auralens.data.RouteAnchor;
import com.example.auralens.data.RouteDatabase;
import com.google.ar.core.Frame;

import java.util.UUID;

/**
 * RouteRecordingActivity
 *
 * Flow:
 * 1. User presses START
 * 2. We host a Cloud Anchor at the current position (takes 2-5 seconds)
 * 3. On success → start recording waypoints as before
 * 4. On stop → save route + cloudAnchorId to database
 *
 * The cloudAnchorId is used by NavigationActivity to re-align the
 * coordinate frame when navigating, giving accurate direction arrows.
 */
public class RouteRecordingActivity extends AppCompatActivity {

    private static final String TAG  = "RouteRecording";
    private static final int    CAMERA_PERMISSION_CODE = 102;

    // ── UI ────────────────────────────────────────────────────────────
    private GLSurfaceView surfaceView;
    private TextView      statusText;
    private TextView      distanceText;
    private TextView      anchorCountText;
    private Button        startButton;
    private Button        stopButton;
    private Button        saveButton;

    // ── AR / Recording ────────────────────────────────────────────────
    private ARCoreManager arCore;
    private RouteRecorder recorder;
    private boolean       isInitialized  = false;
    private boolean       isHosting      = false;   // true while cloud anchor uploads

    // Cloud anchor ID saved at recording start — persisted with the route
    private String startCloudAnchorId = "";

    // ── Services ──────────────────────────────────────────────────────
    private VoiceManager  voiceManager;
    private HapticManager hapticManager;

    // Route metadata from save dialog
    private String routeName;
    private String startLocation;
    private String endLocation;

    // ─────────────────────────────────────────────────────────────────
    //  Lifecycle
    // ─────────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_route_recording);
        initializeViews();
        initializeManagers();
        if (checkCameraPermission()) {
            initializeARCore();
        } else {
            requestCameraPermission();
        }
    }

    private void initializeViews() {
        surfaceView     = findViewById(R.id.surfaceView);
        statusText      = findViewById(R.id.statusText);
        distanceText    = findViewById(R.id.distanceText);
        anchorCountText = findViewById(R.id.anchorCountText);
        startButton     = findViewById(R.id.startButton);
        stopButton      = findViewById(R.id.stopButton);
        saveButton      = findViewById(R.id.saveButton);

        startButton.setOnClickListener(v -> onStartPressed());
        stopButton.setOnClickListener(v -> stopRecording());
        saveButton.setOnClickListener(v -> showSaveDialog());

        stopButton.setEnabled(false);
        saveButton.setEnabled(false);
    }

    private void initializeManagers() {
        voiceManager  = VoiceManager.getInstance(this);
        hapticManager = HapticManager.getInstance(this);
    }

    // ─────────────────────────────────────────────────────────────────
    //  ARCore setup
    // ─────────────────────────────────────────────────────────────────

    private void initializeARCore() {
        arCore = new ARCoreManager(this);

        if (!arCore.initialize()) {
            Toast.makeText(this, "ARCore init failed", Toast.LENGTH_LONG).show();
            speak("ARCore initialization failed");
            finish();
            return;
        }

        recorder = new RouteRecorder(arCore);
        recorder.setCallback(new RouteRecorder.RecordingCallback() {

            @Override
            public void onAnchorPlaced(RouteAnchor anchor, int count) {
                runOnUiThread(() -> {
                    anchorCountText.setText(count + " waypoints");
                    // Only speak the count — never the nav instruction
                    speak("Waypoint " + count);
                    hapticManager.vibrateSuccess();
                });
            }

            @Override
            public void onDistanceUpdated(float totalDistance) {
                runOnUiThread(() ->
                        distanceText.setText(String.format("%.1fm", totalDistance)));
            }

            @Override
            public void onStatusChanged(String status) {
                runOnUiThread(() -> statusText.setText(status));
            }
        });

        surfaceView.setPreserveEGLContextOnPause(true);
        surfaceView.setEGLContextClientVersion(2);
        surfaceView.setRenderer(new GLSurfaceView.Renderer() {

            private final CameraBackgroundRenderer bgRenderer = new CameraBackgroundRenderer();

            @Override
            public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl,
                                         javax.microedition.khronos.egl.EGLConfig config) {
                bgRenderer.createOnGlThread();
                if (arCore != null) arCore.setCameraTextureName(bgRenderer.getTextureId());
            }

            @Override
            public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl,
                                         int w, int h) {
                android.opengl.GLES20.glViewport(0, 0, w, h);
                if (arCore != null && arCore.getSession() != null) {
                    arCore.getSession().setDisplayGeometry(0, w, h);
                }
            }

            @Override
            public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl) {
                android.opengl.GLES20.glClear(
                        android.opengl.GLES20.GL_COLOR_BUFFER_BIT |
                                android.opengl.GLES20.GL_DEPTH_BUFFER_BIT);

                if (!isInitialized || arCore == null || arCore.getSession() == null
                        || arCore.isSessionPaused()) return;

                try {
                    Frame frame = arCore.update(); // also polls cloud anchor hosting
                    if (frame != null) {
                        bgRenderer.draw(frame);
                        if (recorder != null) recorder.update();
                    }
                } catch (com.google.ar.core.exceptions.TextureNotSetException e) {
                    Log.w(TAG, "Texture not set yet");
                } catch (com.google.ar.core.exceptions.SessionPausedException e) {
                    Log.w(TAG, "Session paused");
                }
            }
        });
        surfaceView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        isInitialized = true;
        speak("Stand at your starting point, then press Start.");
        statusText.setText("Ready — stand at start point");
    }

    // ─────────────────────────────────────────────────────────────────
    //  Recording flow
    // ─────────────────────────────────────────────────────────────────

    /**
     * Step 1: User presses Start.
     * We first do a 5-second scan phase so ARCore can collect enough
     * visual feature points, then host the cloud anchor.
     * ERROR_HOSTING_DATASET_PROCESSING_FAILED means feature points were
     * insufficient — the scan phase fixes this.
     */
    private void onStartPressed() {
        if (!isInitialized) {
            Toast.makeText(this, "ARCore not ready", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!arCore.isTracking()) {
            speak("Not tracking yet. Point the camera at the floor and move slowly.");
            return;
        }
        if (isHosting) return;

        startButton.setEnabled(false);
        isHosting = true;

        // Tell user to scan the area for 5 seconds
        statusText.setText("Scanning area… slowly move camera across floor and walls");
        speak("Scanning start point. Slowly move the camera across the floor and nearby walls for 5 seconds.");

        // Wait 5 seconds for ARCore to collect enough feature points, then host
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (!arCore.isTracking()) {
                // Lost tracking during scan — abort
                isHosting = false;
                startButton.setEnabled(true);
                statusText.setText("Tracking lost — try again in better lighting");
                speak("Tracking lost. Try again with better lighting.");
                return;
            }

            statusText.setText("Uploading start point… please hold still");
            speak("Uploading start point. Hold the phone still.");

            arCore.hostCloudAnchorAtCurrentPose((cloudAnchorId, success) -> {
                isHosting = false;
                if (success) {
                    startCloudAnchorId = cloudAnchorId;
                    Log.d(TAG, "Start anchor hosted: " + cloudAnchorId);
                    beginRecording();
                } else {
                    startButton.setEnabled(true);
                    statusText.setText("Upload failed — check internet and try again");
                    speak("Upload failed. Make sure you have internet and the area has visible textures like carpet or furniture.");
                    Toast.makeText(this, "Cloud anchor failed — try again", Toast.LENGTH_LONG).show();
                }
            });
        }, 5000); // 5 second scan window
    }

    /** Step 2: Cloud anchor hosted — now start recording waypoints. */
    private void beginRecording() {
        recorder.startRecording();
        startButton.setEnabled(false);
        stopButton.setEnabled(true);
        saveButton.setEnabled(false);
        speak("Start point saved. Walk your route at a normal pace.");
        hapticManager.vibrateLong();
        statusText.setText("Recording… walk your route");
    }

    private void stopRecording() {
        recorder.stopRecording();
        startButton.setEnabled(true);
        stopButton.setEnabled(false);
        saveButton.setEnabled(true);
        int count = recorder.getAnchorCount();
        speak("Recording complete. " + count + " waypoints. Press Save.");
        hapticManager.vibratePattern(new long[]{0, 100, 100, 100});
        statusText.setText("Done — " + count + " waypoints. Press Save.");
    }

    // ─────────────────────────────────────────────────────────────────
    //  Save dialog
    // ─────────────────────────────────────────────────────────────────

    private void showSaveDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_save_route, null);
        EditText nameInput  = dialogView.findViewById(R.id.routeNameInput);
        EditText startInput = dialogView.findViewById(R.id.startLocationInput);
        EditText endInput   = dialogView.findViewById(R.id.endLocationInput);

        new AlertDialog.Builder(this)
                .setTitle("Save Route")
                .setView(dialogView)
                .setPositiveButton("Save", (dialog, which) -> {
                    routeName     = nameInput.getText().toString().trim();
                    startLocation = startInput.getText().toString().trim();
                    endLocation   = endInput.getText().toString().trim();
                    if (routeName.isEmpty()) routeName = "Route " + System.currentTimeMillis();
                    saveRoute();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveRoute() {
        Route route = new Route();
        route.setRouteId(UUID.randomUUID().toString());
        route.setName(routeName);
        route.setStartLocation(startLocation.isEmpty() ? "Start" : startLocation);
        route.setEndLocation(endLocation.isEmpty() ? "End" : endLocation);
        route.setAnchors(recorder.getRecordedAnchors());
        route.setTotalDistance(recorder.getTotalDistance());
        route.setEstimatedDuration((int)(recorder.getTotalDistance() / 1.4f));

        // ← KEY: save the cloud anchor ID with the route
        route.setCloudAnchorId(startCloudAnchorId);

        RouteDatabase.getInstance(this).routeDao().insertRoute(route);

        speak("Route saved.");
        hapticManager.vibrateSuccess();
        Toast.makeText(this, "Saved: " + routeName, Toast.LENGTH_SHORT).show();
        Log.d(TAG, "Route saved: " + routeName + " | cloudId=" + startCloudAnchorId);
        finish();
    }

    // ─────────────────────────────────────────────────────────────────
    //  Helpers / lifecycle
    // ─────────────────────────────────────────────────────────────────

    private void speak(String text) {
        if (voiceManager != null) voiceManager.speak(text);
    }

    private boolean checkCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestCameraPermission() {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                initializeARCore();
            } else {
                Toast.makeText(this, "Camera permission required", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (arCore != null) arCore.resume();
        if (surfaceView != null) surfaceView.onResume();
    }

    @Override protected void onPause() {
        super.onPause();
        if (arCore != null) arCore.pause();
        if (surfaceView != null) surfaceView.onPause();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (arCore != null) arCore.destroy();
        if (recorder != null) recorder.clear();
    }
}