package com.example.auralens.ar;

import android.util.Log;
import com.example.auralens.data.RouteAnchor;
import com.google.ar.core.Anchor;
import com.google.ar.core.Pose;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Route Recorder - Automatic anchor placement while walking
 */
public class RouteRecorder {
    private static final String TAG = "RouteRecorder";

    // Auto-placement thresholds
    private static final float DISTANCE_THRESHOLD = 3.5f;  // Place anchor every 3.5 meters
    private static final float TURN_THRESHOLD = 30.0f;     // Turn > 30 degrees
    private static final float STOP_VELOCITY = 0.15f;      // Velocity < 0.15 m/s
    private static final long STOP_DURATION = 1500;        // Stop for 1.5 seconds

    private List<RouteAnchor> recordedAnchors = new ArrayList<>();
    private List<Anchor> arAnchors = new ArrayList<>();
    private ARCoreManager arCore;

    // Tracking state
    private Pose lastAnchorPose;
    private Pose previousPose;
    private float lastYaw = 0f;
    private float totalDistance = 0f;
    private long lastMoveTime = 0;
    private long stoppedSince = 0;
    private boolean isRecording = false;

    public interface RecordingCallback {
        void onAnchorPlaced(RouteAnchor anchor, int count);
        void onDistanceUpdated(float totalDistance);
        void onStatusChanged(String status);
    }

    private RecordingCallback callback;

    public RouteRecorder(ARCoreManager arCore) {
        this.arCore = arCore;
    }

    public void setCallback(RecordingCallback callback) {
        this.callback = callback;
    }

    /**
     * Start recording
     */
    public void startRecording() {
        isRecording = true;
        recordedAnchors.clear();
        arAnchors.clear();
        totalDistance = 0f;
        lastAnchorPose = null;
        previousPose = null;

        // Place starting anchor
        placeAutoAnchor("Start", RouteAnchor.AnchorType.START);

        notifyStatus("Recording started - Walk normally");
        Log.d(TAG, "🎬 Recording started");
    }

    /**
     * Stop recording
     */
    public void stopRecording() {
        isRecording = false;

        // Place final anchor
        placeAutoAnchor("Destination", RouteAnchor.AnchorType.DESTINATION);

        notifyStatus("Recording stopped - " + recordedAnchors.size() + " anchors");
        Log.d(TAG, "⏹️ Recording stopped");
    }

    /**
     * Update recording - call every frame
     */
    public void update() {
        if (!isRecording) {
            return;
        }

        Pose currentPose = arCore.getCurrentPose();
        if (currentPose == null || !arCore.isTracking()) {
            notifyStatus("Waiting for tracking...");
            return;
        }

        notifyStatus("Recording... " + recordedAnchors.size() + " anchors");

        // Update total distance
        if (previousPose != null) {
            float frameDist = arCore.calculateDistance(previousPose, currentPose);
            totalDistance += frameDist;

            if (callback != null) {
                callback.onDistanceUpdated(totalDistance);
            }
        }

        // Check for auto-placement triggers
        checkDistanceTrigger(currentPose);
        checkTurnTrigger(currentPose);
        checkStopTrigger(currentPose);

        previousPose = currentPose;
    }

    /**
     * Check if walked enough distance
     */
    private void checkDistanceTrigger(Pose currentPose) {
        if (lastAnchorPose == null) {
            return;
        }

        float distance = arCore.calculateDistance(lastAnchorPose, currentPose);

        if (distance >= DISTANCE_THRESHOLD) {
            placeAutoAnchor("Continue straight", RouteAnchor.AnchorType.STRAIGHT);
        }
    }

    /**
     * Check if user turned
     */
    private void checkTurnTrigger(Pose currentPose) {
        float currentYaw = getYaw(currentPose);

        if (lastAnchorPose != null) {
            float yawDiff = Math.abs(currentYaw - lastYaw);

            // Normalize angle difference
            if (yawDiff > 180) {
                yawDiff = 360 - yawDiff;
            }

            if (yawDiff > TURN_THRESHOLD) {
                String direction = (currentYaw - lastYaw) > 0 ? "right" : "left";

                // Normalize for wrap-around
                if (yawDiff > 180) {
                    direction = direction.equals("right") ? "left" : "right";
                }

                placeAutoAnchor("Turn " + direction, RouteAnchor.AnchorType.TURN);
                lastYaw = currentYaw;
            }
        } else {
            lastYaw = currentYaw;
        }
    }

