package com.ecopulse.app.ui.rainwater;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.location.LocationManagerCompat;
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
import com.ecopulse.app.ui.common.ChoiceTile;
import com.ecopulse.app.ui.common.Motion;
import com.ecopulse.app.ui.common.TileGroup;
import com.ecopulse.app.ui.common.UiState;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;
import java.io.InputStream;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Rainwater calculator (R1): roof and location form, then harvested litres, tank size and a 7-day chart. */
public class RainwaterActivity extends AppCompatActivity {

    private static final String WEATHER_UNAVAILABLE = "WEATHER_UNAVAILABLE";
    private static final long FRESH_FIX_TIMEOUT_MS = 10_000;
    private static final ZoneId PAKISTAN = ZoneId.of("Asia/Karachi");

    private ActivityRainwaterBinding binding;
    private RainwaterViewModel viewModel;
    private FusedLocationProviderClient locationClient;
    private String[] roofTypeLabels;
    private RainwaterLocationViewModel location;
    private PlaceAdapter placeAdapter;
    private List<Place> bundledPlaces = Collections.emptyList();
    private final Handler handler = new Handler(Looper.getMainLooper());
    @Nullable private CancellationTokenSource freshFix;
    private boolean locating;
    private TileGroup roofTiles;
    private TileGroup sourceTiles;
    private double animatedLitres = Double.NaN;

