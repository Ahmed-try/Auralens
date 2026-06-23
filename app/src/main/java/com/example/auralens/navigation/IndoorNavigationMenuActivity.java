package com.example.auralens.navigation;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.RouteDatabase;

/**
 * IndoorNavigationMenuActivity
 *
 * Sits between UserDashboardActivity and the two indoor nav flows:
 *   1. Record a new route  → RouteRecordingActivity
 *   2. Saved routes        → SavedRoutesActivity  → NavigationActivity
 */
public class IndoorNavigationMenuActivity extends AppCompatActivity {

    private VoiceManager voiceManager;
    private HapticManager hapticManager;

    private CardView recordCard;
    private CardView savedRoutesCard;
    private TextView savedCountText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_indoor_nav_menu);

        voiceManager  = VoiceManager.getInstance(this);
        hapticManager = HapticManager.getInstance(this);

        recordCard      = findViewById(R.id.recordNewRouteCard);
        savedRoutesCard = findViewById(R.id.savedRoutesCard);
        savedCountText  = findViewById(R.id.savedRouteCountText);

        recordCard.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            voiceManager.speak("Record new route. Walk to your destination and the system will save waypoints automatically.");
            startActivity(new Intent(this, RouteRecordingActivity.class));
        });

        savedRoutesCard.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            voiceManager.speak("Saved routes.");
            startActivity(new Intent(this, SavedRoutesActivity.class));
        });

        voiceManager.speak("Indoor Navigation. Record a new route or follow a saved one.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh the saved route count each time we come back here
        int count = RouteDatabase.getInstance(this).routeDao().getRouteCount();
        savedCountText.setText(count + " saved route" + (count == 1 ? "" : "s"));
    }
}