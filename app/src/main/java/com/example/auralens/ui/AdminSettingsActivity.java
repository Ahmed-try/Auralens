package com.example.auralens.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.AuthManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AdminSettingsActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "auralens_admin_prefs";

    private SharedPreferences prefs;
    private FirebaseFirestore db;
    private HapticManager hapticManager;
    private VoiceManager voiceManager;
    private AuthManager authManager;

    // Accessibility switches
    private Switch switchVoiceFeedback;
    private Switch switchHapticFeedback;
    private Switch switchHighContrast;
    private Switch switchLargeText;

    // App behaviour switches
    private Switch switchMaintenanceMode;
    private Switch switchAllowNewRegistrations;
    private Switch switchPushNotifications;
    private Switch switchAnalyticsCollection;

    // Detection settings
    private Slider sliderDetectionConfidence;
    private TextView tvConfidenceValue;

    // Navigation settings
    private Slider sliderGPSInterval;
    private TextView tvGPSIntervalValue;

    // Info
    private TextView tvAdminEmail;
    private TextView tvAppVersion;
    private TextView tvLastBackup;

    // Action buttons
    private MaterialButton btnClearCache;
    private MaterialButton btnExportData;
    private MaterialButton btnBackupNow;
    private MaterialButton btnSendTestAlert;
    private MaterialButton btnSaveSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_settings);

        prefs         = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        db            = FirebaseFirestore.getInstance();
        hapticManager = HapticManager.getInstance(this);
        voiceManager  = VoiceManager.getInstance(this);
        authManager   = AuthManager.getInstance();

        bindViews();
        loadSettings();
        setupListeners();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        // Accessibility
        switchVoiceFeedback        = findViewById(R.id.switchVoiceFeedback);
        switchHapticFeedback       = findViewById(R.id.switchHapticFeedback);
        switchHighContrast         = findViewById(R.id.switchHighContrast);
        switchLargeText            = findViewById(R.id.switchLargeText);

        // App behaviour
        switchMaintenanceMode         = findViewById(R.id.switchMaintenanceMode);
        switchAllowNewRegistrations   = findViewById(R.id.switchAllowNewRegistrations);
        switchPushNotifications       = findViewById(R.id.switchPushNotifications);
        switchAnalyticsCollection     = findViewById(R.id.switchAnalyticsCollection);

        // Detection
        sliderDetectionConfidence = findViewById(R.id.sliderDetectionConfidence);
        tvConfidenceValue         = findViewById(R.id.tvConfidenceValue);

        // Navigation
        sliderGPSInterval  = findViewById(R.id.sliderGPSInterval);
        tvGPSIntervalValue = findViewById(R.id.tvGPSIntervalValue);

        // Info
        tvAdminEmail  = findViewById(R.id.tvAdminEmail);
        tvAppVersion  = findViewById(R.id.tvAppVersion);
        tvLastBackup  = findViewById(R.id.tvLastBackup);

        // Buttons
        btnClearCache     = findViewById(R.id.btnClearCache);
        btnExportData     = findViewById(R.id.btnExportData);
        btnBackupNow      = findViewById(R.id.btnBackupNow);
        btnSendTestAlert  = findViewById(R.id.btnSendTestAlert);
        btnSaveSettings   = findViewById(R.id.btnSaveSettings);
    }

    private void loadSettings() {
        // Local prefs
        switchVoiceFeedback.setChecked(prefs.getBoolean("voice_feedback", true));
        switchHapticFeedback.setChecked(prefs.getBoolean("haptic_feedback", true));
        switchHighContrast.setChecked(prefs.getBoolean("high_contrast", false));
        switchLargeText.setChecked(prefs.getBoolean("large_text", false));
        switchPushNotifications.setChecked(prefs.getBoolean("push_notifications", true));
        switchAnalyticsCollection.setChecked(prefs.getBoolean("analytics_collection", true));

        float confidence = prefs.getFloat("detection_confidence", 0.6f);
        sliderDetectionConfidence.setValue(confidence * 100);
        tvConfidenceValue.setText((int)(confidence * 100) + "%");

        float gpsInterval = prefs.getFloat("gps_interval_sec", 3f);
        sliderGPSInterval.setValue(gpsInterval);
        tvGPSIntervalValue.setText((int)gpsInterval + "s");

        // Firestore remote settings
        db.collection("app_config").document("settings")
            .get()
            .addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    Boolean maintenance = doc.getBoolean("maintenanceMode");
                    Boolean allowReg    = doc.getBoolean("allowNewRegistrations");
                    if (maintenance != null) switchMaintenanceMode.setChecked(maintenance);
                    if (allowReg    != null) switchAllowNewRegistrations.setChecked(allowReg);
                }
            });

        // Info section
        if (authManager.getCurrentUser() != null) {
            tvAdminEmail.setText(authManager.getCurrentUser().getEmail());
        }
        tvAppVersion.setText("v1.0.0 (Build 1)");

        long lastBackup = prefs.getLong("last_backup_time", 0);
        if (lastBackup > 0) {
            String formatted = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
                .format(new Date(lastBackup));
            tvLastBackup.setText("Last backup: " + formatted);
        } else {
            tvLastBackup.setText("Last backup: Never");
        }
    }

    private void setupListeners() {
        sliderDetectionConfidence.addOnChangeListener((s, v, fromUser) ->
            tvConfidenceValue.setText((int) v + "%"));

        sliderGPSInterval.addOnChangeListener((s, v, fromUser) ->
            tvGPSIntervalValue.setText((int) v + "s"));

        switchMaintenanceMode.setOnCheckedChangeListener((btn, checked) -> {
            if (checked) {
                new AlertDialog.Builder(this)
                    .setTitle("Enable Maintenance Mode?")
                    .setMessage("This will show a maintenance screen to all non-admin users.")
                    .setPositiveButton("Enable", (d, w) -> pushRemoteSetting("maintenanceMode", true))
                    .setNegativeButton("Cancel", (d, w) -> switchMaintenanceMode.setChecked(false))
                    .show();
            } else {
                pushRemoteSetting("maintenanceMode", false);
            }
        });

        switchAllowNewRegistrations.setOnCheckedChangeListener((btn, checked) ->
            pushRemoteSetting("allowNewRegistrations", checked));

        btnClearCache.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                .setTitle("Clear Cache")
                .setMessage("Clear all locally cached navigation data and detection logs?")
                .setPositiveButton("Clear", (d, w) -> {
                    // In a real app, clear Room DB cache tables here
                    hapticManager.vibrateSuccess();
                    Toast.makeText(this, "Cache cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
        });

        btnExportData.setOnClickListener(v -> exportAnalyticsData());

        btnBackupNow.setOnClickListener(v -> performBackup());

        btnSendTestAlert.setOnClickListener(v -> sendTestAlert());

        btnSaveSettings.setOnClickListener(v -> saveAllSettings());
    }

    private void pushRemoteSetting(String key, Object value) {
        db.collection("app_config").document("settings")
            .update(key, value)
            .addOnFailureListener(e -> {
                // Document may not exist yet - set it
                Map<String, Object> data = new HashMap<>();
                data.put(key, value);
                db.collection("app_config").document("settings").set(data);
            });
    }

    private void saveAllSettings() {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("voice_feedback",        switchVoiceFeedback.isChecked());
        editor.putBoolean("haptic_feedback",       switchHapticFeedback.isChecked());
        editor.putBoolean("high_contrast",         switchHighContrast.isChecked());
        editor.putBoolean("large_text",            switchLargeText.isChecked());
        editor.putBoolean("push_notifications",    switchPushNotifications.isChecked());
        editor.putBoolean("analytics_collection",  switchAnalyticsCollection.isChecked());
        editor.putFloat("detection_confidence",    sliderDetectionConfidence.getValue() / 100f);
        editor.putFloat("gps_interval_sec",        sliderGPSInterval.getValue());
        editor.apply();

        hapticManager.vibrateSuccess();
        Toast.makeText(this, "✓ Settings saved", Toast.LENGTH_SHORT).show();
    }

    private void exportAnalyticsData() {
        Toast.makeText(this, "Preparing export...", Toast.LENGTH_SHORT).show();
        db.collection("users").get()
            .addOnSuccessListener(snap -> {
                // Build a simple CSV-like summary
                StringBuilder sb = new StringBuilder();
                sb.append("userId,email,role,navigationCount,objectsDetected,createdAt\n");
                for (var doc : snap) {
                    sb.append(doc.getId()).append(",")
                      .append(doc.getString("email")).append(",")
                      .append(doc.getString("role")).append(",")
                      .append(doc.getLong("navigationCount")).append(",")
                      .append(doc.getLong("objectsDetected")).append(",")
                      .append(doc.getLong("createdAt")).append("\n");
                }
                // In a real app, write sb to a file and share via Intent
                Toast.makeText(this, "Export ready (" + snap.size() + " users)", Toast.LENGTH_LONG).show();
            })
            .addOnFailureListener(e ->
                Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void performBackup() {
        Toast.makeText(this, "Backing up configuration...", Toast.LENGTH_SHORT).show();
        // Read settings and write snapshot to Firestore backups collection
        Map<String, Object> backup = new HashMap<>();
        backup.put("timestamp",            System.currentTimeMillis());
        backup.put("voice_feedback",       switchVoiceFeedback.isChecked());
        backup.put("haptic_feedback",      switchHapticFeedback.isChecked());
        backup.put("detection_confidence", sliderDetectionConfidence.getValue() / 100f);
        backup.put("gps_interval",         sliderGPSInterval.getValue());
        backup.put("admin",                authManager.getCurrentUser() != null
            ? authManager.getCurrentUser().getEmail() : "unknown");

        db.collection("config_backups").add(backup)
            .addOnSuccessListener(ref -> {
                long now = System.currentTimeMillis();
                prefs.edit().putLong("last_backup_time", now).apply();
                String formatted = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
                    .format(new Date(now));
                tvLastBackup.setText("Last backup: " + formatted);
                hapticManager.vibrateSuccess();
                Toast.makeText(this, "✓ Backup completed", Toast.LENGTH_SHORT).show();
            })
            .addOnFailureListener(e ->
                Toast.makeText(this, "Backup failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void sendTestAlert() {
        Map<String, Object> alert = new HashMap<>();
        alert.put("title",     "Test Alert");
        alert.put("message",   "This is a test alert sent from the Admin Settings panel.");
        alert.put("type",      "info");
        alert.put("status",    "pending");
        alert.put("createdAt", System.currentTimeMillis());
        alert.put("userId",    authManager.getCurrentUserId());

        db.collection("alerts").add(alert)
            .addOnSuccessListener(ref -> {
                hapticManager.vibrateSuccess();
                Toast.makeText(this, "✓ Test alert sent", Toast.LENGTH_SHORT).show();
            })
            .addOnFailureListener(e ->
                Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}
