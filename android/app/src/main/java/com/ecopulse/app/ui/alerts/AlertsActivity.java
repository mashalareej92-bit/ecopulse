package com.ecopulse.app.ui.alerts;

import android.os.Bundle;
import android.view.MenuItem;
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

/** Alerts (L1), newest first. Tapping one marks it as read (L3); the app bar can mark all (L4). */
public class AlertsActivity extends AppCompatActivity {

    private ActivityAlertsBinding binding;
    private AlertsViewModel viewModel;
    private AlertsAdapter adapter;
    private Snackbar errorSnackbar;
    private MenuItem markAll;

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
                getResources().getStringArray(RelativeTime.LABELS_ARRAY), alert -> viewModel.markRead(alert));
        binding.list.setLayoutManager(new LinearLayoutManager(this));
        binding.list.setAdapter(adapter);

        binding.toolbar.inflateMenu(R.menu.menu_alerts);
        markAll = binding.toolbar.getMenu().findItem(R.id.action_mark_all_read);
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() != R.id.action_mark_all_read) return false;
            viewModel.markAllRead();
            return true;
        });

        viewModel = new ViewModelProvider(this).get(AlertsViewModel.class);
        binding.errorState.stateRetry.setOnClickListener(v -> viewModel.load());
        binding.emptyState.stateTitle.setText(R.string.alerts_empty);
        binding.emptyState.stateHint.setText(R.string.alerts_empty_history);
        viewModel.getAlerts().observe(this, state -> {
            render(AlertsScreenState.of(state, viewModel.getLastPage()));
            showMarkAll();
        });
        viewModel.getLocallyRead().observe(this, ids -> {
            adapter.setLocallyRead(ids);
            showMarkAll();
        });
        viewModel.getMessage().observe(this, text -> {
            if (text == null) return;
            Snackbar.make(binding.main, text, Snackbar.LENGTH_SHORT).show();
            viewModel.consumeMessage();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // New alerts arrive while the app is in the background; the old list stays visible while reloading.
        viewModel.load();
    }

    /** "Mark all as read" is in the app bar only while an unread alert is listed. */
    private void showMarkAll() {
        if (markAll != null) markAll.setVisible(viewModel.getUnreadCount() > 0);
    }

    private void render(@NonNull AlertsScreenState state) {
        binding.progress.setVisibility(state.view == AlertsScreenState.View.LOADING ? View.VISIBLE : View.GONE);
        binding.refreshing.setVisibility(state.refreshing ? View.VISIBLE : View.GONE);
        binding.content.setVisibility(state.view == AlertsScreenState.View.LIST ? View.VISIBLE : View.GONE);
        binding.emptyState.getRoot().setVisibility(state.view == AlertsScreenState.View.EMPTY ? View.VISIBLE : View.GONE);
        binding.errorState.getRoot().setVisibility(state.view == AlertsScreenState.View.ERROR ? View.VISIBLE : View.GONE);
        if (state.errorText != null) binding.errorState.stateMessage.setText(state.errorText);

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
