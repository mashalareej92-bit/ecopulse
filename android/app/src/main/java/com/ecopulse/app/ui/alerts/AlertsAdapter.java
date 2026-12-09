package com.ecopulse.app.ui.alerts;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.ecopulse.app.databinding.ItemAlertBinding;
import com.ecopulse.app.network.dto.AlertDto;
import com.ecopulse.app.ui.common.PakistanTime;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Rows of the alerts list: severity chip (label and colour), how long ago (exact PKT time for screen readers),
 * title (which names the station) and message.
 */
public class AlertsAdapter extends ListAdapter<AlertDto, AlertsAdapter.Holder> {

    /** Rebinds only the time of a row. */
    private static final Object PAYLOAD_TIME = new Object();

    private final String[] severityLabels;
    private final String[] timeLabels;

    public AlertsAdapter(@NonNull String[] severityLabels, @NonNull String[] timeLabels) {
        super(DIFF);
        this.severityLabels = severityLabels;
        this.timeLabels = timeLabels;
    }

    /** "5 min ago" goes stale; DiffUtil skips unchanged rows, so their times are refreshed here. */
    public void refreshTimes() {
        notifyItemRangeChanged(0, getItemCount(), PAYLOAD_TIME);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position, @NonNull List<Object> payloads) {
        if (!payloads.isEmpty() && payloads.stream().allMatch(p -> p == PAYLOAD_TIME)) {
            bindTime(holder.binding, getItem(position));
        } else {
            super.onBindViewHolder(holder, position, payloads);
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemAlertBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        AlertDto a = getItem(position);
        ItemAlertBinding b = holder.binding;
        Context context = b.getRoot().getContext();
        b.severity.setText(AlertSeverityStyle.label(a.getSeverity(), severityLabels));
        b.severity.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(context, AlertSeverityStyle.color(a.getSeverity()))));
        b.severity.setTextColor(ContextCompat.getColor(context, AlertSeverityStyle.textColor(a.getSeverity())));
        bindTime(b, a);
        b.title.setText(a.getTitle());
        b.message.setText(a.getMessage());
    }

    private void bindTime(@NonNull ItemAlertBinding b, @NonNull AlertDto a) {
        Locale locale = Locale.getDefault();
        String ago = RelativeTime.format(a.getCreatedAt(), Instant.now(), timeLabels, locale);
        b.time.setText(ago == null ? "" : ago);
        b.time.setContentDescription(PakistanTime.format(a.getCreatedAt(), PakistanTime.DATE_TIME, locale));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemAlertBinding binding;

        Holder(ItemAlertBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static final DiffUtil.ItemCallback<AlertDto> DIFF = new DiffUtil.ItemCallback<AlertDto>() {
        @Override
        public boolean areItemsTheSame(@NonNull AlertDto a, @NonNull AlertDto b) {
            return a.getId() == b.getId();
        }

        @Override
        public boolean areContentsTheSame(@NonNull AlertDto a, @NonNull AlertDto b) {
            return Objects.equals(a.getSeverity(), b.getSeverity())
                    && Objects.equals(a.getTitle(), b.getTitle())
                    && Objects.equals(a.getMessage(), b.getMessage())
                    && Objects.equals(a.getCreatedAt(), b.getCreatedAt());
        }
    };
}
