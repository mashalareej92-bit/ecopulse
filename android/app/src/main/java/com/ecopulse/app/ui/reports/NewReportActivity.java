package com.ecopulse.app.ui.reports;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityNewReportBinding;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ApiError;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.ChoiceTile;
import com.ecopulse.app.ui.common.ReportCategoryIcons;
import com.ecopulse.app.ui.common.ReportCategoryLabels;
import com.ecopulse.app.ui.common.TileGroup;
import com.ecopulse.app.ui.rainwater.LocationPickerActivity;
import com.ecopulse.app.ui.rainwater.PlaceCatalog;
import com.ecopulse.app.ui.common.UiState;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** New pollution report (M1): category, description, location, optional photo. Finishes with RESULT_OK. */
public class NewReportActivity extends AppCompatActivity {

    private ActivityNewReportBinding binding;
    private NewReportViewModel viewModel;
    private FusedLocationProviderClient locationClient;
    private String[] categoryLabels;
    private TileGroup categoryTiles;
    /** Where the camera writes its picture; kept across rotation by the saved state below. */
    @Nullable private Uri cameraUri;
    /** What the place line calls the point after "use my location" or the map (null: derived). */
    @StringRes private int placeLabel;
    private static final String STATE_CAMERA = "camera_uri";
    private static final String STATE_PLACE = "place_label";

