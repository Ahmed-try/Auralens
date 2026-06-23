package com.example.auralens;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.data.AuthManager;
import com.example.auralens.data.User;
import com.example.auralens.ui.AdminDashboardActivity;
import com.example.auralens.ui.LoginActivity;
import com.example.auralens.ui.MaintenanceActivity;
import com.example.auralens.ui.UserDashboardActivity;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

public class MainActivity extends AppCompatActivity {

    private AuthManager     authManager;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        authManager = AuthManager.getInstance();
        db          = FirebaseFirestore.getInstance();

        if (!authManager.isLoggedIn()) {
            goToLogin();
            return;
        }

        loadUserAndRoute();
    }

    // ── Step 1: Load user document ────────────────────────────────────
    private void loadUserAndRoute() {
        String uid = authManager.getCurrentUserId();
        if (uid == null) { goToLogin(); return; }

        db.collection("users").document(uid).get()
            .addOnSuccessListener(snap -> {
                if (!snap.exists()) {
                    showError("User data not found");
                    goToLogin();
                    return;
                }
                User user = snap.toObject(User.class);
                if (user == null) {
                    showError("Failed to load user data");
                    goToLogin();
                    return;
                }

                // Ban check — double-check at app start
                if (user.isBanned()) {
                    showError("Your account has been suspended.");
                    authManager.signOut();
                    goToLogin();
                    return;
                }

                authManager.setCurrentUser(user);

                // ── Step 2: Check maintenance mode ────────────────────
                checkMaintenanceThenRoute(user);
            })
            .addOnFailureListener(e -> {
                showError("Error loading account: " + e.getMessage());
                goToLogin();
            });
    }

    // ── Step 2: Read app_config/settings for maintenance flag ─────────
    private void checkMaintenanceThenRoute(User user) {
        db.collection("app_config").document("settings").get()
            .addOnSuccessListener(config -> {
                Boolean maintenance = config.getBoolean("maintenanceMode");
                if (Boolean.TRUE.equals(maintenance) && !user.isAdmin()) {
                    // Non-admin users see the maintenance screen
                    String message = config.getString("maintenanceMessage");
                    Intent i = new Intent(this, MaintenanceActivity.class);
                    if (message != null) i.putExtra("message", message);
                    startActivity(i);
                    finish();
                } else {
                    routeByRole(user);
                }
            })
            .addOnFailureListener(e -> {
                // If config fetch fails (offline), route normally
                routeByRole(user);
            });
    }

    // ── Step 3: Route to correct dashboard ────────────────────────────
    private void routeByRole(User user) {
        Intent intent = user.isAdmin()
            ? new Intent(this, AdminDashboardActivity.class)
            : new Intent(this, UserDashboardActivity.class);
        startActivity(intent);
        finish();
    }

    private void goToLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }

    private void showError(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
