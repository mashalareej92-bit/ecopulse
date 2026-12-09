package com.ecopulse.app.ui.home;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityMainBinding;
import com.ecopulse.app.databinding.ItemHomeCardBinding;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.UnreadCountDto;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.notify.AlertWork;
import com.ecopulse.app.notify.NotificationPrefs;
import com.ecopulse.app.notify.NotificationRules;
import com.ecopulse.app.ui.air.AirActivity;
import com.ecopulse.app.ui.alerts.AlertBadge;
import com.ecopulse.app.ui.alerts.AlertsActivity;
import com.ecopulse.app.ui.common.UiState;
import com.ecopulse.app.ui.plantation.PlantationActivity;
import com.ecopulse.app.ui.rainwater.RainwaterActivity;
import com.ecopulse.app.ui.reports.ReportsActivity;
import com.ecopulse.app.ui.settings.SettingsActivity;
import com.ecopulse.app.ui.water.WaterActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/** Home screen: greeting from GET /users/me and the feature cards; the Alerts card shows the unread count. */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private HomeViewModel viewModel;
    private Snackbar errorSnackbar;
    private NotificationPrefs notificationPrefs;
    private boolean askingNotifications;

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                askingNotifications = false;
                if (!granted) {
                    Snackbar.make(binding.main, R.string.notif_permission_denied, Snackbar.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        // The toolbar is dark green, so status bar icons must be light.
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        applyInsets();

        setUpCard(binding.cardAir, R.drawable.ic_feature_air,
                R.string.feature_air_title, R.string.feature_air_subtitle);
        binding.cardAir.getRoot().setOnClickListener(v ->
                startActivity(new Intent(this, AirActivity.class)));
        setUpCard(binding.cardWater, R.drawable.ic_feature_water,
                R.string.feature_water_title, R.string.feature_water_subtitle);
        binding.cardWater.getRoot().setOnClickListener(v ->
                startActivity(new Intent(this, WaterActivity.class)));
        setUpCard(binding.cardPlantation, R.drawable.ic_feature_plantation,
                R.string.feature_plantation_title, R.string.feature_plantation_subtitle);
        binding.cardPlantation.getRoot().setOnClickListener(v ->
                startActivity(new Intent(this, PlantationActivity.class)));
        setUpCard(binding.cardRainwater, R.drawable.ic_feature_rainwater,
                R.string.feature_rainwater_title, R.string.feature_rainwater_subtitle);
        binding.cardRainwater.getRoot().setOnClickListener(v ->
                startActivity(new Intent(this, RainwaterActivity.class)));
        setUpCard(binding.cardReports, R.drawable.ic_feature_reports,
                R.string.feature_reports_title, R.string.feature_reports_subtitle);
        binding.cardReports.getRoot().setOnClickListener(v ->
                startActivity(new Intent(this, ReportsActivity.class)));
        setUpCard(binding.cardAlerts, R.drawable.ic_feature_alerts,
                R.string.feature_alerts_title, R.string.feature_alerts_subtitle);
        binding.cardAlerts.getRoot().setOnClickListener(v ->
                startActivity(new Intent(this, AlertsActivity.class)));

        binding.stationHint.setOnClickListener(v -> openSettings());
        notificationPrefs = new NotificationPrefs(this);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        viewModel.getUser().observe(this, this::render);
        viewModel.getUnreadAlerts().observe(this, this::renderBadge);
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Refreshed every time Home comes back: alerts arrive while it is not visible, and Settings may
        // have changed the profile.
        viewModel.onHomeShown();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // So a new alert shows up without waiting for the 15-minute job; at most once a minute.
        AlertWork.checkNowIfDue(this);
    }

    /**
     * Android 13+: once the user has a home station (alerts only exist for one), one line of why, then the
     * system question. Asked once; a refusal is not repeated, Settings explains how to change it.
     */
    private void maybeAskForNotifications(UserDto user) {
        boolean granted = Build.VERSION.SDK_INT < NotificationRules.RUNTIME_PERMISSION_SDK
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        if (askingNotifications || user == null || !NotificationRules.shouldAskPermission(Build.VERSION.SDK_INT,
                granted, notificationPrefs.wasPermissionAsked(), notificationPrefs.isEnabled(),
                user.getHomeStation() != null)) {
            return;
        }
        askingNotifications = true;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.notif_permission_title)
                .setMessage(R.string.notif_permission_message)
                .setCancelable(false)
                .setPositiveButton(R.string.notif_permission_allow, (dialog, which) -> {
                    notificationPrefs.setPermissionAsked();
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                })
                .setNegativeButton(R.string.notif_permission_later, (dialog, which) -> {
                    notificationPrefs.setPermissionAsked();
                    askingNotifications = false;
                })
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_home, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            openSettings();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void renderBadge(UiState<UnreadCountDto> state) {
        // Keep what is shown while reloading, so the badge does not blink.
        if (state != null && state.getStatus() == UiState.Status.LOADING) return;
        String text = AlertBadge.text(state);
        binding.cardAlerts.badge.setVisibility(text == null ? View.GONE : View.VISIBLE);
        if (text != null) {
            binding.cardAlerts.badge.setText(text);
            binding.cardAlerts.badge.setContentDescription(getString(R.string.alerts_badge_description, text));
        }
    }

    private void render(UiState<UserDto> state) {
        if (state == null) return;
        binding.progress.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);

        switch (state.getStatus()) {
            case LOADING:
                dismissError();
                break;
            case SUCCESS:
                dismissError();
                showGreeting(state.getData());
                showStationHint(state);
                maybeAskForNotifications(state.getData());
                break;
            case ERROR:
                showError(state.getError());
                break;
        }
    }

    private void showStationHint(UiState<UserDto> state) {
        Boolean show = HomeStationHint.visibility(state);
        if (show != null) binding.stationHint.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void showGreeting(UserDto user) {
        String name = user == null ? null : user.getDisplayName();
        if (name == null || name.trim().isEmpty()) {
            binding.greeting.setText(R.string.home_greeting_default);
        } else {
            binding.greeting.setText(getString(R.string.home_greeting_named, name));
        }
    }

    private void showError(AppError error) {
        String message = error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN;
        dismissError();
        errorSnackbar = Snackbar.make(binding.main, message, Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.action_retry, v -> viewModel.loadUser());
        errorSnackbar.show();
    }

    private void dismissError() {
        if (errorSnackbar != null) {
            errorSnackbar.dismiss();
            errorSnackbar = null;
        }
    }

    private void setUpCard(ItemHomeCardBinding card, @DrawableRes int icon,
                           @StringRes int title, @StringRes int subtitle) {
        card.icon.setImageResource(icon);
        card.title.setText(title);
        card.subtitle.setText(subtitle);
        // Placeholder until each feature screen exists.
        card.getRoot().setOnClickListener(v ->
                Toast.makeText(this, R.string.coming_soon, Toast.LENGTH_SHORT).show());
    }

    /** Edge-to-edge: green app bar extends under the status bar; content clears the nav bar. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.scroll.setPadding(bars.left, 0, bars.right, bars.bottom);
            // Not consumed: the Snackbar still needs the nav-bar inset to sit above it.
            return insets;
        });
    }
}