    private final ActivityResultLauncher<String[]> locationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::onLocationPermissionResult);

    // The system photo picker: no storage permission needed.
    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(), this::onPhotoPicked);

    private final ActivityResultLauncher<Uri> takePicture = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), saved -> {
                if (saved && cameraUri != null) viewModel.setPhoto(cameraUri);
            });

    private final ActivityResultLauncher<Intent> mapPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() != Activity.RESULT_OK || data == null) return;
                double lat = data.getDoubleExtra(LocationPickerActivity.EXTRA_LATITUDE, Double.NaN);
                double lon = data.getDoubleExtra(LocationPickerActivity.EXTRA_LONGITUDE, Double.NaN);
                if (PlaceCatalog.validPoint(lat, lon)) setPoint(lat, lon, R.string.rainwater_pinned_location);
            });

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (cameraUri != null) outState.putString(STATE_CAMERA, cameraUri.toString());
        outState.putInt(STATE_PLACE, placeLabel);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            String saved = savedInstanceState.getString(STATE_CAMERA);
            cameraUri = saved == null ? null : Uri.parse(saved);
            placeLabel = savedInstanceState.getInt(STATE_PLACE);
        }
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityNewReportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        viewModel = new ViewModelProvider(this).get(NewReportViewModel.class);
        locationClient = LocationServices.getFusedLocationProviderClient(this);

        setUpForm();
        binding.useLocation.setOnClickListener(v -> requestLocation());
        binding.pickOnMap.setOnClickListener(v -> mapPicker.launch(LocationPickerActivity.intent(this,
                parse(viewModel.getLatitude(), PlaceCatalog.ISLAMABAD.latitude),
                parse(viewModel.getLongitude(), PlaceCatalog.ISLAMABAD.longitude))));
        binding.takePhoto.setOnClickListener(v -> openCamera());
        binding.addPhoto.setOnClickListener(v -> pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));
        binding.removePhoto.setOnClickListener(v -> viewModel.removePhoto());
        binding.submit.setOnClickListener(v -> {
            hideKeyboard();
            viewModel.submit();
        });

        // Registered in this order so server field errors (in the result) are applied after client ones.
        viewModel.getInputErrors().observe(this, this::showInputErrors);
        viewModel.getResult().observe(this, this::render);
        viewModel.getPhoto().observe(this, this::showPhoto);
        viewModel.getPhotoProcessing().observe(this, busy -> {
            binding.photoProgress.setVisibility(Boolean.TRUE.equals(busy) ? View.VISIBLE : View.GONE);
            binding.addPhoto.setEnabled(!Boolean.TRUE.equals(busy));
            binding.takePhoto.setEnabled(!Boolean.TRUE.equals(busy));
        });
        viewModel.getPhotoFailed().observe(this, failed -> {
            if (Boolean.TRUE.equals(failed)) {
                binding.photoError.setVisibility(View.VISIBLE);
                viewModel.photoFailureShown();
            }
        });
    }

    // ---------- form ----------

    /** Fills the inputs from the ViewModel (also after rotation), then keeps the ViewModel in sync. */
    private void setUpForm() {
        binding.description.setText(viewModel.getDescription());
        binding.description.addTextChangedListener(new AfterTextChanged(s -> {
            viewModel.setDescription(s);
            binding.descriptionLayout.setError(null);
        }));

        categoryLabels = getResources().getStringArray(R.array.report_category_labels);
        categoryTiles = new TileGroup(binding.categoryTiles, 2, index -> {
            viewModel.setCategory(ReportCategoryLabels.codeAt(index));
            showCategoryError(null);
        });
        for (int i = 0; i < categoryLabels.length; i++) {
            categoryTiles.add(new ChoiceTile(this, ReportCategoryIcons.of(ReportCategoryLabels.codeAt(i)),
                    categoryLabels[i], null));
        }
        categoryTiles.select(ReportCategoryLabels.indexOf(viewModel.getCategory()));
        showPlace();
    }

    private void showCategoryError(@Nullable String message) {
        binding.categoryError.setVisibility(message == null ? View.GONE : View.VISIBLE);
        binding.categoryError.setText(message);
    }

    private void showLocationError(@Nullable String message) {
        binding.locationError.setVisibility(message == null ? View.GONE : View.VISIBLE);
        binding.locationError.setText(message);
    }

    private void showInputErrors(Map<String, ReportInputValidator.Problem> errors) {
        showCategoryError(problemText(errors.get(ReportInputValidator.FIELD_CATEGORY)));
        binding.descriptionLayout.setError(problemText(errors.get(ReportInputValidator.FIELD_DESCRIPTION)));
        String lat = rangeText(errors.get(ReportInputValidator.FIELD_LATITUDE),
                R.string.new_report_error_latitude_range);
        String lon = rangeText(errors.get(ReportInputValidator.FIELD_LONGITUDE),
                R.string.new_report_error_longitude_range);
        showLocationError(lat != null ? lat : lon);
    }

    @Nullable
    private String problemText(@Nullable ReportInputValidator.Problem problem) {
        if (problem == null) return null;
        switch (problem) {
            case REQUIRED: return getString(R.string.new_report_error_required);
            case TOO_SHORT: return getString(R.string.new_report_error_description_short,
                    ReportInputValidator.MIN_DESCRIPTION);
            case TOO_LONG: return getString(R.string.new_report_error_description_long,
                    ReportInputValidator.MAX_DESCRIPTION);
            case OUT_OF_RANGE: return getString(R.string.new_report_error_category);
            default: return getString(R.string.new_report_error_not_a_number);
        }
    }

    @Nullable
    private String rangeText(@Nullable ReportInputValidator.Problem problem, @StringRes int rangeMessage) {
        if (problem == null) return null;
        switch (problem) {
            case REQUIRED: return getString(R.string.new_report_error_required);
            case NOT_A_NUMBER: return getString(R.string.new_report_error_not_a_number);
            default: return getString(rangeMessage);
        }
    }

    /** Puts a server message on the part of the form it is about. */
    private void showFieldError(@Nullable String field, @Nullable String message) {
        if (field == null) return;
        switch (field) {
            case ReportInputValidator.FIELD_CATEGORY: showCategoryError(message); break;
            case ReportInputValidator.FIELD_DESCRIPTION: binding.descriptionLayout.setError(message); break;
            case ReportInputValidator.FIELD_LATITUDE:
            case ReportInputValidator.FIELD_LONGITUDE: showLocationError(message); break;
            default: break;
        }
    }

    // ---------- submit result ----------

    private void render(@Nullable UiState<ReportDto> state) {
        boolean loading = state != null && state.getStatus() == UiState.Status.LOADING;
        binding.submit.setEnabled(!loading);
        binding.submitProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (state == null || loading) {
            binding.submitError.setVisibility(View.GONE);
            return;
        }
        if (state.getStatus() == UiState.Status.SUCCESS && state.getData() != null) {
            Toast.makeText(this, R.string.new_report_submitted, Toast.LENGTH_SHORT).show();
            setResult(Activity.RESULT_OK);
            finish();
            return;
        }
        // ERROR, or a 201 without a body. 413 FILE_TOO_LARGE / 415 UNSUPPORTED_FILE_TYPE carry the
        // server's message, which is shown as is.
        AppError error = state.getError();
        binding.submitError.setVisibility(View.VISIBLE);
        binding.submitError.setText(error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN);
        if (error == null) return;
        for (ApiError.FieldError fe : error.getFieldErrors()) showFieldError(fe.getField(), fe.getMessage());
    }

    // ---------- photo ----------

    private void onPhotoPicked(@Nullable Uri uri) {
        if (uri != null) viewModel.setPhoto(uri); // null = the user closed the picker
    }

    /** The camera app writes into the app cache; no camera permission is needed for that. */
    private void openCamera() {
        try {
            File dir = new File(getCacheDir(), "camera");
            if (!dir.exists() && !dir.mkdirs()) throw new java.io.IOException("no cache dir");
            File file = File.createTempFile("report_", ".jpg", dir);
            cameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            takePicture.launch(cameraUri);
        } catch (java.io.IOException | ActivityNotFoundException e) {
            showMessage(R.string.ui_photo_camera_unavailable);
        }
    }

    private void showPhoto(@Nullable NewReportViewModel.PreparedPhoto photo) {
        boolean has = photo != null;
        if (has) binding.photoError.setVisibility(View.GONE);
        binding.thumbnail.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.removePhoto.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.thumbnail.setImageBitmap(has ? photo.getThumbnail() : null);
    }

    // ---------- location (same pattern as the Rainwater screen) ----------

    private void requestLocation() {
        if (hasLocationPermission()) {
            fetchLastLocation();
        } else {
            locationPermission.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    private void onLocationPermissionResult(Map<String, Boolean> grants) {
        if (Boolean.TRUE.equals(grants.get(Manifest.permission.ACCESS_FINE_LOCATION))
                || Boolean.TRUE.equals(grants.get(Manifest.permission.ACCESS_COARSE_LOCATION))) {
            fetchLastLocation();
        } else {
            showDenied();
        }
    }

    /** Says what is wrong and offers the settings page that fixes it; the chosen place stays as it was. */
    private void showDenied() {
        Snackbar.make(binding.main, R.string.rainwater_permission_denied, Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.rainwater_action_app_settings, v -> startActivity(
                        new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null))))
                .show();
    }

    private void showUnavailable() {
        Snackbar.make(binding.main, R.string.rainwater_location_no_fix, Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.rainwater_action_location_settings, v -> startActivity(
                        new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                .show();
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
            showDenied();
            return;
        }
        try {
            locationClient.getLastLocation()
                    .addOnSuccessListener(this, this::onLocation)
                    .addOnFailureListener(this, e -> showUnavailable());
        } catch (SecurityException e) {
            showDenied();
        }
    }

    private void onLocation(@Nullable Location location) {
        if (location == null) {
            showUnavailable();
            return;
        }
        setPoint(location.getLatitude(), location.getLongitude(), R.string.rainwater_my_location);
        showMessage(R.string.rainwater_location_set);
    }

    /** Makes a point the report's location; the form keeps latitude and longitude as five-decimal text. */
    private void setPoint(double lat, double lon, @StringRes int label) {
        // Locale.US: always a decimal point, which the validator and backend expect.
        viewModel.setLatitude(String.format(Locale.US, "%.5f", lat));
        viewModel.setLongitude(String.format(Locale.US, "%.5f", lon));
        placeLabel = label;
        showLocationError(null);
        showPlace();
    }

    private void showPlace() {
        String lat = viewModel.getLatitude();
        String lon = viewModel.getLongitude();
        boolean isDefault = lat.equals(NewReportViewModel.DEFAULT_LATITUDE)
                && lon.equals(NewReportViewModel.DEFAULT_LONGITUDE);
        binding.placeLine.setText(isDefault ? getString(R.string.ui_place_default)
                : getString(placeLabel != 0 ? placeLabel : R.string.rainwater_pinned_location));
        binding.placeCoordinates.setText(lat + ", " + lon);
    }

    private static double parse(@Nullable String text, double fallback) {
        try {
            return text == null ? fallback : Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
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
