package com.example.auralens.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.AuthManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class UserProfileActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private AuthManager authManager;
    private HapticManager hapticManager;
    private VoiceManager voiceManager;

    // Display fields
    private TextView tvAvatarLetter;
    private TextView tvEmail;
    private TextView tvRole;
    private TextView tvJoinDate;
    private TextView tvNavCount;
    private TextView tvDetCount;
    private TextView tvLastActive;

    // Edit fields
    private TextInputLayout tilDisplayName;
    private TextInputEditText etDisplayName;

    // Buttons
    private MaterialButton btnSaveName;
    private MaterialButton btnChangePassword;
    private MaterialButton btnDeleteAccount;
    private MaterialButton btnLogout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_profile);

        db            = FirebaseFirestore.getInstance();
        authManager   = AuthManager.getInstance();
        hapticManager = HapticManager.getInstance(this);
        voiceManager  = VoiceManager.getInstance(this);

        bindViews();
        loadProfile();
        setupListeners();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        tvAvatarLetter  = findViewById(R.id.tvAvatarLetter);
        tvEmail         = findViewById(R.id.tvEmail);
        tvRole          = findViewById(R.id.tvRole);
        tvJoinDate      = findViewById(R.id.tvJoinDate);
        tvNavCount      = findViewById(R.id.tvNavCount);
        tvDetCount      = findViewById(R.id.tvDetCount);
        tvLastActive    = findViewById(R.id.tvLastActive);
        tilDisplayName  = findViewById(R.id.tilDisplayName);
        etDisplayName   = findViewById(R.id.etDisplayName);
        btnSaveName     = findViewById(R.id.btnSaveName);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        btnDeleteAccount  = findViewById(R.id.btnDeleteAccount);
        btnLogout         = findViewById(R.id.btnLogout);
    }

    private void loadProfile() {
        String uid = authManager.getCurrentUserId();
        if (uid == null) { finish(); return; }

        db.collection("users").document(uid).get()
            .addOnSuccessListener(doc -> {
                String email = doc.getString("email");
                String role  = doc.getString("role");
                String name  = doc.getString("displayName");
                Long   nav   = doc.getLong("navigationCount");
                Long   det   = doc.getLong("objectsDetected");
                Long   created = doc.getLong("createdAt");
                Long   lastLogin = doc.getLong("lastLoginAt");

                // Avatar initial
                String letter = (email != null && !email.isEmpty())
                    ? String.valueOf(email.charAt(0)).toUpperCase() : "U";
                tvAvatarLetter.setText(letter);

                tvEmail.setText(email != null ? email : "–");
                tvRole.setText(role  != null ? role.toUpperCase() : "USER");
                tvNavCount.setText(nav != null ? String.valueOf(nav) : "0");
                tvDetCount.setText(det != null ? String.valueOf(det) : "0");

                SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
                if (created != null)
                    tvJoinDate.setText("Joined " + sdf.format(new Date(created)));
                if (lastLogin != null)
                    tvLastActive.setText("Last active: " + sdf.format(new Date(lastLogin)));

                if (name != null) etDisplayName.setText(name);
                else if (email != null) {
                    int at = email.indexOf('@');
                    etDisplayName.setText(at > 0 ? email.substring(0, at) : email);
                }

                // Update lastLoginAt
                Map<String, Object> upd = new HashMap<>();
                upd.put("lastLoginAt", System.currentTimeMillis());
                db.collection("users").document(uid).update(upd);
            })
            .addOnFailureListener(e ->
                Toast.makeText(this, "Failed to load profile", Toast.LENGTH_SHORT).show());
    }

    private void setupListeners() {
        btnSaveName.setOnClickListener(v -> saveDisplayName());
        btnChangePassword.setOnClickListener(v -> showChangePasswordDialog());
        btnDeleteAccount.setOnClickListener(v -> confirmDeleteAccount());
        btnLogout.setOnClickListener(v -> performLogout());
    }

    private void saveDisplayName() {
        String name = etDisplayName.getText() != null
            ? etDisplayName.getText().toString().trim() : "";
        if (TextUtils.isEmpty(name)) {
            tilDisplayName.setError("Name cannot be empty");
            return;
        }
        tilDisplayName.setError(null);
        String uid = authManager.getCurrentUserId();
        if (uid == null) return;

        db.collection("users").document(uid)
            .update("displayName", name)
            .addOnSuccessListener(v -> {
                hapticManager.vibrateSuccess();
                Toast.makeText(this, "✓ Name updated", Toast.LENGTH_SHORT).show();
                voiceManager.speak("Display name updated to " + name);
            })
            .addOnFailureListener(e ->
                Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void showChangePasswordDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_change_password, null);
        TextInputEditText etCurrent = view.findViewById(R.id.etCurrentPassword);
        TextInputEditText etNew     = view.findViewById(R.id.etNewPassword);
        TextInputEditText etConfirm = view.findViewById(R.id.etConfirmPassword);

        new AlertDialog.Builder(this)
            .setTitle("Change Password")
            .setView(view)
            .setPositiveButton("Change", (d, w) -> {
                String current = etCurrent.getText() != null ? etCurrent.getText().toString() : "";
                String newPwd  = etNew.getText()     != null ? etNew.getText().toString()     : "";
                String confirm = etConfirm.getText() != null ? etConfirm.getText().toString() : "";

                if (current.isEmpty() || newPwd.isEmpty()) {
                    Toast.makeText(this, "Fill in all fields", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!newPwd.equals(confirm)) {
                    Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (newPwd.length() < 6) {
                    Toast.makeText(this, "Password must be 6+ characters", Toast.LENGTH_SHORT).show();
                    return;
                }
                changePassword(current, newPwd);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void changePassword(String current, String newPwd) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getEmail() == null) return;

        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), current);
        user.reauthenticate(credential)
            .addOnSuccessListener(v ->
                user.updatePassword(newPwd)
                    .addOnSuccessListener(v2 -> {
                        hapticManager.vibrateSuccess();
                        Toast.makeText(this, "✓ Password changed successfully", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show()))
            .addOnFailureListener(e ->
                Toast.makeText(this, "Current password is incorrect", Toast.LENGTH_SHORT).show());
    }

    private void confirmDeleteAccount() {
        new AlertDialog.Builder(this)
            .setTitle("Delete Account")
            .setMessage("This will permanently delete your account and all your data. This cannot be undone.")
            .setPositiveButton("Delete", (d, w) -> {
                String uid = authManager.getCurrentUserId();
                // Delete Firestore document then Firebase Auth user
                if (uid != null) {
                    db.collection("users").document(uid).delete()
                        .addOnSuccessListener(v -> {
                            FirebaseUser fbUser = FirebaseAuth.getInstance().getCurrentUser();
                            if (fbUser != null) {
                                fbUser.delete().addOnSuccessListener(v2 -> {
                                    Toast.makeText(this, "Account deleted", Toast.LENGTH_SHORT).show();
                                    authManager.signOut();
                                    Intent intent = new Intent(this, LoginActivity.class);
                                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                    startActivity(intent);
                                });
                            }
                        });
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void performLogout() {
        new AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure?")
            .setPositiveButton("Logout", (d, w) -> {
                authManager.signOut();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}
