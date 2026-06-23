package com.example.auralens.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.AuraLensMessagingService;
import com.example.auralens.MainActivity;
import com.example.auralens.R;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.AuthManager;
import com.example.auralens.data.User;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class LoginActivity extends AppCompatActivity {

    // ── Views (match existing layout IDs exactly) ─────────────────────
    private EditText        emailInput, passwordInput;
    private MaterialButton  loginButton;
    private TextView        signupButton, forgotPassword;
    private ImageView       passwordToggle, volumeIcon;
    private TextView        tvEmailError, tvPasswordError;

    // ── Managers ───────────────────────────────────────────────────────
    private AuthManager  authManager;
    private VoiceManager voiceManager;

    private boolean isPasswordVisible = false;
    private boolean isVoiceEnabled    = true;

    // ══════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        authManager  = AuthManager.getInstance();
        voiceManager = VoiceManager.getInstance(this);

        // Already logged in and verified — skip to main
        if (authManager.isLoggedIn()) {
            goToMain();
            return;
        }

        bindViews();
        setupRealTimeValidation();
        setupListeners();

        // Pre-fill email if redirected back from SignupActivity
        String prefill = getIntent().getStringExtra("prefill_email");
        if (prefill != null) emailInput.setText(prefill);

        // Show success banner if coming from signup
        if (getIntent().getBooleanExtra("signup_success", false)) {
            showInfoBanner("Account created! Please check your email to verify your account.");
        }

        speak("Welcome to AuraLens. Please sign in.");
    }

    // ── Bind views ────────────────────────────────────────────────────
    private void bindViews() {
        emailInput    = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        loginButton   = findViewById(R.id.loginButton);
        signupButton  = findViewById(R.id.signupButton);
        forgotPassword = findViewById(R.id.forgotPassword);
        passwordToggle = findViewById(R.id.passwordToggle);
        volumeIcon    = findViewById(R.id.volumeIcon);
        // Inline error TextViews added to layout
        tvEmailError    = findViewById(R.id.tvEmailError);
        tvPasswordError = findViewById(R.id.tvPasswordError);
    }

    // ── Real-time validation ──────────────────────────────────────────
    private void setupRealTimeValidation() {
        emailInput.addTextChangedListener(new After() {
            @Override public void afterTextChanged(Editable s) {
                String v = s.toString().trim();
                if (!v.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(v).matches()) {
                    showFieldError(tvEmailError, "Enter a valid email address");
                } else {
                    clearFieldError(tvEmailError);
                }
            }
        });

        passwordInput.addTextChangedListener(new After() {
            @Override public void afterTextChanged(Editable s) {
                if (s.length() > 0 && s.length() < 6) {
                    showFieldError(tvPasswordError, "Password must be at least 6 characters");
                } else {
                    clearFieldError(tvPasswordError);
                }
            }
        });
    }

    // ── Listeners ─────────────────────────────────────────────────────
    private void setupListeners() {
        loginButton.setOnClickListener(v -> handleLogin());

        signupButton.setOnClickListener(v -> {
            speak("Opening sign up");
            startActivity(new Intent(this, SignupActivity.class));
        });

        forgotPassword.setOnClickListener(v -> {
            speak("Opening password reset");
            Intent i = new Intent(this, ForgotPasswordActivity.class);
            String typed = emailInput.getText().toString().trim();
            if (!typed.isEmpty()) i.putExtra("prefill_email", typed);
            startActivity(i);
        });

        passwordToggle.setOnClickListener(v -> {
            isPasswordVisible = !isPasswordVisible;
            passwordInput.setInputType(isPasswordVisible
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            passwordInput.setSelection(passwordInput.getText().length());
        });

        volumeIcon.setOnClickListener(v -> {
            isVoiceEnabled = !isVoiceEnabled;
            if (!isVoiceEnabled) voiceManager.stop();
            else speak("Voice enabled");
        });
    }

    // ── Login logic ───────────────────────────────────────────────────
    private void handleLogin() {
        clearFieldError(tvEmailError);
        clearFieldError(tvPasswordError);

        String email    = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        // Client-side validation
        boolean ok = true;
        if (email.isEmpty()) {
            showFieldError(tvEmailError, "Email is required");
            speak("Please enter your email");
            ok = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showFieldError(tvEmailError, "Enter a valid email address");
            speak("Please enter a valid email address");
            ok = false;
        }
        if (password.isEmpty()) {
            showFieldError(tvPasswordError, "Password is required");
            if (ok) speak("Please enter your password");
            ok = false;
        } else if (password.length() < 6) {
            showFieldError(tvPasswordError, "Password must be at least 6 characters");
            if (ok) speak("Password is too short");
            ok = false;
        }
        if (!ok) return;

        setLoading(true);
        speak("Signing in");

        authManager.signIn(email, password, new AuthManager.AuthCallback() {
            @Override
            public void onSuccess() {
                // Save FCM token so admin can send push notifications to this user
                AuraLensMessagingService.saveFcmToken(LoginActivity.this);

                User user = authManager.getCurrentUser();
                String name = user != null ? user.getDisplayNameOrEmail() : "there";
                speak("Welcome back, " + name);
                goToMain();
            }

            @Override
            public void onFailure(String error) {
                setLoading(false);

                // Special structured errors from AuthManager
                if (error != null && error.startsWith("EMAIL_NOT_VERIFIED:")) {
                    String unverifiedEmail = error.substring("EMAIL_NOT_VERIFIED:".length());
                    speak("Please verify your email before signing in.");
                    Intent i = new Intent(LoginActivity.this, VerifyEmailActivity.class);
                    i.putExtra("email", unverifiedEmail);
                    i.putExtra("password", password);
                    startActivity(i);
                    return;
                }

                if (error != null && error.equals("ACCOUNT_BANNED")) {
                    showFieldError(tvEmailError, "Your account has been suspended. Contact support.");
                    speak("Account suspended. Please contact support.");
                    return;
                }

                handleFirebaseError(error);
            }
        });
    }

    /** Maps raw Firebase error strings to user-friendly field errors. */
    private void handleFirebaseError(String raw) {
        if (raw == null) raw = "";
        String lower = raw.toLowerCase();

        if (lower.contains("no user record") || lower.contains("user-not-found")
                || lower.contains("there is no user")) {
            showFieldError(tvEmailError, "No account found with this email address");
            speak("No account found with this email.");

        } else if (lower.contains("password is invalid") || lower.contains("wrong-password")
                || lower.contains("invalid credential") || lower.contains("invalid login credentials")) {
            showFieldError(tvPasswordError, "Incorrect password");
            speak("Incorrect password. Try again or use Forgot Password.");

        } else if (lower.contains("too-many-requests") || lower.contains("too many")) {
            showFieldError(tvPasswordError,
                "Too many failed attempts. Try again later or reset your password.");
            speak("Account temporarily locked due to too many attempts.");

        } else if (lower.contains("network") || lower.contains("timeout")
                || lower.contains("unable to resolve")) {
            showFieldError(tvEmailError, "Network error. Check your connection.");
            speak("Network error. Please check your internet connection.");

        } else {
            showFieldError(tvPasswordError, "Sign in failed. Please try again.");
            speak("Sign in failed.");
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────
    private void setLoading(boolean on) {
        loginButton.setEnabled(!on);
        loginButton.setText(on ? "Signing in…" : "Login");
        emailInput.setEnabled(!on);
        passwordInput.setEnabled(!on);
    }

    private void showFieldError(TextView tv, String msg) {
        if (tv != null) { tv.setText(msg); tv.setVisibility(View.VISIBLE); }
    }

    private void clearFieldError(TextView tv) {
        if (tv != null) { tv.setText(""); tv.setVisibility(View.GONE); }
    }

    private void showInfoBanner(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void goToMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void speak(String text) {
        if (isVoiceEnabled && voiceManager != null) voiceManager.speak(text);
    }

    private abstract static class After implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
        @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}
