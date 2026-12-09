package com.ecopulse.app.notify;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.dto.AlertPageDto;

import java.io.IOException;

import retrofit2.Response;

/**
 * Fetches the unread alerts (L1) with the app's own API client, and posts a notification for each one that is
 * new since the last check. Run every 15 minutes by WorkManager, and once whenever Home opens.
 */
public class AlertCheckWorker extends Worker {

    /** The newest unread alerts; more than a burst is ever worth separate notifications for. */
    private static final int PAGE_SIZE = 50;
    /** The periodic job and the check on opening can overlap; one at a time, so nothing is posted twice. */
    private static final Object LOCK = new Object();

    public AlertCheckWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        NotificationPrefs prefs = new NotificationPrefs(context);
        if (!prefs.isEnabled()) return Result.success();

        synchronized (LOCK) {
            Response<AlertPageDto> response;
            try {
                response = ApiClient.getInstance(context).getService().getAlerts(true, 0, PAGE_SIZE).execute();
            } catch (IOException e) {
                // No network or server down: try again at the next run.
                return Result.retry();
            }
            AlertPageDto page = response.body();
            if (!response.isSuccessful() || page == null) return Result.success();

            NewAlertSelector.Plan plan = NewAlertSelector.select(page.getItems(), prefs.getLastAlertId());
            new AlertNotifier(context).post(plan);
            // Stored even when nothing could be shown (permission off), so turning it on later does not
            // bring a burst of old alerts.
            prefs.setLastAlertId(plan.newBaseline);
            prefs.setLastCheckMillis(System.currentTimeMillis());
            return Result.success();
        }
    }
}
