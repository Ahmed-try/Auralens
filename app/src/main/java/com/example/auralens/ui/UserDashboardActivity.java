package com.example.auralens.ui;
import com.example.auralens.ui.TextReaderActivity;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.AuthManager;
import com.example.auralens.navigation.IndoorNavigationMenuActivity;
import com.example.auralens.utils.NetworkStateManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.firestore.FirebaseFirestore;

public class UserDashboardActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 100;
    private static final String PREFS_NAME = "auralens_user_prefs";

    // ── Managers ─────────────────────────────────────────────────────────────
    private VoiceManager voiceManager;
    private HapticManager hapticManager;
    private AuthManager authManager;
    private FirebaseFirestore db;
    private SharedPreferences prefs;

    // ── Header ────────────────────────────────────────────────────────────────
    private TextView greetingText;
    private TextView systemStatusText;
    private TextView statNavCount;
    private TextView statDetCount;
    private ImageButton profileButton;

    // ── Main Feature Cards ────────────────────────────────────────────────────
    private CardView unifiedViewCard;
    private CardView indoorNavCard;
    private CardView outdoorNavCard;
    private CardView objectDetectionCard;

    // ══════════════════════════════════════════════════════════
    // FIX 1 — textReaderCard variable declared here
    // This was missing from your original file
    // ══════════════════════════════════════════════════════════
    private CardView textReaderCard;

    // ── Secondary Cards ───────────────────────────────────────────────────────
    private CardView accessibilityCard;
    private CardView helpCard;
    private CardView emergencyCard;
    private CardView indoorTransitionCard;
    private CardView outdoorTransitionCard;

    // ── Bottom Bar ────────────────────────────────────────────────────────────
    private FloatingActionButton voiceButton;
    private ImageButton startArButton;
    private ImageButton poiListButton;
    private ImageButton hapticButton;
    private ImageButton audioButton;

    // ── State ─────────────────────────────────────────────────────────────────
    private boolean isVoiceEnabled = true;
    private boolean systemReady    = false;

    // ══════════════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_dashboard);

        prefs         = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        voiceManager  = VoiceManager.getInstance(this);
        hapticManager = HapticManager.getInstance(this);
        authManager   = AuthManager.getInstance();
        db            = FirebaseFirestore.getInstance();

        // Restore voice preference
        isVoiceEnabled = prefs.getBoolean("voice_enabled", true);

        bindViews();
        checkPermissions();
        setupClickListeners();
        loadUserStats();
        updateGreeting();
        observeNetworkState();
        announceWelcome();
    }

    // ── Bind Views ────────────────────────────────────────────────────────────
    private void bindViews() {
        greetingText     = findViewById(R.id.greetingText);
        systemStatusText = findViewById(R.id.systemStatusText);
        statNavCount     = findViewById(R.id.statNavCount);
        statDetCount     = findViewById(R.id.statDetCount);
        profileButton    = findViewById(R.id.profileButton);

        unifiedViewCard     = findViewById(R.id.unifiedViewCard);
        indoorNavCard       = findViewById(R.id.indoorNavCard);
        outdoorNavCard      = findViewById(R.id.outdoorNavCard);
        objectDetectionCard = findViewById(R.id.objectDetectionCard);

        // ══════════════════════════════════════════════════════════
        // FIX 2 — textReaderCard connected to XML here
        // This was missing from your original bindViews()
        // Make sure your activity_user_dashboard.xml has a CardView
        // with android:id="@+id/textReaderCard"
        // ══════════════════════════════════════════════════════════
        textReaderCard = findViewById(R.id.textReaderCard);

        accessibilityCard     = findViewById(R.id.accessibilityCard);
        helpCard              = findViewById(R.id.helpCard);
        emergencyCard         = findViewById(R.id.emergencyCard);
        indoorTransitionCard  = findViewById(R.id.indoorTransitionCard);
        outdoorTransitionCard = findViewById(R.id.outdoorTransitionCard);

        voiceButton   = findViewById(R.id.voiceButton);
        startArButton = findViewById(R.id.startArButton);
        poiListButton = findViewById(R.id.poiListButton);
        hapticButton  = findViewById(R.id.hapticButton);
        audioButton   = findViewById(R.id.audioButton);
    }

    // ── Click Listeners ───────────────────────────────────────────────────────
    private void setupClickListeners() {

        // ── Header ────────────────────────────────────────────────────────────
        profileButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Opening your profile");
            startActivity(new Intent(this, UserProfileActivity.class));
        });

        // ── Main Feature Cards ────────────────────────────────────────────────
        unifiedViewCard.setOnClickListener(v -> {
            if (checkSystemReady()) {
                hapticManager.vibrateSuccess();
                speak("Unified View. Combining AR navigation with live object detection.");
                startActivity(new Intent(this, UnifiedARActivity.class));
            }
        });

        indoorNavCard.setOnClickListener(v -> {
            if (checkSystemReady()) {
                hapticManager.vibrateSuccess();
                speak("Indoor Navigation selected. Starting AR route.");
                Intent i = new Intent(this, IndoorNavigationMenuActivity.class);
                startActivity(i);
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            }
        });

        outdoorNavCard.setOnClickListener(v -> {
            if (checkSystemReady()) {
                hapticManager.vibrateSuccess();
                speak("Outdoor Navigation selected. Initializing GPS routing.");
                startActivity(new Intent(this, OutdoorNavigationActivity.class));
            }
        });

        objectDetectionCard.setOnClickListener(v -> {
            if (checkSystemReady()) {
                hapticManager.vibrateSuccess();
                speak("Object Detection selected. Activating live camera.");
                startActivity(new Intent(this, ObjectDetectionActivity_MobileNet.class));
            }
        });

        // ══════════════════════════════════════════════════════════
        // FIX 3 — textReaderCard click listener added here
        // This was completely missing from your original file
        // This is the main reason clicking did nothing
        // ══════════════════════════════════════════════════════════
        if (textReaderCard != null) {
            textReaderCard.setOnClickListener(v -> {
                hapticManager.vibrateSuccess();
                speak("AI Text Reader selected. Point camera at any text.");
                startActivity(new Intent(this, TextReaderActivity.class));
            });
        }

        // ── Secondary Cards ───────────────────────────────────────────────────
        accessibilityCard.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Accessibility Settings");
            startActivity(new Intent(this, AccessibilitySettingsActivity.class));
        });

        helpCard.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Help and Tutorials");
            startActivity(new Intent(this, HelpActivity.class));
        });

        emergencyCard.setOnClickListener(v -> {
            hapticManager.vibrateWarning();
            speak("Emergency Help");
            startActivity(new Intent(this, EmergencyActivity.class));
        });

        indoorTransitionCard.setOnClickListener(v -> {
            if (checkSystemReady()) {
                hapticManager.vibrateSuccess();
                speak("Indoor transition mode. Follow the AR arrows to navigate between floors.");
                Intent i = new Intent(this, IndoorNavigationMenuActivity.class);
                i.putExtra("mode", "transition");
                startActivity(i);
            }
        });

        outdoorTransitionCard.setOnClickListener(v -> {
            if (checkSystemReady()) {
                hapticManager.vibrateSuccess();
                speak("Outdoor to indoor transition. GPS to AR handoff mode.");
                Intent i = new Intent(this, OutdoorNavigationActivity.class);
                i.putExtra("mode", "transition");
                startActivity(i);
            }
        });

        // ── Bottom Bar ────────────────────────────────────────────────────────
        voiceButton.setOnClickListener(v -> {
            isVoiceEnabled = !isVoiceEnabled;
            prefs.edit().putBoolean("voice_enabled", isVoiceEnabled).apply();
            hapticManager.vibrateSuccess();
            String msg = isVoiceEnabled ? "Voice guidance enabled" : "Voice guidance disabled";
            speak(msg);
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            updateVoiceButtonState();
        });

        startArButton.setOnClickListener(v -> {
            if (checkSystemReady()) {
                hapticManager.vibrateSuccess();
                speak("Starting AR mode");
                startActivity(new Intent(this, UnifiedARActivity.class));
            }
        });

        poiListButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Points of Interest");
            startActivity(new Intent(this, UserPOIListActivity.class));
        });

        hapticButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Accessibility Settings");
            Intent i = new Intent(this, AccessibilitySettingsActivity.class);
            i.putExtra("tab", "haptic");
            startActivity(i);
        });

        audioButton.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Audio Settings");
            Intent i = new Intent(this, AccessibilitySettingsActivity.class);
            i.putExtra("tab", "audio");
            startActivity(i);
        });
    }

    // ── Data Loading ──────────────────────────────────────────────────────────
    private void loadUserStats() {
        String uid = authManager.getCurrentUserId();
        if (uid == null) return;

        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        Long nav = doc.getLong("navigationCount");
                        Long det = doc.getLong("objectsDetected");
                        if (statNavCount != null)
                            statNavCount.setText(nav != null ? String.valueOf(nav) : "0");
                        if (statDetCount != null)
                            statDetCount.setText(det != null ? String.valueOf(det) : "0");
                    }
                });
    }

    private void updateGreeting() {
        if (greetingText == null) return;
        String email = "";
        if (authManager.getCurrentUser() != null && authManager.getCurrentUser().getEmail() != null) {
            email = authManager.getCurrentUser().getEmail();
            int at = email.indexOf('@');
            if (at > 0) email = email.substring(0, at);
            email = Character.toUpperCase(email.charAt(0)) + email.substring(1);
        }

        java.util.Calendar cal = java.util.Calendar.getInstance();
        int hour = cal.get(java.util.Calendar.HOUR_OF_DAY);
        String timeGreet = hour < 12 ? "Good Morning" : hour < 17 ? "Good Afternoon" : "Good Evening";

        greetingText.setText(email.isEmpty() ? timeGreet + "!" : timeGreet + ", " + email + "!");
    }

    private void updateVoiceButtonState() {
        if (voiceButton != null) {
            voiceButton.setImageResource(
                    isVoiceEnabled ? R.drawable.ic_volume : R.drawable.ic_mic
            );
        }
    }

    // ── Permissions ───────────────────────────────────────────────────────────
    private void checkPermissions() {
        String[] permissions = {
                Manifest.permission.CAMERA,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.RECORD_AUDIO
        };
        boolean allGranted = true;
        for (String p : permissions) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                allGranted = false;
                break;
            }
        }
        if (allGranted) {
            updateSystemStatus(true);
        } else {
            ActivityCompat.requestPermissions(this, permissions, PERMISSION_REQUEST_CODE);
        }
    }

    private void updateSystemStatus(boolean ready) {
        systemReady = ready;
        if (systemStatusText == null) return;
        if (ready) {
            systemStatusText.setText("✓ System Ready — Camera, location and accessibility features active.");
            systemStatusText.setBackgroundColor(0xFF1B5E20);
            systemStatusText.setTextColor(0xFF69F0AE);
        } else {
            systemStatusText.setText("⚠ Permissions Required — Tap here to grant camera and location access.");
            systemStatusText.setBackgroundColor(0xFF4E1A00);
            systemStatusText.setTextColor(0xFFFFD740);
            systemStatusText.setOnClickListener(v -> checkPermissions());
        }
    }

    private boolean checkSystemReady() {
        if (!systemReady) {
            hapticManager.vibrateError();
            speak("System not ready. Please grant permissions first.");
            Toast.makeText(this, "Grant camera & location permissions first", Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == PERMISSION_REQUEST_CODE) {
            boolean all = true;
            for (int r : results) if (r != PackageManager.PERMISSION_GRANTED) { all = false; break; }
            updateSystemStatus(all);
            speak(all ? "All permissions granted. System ready." : "Some permissions denied.");
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private void observeNetworkState() {
        NetworkStateManager.getInstance(this)
                .getIsConnected()
                .observe(this, online -> {
                    android.view.View banner = findViewById(R.id.offlineBanner);
                    if (banner != null) {
                        banner.setVisibility(online ? android.view.View.GONE : android.view.View.VISIBLE);
                    }
                    if (online) loadUserStats();
                });
    }

    private void announceWelcome() {
        speak("Welcome to AuraLens. Choose your navigation mode.");
    }

    private void speak(String text) {
        if (isVoiceEnabled && voiceManager != null) voiceManager.speak(text);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserStats();
        isVoiceEnabled = prefs.getBoolean("voice_enabled", true);
        updateVoiceButtonState();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}