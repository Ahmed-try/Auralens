package com.example.auralens.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.widget.ImageButton;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;

public class AccessibilitySettingsActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "auralens_user_prefs";

    private SharedPreferences prefs;
    private HapticManager hapticManager;
    private VoiceManager voiceManager;

    // Voice
    private Switch switchVoiceGuidance;
    private Switch switchVoiceOnNavStart;
    private Switch switchVoiceOnDetection;
    private Slider sliderSpeechRate;
    private Slider sliderSpeechPitch;
    private TextView tvSpeechRateVal;
    private TextView tvSpeechPitchVal;
    private MaterialButton btnTestVoice;

    // Haptic
    private Switch switchHapticFeedback;
    private Switch switchHapticOnObstacle;
    private Switch switchHapticOnTurn;
    private Slider sliderVibrationIntensity;
    private TextView tvVibrationIntensityVal;
    private MaterialButton btnTestHaptic;

    // Visual
    private Switch switchHighContrast;
    private Switch switchLargeText;
    private Switch switchScreenAlwaysOn;

    // Save
    private MaterialButton btnSaveAll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_accessibility_settings);

        prefs         = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        hapticManager = HapticManager.getInstance(this);
        voiceManager  = VoiceManager.getInstance(this);

        bindViews();
        loadSettings();
        setupListeners();

        // Announce which tab was requested
        String tab = getIntent().getStringExtra("tab");
        if ("haptic".equals(tab)) voiceManager.speak("Haptic feedback settings");
        else if ("audio".equals(tab)) voiceManager.speak("Audio settings");
        else voiceManager.speak("Accessibility Settings");
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        // Voice
        switchVoiceGuidance   = findViewById(R.id.switchVoiceGuidance);
        switchVoiceOnNavStart = findViewById(R.id.switchVoiceOnNavStart);
        switchVoiceOnDetection = findViewById(R.id.switchVoiceOnDetection);
        sliderSpeechRate      = findViewById(R.id.sliderSpeechRate);
        sliderSpeechPitch     = findViewById(R.id.sliderSpeechPitch);
        tvSpeechRateVal       = findViewById(R.id.tvSpeechRateVal);
        tvSpeechPitchVal      = findViewById(R.id.tvSpeechPitchVal);
        btnTestVoice          = findViewById(R.id.btnTestVoice);

        // Haptic
        switchHapticFeedback  = findViewById(R.id.switchHapticFeedback);
        switchHapticOnObstacle = findViewById(R.id.switchHapticOnObstacle);
        switchHapticOnTurn    = findViewById(R.id.switchHapticOnTurn);
        sliderVibrationIntensity = findViewById(R.id.sliderVibrationIntensity);
        tvVibrationIntensityVal  = findViewById(R.id.tvVibrationIntensityVal);
        btnTestHaptic         = findViewById(R.id.btnTestHaptic);

        // Visual
        switchHighContrast    = findViewById(R.id.switchHighContrast);
        switchLargeText       = findViewById(R.id.switchLargeText);
        switchScreenAlwaysOn  = findViewById(R.id.switchScreenAlwaysOn);

        btnSaveAll = findViewById(R.id.btnSaveAll);
    }

    private void loadSettings() {
        switchVoiceGuidance.setChecked(prefs.getBoolean("voice_enabled", true));
        switchVoiceOnNavStart.setChecked(prefs.getBoolean("voice_on_nav_start", true));
        switchVoiceOnDetection.setChecked(prefs.getBoolean("voice_on_detection", true));
        switchHapticFeedback.setChecked(prefs.getBoolean("haptic_enabled", true));
        switchHapticOnObstacle.setChecked(prefs.getBoolean("haptic_on_obstacle", true));
        switchHapticOnTurn.setChecked(prefs.getBoolean("haptic_on_turn", true));
        switchHighContrast.setChecked(prefs.getBoolean("high_contrast", false));
        switchLargeText.setChecked(prefs.getBoolean("large_text", false));
        switchScreenAlwaysOn.setChecked(prefs.getBoolean("screen_always_on", false));

        float rate  = prefs.getFloat("speech_rate", 1.0f);
        float pitch = prefs.getFloat("speech_pitch", 1.0f);
        sliderSpeechRate.setValue(rate * 100);
        sliderSpeechPitch.setValue(pitch * 100);
        tvSpeechRateVal.setText(String.format(java.util.Locale.US, "%.1fx", rate));
        tvSpeechPitchVal.setText(String.format(java.util.Locale.US, "%.1fx", pitch));

        float intensity = prefs.getFloat("vibration_intensity", 1.0f);
        sliderVibrationIntensity.setValue(intensity * 100);
        tvVibrationIntensityVal.setText((int)(intensity * 100) + "%");
    }

    private void setupListeners() {
        sliderSpeechRate.addOnChangeListener((s, v, fromUser) -> {
            float r = v / 100f;
            tvSpeechRateVal.setText(String.format(java.util.Locale.US, "%.1fx", r));
            if (voiceManager != null) voiceManager.setSpeechRate(r);
        });

        sliderSpeechPitch.addOnChangeListener((s, v, fromUser) -> {
            float p = v / 100f;
            tvSpeechPitchVal.setText(String.format(java.util.Locale.US, "%.1fx", p));
            if (voiceManager != null) voiceManager.setSpeechPitch(p);
        });

        sliderVibrationIntensity.addOnChangeListener((s, v, fromUser) ->
            tvVibrationIntensityVal.setText((int) v + "%"));

        btnTestVoice.setOnClickListener(v ->
            voiceManager.speak("This is a test of the AuraLens voice guidance system."));

        btnTestHaptic.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            new android.os.Handler().postDelayed(() -> hapticManager.vibrateWarning(), 400);
            new android.os.Handler().postDelayed(() -> hapticManager.vibrateError(), 800);
        });

        btnSaveAll.setOnClickListener(v -> saveAll());
    }

    private void saveAll() {
        prefs.edit()
            .putBoolean("voice_enabled",        switchVoiceGuidance.isChecked())
            .putBoolean("voice_on_nav_start",   switchVoiceOnNavStart.isChecked())
            .putBoolean("voice_on_detection",   switchVoiceOnDetection.isChecked())
            .putBoolean("haptic_enabled",       switchHapticFeedback.isChecked())
            .putBoolean("haptic_on_obstacle",   switchHapticOnObstacle.isChecked())
            .putBoolean("haptic_on_turn",       switchHapticOnTurn.isChecked())
            .putBoolean("high_contrast",        switchHighContrast.isChecked())
            .putBoolean("large_text",           switchLargeText.isChecked())
            .putBoolean("screen_always_on",     switchScreenAlwaysOn.isChecked())
            .putFloat("speech_rate",            sliderSpeechRate.getValue() / 100f)
            .putFloat("speech_pitch",           sliderSpeechPitch.getValue() / 100f)
            .putFloat("vibration_intensity",    sliderVibrationIntensity.getValue() / 100f)
            .apply();

        // Apply screen-always-on flag
        if (switchScreenAlwaysOn.isChecked()) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        hapticManager.vibrateSuccess();
        voiceManager.speak("Settings saved.");
        Toast.makeText(this, "✓ Settings saved", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}
