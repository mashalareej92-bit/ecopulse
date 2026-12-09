package com.ecopulse.app.ui.settings;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivitySettingsBinding;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.core.DeviceIdStore;
import com.ecopulse.app.notify.AlertWork;
import com.ecopulse.app.notify.NotificationPrefs;
import com.ecopulse.app.notify.NotificationRules;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.ChoiceTile;
import com.ecopulse.app.ui.common.StationPicker;
import com.ecopulse.app.ui.common.TileGroup;
import com.ecopulse.app.ui.common.UiState;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Settings (U1 / U2): display name, home station, alert thresholds and water alerts on or off. */
public class SettingsActivity extends AppCompatActivity {

    private ActivitySettingsBinding binding;
    private SettingsViewModel viewModel;
    private StationPicker picker;
    /** The inputs of this activity instance have been filled from the ViewModel. */
    private boolean bound;
    private NotificationPrefs notificationPrefs;
    private TileGroup presetTiles;
    private AlertPreset[] presets;
    private List<StationDto> stationList = java.util.Collections.emptyList();

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> showNotificationsHint());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        setUpNotifications();

        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);
        picker = new StationPicker(binding.station, id -> {
            SettingsForm form = viewModel.getForm();
            if (form != null) form.stationId = id;
            binding.stationLayout.setError(null);
            showArea(id);
        });
        setUpDeviceId();
        setUpPresets();
        binding.retry.setOnClickListener(v -> viewModel.load());
        binding.save.setOnClickListener(v -> save());

        viewModel.getUser().observe(this, s -> render());
        viewModel.getStations().observe(this, s -> render());
        // Client errors first, so server messages from the last save are applied on top of them.
        viewModel.getInputErrors().observe(this, this::showErrors);
        viewModel.getSave().observe(this, this::renderSave);
    }

    // ---------- notifications (local only; not part of the form or U2) ----------

    private void setUpNotifications() {
        notificationPrefs = new NotificationPrefs(this);
        binding.notificationsSwitch.setChecked(notificationPrefs.isEnabled());
        binding.notificationsSwitch.setOnCheckedChangeListener((button, checked) -> {
            notificationPrefs.setEnabled(checked);
            AlertWork.apply(this);
            // Asking again is fine here: the user has just chosen to turn notifications on.
            if (checked && Build.VERSION.SDK_INT >= NotificationRules.RUNTIME_PERMISSION_SDK
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
            showNotificationsHint();
        });
        binding.notificationsOpenSystem.setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
    }

    /** The hint and button show only while the switch is on and the phone blocks notifications. */
    private void showNotificationsHint() {
        boolean allowed = NotificationManagerCompat.from(this).areNotificationsEnabled();
        binding.notificationsBlocked.setVisibility(
                NotificationRules.shouldShowBlockedHint(notificationPrefs.isEnabled(), allowed)
                        ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Coming back from the system settings: the answer may have changed.
        showNotificationsHint();
    }

    private void render() {
        UiState<UserDto> user = viewModel.getUser().getValue();
        UiState<List<StationDto>> stations = viewModel.getStations().getValue();
        SettingsScreenState state = SettingsScreenState.of(user, stations, viewModel.getForm() != null
                && stations != null && stations.getData() != null);

        if (state.view == SettingsScreenState.View.FORM && stations != null && stations.getData() != null) {
            if (viewModel.getForm() == null && user != null && user.getData() != null) {
                viewModel.fillForm(user.getData());
            }
            bindForm(stations.getData());
        }

        binding.progress.setVisibility(state.view == SettingsScreenState.View.LOADING ? View.VISIBLE : View.GONE);
        binding.scroll.setVisibility(state.view == SettingsScreenState.View.FORM ? View.VISIBLE : View.GONE);
        boolean message = state.view == SettingsScreenState.View.ERROR
                || state.view == SettingsScreenState.View.NO_STATIONS;
        binding.messageView.setVisibility(message ? View.VISIBLE : View.GONE);
        if (message) {
            binding.message.setText(state.view == SettingsScreenState.View.NO_STATIONS
                    ? getString(R.string.stations_empty) : state.errorText);
        }
    }

    /** Copies the ViewModel's form into the inputs once, then keeps the form in step with them. */
    private void bindForm(@NonNull List<StationDto> stations) {
        SettingsForm form = viewModel.getForm();
        if (bound || form == null) return;
        bound = true;
        picker.show(stations, form.stationId);
        binding.displayName.setText(form.displayName);
        stationList = stations;
        binding.pm25.setText(form.pm25);
        binding.pm10.setText(form.pm10);
        showProfile(form.displayName);
        showArea(form.stationId);
        selectPreset(AlertPreset.of(form.pm25, form.pm10));
        binding.waterAlerts.setChecked(form.waterAlerts);

        binding.displayName.addTextChangedListener(watch(binding.displayNameLayout, v -> {
            form.displayName = v;
            showProfile(v);
        }));
        binding.pm25.addTextChangedListener(watch(binding.pm25Layout, v -> form.pm25 = v));
        binding.pm10.addTextChangedListener(watch(binding.pm10Layout, v -> form.pm10 = v));
        binding.waterAlerts.setOnCheckedChangeListener((button, checked) -> form.waterAlerts = checked);
    }

    private void save() {
        View focused = getCurrentFocus();
        if (focused != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
        }
        viewModel.save();
    }

    private void renderSave(@Nullable UiState<UserDto> state) {
        boolean saving = state != null && state.getStatus() == UiState.Status.LOADING;
        binding.save.setEnabled(!saving);
        binding.saveProgress.setVisibility(saving ? View.VISIBLE : View.GONE);
        if (state == null || saving) return;

        if (state.getStatus() == UiState.Status.SUCCESS && state.getData() != null) {
            viewModel.onSaveShown(Collections.emptyMap());
            Snackbar.make(binding.main, R.string.settings_saved, Snackbar.LENGTH_LONG).show();
            return;
        }
        SettingsSaveError error = SettingsSaveError.of(state.getError());
        viewModel.onSaveShown(error.fieldMessages);
        showErrors(viewModel.getInputErrors().getValue());
        if (error.snackbarText != null) {
            Snackbar.make(binding.main, error.snackbarText, Snackbar.LENGTH_LONG)
                    .setAction(R.string.action_retry, v -> save())
                    .show();
        }
    }

    /** Server messages from the last save win over the client's own checks. */
    private void showErrors(@Nullable Map<String, SettingsInputValidator.Problem> problems) {
        showError(binding.displayNameLayout, SettingsInputValidator.FIELD_DISPLAY_NAME, problems,
                R.string.settings_error_name_length);
        showError(binding.stationLayout, SettingsInputValidator.FIELD_HOME_STATION, problems,
                R.string.settings_error_station);
        showError(binding.pm25Layout, SettingsInputValidator.FIELD_PM25, problems, R.string.settings_error_range);
        showError(binding.pm10Layout, SettingsInputValidator.FIELD_PM10, problems, R.string.settings_error_range);
        // A level that cannot be saved is never hidden behind a preset.
        if (binding.pm25Layout.getError() != null || binding.pm10Layout.getError() != null) {
            selectPreset(AlertPreset.CUSTOM);
        }
    }

    // ---------- My Area ----------

    /** Avatar (initials, or a leaf without a name) and the name line. */
    private void showProfile(@Nullable String displayName) {
        String initials = ProfileText.initials(displayName);
        binding.avatarInitials.setText(initials);
        binding.avatarInitials.setVisibility(initials == null ? View.GONE : View.VISIBLE);
        binding.avatarLeaf.setVisibility(initials == null ? View.VISIBLE : View.GONE);
        String name = displayName == null ? "" : displayName.trim();
        binding.profileName.setText(name.isEmpty() ? getString(R.string.ui_profile_default_name) : name);
    }

    private void showArea(long stationId) {
        String name = null;
        for (StationDto station : stationList) {
            if (station.getId() == stationId) name = station.getName();
        }
        binding.areaLine.setText(name == null ? getString(R.string.ui_area_none)
                : getString(R.string.ui_area_line, name));
    }

    /** The short phone ID; a tap copies the whole one. */
    private void setUpDeviceId() {
        String full = new DeviceIdStore(this).getDeviceId();
        binding.deviceId.setText(ProfileText.shortDeviceId(full));
        binding.deviceIdCard.setContentDescription(getString(R.string.ui_phone_id_description,
                ProfileText.shortDeviceId(full)));
        binding.deviceIdCard.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) return;
            clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.ui_phone_id_title), full));
            Snackbar.make(binding.main, R.string.ui_phone_id_copied, Snackbar.LENGTH_SHORT).show();
        });
    }

    /** Sensitive and Normal only fill the two levels; Custom shows the fields. */
    private void setUpPresets() {
        presets = new AlertPreset[]{AlertPreset.SENSITIVE, AlertPreset.NORMAL, AlertPreset.CUSTOM};
        presetTiles = new TileGroup(binding.presetTiles, 1, index -> {
            AlertPreset preset = presets[index];
            if (preset.pm25() != null) {
                binding.pm25.setText(preset.pm25());
                binding.pm10.setText(preset.pm10());
            }
            binding.customBlock.setVisibility(preset == AlertPreset.CUSTOM ? View.VISIBLE : View.GONE);
        });
        presetTiles.add(new ChoiceTile(this, R.drawable.ic_ds_alerts, getString(R.string.ui_preset_sensitive),
                getString(R.string.ui_preset_sensitive_hint)));
        presetTiles.add(new ChoiceTile(this, R.drawable.ic_ds_alerts, getString(R.string.ui_preset_normal),
                getString(R.string.ui_preset_normal_hint)));
        presetTiles.add(new ChoiceTile(this, R.drawable.ic_ds_edit, getString(R.string.ui_preset_custom),
                getString(R.string.ui_preset_custom_hint)));
    }

    private void selectPreset(@NonNull AlertPreset preset) {
        presetTiles.select(java.util.Arrays.asList(presets).indexOf(preset));
        binding.customBlock.setVisibility(preset == AlertPreset.CUSTOM ? View.VISIBLE : View.GONE);
    }

    private void showError(@NonNull TextInputLayout layout, @NonNull String field,
                           @Nullable Map<String, SettingsInputValidator.Problem> problems,
                           @StringRes int fieldMessage) {
        String server = viewModel.getServerErrors().get(field);
        SettingsInputValidator.Problem problem = problems == null ? null : problems.get(field);
        String text = server;
        if (text == null && problem != null) {
            switch (problem) {
                case REQUIRED:
                    text = getString(SettingsInputValidator.FIELD_HOME_STATION.equals(field)
                            ? R.string.settings_error_station : R.string.settings_error_required);
                    break;
                case NOT_A_NUMBER: text = getString(R.string.settings_error_not_a_number); break;
                case TOO_MANY_DECIMALS: text = getString(R.string.settings_error_decimals); break;
                default: text = getString(fieldMessage);
            }
        }
        layout.setError(text);
    }

    /** Stores the text and clears that input's old error. */
    private static TextWatcher watch(TextInputLayout layout, Consumer<String> onChange) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                onChange.accept(s.toString());
                layout.setError(null);
            }
        };
    }

    /** Edge-to-edge, as on Home: content clear of the nav bar and keyboard. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.body.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }
}
