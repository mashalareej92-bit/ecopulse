package com.ecopulse.app.ui.alerts;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.DsAlertBannerBinding;

import java.time.Instant;
import java.util.Locale;

/** Draws an {@link AlertBanner} into the shared ds_alert_banner layout; null hides it. */
public final class AlertBannerView {

    private AlertBannerView() { }

    /** @param full true for Home (time and unread count too), false for the compact strip */
    public static void bind(@NonNull DsAlertBannerBinding views, @Nullable AlertBanner banner, boolean full,
                            @NonNull View.OnClickListener onClick) {
        if (banner == null) {
            views.alertCard.setVisibility(View.GONE);
            return;
        }
        Context context = views.alertCard.getContext();
        Locale locale = Locale.getDefault();
        String severity = banner.alert.getSeverity();
        String label = AlertSeverityStyle.label(severity,
                context.getResources().getStringArray(R.array.alert_severity_labels));
        int color = ContextCompat.getColor(context, AlertSeverityStyle.color(severity));
        String title = banner.alert.getTitle() == null ? "" : banner.alert.getTitle();

        views.alertChip.setStatus(label, color);
        views.alertTitle.setText(title);
        boolean strong = banner.isStrong();
        views.alertTitle.setTypeface(views.alertTitle.getTypeface(), strong ? android.graphics.Typeface.BOLD
                : android.graphics.Typeface.NORMAL);
        float density = context.getResources().getDisplayMetrics().density;
        views.alertCard.setStrokeColor(strong ? color : ContextCompat.getColor(context, R.color.ds_hairline));
        views.alertCard.setStrokeWidth(strong ? Math.round(2 * density)
                : context.getResources().getDimensionPixelSize(R.dimen.ds_hairline_width));

        String meta = "";
        if (full) {
            String time = RelativeTime.format(banner.alert.getCreatedAt(), Instant.now(),
                    context.getResources().getStringArray(RelativeTime.LABELS_ARRAY), locale);
            String unread = context.getString(R.string.home_alerts_unread, AlertBanner.countText(banner.unread));
            meta = time == null ? unread : context.getString(R.string.ui_alert_banner_meta, time, unread);
        }
        views.alertMeta.setText(meta);
        views.alertMeta.setVisibility(full ? View.VISIBLE : View.GONE);

        views.alertCard.setContentDescription(context.getString(
                full ? R.string.ui_alert_banner_description : R.string.ui_alert_strip_description, label, title));
        views.alertCard.setOnClickListener(onClick);
        views.alertCard.setVisibility(View.VISIBLE);
    }
}
