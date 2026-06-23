package com.example.auralens.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.media.Image;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.TranslateAnimation;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.ar.ARCoreManager;
import com.example.auralens.ar.CameraBackgroundRenderer;
import com.example.auralens.ar.DepthEstimator;
import com.example.auralens.data.AuthManager;
import com.example.auralens.detection.MobileNetDetector;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * ObjectDetectionActivity_MobileNet — UPDATED WITH ARCORE DEPTH
 *
 * Changes from original:
 *   • Replaced CameraX with ARCore session so we have access to depth frames
 *   • Added DepthEstimator — measures distance to each detected object
 *   • Detection bounding boxes now show the real-world distance in metres
 *   • Voice announces "Chair, 1.2 metres" instead of just "Chair detected"
 *   • Depth is sampled from the ARCore depth image at each frame
 *   • Falls back gracefully if device doesn't support ARCore Depth
 */
public class ObjectDetectionActivity_MobileNet extends AppCompatActivity
        implements GLSurfaceView.Renderer {

    private static final String TAG                = "ObjectDetection";
    private static final int    CAMERA_PERMISSION_CODE = 101;

    // ── UI ────────────────────────────────────────────────────────────
    private GLSurfaceView  glSurfaceView;
    private DetectionOverlay overlayView;
    private TextView       inferenceTimeText;
    private TextView       thresholdValueText;
    private TextView       maxResultsValueText;
    private TextView       threadsValueText;
    private SeekBar        thresholdSeekBar;
    private SeekBar        maxResultsSeekBar;
    private SeekBar        threadsSeekBar;
    private Button         cpuButton, gpuButton;
    private FloatingActionButton expandButton;
    private View           controlsContainer;

    // ── AR + Depth ────────────────────────────────────────────────────
    private ARCoreManager          arCoreManager;
    private CameraBackgroundRenderer bgRenderer = new CameraBackgroundRenderer();
    private boolean                arInitialized = false;
    private DepthEstimator         depthEstimator;

    // ── Detection ─────────────────────────────────────────────────────
    private MobileNetDetector detector;
    private boolean           isDetecting = true;
    private final AtomicBoolean detectBusy  = new AtomicBoolean(false);
    private ExecutorService   detectExecutor;

    // ── Voice & Haptic ────────────────────────────────────────────────
    private VoiceManager  voiceManager;
    private HapticManager hapticManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Throttle: only announce each label once per 3 s
    private String lastAnnouncedLabel  = "";
    private long   lastAnnounceTimeMs  = 0;

    // ── Settings ──────────────────────────────────────────────────────
    private float   confidenceThreshold = 0.50f;
    private int     maxResults          = 3;
    private int     numThreads          = 2;
    private boolean controlsExpanded    = false;

    // Session detection counter → Firestore on destroy
    private int sessionDetectionCount  = 0;

    // Last frame dimensions for depth scaling
    private int lastFrameWidth  = 1;
    private int lastFrameHeight = 1;

    // ══════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_object_detection_mobile);

        initViews();
        initManagers();

        if (hasCameraPermission()) {
            initARAndDetector();
        } else {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        }
    }

    // ── Init ──────────────────────────────────────────────────────────
    private void initViews() {
        glSurfaceView       = findViewById(R.id.glSurfaceView);
        overlayView         = findViewById(R.id.overlayView);
        inferenceTimeText   = findViewById(R.id.inferenceTimeText);
        thresholdValueText  = findViewById(R.id.thresholdValue);
        maxResultsValueText = findViewById(R.id.maxResultsValue);
        threadsValueText    = findViewById(R.id.threadsValue);
        thresholdSeekBar    = findViewById(R.id.thresholdSeekBar);
        maxResultsSeekBar   = findViewById(R.id.maxResultsSeekBar);
        threadsSeekBar      = findViewById(R.id.threadsSeekBar);
        cpuButton           = findViewById(R.id.cpuButton);
        gpuButton           = findViewById(R.id.gpuButton);
        expandButton        = findViewById(R.id.expandButton);
        controlsContainer   = findViewById(R.id.controlsContainer);
        setupControls();
    }

    private void initManagers() {
        voiceManager   = VoiceManager.getInstance(this);
        hapticManager  = HapticManager.getInstance(this);
        detectExecutor = Executors.newSingleThreadExecutor();
        depthEstimator = new DepthEstimator();
    }

    private void initARAndDetector() {
        // ── MobileNet detector ────────────────────────────────────────
        try {
            detector = new MobileNetDetector(this, numThreads);
            Log.d(TAG, "MobileNetDetector initialized");
        } catch (IOException e) {
            Toast.makeText(this, "Detector error: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // ── ARCore session ────────────────────────────────────────────
        arCoreManager = new ARCoreManager(this);

        // Enable depth mode before initialize()
        // (configure is called inside ARCoreManager.initialize())
        boolean ok = arCoreManager.initialize();
        if (!ok) {
            Toast.makeText(this, "ARCore not available — depth disabled",
                Toast.LENGTH_SHORT).show();
            // Continue without depth (depthEstimator will return -1f)
        }

        // Configure GLSurfaceView as the rendering surface
        glSurfaceView.setPreserveEGLContextOnPause(true);
        glSurfaceView.setEGLContextClientVersion(2);
        glSurfaceView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        glSurfaceView.setRenderer(this);
        glSurfaceView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        arInitialized = true;
    }

    // ── GLSurfaceView.Renderer ────────────────────────────────────────
    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        bgRenderer.createOnGlThread();
        if (arCoreManager != null && arInitialized) {
            arCoreManager.setCameraTextureName(bgRenderer.getTextureId());
        }
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        android.opengl.GLES20.glViewport(0, 0, width, height);
        if (arCoreManager != null && arCoreManager.getSession() != null) {
            arCoreManager.getSession().setDisplayGeometry(0, width, height);
        }
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        android.opengl.GLES20.glClear(
                android.opengl.GLES20.GL_COLOR_BUFFER_BIT |
                        android.opengl.GLES20.GL_DEPTH_BUFFER_BIT);

        if (!arInitialized || arCoreManager == null
                || arCoreManager.isSessionPaused()) return;

        try {
            com.google.ar.core.Frame frame = arCoreManager.update();
            if (frame == null) return;

            bgRenderer.draw(frame);

            if (isDetecting && detectBusy.compareAndSet(false, true)) {
                // Acquire depth data HERE on the GL thread while frame is still valid
                final DepthEstimator.DepthData depthData = depthEstimator.acquireDepthData(frame);
                final com.google.ar.core.Frame capturedFrame = frame;
                detectExecutor.execute(() -> {
                    try {
                        runDetection(capturedFrame, depthData);
                    } finally {
                        detectBusy.set(false);
                    }
                });
            }

        } catch (Exception e) {
            Log.w(TAG, "Frame error: " + e.getMessage());
        }
    }

    private void runDetection(com.google.ar.core.Frame frame,
                              DepthEstimator.DepthData depthData) {
        if (detector == null) return;

        Bitmap bmp = frameToBitmap(frame);
        if (bmp == null) return;

        // Rotate 90° to match portrait display
        android.graphics.Matrix matrix = new android.graphics.Matrix();
        matrix.postRotate(90);
        Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0,
                bmp.getWidth(), bmp.getHeight(), matrix, true);
        bmp.recycle();

        lastFrameWidth  = rotated.getWidth();
        lastFrameHeight = rotated.getHeight();

        long t0 = System.currentTimeMillis();
        List<MobileNetDetector.Detection> raw = detector.detect(rotated);
        long inferenceMs = System.currentTimeMillis() - t0;

        List<MobileNetDetector.Detection> filtered = new ArrayList<>();
        for (MobileNetDetector.Detection d : raw) {
            if (d.getConfidence() >= confidenceThreshold) {
                filtered.add(d);
                sessionDetectionCount++;
                if (filtered.size() >= maxResults) break;
            }
        }

        // Measure depth using the pre-acquired snapshot (safe on any thread)
        List<MobileNetDetector.Detection> withDepth = new ArrayList<>();
        for (MobileNetDetector.Detection d : filtered) {
            float distM = depthEstimator.getDistanceMetres(
                    depthData, d.getBoundingBox(), lastFrameWidth, lastFrameHeight);
            withDepth.add(distM >= 0 ? d.withDistance(distM) : d);
        }

        rotated.recycle();

        final long fi = inferenceMs;
        mainHandler.post(() -> updateUI(withDepth, fi));
    }

    private void updateUI(List<MobileNetDetector.Detection> detections, long inferenceMs) {
        inferenceTimeText.setText(inferenceMs + " ms");

        if (detections.isEmpty()) {
            overlayView.clear();
            return;
        }

        overlayView.setDetections(detections, lastFrameWidth, lastFrameHeight);

        // Voice: announce top detection with distance
        MobileNetDetector.Detection top = detections.get(0);
        long now = System.currentTimeMillis();
        boolean newLabel = !top.getLabel().equals(lastAnnouncedLabel);
        boolean throttleExpired = (now - lastAnnounceTimeMs) > 3000;

        if (top.getConfidence() > 0.65f && (newLabel || throttleExpired)) {
            String speech = buildSpeech(top);
            voiceManager.speak(speech);
            if (top.getDistanceMeters() > 0 && top.getDistanceMeters() < 1.5f) {
                hapticManager.vibrateWarning(); // close obstacle warning
            }
            lastAnnouncedLabel  = top.getLabel();
            lastAnnounceTimeMs  = now;
        }
    }

    private String buildSpeech(MobileNetDetector.Detection d) {
        String dist = d.getDistanceSpeech();
        if (dist.isEmpty()) {
            return d.getLabel() + " detected";
        }
        return d.getLabel() + ", " + dist;
        // e.g. "Chair, 1.2 metres"  or  "Person, 30 centimetres"
    }

    // ── Camera image extraction ───────────────────────────────────────
    private Bitmap frameToBitmap(com.google.ar.core.Frame frame) {
        try {
            Image image = frame.acquireCameraImage();
            if (image == null) return null;

            int w = image.getWidth(), h = image.getHeight();
            Image.Plane[] planes = image.getPlanes();
            ByteBuffer yBuf = planes[0].getBuffer();
            ByteBuffer uBuf = planes[1].getBuffer();
            ByteBuffer vBuf = planes[2].getBuffer();

            byte[] nv21 = new byte[yBuf.remaining() + uBuf.remaining() + vBuf.remaining()];
            yBuf.get(nv21, 0, yBuf.remaining());
            vBuf.get(nv21, yBuf.capacity(), vBuf.remaining());
            uBuf.get(nv21, yBuf.capacity() + vBuf.capacity(), uBuf.remaining());

            YuvImage yuvImage = new YuvImage(nv21, ImageFormat.NV21, w, h, null);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            yuvImage.compressToJpeg(new Rect(0, 0, w, h), 75, out);
            byte[] bytes = out.toByteArray();
            image.close();

            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            Log.w(TAG, "frameToBitmap: " + e.getMessage());
            return null;
        }
    }

    // ── Controls setup (identical to original) ────────────────────────
    private void setupControls() {
        expandButton.setOnClickListener(v -> {
            if (controlsExpanded) slideDown(controlsContainer);
            else slideUp(controlsContainer);
            controlsExpanded = !controlsExpanded;
        });

        thresholdSeekBar.setMax(90);
        thresholdSeekBar.setProgress((int)((confidenceThreshold - 0.1f) * 100));
        thresholdValueText.setText(String.format("%.2f", confidenceThreshold));
        thresholdSeekBar.setOnSeekBarChangeListener(new SimpleSeekBar() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean u) {
                confidenceThreshold = 0.1f + p / 100f;
                thresholdValueText.setText(String.format("%.2f", confidenceThreshold));
            }
        });

        maxResultsSeekBar.setMax(9);
        maxResultsSeekBar.setProgress(maxResults - 1);
        maxResultsValueText.setText(String.valueOf(maxResults));
        maxResultsSeekBar.setOnSeekBarChangeListener(new SimpleSeekBar() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean u) {
                maxResults = p + 1;
                maxResultsValueText.setText(String.valueOf(maxResults));
            }
        });

        threadsSeekBar.setMax(3);
        threadsSeekBar.setProgress(numThreads - 1);
        threadsValueText.setText(String.valueOf(numThreads));
        threadsSeekBar.setOnSeekBarChangeListener(new SimpleSeekBar() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean u) {
                numThreads = p + 1;
                threadsValueText.setText(String.valueOf(numThreads));
                if (detector != null) detector.setNumThreads(numThreads);
            }
        });

        if (cpuButton != null) cpuButton.setOnClickListener(v ->
            Toast.makeText(this, "Running on CPU", Toast.LENGTH_SHORT).show());
        if (gpuButton != null) gpuButton.setOnClickListener(v ->
            Toast.makeText(this, "GPU not available in ARCore mode", Toast.LENGTH_SHORT).show());
    }

    private void slideUp(View view) {
        view.setVisibility(View.VISIBLE);
        TranslateAnimation a = new TranslateAnimation(0, 0, view.getHeight(), 0);
        a.setDuration(300); a.setFillAfter(true);
        view.startAnimation(a);
    }

    private void slideDown(View view) {
        TranslateAnimation a = new TranslateAnimation(0, 0, 0, view.getHeight());
        a.setDuration(300); a.setFillAfter(true);
        a.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation animation) {}
            @Override public void onAnimationEnd(Animation animation)   { view.setVisibility(View.GONE); }
            @Override public void onAnimationRepeat(Animation animation) {}
        });
        view.startAnimation(a);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────
    @Override protected void onResume() {
        super.onResume();
        if (arCoreManager != null && arInitialized) arCoreManager.resume();
        if (glSurfaceView != null) glSurfaceView.onResume();
    }

    @Override protected void onPause() {
        super.onPause();
        if (glSurfaceView != null) glSurfaceView.onPause();
        if (arCoreManager != null) arCoreManager.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isDetecting = false;
        detectExecutor.shutdownNow();
        flushDetectionCount();
        if (detector      != null) detector.close();
        if (arCoreManager != null) arCoreManager.destroy();
        if (voiceManager  != null) voiceManager.shutdown();
    }

    private void flushDetectionCount() {
        if (sessionDetectionCount <= 0) return;
        String uid = AuthManager.getInstance().getCurrentUserId();
        if (uid == null) return;
        FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .update("objectsDetected", FieldValue.increment(sessionDetectionCount));
    }

    // ── Permissions ───────────────────────────────────────────────────
    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] perms,
                                           @NonNull int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == CAMERA_PERMISSION_CODE
                && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {
            initARAndDetector();
        } else {
            Toast.makeText(this, "Camera permission required",
                Toast.LENGTH_LONG).show();
            finish();
        }
    }

    // ── SeekBar helper ────────────────────────────────────────────────
    private abstract static class SimpleSeekBar implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar sb) {}
        @Override public void onStopTrackingTouch(SeekBar sb)  {}
    }
}
