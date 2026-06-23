package com.example.auralens.navigation;

import android.content.Context;
import android.location.Location;
import android.util.Log;

import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;

import org.osmdroid.util.GeoPoint;

import java.util.List;

public class NavigationGuide {
    private static final String TAG = "NavigationGuide";

    private VoiceManager voiceManager;
    private HapticManager hapticManager;
    private RouteManager.RouteResult currentRoute;
    private int currentStepIndex = 0;

    private static final float ARRIVAL_DISTANCE = 20.0f; // 20 meters
    private static final float ANNOUNCEMENT_DISTANCE_FAR = 200.0f; // 200 meters
    private static final float ANNOUNCEMENT_DISTANCE_NEAR = 50.0f; // 50 meters
    private static final float ANNOUNCEMENT_DISTANCE_IMMEDIATE = 15.0f; // 15 meters

    private Location lastLocation;
    private boolean navigationStarted = false;
    private NavigationListener listener;

    public interface NavigationListener {
        void onStepChanged(int stepIndex, RouteManager.NavigationStep step);
        void onDestinationReached();
        void onOffRoute(float distanceFromRoute);
        void onNavigationUpdate(String status);
    }

    public NavigationGuide(Context context) {
        this.voiceManager = VoiceManager.getInstance(context);
        this.hapticManager = HapticManager.getInstance(context);
    }

    public void setListener(NavigationListener listener) {
        this.listener = listener;
    }

    public void startNavigation(RouteManager.RouteResult route) {
        this.currentRoute = route;
        this.currentStepIndex = 0;
        this.navigationStarted = true;

        if (currentRoute.navigationSteps != null && !currentRoute.navigationSteps.isEmpty()) {
            announce("Navigation started. Total distance: " + currentRoute.getReadableDistance() +
                    ". Estimated time: " + currentRoute.getReadableDuration());
            hapticManager.vibrateSuccess();

            // Announce first instruction
            RouteManager.NavigationStep firstStep = currentRoute.navigationSteps.get(0);
            announceInstruction(firstStep, ANNOUNCEMENT_DISTANCE_FAR);
        }
    }

    public void updateLocation(Location location) {
        if (!navigationStarted || currentRoute == null || currentRoute.navigationSteps == null) {
            return;
        }

        lastLocation = location;

        // Check if destination reached
        if (isDestinationReached(location)) {
            onDestinationReached();
            return;
        }

        // Check current step
        if (currentStepIndex < currentRoute.navigationSteps.size()) {
            RouteManager.NavigationStep currentStep = currentRoute.navigationSteps.get(currentStepIndex);

            if (currentStep.location != null) {
                Location stepLocation = new Location("");
                stepLocation.setLatitude(currentStep.location.getLatitude());
                stepLocation.setLongitude(currentStep.location.getLongitude());

                float distanceToStep = location.distanceTo(stepLocation);

                // Announce instructions at different distances
                if (distanceToStep <= ANNOUNCEMENT_DISTANCE_IMMEDIATE && !currentStep.announced) {
                    announceInstruction(currentStep, ANNOUNCEMENT_DISTANCE_IMMEDIATE);
                    currentStep.announced = true;
                    hapticManager.vibrateWarning();
                } else if (distanceToStep <= ANNOUNCEMENT_DISTANCE_NEAR && !currentStep.announced) {
                    announceInstruction(currentStep, ANNOUNCEMENT_DISTANCE_NEAR);
                    currentStep.announced = true;
                } else if (distanceToStep <= ANNOUNCEMENT_DISTANCE_FAR && !currentStep.announced) {
                    announceInstruction(currentStep, ANNOUNCEMENT_DISTANCE_FAR);
                    currentStep.announced = true;
                }

                // Move to next step if passed current one
                if (distanceToStep < ARRIVAL_DISTANCE) {
                    moveToNextStep();
                }

                // Update status
                if (listener != null) {
                    String status = String.format("Distance to next turn: %s",
                            GPSManager.getReadableDistance(distanceToStep));
                    listener.onNavigationUpdate(status);
                }
            }
        }
    }

    private void announceInstruction(RouteManager.NavigationStep step, float distance) {
        String distanceText;
        if (distance <= ANNOUNCEMENT_DISTANCE_IMMEDIATE) {
            distanceText = "Now";
        } else if (distance <= ANNOUNCEMENT_DISTANCE_NEAR) {
            distanceText = "In 50 meters";
        } else {
            distanceText = "In 200 meters";
        }

        String announcement = distanceText + ", " + step.instruction;
        announce(announcement);

        Log.d(TAG, "Announced: " + announcement);
    }

    private void moveToNextStep() {
        currentStepIndex++;

        if (currentStepIndex < currentRoute.navigationSteps.size()) {
            RouteManager.NavigationStep nextStep = currentRoute.navigationSteps.get(currentStepIndex);

            if (listener != null) {
                listener.onStepChanged(currentStepIndex, nextStep);
            }

            hapticManager.vibrateSuccess();
            Log.d(TAG, "Moved to step " + currentStepIndex);
        }
    }

    private boolean isDestinationReached(Location location) {
        if (currentRoute.routePoints == null || currentRoute.routePoints.isEmpty()) {
            return false;
        }

        GeoPoint destination = currentRoute.routePoints.get(currentRoute.routePoints.size() - 1);
        Location destLocation = new Location("");
        destLocation.setLatitude(destination.getLatitude());
        destLocation.setLongitude(destination.getLongitude());

        float distanceToDestination = location.distanceTo(destLocation);
        return distanceToDestination < ARRIVAL_DISTANCE;
    }

    private void onDestinationReached() {
        navigationStarted = false;
        announce("You have arrived at your destination");
        hapticManager.vibratePattern(new long[]{0, 200, 100, 200, 100, 200});

        if (listener != null) {
            listener.onDestinationReached();
        }

        Log.d(TAG, "Destination reached");
    }

    public void stopNavigation() {
        navigationStarted = false;
        currentRoute = null;
        currentStepIndex = 0;
        announce("Navigation stopped");
    }

    private void announce(String text) {
        if (voiceManager != null) {
            voiceManager.speak(text);
        }
        Log.d(TAG, "Voice: " + text);
    }

    public boolean isNavigating() {
        return navigationStarted;
    }

    public int getCurrentStepIndex() {
        return currentStepIndex;
    }

    public RouteManager.NavigationStep getCurrentStep() {
        if (currentRoute != null && currentRoute.navigationSteps != null
                && currentStepIndex < currentRoute.navigationSteps.size()) {
            return currentRoute.navigationSteps.get(currentStepIndex);
        }
        return null;
    }

    public float getDistanceToDestination() {
        if (lastLocation == null || currentRoute == null || currentRoute.routePoints == null
                || currentRoute.routePoints.isEmpty()) {
            return 0;
        }

        GeoPoint destination = currentRoute.routePoints.get(currentRoute.routePoints.size() - 1);
        Location destLocation = new Location("");
        destLocation.setLatitude(destination.getLatitude());
        destLocation.setLongitude(destination.getLongitude());

        return lastLocation.distanceTo(destLocation);
    }

    public String getRemainingDistanceText() {
        float distance = getDistanceToDestination();
        return GPSManager.getReadableDistance(distance);
    }
}