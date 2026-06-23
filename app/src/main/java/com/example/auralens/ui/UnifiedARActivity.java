package com.example.auralens.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.ar.ARCoreManager;
import com.example.auralens.detection.MobileNetDetector;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.ar.core.Frame;
import com.google.ar.core.exceptions.CameraNotAvailableException;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * UnifiedARActivity — AR navigation + live object detection.
 *
 * Uses the real APIs:
 *   ARCoreManager(Activity)          — single-arg constructor
 *   arCoreManager.update()           — returns Frame each GL frame
 *   MobileNetDetector(Context)       — constructor throws IOException
 *   detector.detect(Bitmap)          — synchronous, returns List<Detection>
 *   Detection.getLabel/getConfidence — getter methods on inner class
 */
public class UnifiedARActivity extends AppCompatActivity implements GLSurfaceView.Renderer {

    private static final String TAG      = "UnifiedARActivity";
    private static final int    PERM_CODE = 300;

    // ── Managers ──────────────────────────────────────────────────────
    private VoiceManager       voiceManager;
    private HapticManager      hapticManager;
    private ARCoreManager      arCoreManager;
    private MobileNetDetector  detector;

    // ── UI ────────────────────────────────────────────────────────────
    private GLSurfaceView        glSurfaceView;
    private DetectionOverlay     detectionOverlay;
    private TextView             tvStatus;
    private TextView             tvDetectionLabel;
    private FloatingActionButton fabVoiceToggle;
    private MaterialButton       btnStopUnified;

    // ── Threading ─────────────────────────────────────────────────────
    private final Handler         mainHandler    = new Handler(Looper.getMainLooper());
    private final ExecutorService detectionExec  = Executors.newSingleThreadExecutor();
    private final AtomicBoolean   detectBusy     = new AtomicBoolean(false);

    // ── State ─────────────────────────────────────────────────────────
    private boolean voiceEnabled      = true;
    private boolean sessionStarted    = false;
    private String  lastLabel         = "";
    private long    lastAnnounceTime  = 0;

    // ══════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_unified_ar);

        voiceManager  = VoiceManager.getInstance(this);
        hapticManager = HapticManager.getInstance(this);

        bindViews();
        initDetector();

