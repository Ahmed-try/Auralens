package com.example.auralens.accessibility;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import com.example.auralens.utils.Constants;

public class HapticManager {

    private static HapticManager instance;
    private Vibrator vibrator;

    private HapticManager(Context context) {
        vibrator = (Vibrator) context.getApplicationContext()
                .getSystemService(Context.VIBRATOR_SERVICE);
    }

    public static synchronized HapticManager getInstance(Context context) {
        if (instance == null) {
            instance = new HapticManager(context);
        }
        return instance;
    }

    public void vibrateWarning() {
        vibrate(Constants.VIBRATION_PATTERN_WARNING);
    }

    public void vibrateSuccess() {
        vibrate(Constants.VIBRATION_PATTERN_SUCCESS);
    }

    public void vibrateError() {
        vibrate(Constants.VIBRATION_PATTERN_ERROR);
    }

    // NEW: Public method to vibrate with custom pattern
    public void vibratePattern(long[] pattern) {
        vibrate(pattern);
    }

    // NEW: Simple single vibration
    public void vibrate(long milliseconds) {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(milliseconds);
            }
        }
    }
    public void vibrateLong() {
        // 1000ms is a clear "start" signal for accessibility
        vibrate(1000);
    }
    private void vibrate(long[] pattern) {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
            } else {
                vibrator.vibrate(pattern, -1);
            }
        }
    }
}