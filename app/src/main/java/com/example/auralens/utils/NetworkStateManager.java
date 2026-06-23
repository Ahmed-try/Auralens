package com.example.auralens.utils;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/**
 * NetworkStateManager
 *
 * Singleton that watches network connectivity and exposes a LiveData<Boolean>
 * that any Activity or Fragment can observe to show/hide the offline banner.
 *
 * Usage in any Activity:
 *
 *   NetworkStateManager.getInstance(this)
 *       .getIsConnected()
 *       .observe(this, isOnline -> {
 *           offlineBanner.setVisibility(isOnline ? View.GONE : View.VISIBLE);
 *       });
 */
public class NetworkStateManager {

    private static NetworkStateManager instance;

    private final ConnectivityManager         connectivityManager;
    private final MutableLiveData<Boolean>    isConnected = new MutableLiveData<>();
    private final Handler                     mainHandler = new Handler(Looper.getMainLooper());

    private ConnectivityManager.NetworkCallback networkCallback;

    private NetworkStateManager(Context context) {
        connectivityManager = (ConnectivityManager)
            context.getApplicationContext()
                   .getSystemService(Context.CONNECTIVITY_SERVICE);

        // Post the current state immediately
        isConnected.postValue(isCurrentlyConnected());
        registerCallback();
    }

    public static synchronized NetworkStateManager getInstance(Context context) {
        if (instance == null) instance = new NetworkStateManager(context);
        return instance;
    }

    // ── LiveData ──────────────────────────────────────────────────────
    public LiveData<Boolean> getIsConnected() {
        return isConnected;
    }

    /** Synchronous check — safe to call from any thread. */
    public boolean isCurrentlyConnected() {
        if (connectivityManager == null) return true;
        Network activeNetwork = connectivityManager.getActiveNetwork();
        if (activeNetwork == null) return false;
        NetworkCapabilities caps =
            connectivityManager.getNetworkCapabilities(activeNetwork);
        return caps != null && (
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)      ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)  ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        );
    }

    // ── Callback registration ─────────────────────────────────────────
    private void registerCallback() {
        NetworkRequest request = new NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build();

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                mainHandler.post(() -> isConnected.setValue(true));
            }

            @Override
            public void onLost(@NonNull Network network) {
                // Small delay before marking offline to avoid flicker on brief drops
                mainHandler.postDelayed(() -> {
                    if (!isCurrentlyConnected()) {
                        isConnected.setValue(false);
                    }
                }, 1500);
            }

            @Override
            public void onUnavailable() {
                mainHandler.post(() -> isConnected.setValue(false));
            }
        };

        try {
            connectivityManager.registerNetworkCallback(request, networkCallback);
        } catch (Exception e) {
            // Registration can fail if already registered — safe to ignore
        }
    }

    public void unregister() {
        if (networkCallback != null && connectivityManager != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {}
        }
        instance = null;
    }
}
