package com.ecopulse.app.ui.map;

import android.view.View;

import androidx.annotation.NonNull;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.MapInfoWindowBinding;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.PakistanTime;
import com.ecopulse.app.ui.common.ReportCategoryLabels;

import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.infowindow.MarkerInfoWindow;

import java.util.Locale;

/**
 * The bubble above a report marker: category, 2-line description, PKT date and a
 * "View details" button. One instance is shared by all markers, so only one bubble is open.
 * onOpen is fully overridden: osmdroid's own version expects its bonuspack bubble layout.
 */
public class ReportInfoWindow extends MarkerInfoWindow {

    /** Called with the report id when "View details" is tapped. */
    public interface OnOpenReport {
        void onOpenReport(long id);
    }

    private final MapInfoWindowBinding binding;
    private final String[] categoryLabels;
    private final OnOpenReport onOpenReport;

    public ReportInfoWindow(@NonNull MapView mapView, @NonNull String[] categoryLabels,
                            @NonNull OnOpenReport onOpenReport) {
        super(R.layout.map_info_window, mapView);
        this.binding = MapInfoWindowBinding.bind(getView());
        this.categoryLabels = categoryLabels;
        this.onOpenReport = onOpenReport;
    }

    @Override
    public void onOpen(Object item) {
        if (!(item instanceof Marker) || !(((Marker) item).getRelatedObject() instanceof ReportDto)) return;
        ReportDto report = (ReportDto) ((Marker) item).getRelatedObject();

        binding.category.setText(ReportCategoryLabels.label(report.getCategory(), categoryLabels));
        binding.description.setText(report.getDescription());
        String date = PakistanTime.format(report.getCreatedAt(), PakistanTime.DATE_TIME, Locale.getDefault());
        binding.date.setText(date == null ? "" : date);
        binding.date.setVisibility(date == null ? View.GONE : View.VISIBLE);
        binding.details.setOnClickListener(v -> {
            close();
            onOpenReport.onOpenReport(report.getId());
        });
    }

    @Override
    public void onClose() {
        super.onClose();
        binding.details.setOnClickListener(null);
    }
}
