package com.ecopulse.app.notify;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.TaskStackBuilder;
import androidx.core.content.ContextCompat;

import com.ecopulse.app.R;
import com.ecopulse.app.network.dto.AlertDto;
import com.ecopulse.app.ui.alerts.AlertSeverityStyle;
import com.ecopulse.app.ui.alerts.AlertsActivity;

import java.util.ArrayList;
import java.util.List;

/** Posts the notifications for a NewAlertSelector.Plan. */
public final class AlertNotifier {

    static final String CHANNEL_NORMAL = "alerts";
    static final String CHANNEL_URGENT = "alerts_urgent";
    private static final String GROUP = "com.ecopulse.app.ALERTS";
    private static final int SUMMARY_ID = 1;
    private static final int MAX_LINES = 5;

    private final Context context;

    public AlertNotifier(@NonNull Context context) {
        this.context = context.getApplicationContext();
    }

    /** Both channels. Safe to call every time; a channel that exists keeps the user's own settings. */
    public void createChannels() {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel normal = new NotificationChannel(CHANNEL_NORMAL,
                context.getString(R.string.notif_channel_alerts), NotificationManager.IMPORTANCE_DEFAULT);
        normal.setDescription(context.getString(R.string.notif_channel_alerts_description));
        NotificationChannel urgent = new NotificationChannel(CHANNEL_URGENT,
                context.getString(R.string.notif_channel_urgent), NotificationManager.IMPORTANCE_HIGH);
        urgent.setDescription(context.getString(R.string.notif_channel_urgent_description));
        manager.createNotificationChannel(normal);
        manager.createNotificationChannel(urgent);
    }

    /** True if the system will show our notifications (the Android 13 permission and the app switch). */
    public boolean canPost() {
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    /** One notification per alert, or one summary for a burst. Nothing for an empty plan. */
    public void post(@NonNull NewAlertSelector.Plan plan) {
        if (plan.isEmpty() || !canPost()) return;
        createChannels();
        if (plan.isSummary()) {
            postNotification(SUMMARY_ID, summary(plan.all));
        } else {
            for (AlertDto alert : plan.separate) {
                postNotification((int) alert.getId(), single(alert));
            }
        }
    }

    @NonNull
    private Notification single(@NonNull AlertDto alert) {
        String[] severityLabels = context.getResources().getStringArray(R.array.alert_severity_labels);
        AlertNotificationStyle style = AlertNotificationStyle.forSeverity(alert.getSeverity());
        return base(style)
                .setContentTitle(alert.getTitle())
                .setContentText(alert.getMessage())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(alert.getMessage()))
                // The small severity word, next to the app name.
                .setSubText(AlertSeverityStyle.label(alert.getSeverity(), severityLabels))
                .setWhen(System.currentTimeMillis())
                .build();
    }

    @NonNull
    private Notification summary(@NonNull List<AlertDto> alerts) {
        List<String> severities = new ArrayList<>();
        NotificationCompat.InboxStyle inbox = new NotificationCompat.InboxStyle();
        // Newest first in the list the user reads.
        for (int i = alerts.size() - 1, lines = 0; i >= 0 && lines < MAX_LINES; i--, lines++) {
            inbox.addLine(alerts.get(i).getTitle());
        }
        for (AlertDto alert : alerts) severities.add(alert.getSeverity());
        String title = context.getResources().getQuantityString(R.plurals.notif_group_title, alerts.size(), alerts.size());
        return base(AlertNotificationStyle.loudest(severities))
                .setContentTitle(title)
                .setContentText(alerts.get(alerts.size() - 1).getTitle())
                .setStyle(inbox.setBigContentTitle(title))
                .setNumber(alerts.size())
                .build();
    }

    private NotificationCompat.Builder base(@NonNull AlertNotificationStyle style) {
        boolean urgent = style == AlertNotificationStyle.URGENT;
        return new NotificationCompat.Builder(context, urgent ? CHANNEL_URGENT : CHANNEL_NORMAL)
                .setSmallIcon(R.drawable.ic_stat_alert)
                .setColor(ContextCompat.getColor(context, R.color.eco_primary))
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                // Before Android 8 importance is the notification's own priority.
                .setPriority(urgent ? NotificationCompat.PRIORITY_HIGH : NotificationCompat.PRIORITY_DEFAULT)
                .setGroup(GROUP)
                .setAutoCancel(true)
                .setContentIntent(openAlerts());
    }

    /** Opens Alerts with Home beneath it, so Back goes to Home. */
    private PendingIntent openAlerts() {
        return TaskStackBuilder.create(context)
                .addNextIntentWithParentStack(new Intent(context, AlertsActivity.class))
                .getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // The permission is checked by canPost() in post().
    @SuppressLint("MissingPermission")
    private void postNotification(int id, @NonNull Notification notification) {
        NotificationManagerCompat.from(context).notify(id, notification);
    }
}
