# 🦯 Auralens — AR-Powered Accessibility Navigation for Android

> An all-in-one Android application combining Augmented Reality, on-device object detection, hybrid indoor/outdoor navigation, and accessibility-first interaction — no extra hardware required.

---

## 📖 Abstract

Visually impaired individuals, low-vision users, and sighted users in large unfamiliar facilities (airports, malls, hospitals, university campuses) face a persistent navigation challenge: GPS is unreliable indoors, dedicated hardware is expensive and infrastructure-dependent, and most accessibility apps are single-purpose tools.

**Auralens** solves this by integrating AR, computer vision, navigation, and accessibility into a single, unified Android app running on a commodity smartphone.

---

## ✨ Features

| Feature | Technology |
|---|---|
| 🏛️ Indoor AR Navigation | Google ARCore · SLAM · Augmented Image Markers |
| 👁️ Real-Time Object Detection | MobileNet-V3 SSD · TensorFlow Lite · COCO (90 classes) |
| 🗺️ Outdoor Navigation | OpenStreetMap (osmdroid) · OSRM · Nominatim |
| 🔊 Accessibility Output | Android TTS · Vibrator/HapticFeedback APIs |
| 🎨 High-Contrast UI | WCAG 2.1 compliant · Voice-only interaction mode |
| 💾 Persistent State | Room SQLite (local) · Firebase Firestore (cloud) |
| 🔐 Auth & Roles | Firebase Authentication · Role-based access control |
| 📊 Admin Console | User management · System health · Analytics charts |
| 📬 Messaging | Firebase Cloud Messaging (FCM) |

---

## 🏗️ Project Structure

```
com.example.auralens/
├── accessibility/
│   ├── HapticManager.java
│   └── VoiceManager.java
├── ar/
│   ├── ARCoreManager.java
│   ├── ARRenderer.java
│   ├── CameraBackgroundRenderer.java
│   ├── DepthEstimator.java
│   └── RouteRecorder.java
├── data/
│   ├── AuthManager.java
│   ├── Route.java
│   ├── RouteAnchor.java
│   ├── RouteConverters.java
│   ├── RouteDao.java
│   ├── RouteDatabase.java
│   └── User.java
├── detection/
│   └── MobileNetDetector.java
├── navigation/
│   ├── GPSManager.java
│   ├── IndoorNavigationMenuActivity.java
│   ├── NavigationActivity.java
│   ├── NavigationGuide.java
│   ├── RouteManager.java
│   ├── RouteRecordingActivity.java
│   └── SavedRoutesActivity.java
├── ui/
│   ├── AccessibilitySettingsActivity.java
│   ├── AdminDashboardActivity.java
│   ├── AdminSettingsActivity.java
│   ├── AlertsActivity.java
│   ├── AnalyticsActivity.java
│   ├── DetectionOverlay.java
│   ├── EmergencyActivity.java
│   ├── ForgotPasswordActivity.java
│   ├── HelpActivity.java
│   ├── LoginActivity.java
│   ├── MaintenanceActivity.java
│   ├── ObjectDetectionActivity_MobileNet.java
│   ├── OutdoorNavigationActivity.java
│   ├── POIManagementActivity.java
│   ├── SignupActivity.java
│   ├── SplashActivity.java
│   ├── TextReaderActivity.java
│   ├── UnifiedARActivity.java
│   ├── UserDashboardActivity.java
│   ├── UserManagementActivity.java
│   ├── UserPOIListActivity.java
│   ├── UserProfileActivity.java
│   └── VerifyEmailActivity.java
├── utils/
├── AuraLensMessagingService.java
└── MainActivity.java
```

---

## 🛠️ Tech Stack

- **Language:** Java (~17,000 lines across 67 source files)
- **AR:** Google ARCore (SLAM + Augmented Image detection)
- **ML:** TensorFlow Lite · MobileNet-V3 SSD · COCO labels
- **Maps:** OpenStreetMap (osmdroid) · OSRM · Nominatim
- **Backend:** Firebase Auth · Firestore · Cloud Storage · FCM
- **Local DB:** Room (SQLite)
- **Accessibility:** Android TTS · Vibrator/HapticFeedback APIs
- **Build:** Gradle (Kotlin DSL)

---

## 📊 Performance

| Metric | Result |
|---|---|
| Object Detection FPS | 15–25 FPS on mid-range devices |
| Audio Feedback Latency | < 500 ms for proximity alerts |
| Detection Confidence Threshold | 0.5 (90 COCO categories) |
| AR Re-localisation | Successful against printed marker indoors |

---

## 🚀 Getting Started

### Prerequisites

- Android Studio (latest stable)
- Android device with ARCore support (API 26+)
- Google ARCore installed on device
- Firebase project configured

### Setup

1. **Clone the repository**
   ```bash
   git clone https://github.com/YOUR_USERNAME/Auralens.git
   cd Auralens
   ```

2. **Open in Android Studio**
   - File → Open → select the project folder

3. **Configure Firebase**
   - Create a Firebase project at [console.firebase.google.com](https://console.firebase.google.com)
   - Download `google-services.json` and place it in `app/`
   - Enable Authentication, Firestore, Storage, and FCM

4. **Build & Run**
   - Connect your Android device (or use an emulator with ARCore support)
   - Click **Run ▶** in Android Studio

---

## 📱 App Screens

| Screen | Description |
|---|---|
| Splash / Login / Signup | Auth flow with email verification |
| User Dashboard | Central hub for all features |
| Unified AR Activity | AR navigation with live object detection overlay |
| Outdoor Navigation | OSM map with OSRM pedestrian routing |
| Object Detection | Real-time MobileNet camera feed |
| Text Reader | OCR / text accessibility |
| Saved Routes | Browse and replay recorded AR routes |
| Admin Dashboard | User management, analytics, system health |
| Accessibility Settings | Voice mode, haptics, contrast preferences |
| Emergency | One-tap emergency contact |

---

## 🔑 Key Design Decisions

- **No extra hardware** — runs entirely on a commodity Android smartphone
- **On-device ML** — TFLite model runs locally, no internet needed for detection
- **Marker-relative routes** — AR waypoints anchored to a printed image, surviving app restarts
- **Hybrid navigation** — seamless switch between indoor AR and outdoor OSM modes
- **Accessibility-first** — every screen designed for voice-only operation

---

## 🎓 Academic Context

This project was developed as a **Final Year Project (FYP)** and represents the engineering integration of well-known building blocks (ARCore, TFLite, OSM, Firebase, ML Kit) into a coherent, hardware-free, accessibility-first navigation product.

**Keywords:** Augmented Reality · ARCore · Indoor Navigation · Object Detection · MobileNet · TensorFlow Lite · OpenStreetMap · Accessibility · Visually Impaired · Mobile Computing · SLAM · Text-to-Speech · Haptic Feedback · Firebase · Android

---

## 📄 License

This project is submitted as an academic Final Year Project. All rights reserved by the author.

---

## 👤 Author

**Auralens FYP**  
*Built with ❤️ for accessibility*
