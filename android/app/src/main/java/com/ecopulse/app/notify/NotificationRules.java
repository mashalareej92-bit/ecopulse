package com.ecopulse.app.notify;

/** When to ask for the notification permission, when to check now, and when to hint at system settings. Plain Java. */
public final class NotificationRules {

    /** Android 13 (API 33) made notifications a runtime permission. */
    public static final int RUNTIME_PERMISSION_SDK = 33;
    /** The check on opening the app runs at most this often. */
    public static final long MIN_CHECK_GAP_MILLIS = 60_000;

    private NotificationRules() { }

    /**
     * Ask once, and only when it makes sense: on Android 13 or later, not granted, never asked before, the user
     * has not switched notifications off, and a home station is set (alerts only exist for one).
     */
    public static boolean shouldAskPermission(int sdkInt, boolean granted, boolean alreadyAsked,
                                              boolean switchedOn, boolean hasHomeStation) {
        return sdkInt >= RUNTIME_PERMISSION_SDK && !granted && !alreadyAsked && switchedOn && hasHomeStation;
    }

    /** The Settings hint: notifications are wanted, but the system will not show them. */
    public static boolean shouldShowBlockedHint(boolean switchedOn, boolean systemAllows) {
        return switchedOn && !systemAllows;
    }

    /** Due if never checked, if the clock went backwards, or if the gap has passed. */
    public static boolean isCheckDue(long lastCheckMillis, long nowMillis) {
        if (lastCheckMillis <= 0 || nowMillis < lastCheckMillis) return true;
        return nowMillis - lastCheckMillis >= MIN_CHECK_GAP_MILLIS;
    }
}
