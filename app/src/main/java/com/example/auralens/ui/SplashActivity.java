package com.example.auralens.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.auralens.MainActivity;
import com.example.auralens.R;
import com.example.auralens.data.AuthManager;

public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DURATION_MS = 2000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // Fade-in animation on logo and title
        ImageView logo  = findViewById(R.id.splashLogo);
        TextView  title = findViewById(R.id.splashTitle);
        TextView  sub   = findViewById(R.id.splashSubtitle);

        AlphaAnimation fadeIn = new AlphaAnimation(0f, 1f);
        fadeIn.setDuration(800);
        fadeIn.setFillAfter(true);
        if (logo  != null) logo.startAnimation(fadeIn);
        if (title != null) title.startAnimation(fadeIn);
        if (sub   != null) {
            AlphaAnimation fadeInDelayed = new AlphaAnimation(0f, 1f);
            fadeInDelayed.setDuration(800);
            fadeInDelayed.setStartOffset(400);
            fadeInDelayed.setFillAfter(true);
            sub.startAnimation(fadeInDelayed);
        }

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            // Check if user is logged in and verified
            if (AuthManager.getInstance().isLoggedIn()) {
                startActivity(new Intent(this, MainActivity.class));
            } else {
                startActivity(new Intent(this, LoginActivity.class));
            }
            finish();
        }, SPLASH_DURATION_MS);
    }
}
