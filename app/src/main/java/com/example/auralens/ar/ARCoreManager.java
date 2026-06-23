package com.example.auralens.ar;

import android.app.Activity;
import android.util.Log;

import com.google.ar.core.Anchor;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Camera;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.UnavailableException;

import java.util.ArrayList;
import java.util.List;

/**
 * ARCoreManager — SLAM tracking + Cloud Anchor hosting/resolving.
 *
 * Cloud Anchor flow:
 *   RECORDING:   hostCloudAnchor(localAnchor, callback)
 *                → ARCore uploads visual features to Google
 *                → callback returns a cloudAnchorId string
 *                → save that ID to the Route in the database
 *
 *   NAVIGATING:  resolveCloudAnchor(cloudAnchorId, callback)
 *                → ARCore downloads the feature map from Google
 *                → callback returns a resolved Anchor whose Pose
 *                   is in the exact same real-world coordinate frame
 *                   as when it was hosted
 *                → use that resolved Anchor as the navigation origin
 */
public class ARCoreManager {

    private static final String TAG = "ARCoreManager";

    // ── Callbacks ────────────────────────────────────────────────────

    public interface CloudAnchorHostCallback {
        /** Called on the main thread when hosting succeeds or fails. */
        void onHosted(String cloudAnchorId, boolean success);
    }

    public interface CloudAnchorResolveCallback {
        /** Called on the main thread when resolving succeeds or fails. */
        void onResolved(Anchor anchor, boolean success);
    }

    // ── State ────────────────────────────────────────────────────────

    private Session      session;
    private Activity     activity;
    private boolean      isSessionPaused = false;

    private Pose         currentPose;
    private TrackingState trackingState = TrackingState.STOPPED;

    private List<Anchor> placedAnchors = new ArrayList<>();

    // Pending cloud anchor operations (polled each frame)
    private Anchor                    pendingHostAnchor;
    private CloudAnchorHostCallback   pendingHostCallback;

    private Anchor                    pendingResolveAnchor;
    private CloudAnchorResolveCallback pendingResolveCallback;

    // ─────────────────────────────────────────────────────────────────

    public ARCoreManager(Activity activity) {
        this.activity = activity;
    }

    // ── Init ─────────────────────────────────────────────────────────

    public boolean initialize() {
        try {
            if (session == null) {
                switch (ArCoreApk.getInstance().requestInstall(activity, true)) {
                    case INSTALLED:
                        session = new Session(activity);
                        configureSession();
                        Log.d(TAG, "ARCore session created");
                        return true;
                    case INSTALL_REQUESTED:
                        return false;
                }
            }
            return true;
        } catch (UnavailableException e) {
            Log.e(TAG, "ARCore not available", e);
            return false;
        }
    }

    private void configureSession() {
        Config config = new Config(session);
        config.setUpdateMode(Config.UpdateMode.LATEST_CAMERA_IMAGE);
        config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
        config.setLightEstimationMode(Config.LightEstimationMode.AMBIENT_INTENSITY);

        // Enable Cloud Anchors
        config.setCloudAnchorMode(Config.CloudAnchorMode.ENABLED);

        // Enable Depth API — provides per-pixel distance data for obstacle detection.
        // Falls back gracefully: if the device doesn't support depth, ARCore ignores this.
        if (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
            config.setDepthMode(Config.DepthMode.AUTOMATIC);
            Log.d(TAG, "ARCore Depth API enabled (AUTOMATIC mode)");
        } else {
            config.setDepthMode(Config.DepthMode.DISABLED);
            Log.d(TAG, "ARCore Depth API not supported on this device — depth disabled");
        }

        session.configure(config);
        Log.d(TAG, "Session configured");
    }

    // ── Per-frame update ─────────────────────────────────────────────

    public Frame update() {
        if (session == null || isSessionPaused) return null;

        try {
            Frame frame = session.update();
            Camera camera = frame.getCamera();
            trackingState = camera.getTrackingState();

            if (trackingState == TrackingState.TRACKING) {
                currentPose = camera.getPose();
            }

            // Poll pending cloud anchor operations
            pollHosting();
            pollResolving();

            return frame;
        } catch (CameraNotAvailableException e) {
            Log.e(TAG, "Camera not available", e);
            return null;
        }
    }

    // ── Cloud Anchor: HOST ────────────────────────────────────────────

    /**
     * Host a cloud anchor at the current device position.
     * Call this when the user presses "Start" during recording.
     *
     * @param callback receives (cloudAnchorId, true) on success,
     *                 ("", false) on failure
     */
    public void hostCloudAnchorAtCurrentPose(CloudAnchorHostCallback callback) {
        if (session == null || currentPose == null) {
            callback.onHosted("", false);
            return;
        }
        if (trackingState != TrackingState.TRACKING) {
            Log.w(TAG, "Cannot host — not tracking");
            callback.onHosted("", false);
            return;
        }

        try {
            // Create a local anchor at the current pose, then host it.
            // Use hostCloudAnchor (no TTL argument) — most compatible with API key auth.
            Anchor localAnchor   = session.createAnchor(currentPose);
            pendingHostAnchor    = session.hostCloudAnchor(localAnchor);
            pendingHostCallback  = callback;
            Log.d(TAG, "Cloud anchor hosting started...");
        } catch (Exception e) {
            Log.e(TAG, "Failed to start hosting", e);
            callback.onHosted("", false);
        }
    }