    private final ActivityResultLauncher<Intent> mapPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() != RESULT_OK || data == null
                        || !data.hasExtra(LocationPickerActivity.EXTRA_LATITUDE)) {
                    return;
                }
                double lat = data.getDoubleExtra(LocationPickerActivity.EXTRA_LATITUDE, Double.NaN);
                double lon = data.getDoubleExtra(LocationPickerActivity.EXTRA_LONGITUDE, Double.NaN);
                if (PlaceCatalog.validPoint(lat, lon)) location.choose(new Place(null, lat, lon, Place.Kind.PIN));
            });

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
        location = new ViewModelProvider(this).get(RainwaterLocationViewModel.class);

        setUpForm();
        setUpLocationChooser();
        binding.calculate.setOnClickListener(v -> calculate());
        binding.retry.setOnClickListener(v -> calculate());
        binding.useLocation.setOnClickListener(v -> requestLocation());
        binding.learnMore.setOnClickListener(v -> {
            boolean open = binding.formulaBlock.getVisibility() != View.VISIBLE;
            binding.formulaBlock.setVisibility(open ? View.VISIBLE : View.GONE);
            binding.learnMore.setText(open ? R.string.ui_show_less : R.string.ui_learn_more);
        });
        binding.pickOnMap.setOnClickListener(v -> {
            Place now = location.current();
            mapPicker.launch(LocationPickerActivity.intent(this, now.latitude, now.longitude));
        });

        // Registered in this order so server field errors (in the result) are applied after client ones.
        viewModel.getInputErrors().observe(this, this::showInputErrors);
        viewModel.getResult().observe(this, this::render);
    }

    // ---------- form ----------

    /** Fills the inputs from the ViewModel (also after rotation), then keeps the ViewModel in sync. */
    private void setUpForm() {
        binding.roofArea.setText(viewModel.getRoofArea());
        binding.manualRainfall.setText(viewModel.getManualRainfall());
        binding.householdSize.setText(viewModel.getHouseholdSize());
        binding.storageDays.setText(viewModel.getStorageDays());

        binding.roofArea.addTextChangedListener(new AfterTextChanged(viewModel::setRoofArea));
        binding.manualRainfall.addTextChangedListener(new AfterTextChanged(viewModel::setManualRainfall));
        binding.householdSize.addTextChangedListener(new AfterTextChanged(viewModel::setHouseholdSize));
        binding.storageDays.addTextChangedListener(new AfterTextChanged(viewModel::setStorageDays));

        roofTypeLabels = getResources().getStringArray(R.array.rainwater_roof_type_labels);
        int[] roofIcons = {R.drawable.ic_ds_roof_concrete, R.drawable.ic_ds_roof_metal, R.drawable.ic_ds_roof_tile,
                R.drawable.ic_ds_more};
        roofTiles = new TileGroup(binding.roofTiles, 2, index -> {
            viewModel.setRoofType(RainwaterInputValidator.ROOF_TYPES.get(index));
            showRoofError(null);
        });
        for (int i = 0; i < roofTypeLabels.length; i++) {
            roofTiles.add(new ChoiceTile(this, roofIcons[Math.min(i, roofIcons.length - 1)], roofTypeLabels[i], null));
        }
        roofTiles.select(RainwaterInputValidator.ROOF_TYPES.indexOf(viewModel.getRoofType()));

        // Rain from the forecast, or a number the person knows: two clearly separate choices.
        sourceTiles = new TileGroup(binding.sourceTiles, 2, index -> {
            boolean manual = index == 1;
            viewModel.setManual(manual);
            updateManualVisibility(manual);
        });
        sourceTiles.add(new ChoiceTile(this, R.drawable.ic_ds_cloud, getString(R.string.ui_source_forecast),
                getString(R.string.ui_source_forecast_hint)));
        sourceTiles.add(new ChoiceTile(this, R.drawable.ic_ds_edit, getString(R.string.ui_source_manual),
                getString(R.string.ui_source_manual_hint)));
        sourceTiles.select(viewModel.isManual() ? 1 : 0);
        updateManualVisibility(viewModel.isManual());
    }

    private void showRoofError(@Nullable String message) {
        binding.roofTypeError.setVisibility(message == null ? View.GONE : View.VISIBLE);
        binding.roofTypeError.setText(message);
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
        showRoofError(problemText(errors.get(RainwaterInputValidator.FIELD_ROOF_TYPE),
                R.string.rainwater_error_roof_type));
        String latitudeProblem = problemText(errors.get(RainwaterInputValidator.FIELD_LATITUDE),
                R.string.rainwater_error_latitude_range);
        String longitudeProblem = problemText(errors.get(RainwaterInputValidator.FIELD_LONGITUDE),
                R.string.rainwater_error_longitude_range);
        showLocationError(latitudeProblem != null ? latitudeProblem : longitudeProblem);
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
        Motion.pulse(binding.loadingState.getRoot(), loading);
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
            if (RainwaterInputValidator.FIELD_LATITUDE.equals(fe.getField())
                    || RainwaterInputValidator.FIELD_LONGITUDE.equals(fe.getField())) {
                showLocationError(fe.getMessage());
                continue;
            }
            if (RainwaterInputValidator.FIELD_ROOF_TYPE.equals(fe.getField())) {
                showRoofError(fe.getMessage());
                continue;
            }
            TextInputLayout layout = fe.getField() == null ? null : layoutFor(fe.getField());
            if (layout != null) layout.setError(fe.getMessage());
        }
    }

    private void showResult(@NonNull RainwaterResponse r) {
        binding.resultCard.setVisibility(View.VISIBLE);
        if (Double.compare(animatedLitres, r.getHarvestedLitres()) != 0) {
            animatedLitres = r.getHarvestedLitres();
            Motion.countUp(binding.harvested, r.getHarvestedLitres(),
                    v -> getString(R.string.rainwater_litres, wholeNumber(v)));
        }
        binding.suggestedTank.setText(getString(R.string.rainwater_suggested_tank,
                wholeNumber(r.getSuggestedTankLitres())));
        showSizing(r);
        binding.totalRainfall.setText(getString(R.string.rainwater_total_rainfall, oneDecimal(r.getRainfallMm())));
        binding.runoffFactor.setText(getString(R.string.rainwater_runoff_factor,
                String.format(Locale.getDefault(), "%.2f", r.getRunoffFactor())));
        binding.sourceChip.setStatus(sourceLabel(r.getRainfallSource()), ContextCompat.getColor(this, R.color.ds_tide));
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

    /** The dropdown, the selection line and the link from the selection to the form's latitude and longitude. */
    private void setUpLocationChooser() {
        bundledPlaces = PlaceCatalog.parseBundled(readAsset("places_pk.json"));
        placeAdapter = new PlaceAdapter(this);
        placeAdapter.setPlaces(PlaceCatalog.combine(location.stationPlaces(), bundledPlaces));
        binding.placeSearch.setAdapter(placeAdapter);
        // Restored from the ViewModel instead: a system-restored text would filter the list to one item.
        binding.placeSearch.setSaveEnabled(false);
        binding.placeSearch.setOnItemClickListener((parent, view, position, id) -> {
            location.choose(placeAdapter.getItem(position));
            hideKeyboard();
        });
        binding.placeSearch.setOnClickListener(v -> {
            placeAdapter.getFilter().filter(null);
            binding.placeSearch.showDropDown();
        });

        location.getStations().observe(this, state ->
                placeAdapter.setPlaces(PlaceCatalog.combine(location.stationPlaces(), bundledPlaces)));
        location.getUser().observe(this, state -> {
            if (state != null && state.getStatus() == UiState.Status.SUCCESS) location.onUserLoaded(state.getData());
        });
        location.getSelection().observe(this, this::showSelection);
    }

    /** One line (name, or "Pinned location"), the coordinates in small text, and the values the request sends. */
    private void showSelection(@NonNull Place place) {
        binding.placeLine.setText(place.name == null ? getString(R.string.rainwater_pinned_location) : place.name);
        binding.placeCoordinates.setText(PlaceCatalog.coordinates(place.latitude, place.longitude));
        binding.placeSearch.setText(place.name == null ? "" : place.name, false);
        viewModel.setLatitude(PlaceCatalog.decimal(place.latitude));
        viewModel.setLongitude(PlaceCatalog.decimal(place.longitude));
        showLocationError(null);
    }

    private void showLocationError(@Nullable String message) {
        binding.locationError.setVisibility(message == null ? View.GONE : View.VISIBLE);
        binding.locationError.setText(message);
    }

    @Nullable
    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            return new String(readAll(in), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    /** Permission, then location services, then the last known fix, then one fresh request (10 s). */
    private void requestLocation() {
        if (locating) return;
        if (!hasLocationPermission()) {
            locationPermission.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
            return;
        }
        LocationManager manager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (manager == null || !LocationManagerCompat.isLocationEnabled(manager)) {
            showFix(R.string.rainwater_location_off, R.string.rainwater_action_location_settings,
                    new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }
        fetchLastLocation();
    }

    private void onLocationPermissionResult(Map<String, Boolean> grants) {
        // Coarse alone is enough for a rainfall forecast.
        if (Boolean.TRUE.equals(grants.get(Manifest.permission.ACCESS_FINE_LOCATION))
                || Boolean.TRUE.equals(grants.get(Manifest.permission.ACCESS_COARSE_LOCATION))) {
            requestLocation();
        } else {
            showFix(R.string.rainwater_permission_denied, R.string.rainwater_action_app_settings,
                    new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null)));
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    // Checked by hasLocationPermission() before this runs; SecurityException is still caught in case it is revoked.
    @SuppressLint("MissingPermission")
    private void fetchLastLocation() {
        setLocating(true);
        try {
            locationClient.getLastLocation().addOnCompleteListener(this, task -> {
                Location last = task.isSuccessful() ? task.getResult() : null;
                if (last != null) {
                    onFix(last);
                } else {
                    fetchFreshLocation();
                }
            });
        } catch (SecurityException e) {
            setLocating(false);
            onLocationPermissionResult(Collections.emptyMap());
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchFreshLocation() {
        CancellationTokenSource source = new CancellationTokenSource();
        freshFix = source;
        // One request; if there is no fix in about 10 seconds it is cancelled and reported as "no fix".
        handler.postDelayed(source::cancel, FRESH_FIX_TIMEOUT_MS);
        try {
            locationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, source.getToken())
                    .addOnCompleteListener(this, task -> {
                        handler.removeCallbacksAndMessages(null);
                        freshFix = null;
                        Location fix = task.isSuccessful() ? task.getResult() : null;
                        if (fix != null) {
                            onFix(fix);
                        } else {
                            setLocating(false);
                            showFix(R.string.rainwater_location_no_fix, R.string.rainwater_action_location_settings,
                                    new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                        }
                    });
        } catch (SecurityException e) {
            setLocating(false);
            onLocationPermissionResult(Collections.emptyMap());
        }
    }

    private void onFix(@NonNull Location fix) {
        setLocating(false);
        if (!PlaceCatalog.validPoint(fix.getLatitude(), fix.getLongitude())) {
            showFix(R.string.rainwater_location_no_fix, R.string.rainwater_action_location_settings,
                    new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }
        location.choose(new Place(getString(R.string.rainwater_my_location), fix.getLatitude(), fix.getLongitude(),
                Place.Kind.PIN));
        showMessage(R.string.rainwater_location_set);
    }

    private void setLocating(boolean value) {
        locating = value;
        binding.useLocation.setEnabled(!value);
        binding.useLocation.setText(value ? R.string.rainwater_locating : R.string.rainwater_use_my_location);
    }

    /** A message that says what is wrong, with a button to the settings page that fixes it. */
    private void showFix(@StringRes int message, @StringRes int action, @NonNull Intent settings) {
        Snackbar.make(binding.main, message, Snackbar.LENGTH_INDEFINITE)
                .setAction(action, v -> {
                    try {
                        startActivity(settings);
                    } catch (android.content.ActivityNotFoundException e) {
                        startActivity(new Intent(Settings.ACTION_SETTINGS));
                    }
                })
                .show();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (freshFix != null) freshFix.cancel();
        super.onDestroy();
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
