package com.ecopulse.app.notify;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/** The notification settings of this device. Local only: nothing here is sent to the server. */
public final class NotificationPrefs {

    private static final String FILE = "notifications";
    private static final String ENABLED = "enabled";
    private static final String LAST_ALERT_ID = "lastAlertId";
    private static final String LAST_CHECK = "lastCheckMillis";
    private static final String PERMISSION_ASKED = "permissionAsked";

    private final SharedPreferences prefs;

    public NotificationPrefs(@NonNull Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** The Settings switch. On until the user turns it off. */
    public boolean isEnabled() { return prefs.getBoolean(ENABLED, true); }
    public void setEnabled(boolean enabled) { prefs.edit().putBoolean(ENABLED, enabled).apply(); }

    /** The highest alert id already handled, or NewAlertSelector.NO_BASELINE before the first check. */
    public long getLastAlertId() { return prefs.getLong(LAST_ALERT_ID, NewAlertSelector.NO_BASELINE); }
    public void setLastAlertId(long id) { prefs.edit().putLong(LAST_ALERT_ID, id).apply(); }

    public long getLastCheckMillis() { return prefs.getLong(LAST_CHECK, 0); }
    public void setLastCheckMillis(long millis) { prefs.edit().putLong(LAST_CHECK, millis).apply(); }

    /** The permission dialog has been shown once; it is not shown again. */
    public boolean wasPermissionAsked() { return prefs.getBoolean(PERMISSION_ASKED, false); }
    public void setPermissionAsked() { prefs.edit().putBoolean(PERMISSION_ASKED, true).apply(); }
}
