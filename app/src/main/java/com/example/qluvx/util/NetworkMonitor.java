package com.example.qluvx.util;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;

/**
 * Observes real Android network connectivity via ConnectivityManager.NetworkCallback
 * so the dark glassmorphism "You're Offline — Reconnect" banner reacts in real time.
 */
public class NetworkMonitor {

    public interface Listener {
        void onConnectivityChanged(boolean isOnline);
    }

    private final Context appContext;
    private final ConnectivityManager connectivityManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ConnectivityManager.NetworkCallback networkCallback;
    private boolean registered = false;

    public NetworkMonitor(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.connectivityManager = (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
    }

    public boolean isOnline() {
        if (connectivityManager == null) return true;
        Network active = connectivityManager.getActiveNetwork();
        if (active == null) return false;
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    public void start(@NonNull Listener listener) {
        mainHandler.post(() -> listener.onConnectivityChanged(isOnline()));
        if (connectivityManager == null || registered) return;

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                mainHandler.post(() -> listener.onConnectivityChanged(true));
            }

            @Override
            public void onLost(@NonNull Network network) {
                mainHandler.post(() -> listener.onConnectivityChanged(isOnline()));
            }

            @Override
            public void onUnavailable() {
                mainHandler.post(() -> listener.onConnectivityChanged(false));
            }
        };

        try {
            NetworkRequest request = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();
            connectivityManager.registerNetworkCallback(request, networkCallback);
            registered = true;
        } catch (Exception ignored) {
            registered = false;
        }
    }

    public void stop() {
        if (connectivityManager != null && registered && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {
            }
        }
        registered = false;
        networkCallback = null;
    }
}
