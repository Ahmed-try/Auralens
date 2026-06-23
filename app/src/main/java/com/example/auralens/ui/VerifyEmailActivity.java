package com.example.auralens.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.MainActivity;
import com.example.auralens.R;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.AuthManager;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;

public class VerifyEmailActivity extends AppCompatActivity {

    // ── Views ──────────────────────────────────────────────────────────
    private TextView       tvEmailAddress;
    private TextView       tvStatus;
    private MaterialButton btnCheckVerification;
    private MaterialButton btnResend;
    private TextView       btnBackToLogin;
    private ImageButton    btnBack;

    // ── State ──────────────────────────────────────────────────────────
    private String email    = "";
    private String password = "";
    private boolean fromSignup = false;

    private AuthManager  authManager;
    private VoiceManager voiceManager;

    // Auto-poll every 5 seconds
    private static final long POLL_INTERVAL_MS  = 5000;
    // Resend cooldown: 60 seconds
    private static final long RESEND_COOLDOWN_MS = 60_000;

    private final Handler    pollHandler  = new Handler(Looper.getMainLooper());
    private Runnable         pollRunnable;
    private CountDownTimer   resendTimer;
    private boolean          isPolling    = false;

    // ══════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_verify_email);

        authManager  = AuthManager.getInstance();
        voiceManager = VoiceManager.getInstance(this);

        email      = getIntent().getStringExtra("email");
        password   = getIntent().getStringExtra("password");
        fromSignup = getIntent().getBooleanExtra("from_signup", false);

        if (email == null) email = "";
        if (password == null) password = "";

        bindViews();
        setupListeners();
        displayEmail();
        startPolling();

        if (fromSignup) {
            voiceManager.speak(
                    "Account created! We sent a verification email to " + email +
                            ". Please open it and tap the link, then come back here.");
        } else {
            voiceManager.speak(
                    "Please verify your email. We sent a link to " + email +
                            ". Check your inbox and tap the link.");
        }
    }

    // ── Bind ──────────────────────────────────────────────────────────
    private void bindViews() {
        btnBack              = findViewById(R.id.btnBack);
        tvEmailAddress       = findViewById(R.id.tvEmailAddress);
        tvStatus             = findViewById(R.id.tvStatus);
        btnCheckVerification = findViewById(R.id.btnCheckVerification);
        btnResend            = findViewById(R.id.btnResend);
        btnBackToLogin       = findViewById(R.id.btnBackToLogin);
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> goToLogin());

        btnCheckVerification.setOnClickListener(v -> {
            tvStatus.setText("Checking…");
            tvStatus.setTextColor(0xFFAAAAAA);
            checkVerification();
        });

        btnResend.setOnClickListener(v -> resendEmail());

        btnBackToLogin.setOnClickListener(v -> goToLogin());
    }

    private void displayEmail() {
        if (tvEmailAddress != null) tvEmailAddress.setText(email);
    }

    // ── Polling ───────────────────────────────────────────────────────
    private void startPolling() {
        isPolling = true;
        pollRunnable = new Runnable() {
            @Override public void run() {
                if (!isPolling) return;
                checkVerification();
                pollHandler.postDelayed(this, POLL_INTERVAL_MS);
            }
        };
        pollHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
    }

    private void stopPolling() {
        isPolling = false;
        if (pollRunnable != null) pollHandler.removeCallbacks(pollRunnable);
    }

    private void checkVerification() {
        authManager.refreshAndCheckVerification(new AuthManager.AuthCallback() {
            @Override
            public void onSuccess() {
                stopPolling();
                tvStatus.setText("✓ Email verified! Signing you in…");
                tvStatus.setTextColor(0xFF69F0AE);
                voiceManager.speak("Email verified! Signing you in.");
                btnCheckVerification.setEnabled(false);

                // Short delay then go to main
                pollHandler.postDelayed(() -> {
                    startActivity(new Intent(VerifyEmailActivity.this, MainActivity.class));
                    finish();
                }, 1200);
            }

            @Override
            public void onFailure(String error) {
                // Not verified yet — only update status text if user tapped manually
                if ("Not yet verified".equals(error)) {
                    tvStatus.setText("Not verified yet. Check your inbox.");
                    tvStatus.setTextColor(0xFFFFD740);
                } else if (error != null && error.contains("network")) {
                    tvStatus.setText("Network error. Check your connection.");
                    tvStatus.setTextColor(0xFFFF5252);
                }
                // Polling continues silently
            }
        });
    }

    // ── Resend email ──────────────────────────────────────────────────
    private void resendEmail() {
        btnResend.setEnabled(false);
        tvStatus.setText("Sending verification email…");
        tvStatus.setTextColor(0xFFAAAAAA);

        authManager.resendVerificationEmail(email, password, new AuthManager.AuthCallback() {
            @Override
            public void onSuccess() {
                tvStatus.setText("Verification email sent! Check your inbox.");
                tvStatus.setTextColor(0xFF69F0AE);
                voiceManager.speak("Verification email sent. Check your inbox and spam folder.");
                startResendCooldown();
            }

            @Override
            public void onFailure(String error) {
                tvStatus.setText("Failed to send email. Try again.");
                tvStatus.setTextColor(0xFFFF5252);
                voiceManager.speak("Failed to send verification email. Please try again.");
                btnResend.setEnabled(true);
            }
        });
    }

    /** 60-second cooldown on the Resend button to prevent spam. */
    private void startResendCooldown() {
        resendTimer = new CountDownTimer(RESEND_COOLDOWN_MS, 1000) {
            @Override public void onTick(long remaining) {
                btnResend.setText("Resend in " + (remaining / 1000) + "s");
            }
            @Override public void onFinish() {
                btnResend.setEnabled(true);
                btnResend.setText("Resend Email");
            }
        }.start();
    }

    // ── Navigation ────────────────────────────────────────────────────
    private void goToLogin() {
        stopPolling();
        Intent i = new Intent(this, LoginActivity.class);
        if (!email.isEmpty()) i.putExtra("prefill_email", email);
        i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(i);
        finish();
    }

    // ── Lifecycle ─────────────────────────────────────────────────────
    @Override
    protected void onResume() {
        super.onResume();
        // User may have come back from their email app — check immediately
        checkVerification();
        if (!isPolling) startPolling();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopPolling();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopPolling();
        if (resendTimer != null) resendTimer.cancel();
        if (voiceManager != null) voiceManager.shutdown();
    }
}