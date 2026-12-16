package com.ecopulse.app.ui.reports;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityReportsBinding;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.UiState;
import com.ecopulse.app.ui.map.MapActivity;
import com.google.android.material.snackbar.Snackbar;

import java.util.Collections;
import java.util.List;

/** Pollution reports of the last 30 days (M2), newest first, with a button to add one. */
public class ReportsActivity extends AppCompatActivity {

    private ActivityReportsBinding binding;
    private ReportsViewModel viewModel;
    private ReportsAdapter adapter;
    private Snackbar errorSnackbar;

    // onResume reloads the list after NewReportActivity closes; RESULT_OK also scrolls to the new report.
    private final ActivityResultLauncher<Intent> newReport = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) viewModel.requestScrollToTop();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityReportsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        binding.toolbar.inflateMenu(R.menu.menu_reports);
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() != R.id.action_map) return false;
            startActivity(new Intent(this, MapActivity.class));
            return true;
        });
        applyInsets();

        viewModel = new ViewModelProvider(this).get(ReportsViewModel.class);
        adapter = new ReportsAdapter(getResources().getStringArray(R.array.report_category_labels),
                id -> startActivity(ReportDetailActivity.intent(this, id)));
        binding.list.setLayoutManager(new LinearLayoutManager(this));
        binding.list.setAdapter(adapter);

        binding.newReport.setOnClickListener(v -> newReport.launch(new Intent(this, NewReportActivity.class)));
        binding.errorState.stateRetry.setOnClickListener(v -> viewModel.load());
        binding.emptyState.stateTitle.setText(R.string.reports_empty);
        binding.emptyState.stateHint.setText(R.string.ui_reports_empty_hint);

        viewModel.getReports().observe(this, this::render);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Fresh list every time the screen comes back (new reports from this or other devices).
        viewModel.load();
    }

    private void render(@Nullable UiState<List<ReportDto>> state) {
        if (state == null) return;
        boolean hasRows = adapter.getItemCount() > 0;

        switch (state.getStatus()) {
            case LOADING:
                // Keep the current rows during a refresh; a full-screen spinner only when there are none.
                binding.progress.setVisibility(hasRows ? View.GONE : View.VISIBLE);
                binding.refreshing.setVisibility(hasRows ? View.VISIBLE : View.GONE);
                binding.errorState.getRoot().setVisibility(View.GONE);
                binding.emptyState.getRoot().setVisibility(View.GONE);
                break;
            case SUCCESS:
                dismissError();
                hideProgress();
                List<ReportDto> rows = state.getData() == null ? Collections.emptyList() : state.getData();
                binding.errorState.getRoot().setVisibility(View.GONE);
                binding.emptyState.getRoot().setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                binding.list.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
                boolean toTop = viewModel.consumeScrollToTop();
                adapter.submitList(rows, () -> {
                    if (toTop) binding.list.scrollToPosition(0);
                });
                break;
            case ERROR:
                hideProgress();
                showError(state.getError(), hasRows);
                break;
        }
    }

    /** With rows on screen: keep them and offer Retry in a Snackbar. Without: a full error view. */
    private void showError(@Nullable AppError error, boolean hasRows) {
        String message = error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN;
        binding.emptyState.getRoot().setVisibility(View.GONE);
        if (hasRows) {
            dismissError();
            errorSnackbar = Snackbar.make(binding.main, message, Snackbar.LENGTH_INDEFINITE)
                    .setAnchorView(binding.newReport)
                    .setAction(R.string.action_retry, v -> viewModel.load());
            errorSnackbar.show();
        } else {
            binding.list.setVisibility(View.GONE);
            binding.errorState.getRoot().setVisibility(View.VISIBLE);
            binding.errorState.stateMessage.setText(message);
        }
    }

    private void hideProgress() {
        binding.progress.setVisibility(View.GONE);
        binding.refreshing.setVisibility(View.GONE);
    }

    private void dismissError() {
        if (errorSnackbar != null) {
            errorSnackbar.dismiss();
            errorSnackbar = null;
        }
    }

    /** Edge-to-edge, as on Home: app bar under the status bar; list and button clear the nav bar. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.list.setPadding(bars.left, binding.list.getPaddingTop(), bars.right,
                    bars.bottom + getResources().getDimensionPixelSize(R.dimen.reports_list_bottom_space));
            View fab = binding.newReport;
            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams) fab.getLayoutParams();
            int margin = getResources().getDimensionPixelSize(R.dimen.reports_fab_margin);
            lp.bottomMargin = margin + bars.bottom;
            lp.rightMargin = margin + bars.right;
            fab.setLayoutParams(lp);
            return insets;
        });
    }
}