        if (hasCameraPermission()) {
            initARSession();
        } else {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.CAMERA}, PERM_CODE);
        }
    }

    // ── Bind ──────────────────────────────────────────────────────────
    private void bindViews() {
        glSurfaceView    = findViewById(R.id.glSurfaceView);
        detectionOverlay = findViewById(R.id.detectionOverlay);
        tvStatus         = findViewById(R.id.tvStatus);
        tvDetectionLabel = findViewById(R.id.tvDetectionLabel);
        fabVoiceToggle   = findViewById(R.id.fabVoiceToggle);
        btnStopUnified   = findViewById(R.id.btnStopUnified);

        fabVoiceToggle.setOnClickListener(v -> {
            voiceEnabled = !voiceEnabled;
            hapticManager.vibrateSuccess();
            Toast.makeText(this, voiceEnabled ? "Voice on" : "Voice off",
                Toast.LENGTH_SHORT).show();
        });
        btnStopUnified.setOnClickListener(v -> finish());

        // Configure GL surface
        glSurfaceView.setPreserveEGLContextOnPause(true);
        glSurfaceView.setEGLContextClientVersion(2);
        glSurfaceView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        glSurfaceView.setRenderer(this);
        glSurfaceView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
    }

    // ── Detector init (constructor throws IOException) ─────────────────
    private void initDetector() {
        try {
            detector = new MobileNetDetector(this);
            Log.d(TAG, "MobileNetDetector initialized");
        } catch (IOException e) {
            Log.e(TAG, "Failed to initialize detector", e);
            detector = null;
            mainHandler.post(() ->
                Toast.makeText(this, "Object detection unavailable", Toast.LENGTH_SHORT).show());
        }
    }

    // ── ARCore session ────────────────────────────────────────────────
    private void initARSession() {
        arCoreManager = new ARCoreManager(this);     // single-arg constructor
        boolean ok = arCoreManager.initialize();
        sessionStarted = ok;

        if (ok) {
            tvStatus.setText("Unified AR active");
            voiceManager.speak("Unified AR mode active. Navigation and object detection running.");
        } else {
            tvStatus.setText("ARCore unavailable — detection only");
            voiceManager.speak("AR not available. Running object detection only.");
        }
    }

    // ── GLSurfaceView.Renderer ────────────────────────────────────────
    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        if (arCoreManager != null && sessionStarted) {
            int[] textures = new int[1];
            gl.glGenTextures(1, textures, 0);
            arCoreManager.setCameraTextureName(textures[0]);
        }
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        gl.glViewport(0, 0, width, height);
    }

    /**
     * Called ~60x/sec on the GL thread.
     * Pull an ARCore frame, then dispatch a Bitmap to the detector
     * on a background thread (skip if detector is still busy).
     */
    @Override
    public void onDrawFrame(GL10 gl) {
        if (arCoreManager == null || !sessionStarted) return;

        Frame frame = arCoreManager.update();
        if (frame == null || detector == null) return;

        // Only dispatch a new detection if the previous one finished
        if (detectBusy.compareAndSet(false, true)) {
            // Extract camera image as Bitmap on this GL thread
            Bitmap bmp = frameToBitmap(frame);
            if (bmp == null) {
                detectBusy.set(false);
                return;
            }

            detectionExec.execute(() -> {
                try {
                    // detect() is synchronous and returns List<Detection>
                    List<MobileNetDetector.Detection> results = detector.detect(bmp);
                    bmp.recycle();
                    final int bmpW = bmp.getWidth(); final int bmpH = bmp.getHeight(); mainHandler.post(() -> handleResults(results, bmpW, bmpH));
                } finally {
                    detectBusy.set(false);
                }
            });
        }
    }

    /** Convert an ARCore Frame's camera image to a Bitmap. */
    private Bitmap frameToBitmap(Frame frame) {
        try {
            android.media.Image image = frame.acquireCameraImage();
            if (image == null) return null;

            int width  = image.getWidth();
            int height = image.getHeight();

            // YUV_420_888 → ARGB_8888 via NV21 intermediate
            android.media.Image.Plane[] planes = image.getPlanes();
            ByteBuffer yBuf  = planes[0].getBuffer();
            ByteBuffer uBuf  = planes[1].getBuffer();
            ByteBuffer vBuf  = planes[2].getBuffer();

            int ySize = yBuf.remaining();
            int uSize = uBuf.remaining();
            int vSize = vBuf.remaining();

            byte[] nv21 = new byte[ySize + uSize + vSize];
            yBuf.get(nv21, 0, ySize);
            vBuf.get(nv21, ySize, vSize);
            uBuf.get(nv21, ySize + vSize, uSize);

            android.graphics.YuvImage yuvImage =
                new android.graphics.YuvImage(nv21, ImageFormat.NV21, width, height, null);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            yuvImage.compressToJpeg(new android.graphics.Rect(0, 0, width, height), 80, out);
            byte[] jpegBytes = out.toByteArray();
            image.close();

            return android.graphics.BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.length);
        } catch (Exception e) {
            Log.w(TAG, "frameToBitmap failed: " + e.getMessage());
            return null;
        }
    }

    /** Update UI and speak announcements based on detection results. */
    private void handleResults(List<MobileNetDetector.Detection> results, int imgW, int imgH) {
        if (results == null || results.isEmpty()) {
            tvDetectionLabel.setVisibility(View.GONE);
            return;
        }

        MobileNetDetector.Detection top = results.get(0);
        // Use the real getter methods: getLabel() and getConfidence()
        String label      = top.getLabel();
        float  confidence = top.getConfidence();

        tvDetectionLabel.setText(label + " (" + (int)(confidence * 100) + "%)");
        tvDetectionLabel.setVisibility(View.VISIBLE);

        // Throttled voice + haptic — announce each unique label at most once per 3 s
        long now = System.currentTimeMillis();
        if (confidence > 0.7f &&
                (!label.equals(lastLabel) || now - lastAnnounceTime > 3000)) {
            if (voiceEnabled) voiceManager.speak(label + " detected");
            hapticManager.vibrateWarning();
            lastLabel        = label;
            lastAnnounceTime = now;
        }

        detectionOverlay.setDetections(results, imgW, imgH);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────
    @Override
    protected void onResume() {
        super.onResume();
        if (arCoreManager != null && sessionStarted) arCoreManager.resume();
        glSurfaceView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        glSurfaceView.onPause();
        if (arCoreManager != null) arCoreManager.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        detectionExec.shutdownNow();
        if (detector      != null) detector.close();
        if (arCoreManager != null) arCoreManager.destroy();
        if (voiceManager  != null) voiceManager.shutdown();
    }

    // ── Permissions ───────────────────────────────────────────────────
    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == PERM_CODE && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {
            initARSession();
        } else {
            Toast.makeText(this, "Camera permission required", Toast.LENGTH_SHORT).show();
            finish();
        }
    }
}
