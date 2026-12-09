package com.ecopulse.app.ui.reports;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ItemReportBinding;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.PakistanTime;
import com.ecopulse.app.ui.common.ReportCategoryIcons;
import com.ecopulse.app.ui.common.ReportCategoryLabels;

import java.util.Locale;
import java.util.Objects;

/** Rows of the reports list: category, 2-line description, reporter, PKT date and a photo marker. */
public class ReportsAdapter extends ListAdapter<ReportDto, ReportsAdapter.Holder> {

    /** Called with the report id when a row is tapped. */
    public interface OnReportClick {
        void onReportClick(long id);
    }

    private final OnReportClick onClick;
    private final String[] categoryLabels;

    public ReportsAdapter(@NonNull String[] categoryLabels, @NonNull OnReportClick onClick) {
        super(DIFF);
        this.categoryLabels = categoryLabels;
        this.onClick = onClick;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemReportBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ReportDto r = getItem(position);
        ItemReportBinding b = holder.binding;
        b.category.setText(ReportCategoryLabels.label(r.getCategory(), categoryLabels));
        b.categoryIcon.setImageResource(ReportCategoryIcons.of(r.getCategory()));
        b.description.setText(r.getDescription());
        String date = PakistanTime.format(r.getCreatedAt(), PakistanTime.DATE_TIME, Locale.getDefault());
        b.meta.setText(b.getRoot().getContext().getString(R.string.reports_item_meta,
                r.getReporterName(), date == null ? "" : date));
        b.photoIndicator.setVisibility(r.hasPhoto() ? View.VISIBLE : View.GONE);
        b.getRoot().setOnClickListener(v -> onClick.onReportClick(r.getId()));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemReportBinding binding;

        Holder(ItemReportBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static final DiffUtil.ItemCallback<ReportDto> DIFF = new DiffUtil.ItemCallback<ReportDto>() {
        @Override
        public boolean areItemsTheSame(@NonNull ReportDto a, @NonNull ReportDto b) {
            return a.getId() == b.getId();
        }

        // Reports never change after they are created, but compare the shown fields anyway.
        @Override
        public boolean areContentsTheSame(@NonNull ReportDto a, @NonNull ReportDto b) {
            return Objects.equals(a.getCategory(), b.getCategory())
                    && Objects.equals(a.getDescription(), b.getDescription())
                    && Objects.equals(a.getReporterName(), b.getReporterName())
                    && Objects.equals(a.getCreatedAt(), b.getCreatedAt())
                    && a.hasPhoto() == b.hasPhoto();
        }
    };
}
