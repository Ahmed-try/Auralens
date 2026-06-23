package com.example.auralens.utils;

public class Constants {
    // Permission Request Codes
    public static final int CAMERA_PERMISSION_CODE = 100;
    public static final int LOCATION_PERMISSION_CODE = 101;
    public static final int AUDIO_PERMISSION_CODE = 102;

    // Object Detection
    public static final float DETECTION_THRESHOLD = 0.5f;
    public static final int SAFE_DISTANCE_METERS = 2;
    public static final int WARNING_DISTANCE_METERS = 1;

    // Navigation Modes
    public static final String MODE_INDOOR = "indoor";
    public static final String MODE_OUTDOOR = "outdoor";

    // Vibration Patterns (milliseconds)
    public static final long[] VIBRATION_PATTERN_WARNING = {0, 200, 100, 200};
    public static final long[] VIBRATION_PATTERN_SUCCESS = {0, 100};
    public static final long[] VIBRATION_PATTERN_ERROR = {0, 500};

    // NEW: Additional vibration patterns for navigation
    public static final long[] VIBRATION_PATTERN_ARRIVAL = {0, 200, 100, 200, 100, 200};
    public static final long[] VIBRATION_PATTERN_TURN = {0, 150, 100, 150};
    public static final long[] VIBRATION_PATTERN_OFF_ROUTE = {0, 100, 100, 100, 100, 100};
}