package com.example.auralens.data;

public class User {

    private String userId;
    private String email;
    private String displayName;
    private String role;          // "user" or "admin"
    private String status;        // "active" or "banned"
    private long   createdAt;
    private long   lastLoginAt;
    private int    navigationCount;
    private int    objectsDetected;
    private long   indoorNavCount;
    private long   outdoorNavCount;

    /** Required empty constructor for Firestore deserialization. */
    public User() {}

    public User(String userId, String email, String role) {
        this.userId      = userId;
        this.email       = email;
        this.role        = role;
        this.status      = "active";
        this.createdAt   = System.currentTimeMillis();
        this.lastLoginAt = System.currentTimeMillis();
    }

    // ── Getters / Setters ─────────────────────────────────────────────

    public String getUserId()                    { return userId; }
    public void   setUserId(String v)             { this.userId = v; }

    public String getEmail()                     { return email; }
    public void   setEmail(String v)              { this.email = v; }

    public String getDisplayName()               { return displayName; }
    public void   setDisplayName(String v)        { this.displayName = v; }

    public String getRole()                      { return role; }
    public void   setRole(String v)               { this.role = v; }

    public String getStatus()                    { return status; }
    public void   setStatus(String v)             { this.status = v; }

    public long   getCreatedAt()                 { return createdAt; }
    public void   setCreatedAt(long v)            { this.createdAt = v; }

    public long   getLastLoginAt()               { return lastLoginAt; }
    public void   setLastLoginAt(long v)          { this.lastLoginAt = v; }

    public int    getNavigationCount()           { return navigationCount; }
    public void   setNavigationCount(int v)       { this.navigationCount = v; }

    public int    getObjectsDetected()           { return objectsDetected; }
    public void   setObjectsDetected(int v)       { this.objectsDetected = v; }

    public long   getIndoorNavCount()            { return indoorNavCount; }
    public void   setIndoorNavCount(long v)       { this.indoorNavCount = v; }

    public long   getOutdoorNavCount()           { return outdoorNavCount; }
    public void   setOutdoorNavCount(long v)      { this.outdoorNavCount = v; }

    // ── Helpers ───────────────────────────────────────────────────────

    public boolean isAdmin()  { return "admin".equals(role); }
    public boolean isBanned() { return "banned".equals(status); }

    /** Friendly name for greetings — prefers displayName, falls back to email prefix. */
    public String getDisplayNameOrEmail() {
        if (displayName != null && !displayName.trim().isEmpty()) return displayName.trim();
        if (email == null || email.isEmpty()) return "User";
        int at = email.indexOf('@');
        String name = at > 0 ? email.substring(0, at) : email;
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
