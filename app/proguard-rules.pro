# ════════════════════════════════════════════════════════════════════
# AuraLens ProGuard Rules
# Applied when isMinifyEnabled = true in build.gradle.kts release config
# ════════════════════════════════════════════════════════════════════

# ── Android basics ───────────────────────────────────────────────────
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver

# ── Firebase Firestore / Auth ─────────────────────────────────────────
# Keep all model classes used by Firestore toObject()
-keep class com.example.auralens.data.User { *; }
-keep class com.example.auralens.data.Route { *; }
-keep class com.example.auralens.data.RouteAnchor { *; }

# Firebase itself
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# ── ARCore ───────────────────────────────────────────────────────────
-keep class com.google.ar.** { *; }
-dontwarn com.google.ar.**

# ── TensorFlow Lite ──────────────────────────────────────────────────
-keep class org.tensorflow.** { *; }
-dontwarn org.tensorflow.**

# ── OkHttp / Networking ──────────────────────────────────────────────
-dontwarn okhttp3.**
-dontwarn okio.**

# ── MPAndroidChart ───────────────────────────────────────────────────
-keep class com.github.mikephil.charting.** { *; }

# ── OSMDroid ─────────────────────────────────────────────────────────
-keep class org.osmdroid.** { *; }

# ── Room Database ────────────────────────────────────────────────────
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-dontwarn androidx.room.**

# ── Gson (used by RouteConverters) ───────────────────────────────────
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# ── Guava ────────────────────────────────────────────────────────────
-dontwarn com.google.common.**

# ── Keep R class ─────────────────────────────────────────────────────
-keepclassmembers class **.R$* { public static <fields>; }

# ── Crash reporting — preserve stack traces ──────────────────────────
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
