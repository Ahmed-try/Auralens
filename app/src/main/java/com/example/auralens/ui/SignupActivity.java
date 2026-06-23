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

import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.R;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.AuthManager;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;

public class SignupActivity extends AppCompatActivity {

    // ── Views (match existing layout IDs exactly) ─────────────────────
    private EditText       emailInput, passwordInput, confirmPasswordInput;
    private MaterialButton signupButton;
    private TextView       loginButton;
    private ImageView      backButton, volumeIcon, passwordToggle, confirmPasswordToggle;

    // Extra views added to layout
    private TextView tvEmailError, tvPasswordError, tvConfirmError, tvPasswordStrength;

    // ── Managers ───────────────────────────────────────────────────────
    private AuthManager  authManager;
    private VoiceManager voiceManager;

    private boolean isPasswordVisible      = false;
    private boolean isConfirmPasswordVisible = false;
    private boolean isVoiceEnabled         = true;

    // ══════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        authManager  = AuthManager.getInstance();
        voiceManager = VoiceManager.getInstance(this);

        bindViews();
        setupValidation();
        setupListeners();

        speak("Create your AuraLens account.");
    }

    // ── Bind ──────────────────────────────────────────────────────────
    private void bindViews() {
        emailInput           = findViewById(R.id.emailInput);
        passwordInput        = findViewById(R.id.passwordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
        signupButton         = findViewById(R.id.signupButton);
        loginButton          = findViewById(R.id.loginButton);
        backButton           = findViewById(R.id.backButton);
        volumeIcon           = findViewById(R.id.volumeIcon);
        passwordToggle       = findViewById(R.id.passwordToggle);
        confirmPasswordToggle = findViewById(R.id.confirmPasswordToggle);

        // Extra views in updated layout
        tvEmailError         = findViewById(R.id.tvEmailError);
        tvPasswordError      = findViewById(R.id.tvPasswordError);
        tvConfirmError       = findViewById(R.id.tvConfirmError);
        tvPasswordStrength   = findViewById(R.id.tvPasswordStrength);
    }

    // ── Real-time validation ──────────────────────────────────────────
    private void setupValidation() {

        emailInput.addTextChangedListener(new After() {
            @Override public void afterTextChanged(Editable s) {
                String v = s.toString().trim();
                if (!v.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(v).matches()) {
                    showError(tvEmailError, "Enter a valid email address");
                } else {
                    clearError(tvEmailError);
                }
            }
        });

        passwordInput.addTextChangedListener(new After() {
            @Override public void afterTextChanged(Editable s) {
                String pw = s.toString();
                updateStrength(pw);
                clearError(tvPasswordError);
                // Re-check confirm if already typed
                String confirm = confirmPasswordInput.getText().toString();
                if (!confirm.isEmpty()) checkMatch(pw, confirm);
            }
        });

        confirmPasswordInput.addTextChangedListener(new After() {
            @Override public void afterTextChanged(Editable s) {
                checkMatch(passwordInput.getText().toString(), s.toString());
            }
        });
    }

    private void updateStrength(String pw) {
        if (tvPasswordStrength == null) return;
        if (pw.isEmpty()) { tvPasswordStrength.setVisibility(View.GONE); return; }

        int score = 0;
        if (pw.length() >= 8)                        score++;
        if (pw.matches(".*[A-Z].*"))                 score++;
        if (pw.matches(".*[a-z].*"))                 score++;
        if (pw.matches(".*[0-9].*"))                 score++;
        if (pw.matches(".*[^A-Za-z0-9].*"))          score++;

        String label; int color;
        if      (score <= 1) { label = "Weak";        color = 0xFFFF5252; }
        else if (score <= 2) { label = "Fair";        color = 0xFFFFD740; }
        else if (score <= 3) { label = "Good";        color = 0xFFFFB800; }
        else if (score == 4) { label = "Strong";      color = 0xFF69F0AE; }
        else                 { label = "Very Strong"; color = 0xFF00E676; }

        tvPasswordStrength.setText("Password strength: " + label);
        tvPasswordStrength.setTextColor(color);
        tvPasswordStrength.setVisibility(View.VISIBLE);
    }

    private void checkMatch(String pw, String confirm) {
        if (confirm.isEmpty()) { clearError(tvConfirmError); return; }
        if (!pw.equals(confirm)) showError(tvConfirmError, "Passwords do not match");
        else clearError(tvConfirmError);
    }

    // ── Listeners ─────────────────────────────────────────────────────
    private void setupListeners() {
        signupButton.setOnClickListener(v -> handleSignup());
        loginButton.setOnClickListener(v -> finish());
        backButton.setOnClickListener(v -> finish());

        volumeIcon.setOnClickListener(v -> {
            isVoiceEnabled = !isVoiceEnabled;
            if (!isVoiceEnabled) voiceManager.stop();
            else speak("Voice enabled");
        });

        passwordToggle.setOnClickListener(v -> {
            isPasswordVisible = !isPasswordVisible;
            passwordInput.setInputType(isPasswordVisible
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            passwordInput.setSelection(passwordInput.getText().length());
        });

        confirmPasswordToggle.setOnClickListener(v -> {
            isConfirmPasswordVisible = !isConfirmPasswordVisible;
            confirmPasswordInput.setInputType(isConfirmPasswordVisible
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            confirmPasswordInput.setSelection(confirmPasswordInput.getText().length());
        });
    }

    // ── Signup logic ──────────────────────────────────────────────────
    private void handleSignup() {
        clearError(tvEmailError);
        clearError(tvPasswordError);
        clearError(tvConfirmError);

        String email    = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        String confirm  = confirmPasswordInput.getText().toString();

        // Validation
        boolean ok = true;
        if (email.isEmpty()) {
            showError(tvEmailError, "Email is required");
            speak("Please enter your email address");
            ok = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError(tvEmailError, "Enter a valid email address");
            speak("Please enter a valid email address");
            ok = false;
        }
        if (password.isEmpty()) {
            showError(tvPasswordError, "Password is required");
            if (ok) speak("Please create a password");
            ok = false;
        } else if (password.length() < 6) {
            showError(tvPasswordError, "Password must be at least 6 characters");
            if (ok) speak("Password must be at least 6 characters");
            ok = false;
        }
        if (confirm.isEmpty()) {
            showError(tvConfirmError, "Please confirm your password");
            if (ok) speak("Please confirm your password");
            ok = false;
        } else if (!password.equals(confirm)) {
            showError(tvConfirmError, "Passwords do not match");
            if (ok) speak("Passwords do not match");
            ok = false;
        }
        if (!ok) return;

        // ── Step 1: Check if email is already registered ──────────────
        setLoading(true);
        speak("Checking email availability");

        FirebaseAuth.getInstance().fetchSignInMethodsForEmail(email)
            .addOnSuccessListener(result -> {
                boolean alreadyExists = result.getSignInMethods() != null
                    && !result.getSignInMethods().isEmpty();

                if (alreadyExists) {
                    setLoading(false);
                    showError(tvEmailError,
                        "An account with this email already exists. Please sign in.");
                    speak("This email is already registered. Please sign in.");
                    return;
                }

                // ── Step 2: Create account ────────────────────────────
                speak("Creating your account");
                authManager.signUp(email, password, new AuthManager.AuthCallback() {
                    @Override
                    public void onSuccess() {
                        setLoading(false);
                        // Go to VerifyEmailActivity — user must verify before login
                        Intent i = new Intent(SignupActivity.this, VerifyEmailActivity.class);
                        i.putExtra("email",    email);
                        i.putExtra("password", password);
                        i.putExtra("from_signup", true);
                        startActivity(i);
                        finish();
                    }

                    @Override
                    public void onFailure(String error) {
                        setLoading(false);
                        handleSignupError(error);
                    }
                });
            })
            .addOnFailureListener(e -> {
                // If the check itself fails (network), attempt anyway
                setLoading(false);
                speak("Network error. Please check your connection.");
                showError(tvEmailError, "Network error. Check your connection and try again.");
            });
    }

    private void handleSignupError(String raw) {
        if (raw == null) raw = "";
        String lower = raw.toLowerCase();

        if (lower.contains("email-already-in-use") || lower.contains("already in use")) {
            showError(tvEmailError,
                "This email is already registered. Please sign in.");
            speak("This email is already registered.");
        } else if (lower.contains("invalid-email") || lower.contains("badly formatted")) {
            showError(tvEmailError, "Invalid email address");
            speak("Invalid email address.");
        } else if (lower.contains("weak-password")) {
            showError(tvPasswordError, "Password is too weak. Add numbers or symbols.");
            speak("Please choose a stronger password.");
        } else if (lower.contains("network") || lower.contains("timeout")) {
            showError(tvEmailError, "Network error. Check your connection.");
            speak("Network error. Please check your internet connection.");
        } else {
            showError(tvPasswordError, "Sign up failed. Please try again.");
            speak("Sign up failed. Please try again.");
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────
    private void setLoading(boolean on) {
        signupButton.setEnabled(!on);
        signupButton.setText(on ? "Please wait…" : "Create Account");
        emailInput.setEnabled(!on);
        passwordInput.setEnabled(!on);
        confirmPasswordInput.setEnabled(!on);
    }

    private void showError(TextView tv, String msg) {
        if (tv != null) { tv.setText(msg); tv.setVisibility(View.VISIBLE); }
    }

    private void clearError(TextView tv) {
        if (tv != null) { tv.setText(""); tv.setVisibility(View.GONE); }
    }

    private void speak(String t) {
        if (isVoiceEnabled && voiceManager != null) voiceManager.speak(t);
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
