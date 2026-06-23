package com.example.auralens.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;

public class HelpActivity extends AppCompatActivity {

    private HapticManager hapticManager;
    private VoiceManager voiceManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help);

        hapticManager = HapticManager.getInstance(this);
        voiceManager  = VoiceManager.getInstance(this);

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        voiceManager.speak("Help and Tutorials. Tap any section to learn more.");

        setupExpandableSection(R.id.cardIndoorNav, R.id.bodyIndoorNav,
            "Indoor Navigation uses Augmented Reality to guide you through buildings. " +
            "Step 1: Tap Indoor Navigation on the dashboard. " +
            "Step 2: Point your camera around to let the system map the space. " +
            "Step 3: Select your destination from the POI list. " +
            "Step 4: Follow the AR arrows overlaid on your camera view. " +
            "Voice guidance will announce turns and arrival.");

        setupExpandableSection(R.id.cardOutdoorNav, R.id.bodyOutdoorNav,
            "Outdoor Navigation uses GPS to guide you along streets and paths. " +
            "Step 1: Tap Outdoor Navigation on the dashboard. " +
            "Step 2: Enter or select your destination. " +
            "Step 3: Follow the turn-by-turn directions shown on the map. " +
            "Step 4: Voice guidance announces upcoming turns. " +
            "Tip: Stay in an open area for best GPS accuracy.");

        setupExpandableSection(R.id.cardObjectDetection, R.id.bodyObjectDetection,
            "Object Detection uses your camera to identify obstacles and objects in real time. " +
            "Step 1: Tap Object Detection on the dashboard. " +
            "Step 2: Hold your phone in front of you as you walk. " +
            "Step 3: The system will announce detected objects and their distances. " +
            "Step 4: Haptic vibrations warn you of close obstacles. " +
            "Tip: Keep the lens clean for best detection accuracy.");

        setupExpandableSection(R.id.cardUnifiedView, R.id.bodyUnifiedView,
            "Unified View combines AR Navigation with live Object Detection simultaneously. " +
            "Step 1: Tap Unified View or the AR button at the bottom. " +
            "Step 2: The screen shows AR navigation arrows and detects objects at the same time. " +
            "Step 3: Voice guidance handles both navigation instructions and obstacle warnings. " +
            "Note: This mode uses more battery. Keep your device charged.");

        setupExpandableSection(R.id.cardAccessibility, R.id.bodyAccessibility,
            "AuraLens is built accessibility-first. " +
            "Voice Guidance: All actions are announced via text-to-speech. Adjust speed and pitch in Accessibility Settings. " +
            "Haptic Feedback: Vibration patterns signal turns, obstacles, and arrivals. " +
            "High Contrast: Enable in Accessibility Settings for better visibility. " +
            "Voice Toggle: The microphone button on the dashboard toggles voice on and off at any time.");

        setupExpandableSection(R.id.cardEmergency, R.id.bodyEmergency,
            "Emergency Help is always one tap away from the dashboard. " +
            "The Emergency screen lets you: " +
            "1. Call a pre-set emergency contact immediately. " +
            "2. Share your GPS location via SMS. " +
            "3. Call emergency services (112 / 911). " +
            "Set your emergency contact in your Profile screen.");

        setupExpandableSection(R.id.cardPOI, R.id.bodyPOI,
            "Points of Interest are pre-mapped locations in a building or area. " +
            "Tap the map pin button at the bottom of the dashboard to browse POIs. " +
            "Filter by category such as Entrance, Exit, Restroom, Lab, or Elevator. " +
            "Tap any POI to start navigation directly to that location.");
    }

    private void setupExpandableSection(int cardId, int bodyId, String bodyText) {
        CardView card = findViewById(cardId);
        LinearLayout body = findViewById(bodyId);
        TextView bodyTv = (TextView) body.getChildAt(0);
        if (bodyTv != null) bodyTv.setText(bodyText);

        // Find the header row (first child of the card's LinearLayout)
        LinearLayout cardContent = (LinearLayout) card.getChildAt(0);
        LinearLayout header = (LinearLayout) cardContent.getChildAt(0);
        ImageButton chevron = (ImageButton) header.getChildAt(header.getChildCount() - 1);

        header.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            boolean isExpanded = body.getVisibility() == View.VISIBLE;
            body.setVisibility(isExpanded ? View.GONE : View.VISIBLE);
            chevron.setImageResource(isExpanded
                ? R.drawable.ic_expand_more
                : R.drawable.ic_expand_less);
            if (!isExpanded && bodyTv != null) {
                voiceManager.speak(bodyTv.getText().toString());
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}
