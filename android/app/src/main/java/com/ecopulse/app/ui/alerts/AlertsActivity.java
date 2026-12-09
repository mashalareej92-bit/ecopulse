package com.ecopulse.app.ui.alerts;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityAlertsBinding;
import com.google.android.material.snackbar.Snackbar;

/** Alerts (L1), newest first. Reading them does not mark them as read (not part of v1). */
public class AlertsActivity extends AppCompatActivity {

    private ActivityAlertsBinding binding;
    private AlertsViewModel viewModel;
    private AlertsAdapter adapter;
    private Snackbar errorSnackbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityAlertsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        adapter = new AlertsAdapter(getResources().getStringArray(R.array.alert_severity_labels),
                getResources().getStringArray(RelativeTime.LABELS_ARRAY));
        binding.list.setLayoutManager(new LinearLayoutManager(this));
        binding.list.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(AlertsViewModel.class);
        binding.retry.setOnClickListener(v -> viewModel.load());
        viewModel.getAlerts().observe(this, state ->
                render(AlertsScreenState.of(state, viewModel.getLastPage())));
    }

    @Override
    protected void onStart() {
        super.onStart();
        // New alerts arrive while the app is in the background; the old list stays visible while reloading.
        viewModel.load();
    }

    private void render(@NonNull AlertsScreenState state) {
        binding.progress.setVisibility(state.view == AlertsScreenState.View.LOADING ? View.VISIBLE : View.GONE);
        binding.refreshing.setVisibility(state.refreshing ? View.VISIBLE : View.GONE);
        binding.content.setVisibility(state.view == AlertsScreenState.View.LIST ? View.VISIBLE : View.GONE);
        binding.emptyView.setVisibility(state.view == AlertsScreenState.View.EMPTY ? View.VISIBLE : View.GONE);
        binding.errorView.setVisibility(state.view == AlertsScreenState.View.ERROR ? View.VISIBLE : View.GONE);
        if (state.errorText != null) binding.errorMessage.setText(state.errorText);

        if (state.page != null) {
            adapter.submitList(state.page.getItems(), adapter::refreshTimes);
            binding.disclaimer.setVisibility(state.hasWaterAlert() ? View.VISIBLE : View.GONE);
            // Water is always simulated; each air alert's message says whether it was live or simulated.
            binding.simulatedLabel.setVisibility(state.hasWaterAlert() ? View.VISIBLE : View.GONE);
            binding.truncatedNote.setVisibility(state.isTruncated() ? View.VISIBLE : View.GONE);
            if (state.isTruncated()) {
                binding.truncatedNote.setText(getString(R.string.alerts_truncated,
                        state.page.getItems().size(), state.page.getTotalItems()));
            }
        }

        if (errorSnackbar != null) {
            errorSnackbar.dismiss();
            errorSnackbar = null;
        }
        if (state.refreshErrorText != null) {
            errorSnackbar = Snackbar.make(binding.main, state.refreshErrorText, Snackbar.LENGTH_INDEFINITE)
                    .setAction(R.string.action_retry, v -> viewModel.load());
            errorSnackbar.show();
        }
    }

    /** Edge-to-edge, as on Home. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.body.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }
}
