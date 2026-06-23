package com.example.auralens.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.R;
import com.example.auralens.accessibility.VoiceManager;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;

public class ForgotPasswordActivity extends AppCompatActivity {

    // ── Views ──────────────────────────────────────────────────────────
    private ImageView      btnBack;
    private EditText       emailInput;
    private TextView       tvEmailError;
    private MaterialButton btnSendReset;
    private LinearLayout   layoutForm, layoutSuccess;
    private TextView       tvSuccessEmail;
    private MaterialButton btnBackToLogin, btnResend;

    // ── State ──────────────────────────────────────────────────────────
    private VoiceManager voiceManager;
    private String lastSentEmail = "";

    // ══════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        voiceManager = VoiceManager.getInstance(this);

        bindViews();
        setupListeners();

        // Pre-fill email if user came from LoginActivity
        String prefill = getIntent().getStringExtra("prefill_email");
        if (prefill != null && !prefill.isEmpty()) emailInput.setText(prefill);

        voiceManager.speak(
            "Password reset. Enter the email linked to your account and we'll send you a reset link.");
    }

    // ── Bind ──────────────────────────────────────────────────────────
    private void bindViews() {
        btnBack        = findViewById(R.id.btnBack);
        emailInput     = findViewById(R.id.emailInput);
        tvEmailError   = findViewById(R.id.tvEmailError);
        btnSendReset   = findViewById(R.id.btnSendReset);
        layoutForm     = findViewById(R.id.layoutForm);
        layoutSuccess  = findViewById(R.id.layoutSuccess);
        tvSuccessEmail = findViewById(R.id.tvSuccessEmail);
        btnBackToLogin = findViewById(R.id.btnBackToLogin);
        btnResend      = findViewById(R.id.btnResend);
    }

    // ── Listeners ─────────────────────────────────────────────────────
    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());

        emailInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                String v = s.toString().trim();
                if (!v.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(v).matches()) {
                    showError("Enter a valid email address");
                } else {
                    clearError();
                }
            }
        });

        btnSendReset.setOnClickListener(v -> handleSendReset());

        btnBackToLogin.setOnClickListener(v -> {
            Intent i = new Intent(this, LoginActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        });

        btnResend.setOnClickListener(v -> {
            layoutSuccess.setVisibility(View.GONE);
            layoutForm.setVisibility(View.VISIBLE);
            emailInput.setText(lastSentEmail);
            btnSendReset.setEnabled(true);
            btnSendReset.setText("Send Reset Link");
            voiceManager.speak("Enter your email again to resend the reset link.");
        });
    }

    // ── Reset logic ───────────────────────────────────────────────────
    private void handleSendReset() {
        clearError();
        String email = emailInput.getText().toString().trim();

        if (email.isEmpty()) {
            showError("Please enter your email address");
            voiceManager.speak("Please enter your email address");
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Enter a valid email address");
            voiceManager.speak("Please enter a valid email address");
            return;
        }

        setLoading(true);
        voiceManager.speak("Checking account");

        // ── Step 1: Verify the email is actually registered ───────────
        FirebaseAuth.getInstance().fetchSignInMethodsForEmail(email)
            .addOnSuccessListener(result -> {
                boolean registered = result.getSignInMethods() != null
                    && !result.getSignInMethods().isEmpty();

                if (!registered) {
                    setLoading(false);
                    showError("No account found with this email address");
                    voiceManager.speak(
                        "No account found with this email. " +
                        "Please check the address or create a new account.");
                    return;
                }

                // ── Step 2: Send the reset email ──────────────────────
                sendResetEmail(email);
            })
            .addOnFailureListener(e -> {
                // Check failed — attempt reset anyway; Firebase surfaces errors naturally
                sendResetEmail(email);
            });
    }

    private void sendResetEmail(String email) {
        FirebaseAuth.getInstance().sendPasswordResetEmail(email)
            .addOnSuccessListener(v -> {
                setLoading(false);
                lastSentEmail = email;
                showSuccessScreen(email);
            })
            .addOnFailureListener(e -> {
                setLoading(false);
                handleResetError(e.getMessage());
            });
    }

    private void showSuccessScreen(String email) {
        layoutForm.setVisibility(View.GONE);
        layoutSuccess.setVisibility(View.VISIBLE);
        tvSuccessEmail.setText(email);
        voiceManager.speak(
            "Reset link sent to " + email +
            ". Check your inbox and spam folder. The link expires in 1 hour.");
    }

    private void handleResetError(String raw) {
        if (raw == null) raw = "";
        String lower = raw.toLowerCase();
        if (lower.contains("user-not-found") || lower.contains("no user record")) {
            showError("No account found with this email address");
            voiceManager.speak("No account found with this email.");
        } else if (lower.contains("too-many-requests") || lower.contains("too many")) {
            showError("Too many requests. Wait a few minutes and try again.");
            voiceManager.speak("Too many requests. Please wait before trying again.");
        } else if (lower.contains("network") || lower.contains("timeout")) {
            showError("Network error. Check your connection.");
            voiceManager.speak("Network error.");
        } else {
            showError("Failed to send reset email. Please try again.");
            voiceManager.speak("Failed to send reset email.");
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────
    private void setLoading(boolean on) {
        btnSendReset.setEnabled(!on);
        btnSendReset.setText(on ? "Sending…" : "Send Reset Link");
        emailInput.setEnabled(!on);
    }

    private void showError(String msg) {
        if (tvEmailError != null) {
            tvEmailError.setText(msg);
            tvEmailError.setVisibility(View.VISIBLE);
        }
    }

    private void clearError() {
        if (tvEmailError != null) {
            tvEmailError.setText("");
            tvEmailError.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}
