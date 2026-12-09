package com.ecopulse.app.ui.reports;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityReportDetailBinding;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.PakistanTime;
import com.ecopulse.app.ui.common.ReportCategoryLabels;
import com.ecopulse.app.ui.common.UiState;

import java.util.Locale;

/** One report (M3) with its photo (M4) if it has one. Open with {@link #intent(Context, long)}. */
public class ReportDetailActivity extends AppCompatActivity {

    private static final String EXTRA_REPORT_ID = "com.ecopulse.app.extra.REPORT_ID";

    private ActivityReportDetailBinding binding;
    private ReportDetailViewModel viewModel;

    @NonNull
    public static Intent intent(@NonNull Context context, long reportId) {
        return new Intent(context, ReportDetailActivity.class).putExtra(EXTRA_REPORT_ID, reportId);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityReportDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        viewModel = new ViewModelProvider(this).get(ReportDetailViewModel.class);
        binding.retry.setOnClickListener(v -> viewModel.load());
        viewModel.getReport().observe(this, this::render);
        viewModel.getPhoto().observe(this, this::renderPhoto);

        long id = getIntent().getLongExtra(EXTRA_REPORT_ID, -1);
        if (id < 0) {
            // Opened without an id: nothing to load, say so instead of an empty screen.
            showMessage(getString(R.string.report_detail_not_found), false);
            return;
        }
        viewModel.start(id);
    }

    private void render(@Nullable UiState<ReportDto> state) {
        if (state == null) return;
        boolean loading = state.getStatus() == UiState.Status.LOADING;
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            binding.content.setVisibility(View.GONE);
            binding.messageView.setVisibility(View.GONE);
            return;
        }
        ReportDto report = state.getData();
        if (state.getStatus() == UiState.Status.SUCCESS && report != null) {
            binding.messageView.setVisibility(View.GONE);
            showReport(report);
            return;
        }
        AppError error = state.getError();
        if (error != null && error.getHttpStatus() == 404) {
            // Retrying cannot help: the report does not exist.
            showMessage(getString(R.string.report_detail_not_found), false);
        } else {
            showMessage(error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN, true);
        }
    }

    private void showMessage(String message, boolean canRetry) {
        binding.content.setVisibility(View.GONE);
        binding.progress.setVisibility(View.GONE);
        binding.messageView.setVisibility(View.VISIBLE);
        binding.message.setText(message);
        binding.retry.setVisibility(canRetry ? View.VISIBLE : View.GONE);
    }

    private void showReport(ReportDto r) {
        binding.content.setVisibility(View.VISIBLE);
        binding.category.setStatus(ReportCategoryLabels.label(r.getCategory(),
                getResources().getStringArray(R.array.report_category_labels)),
                androidx.core.content.ContextCompat.getColor(this, R.color.ds_tide));
        String date = PakistanTime.format(r.getCreatedAt(), PakistanTime.DATE_TIME, Locale.getDefault());
        binding.date.setText(date == null ? "" : date);
        binding.reporter.setText(getString(R.string.report_detail_reporter, r.getReporterName()));
        binding.coordinates.setText(getString(R.string.report_detail_coordinates,
                String.format(Locale.US, "%.5f", r.getLatitude()),
                String.format(Locale.US, "%.5f", r.getLongitude())));
        binding.description.setText(r.getDescription());
        binding.photoSection.setVisibility(r.hasPhoto() ? View.VISIBLE : View.GONE);
    }

    private void renderPhoto(@Nullable UiState<Bitmap> state) {
        boolean loading = state != null && state.getStatus() == UiState.Status.LOADING;
        Bitmap bitmap = state == null ? null : state.getData();
        boolean failed = state != null && state.getStatus() == UiState.Status.ERROR;

        binding.photoProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.photo.setVisibility(bitmap != null ? View.VISIBLE : View.GONE);
        binding.photo.setImageBitmap(bitmap);
        binding.photoUnavailable.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.photo.setOnClickListener(bitmap == null ? null : v -> com.ecopulse.app.ui.common.PhotoViewer.show(
                this, bitmap, getString(R.string.report_detail_photo)));
    }

    /** Edge-to-edge, as on Home. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.scroll.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }
}