    /**
     * Check if user stopped walking
     */
    private void checkStopTrigger(Pose currentPose) {
        if (previousPose == null) {
            return;
        }

        float velocity = arCore.calculateDistance(previousPose, currentPose);
        long currentTime = System.currentTimeMillis();

        if (velocity < STOP_VELOCITY) {
            if (stoppedSince == 0) {
                stoppedSince = currentTime;
            } else if (currentTime - stoppedSince > STOP_DURATION &&
                    currentTime - lastMoveTime > STOP_DURATION) {

                // User has been stopped for long enough
                placeAutoAnchor("Stop point", RouteAnchor.AnchorType.STOP);
                lastMoveTime = currentTime;
                stoppedSince = 0;
            }
        } else {
            stoppedSince = 0;
        }
    }

    /**
     * Place an automatic anchor
     */
    private void placeAutoAnchor(String instruction, RouteAnchor.AnchorType type) {
        Anchor anchor = arCore.placeAnchor();
        if (anchor == null) {
            Log.w(TAG, "Failed to place anchor");
            return;
        }

        Pose pose = anchor.getPose();
        RouteAnchor routeAnchor = createRouteAnchor(pose, instruction, type);

        // Calculate distance from last anchor
        if (lastAnchorPose != null && recordedAnchors.size() > 0) {
            float dist = arCore.calculateDistance(lastAnchorPose, pose);
            RouteAnchor lastAnchor = recordedAnchors.get(recordedAnchors.size() - 1);
            lastAnchor.setDistanceToNext(dist);
        }

        recordedAnchors.add(routeAnchor);
        arAnchors.add(anchor);
        lastAnchorPose = pose;

        if (callback != null) {
            callback.onAnchorPlaced(routeAnchor, recordedAnchors.size());
        }

        Log.d(TAG, String.format("📍 Anchor #%d: %s at (%.2f, %.2f, %.2f)",
                recordedAnchors.size(), instruction,
                pose.tx(), pose.ty(), pose.tz()));
    }

    /**
     * Place manual anchor (for destination)
     */
    public void placeManualAnchor(String instruction) {
        if (!isRecording) {
            return;
        }
        placeAutoAnchor(instruction, RouteAnchor.AnchorType.DESTINATION);
    }

    /**
     * Create RouteAnchor from pose
     */
    private RouteAnchor createRouteAnchor(Pose pose, String instruction, RouteAnchor.AnchorType type) {
        RouteAnchor anchor = new RouteAnchor();
        anchor.setAnchorId(UUID.randomUUID().toString());
        anchor.setSequenceNumber(recordedAnchors.size());
        anchor.setPosX(pose.tx());
        anchor.setPosY(pose.ty());
        anchor.setPosZ(pose.tz());
        anchor.setRotX(pose.qx());
        anchor.setRotY(pose.qy());
        anchor.setRotZ(pose.qz());
        anchor.setRotW(pose.qw());
        anchor.setInstruction(instruction);
        anchor.setType(type);
        anchor.setTimestamp(System.currentTimeMillis());
        return anchor;
    }

    /**
     * Get yaw from pose
     */
    private float getYaw(Pose pose) {
        float[] q = {pose.qx(), pose.qy(), pose.qz(), pose.qw()};
        float siny_cosp = 2 * (q[3] * q[2] + q[0] * q[1]);
        float cosy_cosp = 1 - 2 * (q[1] * q[1] + q[2] * q[2]);
        return (float) Math.toDegrees(Math.atan2(siny_cosp, cosy_cosp));
    }

    private void notifyStatus(String status) {
        if (callback != null) {
            callback.onStatusChanged(status);
        }
    }

    // Getters
    public List<RouteAnchor> getRecordedAnchors() {
        return new ArrayList<>(recordedAnchors);
    }

    public float getTotalDistance() {
        return totalDistance;
    }

    public int getAnchorCount() {
        return recordedAnchors.size();
    }

    public boolean isRecording() {
        return isRecording;
    }

    public void clear() {
        recordedAnchors.clear();

        for (Anchor anchor : arAnchors) {
            anchor.detach();
        }
        arAnchors.clear();

        totalDistance = 0f;
        lastAnchorPose = null;
        isRecording = false;
    }
}