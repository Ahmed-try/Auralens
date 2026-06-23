package com.example.auralens.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.navigation.GPSManager;
import com.example.auralens.navigation.NavigationGuide;
import com.example.auralens.navigation.RouteManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import com.example.auralens.data.AuthManager;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

public class OutdoorNavigationActivity extends AppCompatActivity implements
        GPSManager.GPSListener, NavigationGuide.NavigationListener {

    private static final String TAG = "OutdoorNavActivity";
    private static final int LOCATION_PERMISSION_REQUEST = 100;

    // UI Components
    private MapView mapView;
    private TextView statusText, distanceText, instructionText;
    private Button setDestinationButton, startNavigationButton, stopNavigationButton;
    private ImageButton centerLocationButton, backButton;
    private FloatingActionButton voiceButton;

    // Managers
    private GPSManager gpsManager;
    private RouteManager routeManager;
    private NavigationGuide navigationGuide;
    private VoiceManager voiceManager;
    private HapticManager hapticManager;

    // Map overlays
    private MyLocationNewOverlay myLocationOverlay;
    private Marker destinationMarker;
    private Polyline routePolyline;

    // State
    private Location currentLocation;
    private Location destinationLocation;
    private RouteManager.RouteResult currentRoute;
    private boolean isNavigating = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Configure OSMDroid
        Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this));
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_outdoor_navigation);

        initializeManagers();
        initializeViews();
        setupMap();
        setupClickListeners();
        checkPermissionsAndStartGPS();
    }

    private void initializeManagers() {
        gpsManager = GPSManager.getInstance(this);
        gpsManager.setListener(this);

        routeManager = new RouteManager();
        navigationGuide = new NavigationGuide(this);
        navigationGuide.setListener(this);

        voiceManager = VoiceManager.getInstance(this);
        hapticManager = HapticManager.getInstance(this);
    }

    private void initializeViews() {
        mapView = findViewById(R.id.mapView);
        statusText = findViewById(R.id.statusText);
        distanceText = findViewById(R.id.distanceText);
        instructionText = findViewById(R.id.instructionText);

        setDestinationButton = findViewById(R.id.setDestinationButton);
        startNavigationButton = findViewById(R.id.startNavigationButton);
        stopNavigationButton = findViewById(R.id.stopNavigationButton);
        centerLocationButton = findViewById(R.id.centerLocationButton);
        backButton = findViewById(R.id.backButton);
        voiceButton = findViewById(R.id.voiceButton);

        // Initially hide navigation controls
        startNavigationButton.setVisibility(View.GONE);
        stopNavigationButton.setVisibility(View.GONE);
        instructionText.setVisibility(View.GONE);
    }

    private void setupMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.setBuiltInZoomControls(false);

        IMapController mapController = mapView.getController();
        mapController.setZoom(15.0);

        // Add my location overlay
        myLocationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), mapView);
        myLocationOverlay.enableMyLocation();
        myLocationOverlay.enableFollowLocation();
        mapView.getOverlays().add(myLocationOverlay);

        // Set up map click listener for destination selection
        mapView.setOnClickListener(v -> {
            // This is handled by long press instead
        });
    }

    private void setupClickListeners() {
        backButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            finish();
        });

        centerLocationButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            centerOnCurrentLocation();
        });

        setDestinationButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            showDestinationDialog();
        });

        startNavigationButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            startNavigation();
        });

        stopNavigationButton.setOnClickListener(v -> {
            hapticManager.vibrateWarning();
            stopNavigation();
        });

        voiceButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Voice guidance is active. Speak to interact.");
            Toast.makeText(this, "Voice interaction", Toast.LENGTH_SHORT).show();
        });
    }

    private void checkPermissionsAndStartGPS() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST);
        } else {
            startGPSTracking();
        }
    }

    private void startGPSTracking() {
        gpsManager.startLocationUpdates(this);

        // Get current location
        gpsManager.getCurrentLocation(this, new GPSManager.LocationResultCallback() {
            @Override
            public void onSuccess(Location location) {
                currentLocation = location;
                centerOnLocation(new GeoPoint(location.getLatitude(), location.getLongitude()));
                updateStatus("GPS ready. Tap 'Set Destination' to begin.");
                speak("GPS ready. Location acquired.");
            }

            @Override
            public void onError(String error) {
                updateStatus("Error: " + error);
                speak("Unable to get location. " + error);
            }
        });
    }

    private void showDestinationDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Set Destination");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_set_destination, null);
        EditText latInput = dialogView.findViewById(R.id.latitudeInput);
        EditText lonInput = dialogView.findViewById(R.id.longitudeInput);
        Button useCurrentButton = dialogView.findViewById(R.id.useCurrentLocationButton);

        // Pre-fill with current location + offset for testing
        if (currentLocation != null) {
            latInput.setText(String.valueOf(currentLocation.getLatitude() + 0.01));
            lonInput.setText(String.valueOf(currentLocation.getLongitude() + 0.01));
        }

        useCurrentButton.setOnClickListener(v -> {
            if (currentLocation != null) {
                latInput.setText(String.valueOf(currentLocation.getLatitude()));
                lonInput.setText(String.valueOf(currentLocation.getLongitude()));
            }
        });

        builder.setView(dialogView);
        builder.setPositiveButton("Set", (dialog, which) -> {
            try {
                double lat = Double.parseDouble(latInput.getText().toString());
                double lon = Double.parseDouble(lonInput.getText().toString());
                setDestination(lat, lon);
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Invalid coordinates", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", null);

        builder.create().show();
    }

    private void setDestination(double latitude, double longitude) {
        destinationLocation = new Location("");
        destinationLocation.setLatitude(latitude);
        destinationLocation.setLongitude(longitude);

        // Add destination marker
        if (destinationMarker != null) {
            mapView.getOverlays().remove(destinationMarker);
        }

        destinationMarker = new Marker(mapView);
        destinationMarker.setPosition(new GeoPoint(latitude, longitude));
        destinationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        destinationMarker.setTitle("Destination");
        mapView.getOverlays().add(destinationMarker);

        // Calculate route
        if (currentLocation != null) {
            calculateRoute();
        }

        updateStatus("Destination set. Calculating route...");
        speak("Destination set. Calculating route.");
        hapticManager.vibrateSuccess();
    }

    private void calculateRoute() {
        if (currentLocation == null || destinationLocation == null) {
            Toast.makeText(this, "Current location or destination not available", Toast.LENGTH_SHORT).show();
            return;
        }

        updateStatus("Calculating route...");

        routeManager.calculateRoute(currentLocation, destinationLocation, new RouteManager.RouteCallback() {
            @Override
            public void onRouteCalculated(RouteManager.RouteResult result) {
                currentRoute = result;
                displayRoute(result);

                String message = "Route calculated. Distance: " + result.getReadableDistance() +
                        ". Time: " + result.getReadableDuration();
                updateStatus(message);
                speak(message);

                startNavigationButton.setVisibility(View.VISIBLE);
                hapticManager.vibrateSuccess();
            }

            @Override
            public void onRouteError(String error) {
                updateStatus("Route error: " + error);
                speak("Unable to calculate route. " + error);
                hapticManager.vibrateError();
            }
        });
    }

    private void displayRoute(RouteManager.RouteResult route) {
        // Remove old route if exists
        if (routePolyline != null) {
            mapView.getOverlays().remove(routePolyline);
        }

        // Create new route polyline
        routePolyline = new Polyline(mapView);
        routePolyline.setPoints(route.routePoints);
        routePolyline.setColor(Color.BLUE);
        routePolyline.setWidth(8.0f);
        mapView.getOverlays().add(routePolyline);

        // Update distance display
        distanceText.setText("Distance: " + route.getReadableDistance() + " | Time: " + route.getReadableDuration());
        distanceText.setVisibility(View.VISIBLE);

        mapView.invalidate();
    }

    private void startNavigation() {
        if (currentRoute == null) {
            Toast.makeText(this, "No route available", Toast.LENGTH_SHORT).show();
            return;
        }

        isNavigating = true;
        navigationGuide.startNavigation(currentRoute);

        startNavigationButton.setVisibility(View.GONE);
        stopNavigationButton.setVisibility(View.VISIBLE);
        instructionText.setVisibility(View.VISIBLE);
        setDestinationButton.setEnabled(false);

        updateStatus("Navigation started");
        hapticManager.vibrateSuccess();
    }

    private void stopNavigation() {
        isNavigating = false;
        navigationGuide.stopNavigation();

        startNavigationButton.setVisibility(View.VISIBLE);
        stopNavigationButton.setVisibility(View.GONE);
        instructionText.setVisibility(View.GONE);
        setDestinationButton.setEnabled(true);

        updateStatus("Navigation stopped");
        hapticManager.vibrateSuccess();
    }

    private void centerOnCurrentLocation() {
        if (currentLocation != null) {
            centerOnLocation(new GeoPoint(currentLocation.getLatitude(), currentLocation.getLongitude()));
        }
    }

    private void centerOnLocation(GeoPoint point) {
        mapView.getController().animateTo(point);
    }

    // GPSManager.GPSListener implementation
    @Override
    public void onLocationUpdate(Location location) {
        currentLocation = location;

        if (isNavigating) {
            navigationGuide.updateLocation(location);

            // Update distance to destination
            float distance = navigationGuide.getDistanceToDestination();
            distanceText.setText("Remaining: " + GPSManager.getReadableDistance(distance));
        }
    }

    @Override
    public void onLocationError(String error) {
        updateStatus("Location error: " + error);
        Log.e(TAG, "Location error: " + error);
    }

    // NavigationGuide.NavigationListener implementation
    @Override
    public void onStepChanged(int stepIndex, RouteManager.NavigationStep step) {
        instructionText.setText(step.instruction);
        hapticManager.vibrateSuccess();
    }

    @Override
    public void onDestinationReached() {
        stopNavigation();
        updateStatus("You have arrived!");
        speak("You have arrived at your destination!");
        incrementOutdoorNavCount();

        new AlertDialog.Builder(this)
                .setTitle("Destination Reached")
                .setMessage("You have arrived at your destination!")
                .setPositiveButton("OK", null)
                .show();
    }

    private void incrementOutdoorNavCount() {
        String uid = AuthManager.getInstance().getCurrentUserId();
        if (uid == null) return;
        FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .update(
                "navigationCount", FieldValue.increment(1),
                "outdoorNavCount", FieldValue.increment(1)
            )
            .addOnFailureListener(e ->
                android.util.Log.w("OutdoorNav", "Counter update failed: " + e.getMessage()));
    }

    @Override
    public void onOffRoute(float distanceFromRoute) {
        speak("You are off route. Recalculating.");
        calculateRoute();
    }

    @Override
    public void onNavigationUpdate(String status) {
        // Can be used for additional status updates
    }

    private void updateStatus(String status) {
        statusText.setText(status);
    }

    private void speak(String text) {
        if (voiceManager != null) {
            voiceManager.speak(text);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startGPSTracking();
            } else {
                Toast.makeText(this, "Location permission required for navigation", Toast.LENGTH_LONG).show();
                updateStatus("Location permission denied");
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapView.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        gpsManager.stopLocationUpdates();
        if (voiceManager != null) {
            voiceManager.shutdown();
        }
    }
}