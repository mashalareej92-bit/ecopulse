package com.ecopulse.app.core;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import java.util.UUID;

/**
 * Holds this installation's anonymous identity (API contract, section 1: no login).
 * A random UUID v4 is generated on the first call and returned on every later call.
 */
public class DeviceIdStore {

    static final String PREFS_NAME = "ecopulse_prefs";
    static final String KEY_DEVICE_ID = "device_id";

    private final SharedPreferences prefs;

    public DeviceIdStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Returns the stored device id, creating and saving one the first time. */
    @NonNull
    public synchronized String getDeviceId() {
        String id = prefs.getString(KEY_DEVICE_ID, null);
        if (id == null || id.isEmpty()) {
            id = UUID.randomUUID().toString();
            // commit() rather than apply(): the id must be on disk before it is ever sent.
            prefs.edit().putString(KEY_DEVICE_ID, id).commit();
        }
        return id;
    }
}
