package com.ecopulse.app.notify;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * Starts and stops the alert checks. This is polling, not push: the job runs about every 15 minutes (Android
 * decides the exact time) and once when Home opens.
 */
public final class AlertWork {

    private static final String PERIODIC = "alert-check";
    private static final String ONCE = "alert-check-now";
    /** The least WorkManager allows for periodic work. */
    private static final long PERIOD_MINUTES = 15;

    private AlertWork() { }

    private static Constraints needsNetwork() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }

    /** Keeps an existing schedule as it is, so calling it on every start is fine. */
    public static void schedule(@NonNull Context context) {
        new AlertNotifier(context).createChannels();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(AlertCheckWorker.class,
                PERIOD_MINUTES, TimeUnit.MINUTES).setConstraints(needsNetwork()).build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    /** The switch is off: no more checks, and one that is queued is dropped. */
    public static void cancel(@NonNull Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC);
        WorkManager.getInstance(context).cancelUniqueWork(ONCE);
    }

    /** Applies the stored switch. */
    public static void apply(@NonNull Context context) {
        if (new NotificationPrefs(context).isEnabled()) schedule(context);
        else cancel(context);
    }

    /** A check right now, at most once a minute; used when Home comes to the front. */
    public static void checkNowIfDue(@NonNull Context context) {
        NotificationPrefs prefs = new NotificationPrefs(context);
        if (!prefs.isEnabled()) return;
        long now = System.currentTimeMillis();
        if (!NotificationRules.isCheckDue(prefs.getLastCheckMillis(), now)) return;
        // Counted when it is requested, so quick returns to Home queue only one.
        prefs.setLastCheckMillis(now);
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(AlertCheckWorker.class)
                .setConstraints(needsNetwork()).build();
        WorkManager.getInstance(context).enqueueUniqueWork(ONCE, ExistingWorkPolicy.KEEP, request);
    }
}