    private void pollHosting() {
        if (pendingHostAnchor == null) return;

        Anchor.CloudAnchorState state = pendingHostAnchor.getCloudAnchorState();

        if (state == Anchor.CloudAnchorState.SUCCESS) {
            String id = pendingHostAnchor.getCloudAnchorId();
            Log.d(TAG, "Cloud anchor hosted: " + id);
            CloudAnchorHostCallback cb = pendingHostCallback;
            pendingHostAnchor   = null;
            pendingHostCallback = null;
            activity.runOnUiThread(() -> cb.onHosted(id, true));

        } else if (state != Anchor.CloudAnchorState.TASK_IN_PROGRESS) {
            Log.e(TAG, "Cloud anchor hosting failed: " + state);
            CloudAnchorHostCallback cb = pendingHostCallback;
            pendingHostAnchor   = null;
            pendingHostCallback = null;
            activity.runOnUiThread(() -> cb.onHosted("", false));
        }
        // TASK_IN_PROGRESS → keep polling
    }

    // ── Cloud Anchor: RESOLVE ─────────────────────────────────────────

    /**
     * Resolve a previously hosted cloud anchor by ID.
     * Call this when navigation starts, before following waypoints.
     *
     * @param cloudAnchorId the ID returned by hostCloudAnchorAtCurrentPose
     * @param callback      receives (resolvedAnchor, true) on success
     */
    public void resolveCloudAnchor(String cloudAnchorId, CloudAnchorResolveCallback callback) {
        if (session == null || cloudAnchorId == null || cloudAnchorId.isEmpty()) {
            callback.onResolved(null, false);
            return;
        }

        try {
            pendingResolveAnchor    = session.resolveCloudAnchor(cloudAnchorId);
            pendingResolveCallback  = callback;
            Log.d(TAG, "Cloud anchor resolving: " + cloudAnchorId);
        } catch (Exception e) {
            Log.e(TAG, "Failed to start resolving", e);
            callback.onResolved(null, false);
        }
    }

    private void pollResolving() {
        if (pendingResolveAnchor == null) return;

        Anchor.CloudAnchorState state = pendingResolveAnchor.getCloudAnchorState();

        if (state == Anchor.CloudAnchorState.SUCCESS) {
            Log.d(TAG, "Cloud anchor resolved successfully");
            Anchor resolved = pendingResolveAnchor;
            CloudAnchorResolveCallback cb = pendingResolveCallback;
            pendingResolveAnchor    = null;
            pendingResolveCallback  = null;
            activity.runOnUiThread(() -> cb.onResolved(resolved, true));

        } else if (state != Anchor.CloudAnchorState.TASK_IN_PROGRESS) {
            Log.e(TAG, "Cloud anchor resolve failed: " + state);
            CloudAnchorResolveCallback cb = pendingResolveCallback;
            pendingResolveAnchor    = null;
            pendingResolveCallback  = null;
            activity.runOnUiThread(() -> cb.onResolved(null, false));
        }
    }

    // ── Local anchors ─────────────────────────────────────────────────

    public Anchor placeAnchor() {
        if (session == null || currentPose == null
                || trackingState != TrackingState.TRACKING) return null;
        try {
            Anchor anchor = session.createAnchor(currentPose);
            placedAnchors.add(anchor);
            return anchor;
        } catch (Exception e) {
            Log.e(TAG, "Failed to place anchor", e);
            return null;
        }
    }

    // ── Getters / utilities ───────────────────────────────────────────

    public void setCameraTextureName(int textureId) {
        if (session != null) session.setCameraTextureName(textureId);
    }

    public Pose getCurrentPose() { return currentPose; }

    public boolean isTracking() {
        return trackingState == TrackingState.TRACKING;
    }

    public boolean isSessionPaused() { return isSessionPaused; }

    public Session getSession() { return session; }

    public TrackingState getTrackingState() { return trackingState; }

    public float calculateDistance(Pose p1, Pose p2) {
        float dx = p2.tx() - p1.tx();
        float dy = p2.ty() - p1.ty();
        float dz = p2.tz() - p1.tz();
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // ── Session lifecycle ─────────────────────────────────────────────

    public void resume() {
        if (session != null) {
            try {
                session.resume();
                isSessionPaused = false;
            } catch (CameraNotAvailableException e) {
                Log.e(TAG, "Camera not available on resume", e);
            }
        }
    }

    public void pause() {
        if (session != null) {
            session.pause();
            isSessionPaused = true;
        }
    }

    public void destroy() {
        pendingHostAnchor    = null;
        pendingHostCallback  = null;
        pendingResolveAnchor = null;
        pendingResolveCallback = null;
        for (Anchor a : placedAnchors) a.detach();
        placedAnchors.clear();
        if (session != null) {
            session.close();
            session = null;
        }
        currentPose = null;
    }

    public void clearAnchors() {
        for (Anchor a : placedAnchors) a.detach();
        placedAnchors.clear();
    }

    public List<Anchor> getPlacedAnchors() {
        return new ArrayList<>(placedAnchors);
    }
}