package com.example.auralens.data;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class AuthManager {

    private static AuthManager instance;

    private final FirebaseAuth      auth;
    private final FirebaseFirestore db;
    private User currentUser;

    private AuthManager() {
        auth = FirebaseAuth.getInstance();
        db   = FirebaseFirestore.getInstance();
    }

    public static synchronized AuthManager getInstance() {
        if (instance == null) instance = new AuthManager();
        return instance;
    }

    // ── Sign Up ────────────────────────────────────────────────────────
    public void signUp(String email, String password, AuthCallback callback) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener(result -> {
                FirebaseUser fbUser = result.getUser();
                if (fbUser == null) { callback.onFailure("User creation failed"); return; }

                // Send email verification immediately after account creation
                fbUser.sendEmailVerification()
                    .addOnCompleteListener(task -> {
                        // Whether the email send succeeded or not, still create the document
                        createUserDocument(fbUser.getUid(), fbUser.getEmail(), callback);
                    });
            })
            .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    private void createUserDocument(String uid, String email, AuthCallback callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("userId",          uid);
        data.put("email",           email != null ? email : "");
        data.put("displayName",     "");
        data.put("role",            "user");
        data.put("status",          "active");
        data.put("createdAt",       System.currentTimeMillis());
        data.put("lastLoginAt",     System.currentTimeMillis());
        data.put("navigationCount", 0);
        data.put("objectsDetected", 0);
        data.put("indoorNavCount",  0);
        data.put("outdoorNavCount", 0);

        db.collection("users").document(uid)
            .set(data)
            .addOnSuccessListener(v -> {
                currentUser = new User(uid, email != null ? email : "", "user");
                callback.onSuccess();
            })
            .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    // ── Sign In ────────────────────────────────────────────────────────
    public void signIn(String email, String password, AuthCallback callback) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener(result -> {
                FirebaseUser fbUser = result.getUser();
                if (fbUser == null) { callback.onFailure("Authentication failed"); return; }

                // ── Email verification check ──────────────────────────
                if (!fbUser.isEmailVerified()) {
                    auth.signOut();
                    callback.onFailure("EMAIL_NOT_VERIFIED:" + email);
                    return;
                }

                loadUserData(fbUser.getUid(), callback);
            })
            .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    private void loadUserData(String uid, AuthCallback callback) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener(snap -> {
                if (!snap.exists()) {
                    // Firestore doc missing — recreate gracefully
                    FirebaseUser fbUser = auth.getCurrentUser();
                    String email = fbUser != null && fbUser.getEmail() != null
                        ? fbUser.getEmail() : "";
                    createUserDocument(uid, email, callback);
                    return;
                }

                currentUser = snap.toObject(User.class);
                if (currentUser == null) {
                    callback.onFailure("Failed to load user data");
                    return;
                }

                // ── Ban check ─────────────────────────────────────────
                if (currentUser.isBanned()) {
                    auth.signOut();
                    currentUser = null;
                    callback.onFailure("ACCOUNT_BANNED");
                    return;
                }

                // ── Update lastLoginAt ────────────────────────────────
                db.collection("users").document(uid)
                    .update("lastLoginAt", System.currentTimeMillis());

                callback.onSuccess();
            })
            .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    // ── Resend verification email ──────────────────────────────────────
    public void resendVerificationEmail(String email, String password, AuthCallback callback) {
        // Re-authenticate to get a fresh FirebaseUser, then send verification
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener(result -> {
                FirebaseUser fbUser = result.getUser();
                if (fbUser == null) { callback.onFailure("Authentication failed"); return; }
                fbUser.sendEmailVerification()
                    .addOnSuccessListener(v -> { auth.signOut(); callback.onSuccess(); })
                    .addOnFailureListener(e -> { auth.signOut(); callback.onFailure(e.getMessage()); });
            })
            .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    // ── Check if current Firebase user is verified (for polling) ──────
    public void refreshAndCheckVerification(AuthCallback callback) {
        FirebaseUser fbUser = auth.getCurrentUser();
        if (fbUser == null) { callback.onFailure("Not signed in"); return; }
        fbUser.reload()
            .addOnSuccessListener(v -> {
                if (fbUser.isEmailVerified()) {
                    loadUserData(fbUser.getUid(), callback);
                } else {
                    callback.onFailure("Not yet verified");
                }
            })
            .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    // ── Session ────────────────────────────────────────────────────────
    public void signOut() {
        auth.signOut();
        currentUser = null;
    }

    public boolean isLoggedIn() {
        FirebaseUser u = auth.getCurrentUser();
        return u != null && u.isEmailVerified();
    }

    public String getCurrentUserId() {
        FirebaseUser u = auth.getCurrentUser();
        return u != null ? u.getUid() : null;
    }

    public User getCurrentUser()           { return currentUser; }
    public void setCurrentUser(User user)  { this.currentUser = user; }

    // ── Callback ───────────────────────────────────────────────────────
    public interface AuthCallback {
        void onSuccess();
        void onFailure(String error);
    }
}
