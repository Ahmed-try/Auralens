package com.example.auralens.accessibility;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import java.util.Locale;

/**
 * VoiceManager — UPDATED
 *
 * Added: setSpeechRate(float) and setSpeechPitch(float)
 * used by AccessibilitySettingsActivity.
 *
 * Drop this file on top of the existing VoiceManager.java.
 */
public class VoiceManager {

    private static final String TAG = "VoiceManager";
    private static VoiceManager instance;

    private TextToSpeech tts;
    private boolean isReady = false;

    // Persisted rate/pitch so they survive across speak() calls
    private float speechRate  = 1.0f;
    private float speechPitch = 1.0f;

    private VoiceManager(Context context) {
        tts = new TextToSpeech(context.getApplicationContext(), status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(Locale.US);
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                        result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.e(TAG, "Language not supported");
                } else {
                    isReady = true;
                    tts.setSpeechRate(speechRate);
                    tts.setPitch(speechPitch);
                    Log.d(TAG, "TTS initialized successfully");
                }
            } else {
                Log.e(TAG, "TTS initialization failed");
            }
        });
    }

    public static synchronized VoiceManager getInstance(Context context) {
        if (instance == null) {
            instance = new VoiceManager(context);
        }
        return instance;
    }

    public void speak(String text) {
        if (isReady) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null);
        } else {
            Log.w(TAG, "TTS not ready yet");
        }
    }

    public void speakQueued(String text) {
        if (isReady) {
            tts.speak(text, TextToSpeech.QUEUE_ADD, null, null);
        }
    }

    public void stop() {
        if (tts != null) tts.stop();
    }

    /** Called by AccessibilitySettingsActivity when slider changes. */
    public void setSpeechRate(float rate) {
        this.speechRate = rate;
        if (isReady) tts.setSpeechRate(rate);
    }

    /** Called by AccessibilitySettingsActivity when slider changes. */
    public void setSpeechPitch(float pitch) {
        this.speechPitch = pitch;
        if (isReady) tts.setPitch(pitch);
    }

    public boolean isReady() {
        return isReady;
    }

    public void shutdown() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            instance = null;
        }
    }
}
