package com.ecopulse.app.ui.rainwater;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityRainwaterBinding;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ApiError;
import com.ecopulse.app.network.dto.DailyRainfallDto;
import com.ecopulse.app.network.dto.RainwaterResponse;
import com.ecopulse.app.ui.common.BarChartView;
import com.ecopulse.app.ui.common.UiState;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Rainwater calculator (R1): roof and location form, then harvested litres, tank size and a 7-day chart. */
public class RainwaterActivity extends AppCompatActivity {

    private static final String WEATHER_UNAVAILABLE = "WEATHER_UNAVAILABLE";
    private static final ZoneId PAKISTAN = ZoneId.of("Asia/Karachi");

    private ActivityRainwaterBinding binding;
    private RainwaterViewModel viewModel;
    private FusedLocationProviderClient locationClient;
    private String[] roofTypeLabels;

    private final ActivityResultLauncher<String[]> locationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::onLocationPermissionResult);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        // Same dark green toolbar as Home, so status bar icons must be light.
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityRainwaterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        viewModel = new ViewModelProvider(this).get(RainwaterViewModel.class);
        locationClient = LocationServices.getFusedLocationProviderClient(this);

        setUpForm();
        binding.calculate.setOnClickListener(v -> calculate());
        binding.retry.setOnClickListener(v -> calculate());
        binding.useLocation.setOnClickListener(v -> requestLocation());

        // Registered in this order so server field errors (in the result) are applied after client ones.
        viewModel.getInputErrors().observe(this, this::showInputErrors);
        viewModel.getResult().observe(this, this::render);
    }

    // ---------- form ----------

    /** Fills the inputs from the ViewModel (also after rotation), then keeps the ViewModel in sync. */
    private void setUpForm() {
        binding.roofArea.setText(viewModel.getRoofArea());
        binding.latitude.setText(viewModel.getLatitude());
        binding.longitude.setText(viewModel.getLongitude());
        binding.manualRainfall.setText(viewModel.getManualRainfall());
        binding.householdSize.setText(viewModel.getHouseholdSize());
        binding.storageDays.setText(viewModel.getStorageDays());

        binding.roofArea.addTextChangedListener(new AfterTextChanged(viewModel::setRoofArea));
        binding.latitude.addTextChangedListener(new AfterTextChanged(viewModel::setLatitude));
        binding.longitude.addTextChangedListener(new AfterTextChanged(viewModel::setLongitude));
        binding.manualRainfall.addTextChangedListener(new AfterTextChanged(viewModel::setManualRainfall));
        binding.householdSize.addTextChangedListener(new AfterTextChanged(viewModel::setHouseholdSize));
        binding.storageDays.addTextChangedListener(new AfterTextChanged(viewModel::setStorageDays));

        roofTypeLabels = getResources().getStringArray(R.array.rainwater_roof_type_labels);
        binding.roofType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, roofTypeLabels));
        // Restored from the ViewModel instead: a system-restored text would filter the list to one item.
        binding.roofType.setSaveEnabled(false);
        int selected = RainwaterInputValidator.ROOF_TYPES.indexOf(viewModel.getRoofType());
        if (selected >= 0) binding.roofType.setText(roofTypeLabels[selected], false);
        binding.roofType.setOnItemClickListener((parent, view, position, id) ->
                viewModel.setRoofType(RainwaterInputValidator.ROOF_TYPES.get(position)));

        binding.manualSwitch.setChecked(viewModel.isManual());
        updateManualVisibility(viewModel.isManual());
        binding.manualSwitch.setOnCheckedChangeListener((button, checked) -> {
            viewModel.setManual(checked);
            updateManualVisibility(checked);
        });
    }

    private void updateManualVisibility(boolean manual) {
        binding.manualRainfallLayout.setVisibility(manual ? View.VISIBLE : View.GONE);
        binding.forecastNote.setVisibility(manual ? View.GONE : View.VISIBLE);
    }

    private void calculate() {
        hideKeyboard();
        viewModel.calculate();
    }

    private void showInputErrors(Map<String, RainwaterInputValidator.Problem> errors) {
        binding.roofAreaLayout.setError(problemText(errors.get(RainwaterInputValidator.FIELD_ROOF_AREA),
                R.string.rainwater_error_roof_area_range));
        binding.roofTypeLayout.setError(problemText(errors.get(RainwaterInputValidator.FIELD_ROOF_TYPE),
                R.string.rainwater_error_roof_type));
        binding.latitudeLayout.setError(problemText(errors.get(RainwaterInputValidator.FIELD_LATITUDE),
                R.string.rainwater_error_latitude_range));
        binding.longitudeLayout.setError(problemText(errors.get(RainwaterInputValidator.FIELD_LONGITUDE),
                R.string.rainwater_error_longitude_range));
        binding.manualRainfallLayout.setError(problemText(errors.get(RainwaterInputValidator.FIELD_MANUAL_RAINFALL),
                R.string.rainwater_error_rainfall_range));
        binding.householdSizeLayout.setError(problemText(errors.get(RainwaterInputValidator.FIELD_HOUSEHOLD_SIZE),
                R.string.rainwater_error_household_range));
        binding.storageDaysLayout.setError(problemText(errors.get(RainwaterInputValidator.FIELD_STORAGE_DAYS),
                R.string.rainwater_error_storage_range));
    }

    @Nullable
    private String problemText(@Nullable RainwaterInputValidator.Problem problem, @StringRes int rangeMessage) {
        if (problem == null) return null;
        switch (problem) {
            case REQUIRED: return getString(R.string.rainwater_error_required);
            case NOT_A_NUMBER: return getString(R.string.rainwater_error_not_a_number);
            case NOT_A_WHOLE_NUMBER: return getString(R.string.rainwater_error_whole_number);
            default: return getString(rangeMessage);
        }
    }

    /** The input showing errors for a contract field name, or null for a field not on this screen. */
    @Nullable
    private TextInputLayout layoutFor(String field) {
        switch (field) {
            case RainwaterInputValidator.FIELD_ROOF_AREA: return binding.roofAreaLayout;
            case RainwaterInputValidator.FIELD_ROOF_TYPE: return binding.roofTypeLayout;
            case RainwaterInputValidator.FIELD_LATITUDE: return binding.latitudeLayout;
            case RainwaterInputValidator.FIELD_LONGITUDE: return binding.longitudeLayout;
            case RainwaterInputValidator.FIELD_MANUAL_RAINFALL: return binding.manualRainfallLayout;
            case RainwaterInputValidator.FIELD_HOUSEHOLD_SIZE: return binding.householdSizeLayout;
            case RainwaterInputValidator.FIELD_STORAGE_DAYS: return binding.storageDaysLayout;
            default: return null;
        }
    }

    // ---------- states ----------

    private void render(@Nullable UiState<RainwaterResponse> state) {
        if (state == null) {
            // Nothing calculated yet: the form and a short hint, never an empty screen.
            binding.idleHint.setVisibility(View.VISIBLE);
            binding.progress.setVisibility(View.GONE);
            binding.errorCard.setVisibility(View.GONE);
            binding.resultCard.setVisibility(View.GONE);
            binding.calculate.setEnabled(true);
            return;
        }
        boolean loading = state.getStatus() == UiState.Status.LOADING;
        binding.idleHint.setVisibility(View.GONE);
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.calculate.setEnabled(!loading);

        RainwaterResponse data = state.getData();
        if (state.getStatus() == UiState.Status.SUCCESS && data != null) {
            binding.errorCard.setVisibility(View.GONE);
            showResult(data);
        } else if (state.getStatus() == UiState.Status.SUCCESS || state.getStatus() == UiState.Status.ERROR) {
            // A 200 without a body is treated as an unexpected error.
            binding.resultCard.setVisibility(View.GONE);
            showError(state.getError());
        } else {
            binding.errorCard.setVisibility(View.GONE);
            binding.resultCard.setVisibility(View.GONE);
        }
    }

    private void showError(@Nullable AppError error) {
        binding.errorCard.setVisibility(View.VISIBLE);
        binding.errorMessage.setText(error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN);
        boolean weatherDown = error != null && WEATHER_UNAVAILABLE.equals(error.getCode());
        binding.weatherHint.setVisibility(weatherDown ? View.VISIBLE : View.GONE);

        if (error == null) return;
        for (ApiError.FieldError fe : error.getFieldErrors()) {
            TextInputLayout layout = fe.getField() == null ? null : layoutFor(fe.getField());
            if (layout != null) layout.setError(fe.getMessage());
        }
    }

    private void showResult(@NonNull RainwaterResponse r) {
        binding.resultCard.setVisibility(View.VISIBLE);
        binding.harvested.setText(getString(R.string.rainwater_litres, wholeNumber(r.getHarvestedLitres())));
        binding.suggestedTank.setText(getString(R.string.rainwater_suggested_tank,
                wholeNumber(r.getSuggestedTankLitres())));
        showSizing(r);
        binding.totalRainfall.setText(getString(R.string.rainwater_total_rainfall, oneDecimal(r.getRainfallMm())));
        binding.runoffFactor.setText(getString(R.string.rainwater_runoff_factor,
                String.format(Locale.getDefault(), "%.2f", r.getRunoffFactor())));
        binding.sourceChip.setText(sourceLabel(r.getRainfallSource()));
        binding.formula.setText(r.getFormula());

        String fetched = isForecast(r.getRainfallSource()) ? pakistanTime(r.getForecastFetchedAt()) : null;
        binding.fetchedAt.setVisibility(fetched == null ? View.GONE : View.VISIBLE);
        if (fetched != null) binding.fetchedAt.setText(getString(R.string.rainwater_fetched_at, fetched));

        List<DailyRainfallDto> days = r.getDailyRainfall();
        int chartVisibility = days.isEmpty() ? View.GONE : View.VISIBLE;
        binding.chartTitle.setVisibility(chartVisibility);
        binding.chart.setVisibility(chartVisibility);
        if (!days.isEmpty()) {
            List<BarChartView.Bar> bars = new ArrayList<>();
            for (DailyRainfallDto day : days) {
                bars.add(new BarChartView.Bar(shortDate(day.getDate()), (float) day.getMm(), oneDecimal(day.getMm())));
            }
            binding.chart.setBars(bars);
            binding.chart.setContentDescription(getString(R.string.rainwater_chart_description,
                    days.size(), oneDecimal(r.getRainfallMm())));
        }
    }

    /** The tank-for-your-home lines; hidden when the request had no household. */
    private void showSizing(@NonNull RainwaterResponse r) {
        binding.sizingBlock.setVisibility(r.hasHouseholdSizing() ? View.VISIBLE : View.GONE);
        if (!r.hasHouseholdSizing()) return;
        binding.sizingCovers.setText(getString(R.string.rainwater_covers_days, oneDecimal(r.getDaysCovered())));
        binding.sizingTank.setText(getString(R.string.rainwater_recommended_tank,
                wholeNumber(r.getRecommendedTankLitres())));
        binding.sizingExact.setText(getString(R.string.rainwater_calculated_need, wholeNumber(r.getExactTankLitres())));
        Integer litres = r.getLitresPerPersonPerDay();
        binding.sizingAssumption.setVisibility(litres == null ? View.GONE : View.VISIBLE);
        if (litres != null) binding.sizingAssumption.setText(getString(R.string.rainwater_assumption, litres));
        String note = r.getSizingNote();
        binding.sizingNote.setVisibility(note == null || note.isEmpty() ? View.GONE : View.VISIBLE);
        binding.sizingNote.setText(note);
    }

    private String sourceLabel(@Nullable String source) {
        if (RainwaterResponse.SOURCE_FORECAST.equals(source)) return getString(R.string.rainwater_source_forecast);
        if (RainwaterResponse.SOURCE_CACHED.equals(source)) return getString(R.string.rainwater_source_cached);
        if (RainwaterResponse.SOURCE_MANUAL.equals(source)) return getString(R.string.rainwater_source_manual);
        return source == null ? "" : source;
    }

    private static boolean isForecast(@Nullable String source) {
        return RainwaterResponse.SOURCE_FORECAST.equals(source) || RainwaterResponse.SOURCE_CACHED.equals(source);
    }

    // ---------- formatting ----------

    /** "2,465" (grouping for the user's locale, half-up). */
    private static String wholeNumber(double value) {
        NumberFormat format = NumberFormat.getIntegerInstance(Locale.getDefault());
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }

    private static String oneDecimal(double value) {
        return String.format(Locale.getDefault(), "%.1f", value);
    }

    /** UTC ISO-8601 to e.g. "7 Dec 2026, 3:48 PM" in Pakistan time; null if missing or unreadable. */
    @Nullable
    private static String pakistanTime(@Nullable String isoUtc) {
        if (isoUtc == null) return null;
        try {
            return Instant.parse(isoUtc).atZone(PAKISTAN)
                    .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.getDefault()));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** "2026-12-10" to "10 Dec"; the raw text if it cannot be read. */
    private static String shortDate(@Nullable String isoDate) {
        if (isoDate == null) return "";
        try {
            return LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()));
        } catch (DateTimeParseException e) {
            return isoDate;
        }
    }

    // ---------- location ----------

    private void requestLocation() {
        if (hasLocationPermission()) {
            fetchLastLocation();
        } else {
            locationPermission.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    private void onLocationPermissionResult(Map<String, Boolean> grants) {
        // Coarse alone is enough for a rainfall forecast.
        if (Boolean.TRUE.equals(grants.get(Manifest.permission.ACCESS_FINE_LOCATION))
                || Boolean.TRUE.equals(grants.get(Manifest.permission.ACCESS_COARSE_LOCATION))) {
            fetchLastLocation();
        } else {
            showMessage(R.string.rainwater_location_denied);
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    // Checked by hasLocationPermission() just above; SecurityException is still caught in case it is revoked.
    @SuppressLint("MissingPermission")
    private void fetchLastLocation() {
        if (!hasLocationPermission()) {
            showMessage(R.string.rainwater_location_denied);
            return;
        }
        try {
            // Activity-scoped listeners are removed when the activity stops, so nothing leaks on rotation.
            locationClient.getLastLocation()
                    .addOnSuccessListener(this, this::onLocation)
                    .addOnFailureListener(this, e -> showMessage(R.string.rainwater_location_unavailable));
        } catch (SecurityException e) {
            showMessage(R.string.rainwater_location_denied);
        }
    }

    private void onLocation(@Nullable Location location) {
        if (location == null) {
            showMessage(R.string.rainwater_location_unavailable);
            return;
        }
        // Locale.US: always a decimal point, which the validator and backend expect.
        binding.latitude.setText(String.format(Locale.US, "%.4f", location.getLatitude()));
        binding.longitude.setText(String.format(Locale.US, "%.4f", location.getLongitude()));
        binding.latitudeLayout.setError(null);
        binding.longitudeLayout.setError(null);
        showMessage(R.string.rainwater_location_filled);
    }

    // ---------- helpers ----------

    private void showMessage(@StringRes int message) {
        Snackbar.make(binding.main, message, Snackbar.LENGTH_LONG).show();
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
        focused.clearFocus();
    }

    /** Edge-to-edge, as on Home: app bar under the status bar, content clear of the nav bar and keyboard. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.scroll.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }

    /** TextWatcher that only reports the final text. */
    private static final class AfterTextChanged implements TextWatcher {
        private final Consumer<String> onChange;

        AfterTextChanged(Consumer<String> onChange) { this.onChange = onChange; }

        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
        @Override public void afterTextChanged(Editable s) { onChange.accept(s.toString()); }
    }
}
