package com.example.auralens.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.R;
import com.example.auralens.data.AuthManager;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;

public class MaintenanceActivity extends AppCompatActivity {

    private static final long POLL_INTERVAL_MS = 30_000; // Check every 30s

    private final Handler     pollHandler = new Handler(Looper.getMainLooper());
    private Runnable          pollRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_maintenance);

        // Display custom message if set by admin
        String message = getIntent().getStringExtra("message");
        TextView tvMessage = findViewById(R.id.tvMaintenanceMessage);
        if (tvMessage != null && message != null && !message.isEmpty()) {
            tvMessage.setText(message);
        }

        MaterialButton btnLogout = findViewById(R.id.btnLogout);
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                AuthManager.getInstance().signOut();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            });
        }

        MaterialButton btnRetry = findViewById(R.id.btnRetry);
        if (btnRetry != null) {
            btnRetry.setOnClickListener(v -> checkMaintenanceStatus());
        }

        // Auto-poll every 30 seconds — if admin turns off maintenance,
        // users are automatically taken back into the app
        startPolling();
    }

    private void startPolling() {
        pollRunnable = new Runnable() {
            @Override public void run() {
                checkMaintenanceStatus();
                pollHandler.postDelayed(this, POLL_INTERVAL_MS);
            }
        };
        pollHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
    }

    private void checkMaintenanceStatus() {
        FirebaseFirestore.getInstance()
            .collection("app_config").document("settings").get()
            .addOnSuccessListener(doc -> {
                Boolean maintenance = doc.getBoolean("maintenanceMode");
                if (!Boolean.TRUE.equals(maintenance)) {
                    // Maintenance is over — go back to main
                    pollHandler.removeCallbacks(pollRunnable);
                    startActivity(new Intent(this,
                        com.example.auralens.MainActivity.class));
                    finish();
                }
            });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (pollRunnable != null) pollHandler.removeCallbacks(pollRunnable);
    }
}
