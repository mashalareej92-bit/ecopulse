package com.ecopulse.app.core;

import android.app.Application;

import com.ecopulse.app.notify.AlertWork;

/**
 * Application entry point. Registered in AndroidManifest via android:name.
 * Shared singletons (ApiClient) are created lazily from the application context,
 * so nothing has to be initialised here yet; this class is the place for future app-wide setup.
 */
public class EcoPulseApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Create the device id early so it exists before the first network call.
        new DeviceIdStore(this).getDeviceId();
        // Start or stop the periodic alert check as the Notifications switch says (the default is on).
        AlertWork.apply(this);
    }
}
