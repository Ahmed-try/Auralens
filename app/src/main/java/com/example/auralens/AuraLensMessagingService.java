package com.example.auralens;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.example.auralens.ui.LoginActivity;
import com.example.auralens.ui.UserDashboardActivity;
import com.example.auralens.data.AuthManager;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.HashMap;
import java.util.Map;

/**
 * AuraLensMessagingService
 *
 * Handles incoming Firebase Cloud Messaging (FCM) push notifications.
 *
 * How it works:
 *   - Each user's FCM token is saved to Firestore users/{uid}/fcmToken on login.
 *   - From the Admin Dashboard (Alerts screen), admins can trigger notifications
 *     via Firebase Console or Cloud Functions.
 *   - This service receives the notification and shows it in the system tray.
 *
 * To send from Admin Dashboard:
 *   Firebase Console → Cloud Messaging → Send Message
 *   OR use the AdminNotificationHelper in AlertsActivity (see below).
 */
public class AuraLensMessagingService extends FirebaseMessagingService {

    private static final String TAG          = "FCMService";
    private static final String CHANNEL_ID   = "auralens_alerts";
    private static final String CHANNEL_NAME = "AuraLens Alerts";
    private static final int    NOTIF_ID     = 1001;

    // ── Incoming message ──────────────────────────────────────────────
    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        Log.d(TAG, "FCM message received from: " + message.getFrom());

        String title = "AuraLens";
        String body  = "You have a new notification";

        // Prefer notification payload (set by Firebase Console)
        if (message.getNotification() != null) {
            if (message.getNotification().getTitle() != null)
                title = message.getNotification().getTitle();
            if (message.getNotification().getBody() != null)
                body  = message.getNotification().getBody();
        }

        // Data payload overrides notification payload
        Map<String, String> data = message.getData();
        if (data.containsKey("title")) title = data.get("title");
        if (data.containsKey("body"))  body  = data.get("body");

        showNotification(title, body, data);
    }

    // ── Token refresh ─────────────────────────────────────────────────
    @Override
    public void onNewToken(@NonNull String token) {
        Log.d(TAG, "FCM token refreshed: " + token);
        saveFcmToken(token);
    }

    // ── Show system notification ──────────────────────────────────────
    private void showNotification(String title, String body, Map<String, String> data) {
        createNotificationChannel();

        // Tap opens the dashboard (or login if not authenticated)
        Intent intent = AuthManager.getInstance().isLoggedIn()
            ? new Intent(this, UserDashboardActivity.class)
            : new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
            ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            : PendingIntent.FLAG_UPDATE_CURRENT;

        PendingIntent pendingIntent = PendingIntent.getActivity(
            this, 0, intent, flags);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent);

        NotificationManager nm =
            (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIF_ID, builder.build());
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("AuraLens system alerts and announcements");
            NotificationManager nm =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    // ── Save token to Firestore ───────────────────────────────────────
    /**
     * Call this from LoginActivity after successful login, and here on token refresh.
     * Stores the FCM token so admins/Cloud Functions can target specific users.
     */
    public static void saveFcmToken(Context context) {
        FirebaseMessaging.getInstance().getToken()
            .addOnSuccessListener(token -> saveFcmToken(token))
            .addOnFailureListener(e ->
                Log.w(TAG, "Failed to get FCM token", e));
    }

    private static void saveFcmToken(String token) {
        String uid = AuthManager.getInstance().getCurrentUserId();
        if (uid == null || token == null) return;

        Map<String, Object> update = new HashMap<>();
        update.put("fcmToken",      token);
        update.put("lastLoginAt",   System.currentTimeMillis());

        FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .update(update)
            .addOnFailureListener(e -> Log.w(TAG, "Failed to save FCM token: " + e.getMessage()));
    }
}
