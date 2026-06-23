package com.example.auralens.navigation;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

public class GPSManager {
    private static final String TAG = "GPSManager";
    private static GPSManager instance;

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private Location currentLocation;
    private GPSListener listener;

    private static final long UPDATE_INTERVAL = 2000; // 2 seconds
    private static final long FASTEST_INTERVAL = 1000; // 1 second
    private static final float MIN_DISTANCE = 2.0f; // 2 meters

    public interface GPSListener {
        void onLocationUpdate(Location location);
        void onLocationError(String error);
    }

    private GPSManager() {
        // Private constructor for singleton
    }

    public static GPSManager getInstance(Context context) {
        if (instance == null) {
            instance = new GPSManager();
            instance.fusedLocationClient = LocationServices.getFusedLocationProviderClient(context);
        }
        return instance;
    }

    public void setListener(GPSListener listener) {
        this.listener = listener;
    }

    public void startLocationUpdates(Context context) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            if (listener != null) {
                listener.onLocationError("Location permission not granted");
            }
            return;
        }

        LocationRequest locationRequest = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL)
                .setMinUpdateIntervalMillis(FASTEST_INTERVAL)
                .setMinUpdateDistanceMeters(MIN_DISTANCE)
                .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult == null) {
                    return;
                }

                for (Location location : locationResult.getLocations()) {
                    currentLocation = location;
                    Log.d(TAG, "Location update: " + location.getLatitude() + ", " + location.getLongitude());

                    if (listener != null) {
                        listener.onLocationUpdate(location);
                    }
                }
            }
        };

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
        Log.d(TAG, "Location updates started");
    }

    public void stopLocationUpdates() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
            Log.d(TAG, "Location updates stopped");
        }
    }

    public void getCurrentLocation(Context context, LocationResultCallback callback) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            callback.onError("Location permission not granted");
            return;
        }

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        currentLocation = location;
                        callback.onSuccess(location);
                    } else {
                        callback.onError("Unable to get location");
                    }
                })
                .addOnFailureListener(e -> {
                    callback.onError("Error getting location: " + e.getMessage());
                });
    }

    public Location getLastKnownLocation() {
        return currentLocation;
    }

    public interface LocationResultCallback {
        void onSuccess(Location location);
        void onError(String error);
    }

    // Calculate distance between two locations in meters
    public static float calculateDistance(Location start, Location end) {
        return start.distanceTo(end);
    }

    // Calculate bearing (direction) from one location to another
    public static float calculateBearing(Location start, Location end) {
        return start.bearingTo(end);
    }

    // Get human-readable distance
    public static String getReadableDistance(float meters) {
        if (meters < 1000) {
            return String.format("%.0f meters", meters);
        } else {
            return String.format("%.1f km", meters / 1000);
        }
    }

    // Get direction text from bearing
    public static String getDirectionFromBearing(float bearing) {
        if (bearing < 0) bearing += 360;

        if (bearing >= 337.5 || bearing < 22.5) return "North";
        if (bearing >= 22.5 && bearing < 67.5) return "Northeast";
        if (bearing >= 67.5 && bearing < 112.5) return "East";
        if (bearing >= 112.5 && bearing < 157.5) return "Southeast";
        if (bearing >= 157.5 && bearing < 202.5) return "South";
        if (bearing >= 202.5 && bearing < 247.5) return "Southwest";
        if (bearing >= 247.5 && bearing < 292.5) return "West";
        if (bearing >= 292.5 && bearing < 337.5) return "Northwest";

        return "Unknown";
    }
}