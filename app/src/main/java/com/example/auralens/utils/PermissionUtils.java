package com.example.auralens.utils;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;

import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * PermissionUtils
 *
 * Centralises all permission checking and rationale dialogs for the app.
 *
 * Usage:
 *   // Check and request all permissions needed for AR navigation:
 *   PermissionUtils.requestARPermissions(activity, REQUEST_CODE);
 *
 *   // In onRequestPermissionsResult:
 *   if (PermissionUtils.allGranted(grantResults)) { ... }
 *   else { PermissionUtils.showSettingsDialog(activity); }
 */
public class PermissionUtils {

    // ── Permission groups ─────────────────────────────────────────────
    public static final String[] AR_PERMISSIONS = {
        Manifest.permission.CAMERA
    };

    public static final String[] NAVIGATION_PERMISSIONS = {
        Manifest.permission.CAMERA,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    };

    public static final String[] FULL_PERMISSIONS = {
        Manifest.permission.CAMERA,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.RECORD_AUDIO
    };

    public static final String[] EMERGENCY_PERMISSIONS = {
        Manifest.permission.CALL_PHONE,
        Manifest.permission.SEND_SMS,
        Manifest.permission.ACCESS_FINE_LOCATION
    };

    // ── Check ─────────────────────────────────────────────────────────
    public static boolean hasPermission(Activity activity, String permission) {
        return ContextCompat.checkSelfPermission(activity, permission)
            == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasAllPermissions(Activity activity, String[] permissions) {
        for (String p : permissions) {
            if (!hasPermission(activity, p)) return false;
        }
        return true;
    }

    /** Returns only the permissions from the list that are not yet granted. */
    public static String[] getMissingPermissions(Activity activity, String[] permissions) {
        List<String> missing = new ArrayList<>();
        for (String p : permissions) {
            if (!hasPermission(activity, p)) missing.add(p);
        }
        return missing.toArray(new String[0]);
    }

    // ── Request ───────────────────────────────────────────────────────
    public static void requestARPermissions(Activity activity, int requestCode) {
        requestPermissions(activity, AR_PERMISSIONS, requestCode,
            "Camera Access Required",
            "AuraLens needs camera access to run augmented reality navigation. " +
            "Without this, AR features will not work.");
    }

    public static void requestNavigationPermissions(Activity activity, int requestCode) {
        requestPermissions(activity, NAVIGATION_PERMISSIONS, requestCode,
            "Location & Camera Required",
            "Navigation requires your camera for AR overlays and your location " +
            "for GPS routing. Both are needed for accurate guidance.");
    }

    public static void requestFullPermissions(Activity activity, int requestCode) {
        requestPermissions(activity, FULL_PERMISSIONS, requestCode,
            "Permissions Required",
            "AuraLens needs camera, location, and microphone access for full " +
            "navigation and voice guidance features.");
    }

    public static void requestEmergencyPermissions(Activity activity, int requestCode) {
        requestPermissions(activity, EMERGENCY_PERMISSIONS, requestCode,
            "Emergency Feature Permissions",
            "To call your emergency contact and share your location, " +
            "AuraLens needs phone call, SMS, and location permissions.");
    }

    /**
     * Core request method — shows rationale dialog if needed,
     * otherwise requests directly.
     */
    public static void requestPermissions(Activity activity, String[] permissions,
                                          int requestCode, String title, String rationale) {
        String[] missing = getMissingPermissions(activity, permissions);
        if (missing.length == 0) return; // All already granted

        // Check if any require rationale (user previously denied)
        boolean needsRationale = false;
        for (String p : missing) {
            if (ActivityCompat.shouldShowRequestPermissionRationale(activity, p)) {
                needsRationale = true;
                break;
            }
        }

        if (needsRationale) {
            new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(rationale)
                .setPositiveButton("Grant Access", (d, w) ->
                    ActivityCompat.requestPermissions(activity, missing, requestCode))
                .setNegativeButton("Not Now", null)
                .show();
        } else {
            ActivityCompat.requestPermissions(activity, missing, requestCode);
        }
    }

    // ── Result helpers ────────────────────────────────────────────────
    public static boolean allGranted(int[] grantResults) {
        if (grantResults.length == 0) return false;
        for (int r : grantResults) {
            if (r != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    /**
     * Shows a dialog directing the user to app settings when they have
     * permanently denied a permission ("Don't ask again").
     */
    public static void showSettingsDialog(Activity activity) {
        showSettingsDialog(activity,
            "Permission Required",
            "This feature requires a permission that you have permanently denied. " +
            "Please go to Settings and enable it manually.");
    }

    public static void showSettingsDialog(Activity activity, String title, String message) {
        new AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Open Settings", (d, w) -> {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.fromParts("package", activity.getPackageName(), null));
                activity.startActivity(intent);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }
}
