package com.example.auralens.navigation;

import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;

import org.osmdroid.util.GeoPoint;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class RouteManager {
    private static final String TAG = "RouteManager";
    private static final String OSRM_BASE_URL = "https://router.project-osrm.org/route/v1/foot/";

    private OkHttpClient client;
    private Gson gson;
    private Handler mainHandler;

    public interface RouteCallback {
        void onRouteCalculated(RouteResult result);
        void onRouteError(String error);
    }

    public RouteManager() {
        client = new OkHttpClient();
        gson = new Gson();
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public void calculateRoute(Location start, Location destination, RouteCallback callback) {
        String url = buildRouteUrl(start, destination);
        Log.d(TAG, "Calculating route: " + url);

        Request request = new Request.Builder()
                .url(url)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Route calculation failed", e);
                mainHandler.post(() -> callback.onRouteError("Failed to calculate route: " + e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    mainHandler.post(() -> callback.onRouteError("Server error: " + response.code()));
                    return;
                }

                try {
                    String jsonData = response.body().string();
                    OSRMResponse osrmResponse = gson.fromJson(jsonData, OSRMResponse.class);

                    if (osrmResponse != null && osrmResponse.routes != null && !osrmResponse.routes.isEmpty()) {
                        RouteResult result = parseRouteResult(osrmResponse);
                        mainHandler.post(() -> callback.onRouteCalculated(result));
                    } else {
                        mainHandler.post(() -> callback.onRouteError("No route found"));
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing route", e);
                    mainHandler.post(() -> callback.onRouteError("Error parsing route data"));
                }
            }
        });
    }

    private String buildRouteUrl(Location start, Location destination) {
        return OSRM_BASE_URL +
                start.getLongitude() + "," + start.getLatitude() + ";" +
                destination.getLongitude() + "," + destination.getLatitude() +
                "?overview=full&steps=true&geometries=geojson";
    }

    private RouteResult parseRouteResult(OSRMResponse response) {
        RouteResult result = new RouteResult();

        Route route = response.routes.get(0);
        result.distance = route.distance;
        result.duration = route.duration;

        // Parse geometry points
        result.routePoints = new ArrayList<>();
        if (route.geometry != null && route.geometry.coordinates != null) {
            for (double[] coord : route.geometry.coordinates) {
                result.routePoints.add(new GeoPoint(coord[1], coord[0])); // lat, lon
            }
        }

        // Parse steps for turn-by-turn navigation
        result.navigationSteps = new ArrayList<>();
        if (route.legs != null && !route.legs.isEmpty()) {
            for (Step step : route.legs.get(0).steps) {
                NavigationStep navStep = new NavigationStep();
                navStep.instruction = step.maneuver != null ? getManeuverInstruction(step.maneuver) : "Continue";
                navStep.distance = step.distance;
                navStep.duration = step.duration;

                if (step.maneuver != null && step.maneuver.location != null && step.maneuver.location.length >= 2) {
                    navStep.location = new GeoPoint(step.maneuver.location[1], step.maneuver.location[0]);
                }

                result.navigationSteps.add(navStep);
            }
        }

        return result;
    }

    private String getManeuverInstruction(Maneuver maneuver) {
        String type = maneuver.type != null ? maneuver.type : "";
        String modifier = maneuver.modifier != null ? maneuver.modifier : "";

        switch (type) {
            case "turn":
                return "Turn " + modifier;
            case "new name":
                return "Continue";
            case "depart":
                return "Head " + modifier;
            case "arrive":
                return "Arrive at destination";
            case "merge":
                return "Merge " + modifier;
            case "on ramp":
                return "Take the ramp " + modifier;
            case "off ramp":
                return "Take the exit " + modifier;
            case "fork":
                return "Take the fork " + modifier;
            case "end of road":
                return "At the end of the road, turn " + modifier;
            case "continue":
                return "Continue " + modifier;
            case "roundabout":
                return "Take the roundabout";
            default:
                return "Continue";
        }
    }

    // OSRM Response Classes
    private static class OSRMResponse {
        @SerializedName("routes")
        List<Route> routes;
    }

    private static class Route {
        @SerializedName("distance")
        double distance;

        @SerializedName("duration")
        double duration;

        @SerializedName("geometry")
        Geometry geometry;

        @SerializedName("legs")
        List<Leg> legs;
    }

    private static class Geometry {
        @SerializedName("coordinates")
        List<double[]> coordinates;
    }

    private static class Leg {
        @SerializedName("steps")
        List<Step> steps;
    }

    private static class Step {
        @SerializedName("distance")
        double distance;

        @SerializedName("duration")
        double duration;

        @SerializedName("maneuver")
        Maneuver maneuver;
    }

    private static class Maneuver {
        @SerializedName("type")
        String type;

        @SerializedName("modifier")
        String modifier;

        @SerializedName("location")
        double[] location;
    }

    // Result Classes
    public static class RouteResult {
        public double distance; // in meters
        public double duration; // in seconds
        public List<GeoPoint> routePoints;
        public List<NavigationStep> navigationSteps;

        public String getReadableDistance() {
            if (distance < 1000) {
                return String.format("%.0f m", distance);
            } else {
                return String.format("%.1f km", distance / 1000);
            }
        }

        public String getReadableDuration() {
            int minutes = (int) (duration / 60);
            if (minutes < 60) {
                return minutes + " min";
            } else {
                int hours = minutes / 60;
                int remainingMinutes = minutes % 60;
                return hours + "h " + remainingMinutes + "m";
            }
        }
    }

    public static class NavigationStep {
        public String instruction;
        public double distance;
        public double duration;
        public GeoPoint location;
        public boolean announced = false;

        public String getDistanceText() {
            if (distance < 1000) {
                return String.format("in %.0f meters", distance);
            } else {
                return String.format("in %.1f kilometers", distance / 1000);
            }
        }
    }
}