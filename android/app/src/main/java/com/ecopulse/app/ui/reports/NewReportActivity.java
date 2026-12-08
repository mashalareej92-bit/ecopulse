package com.ecopulse.app.ui.reports;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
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
import com.ecopulse.app.databinding.ActivityNewReportBinding;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ApiError;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.ReportCategoryLabels;
import com.ecopulse.app.ui.common.UiState;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** New pollution report (M1): category, description, location, optional photo. Finishes with RESULT_OK. */
public class NewReportActivity extends AppCompatActivity {

    private ActivityNewReportBinding binding;
    private NewReportViewModel viewModel;
    private FusedLocationProviderClient locationClient;
    private String[] categoryLabels;

    private final ActivityResultLauncher<String[]> locationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::onLocationPermissionResult);

    // The system photo picker: no storage permission needed.
    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(), this::onPhotoPicked);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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
        });
        viewModel.getPhotoFailed().observe(this, failed -> {
            if (Boolean.TRUE.equals(failed)) {
                showMessage(R.string.new_report_photo_failed);
                viewModel.photoFailureShown();
            }
        });
    }

    // ---------- form ----------

    /** Fills the inputs from the ViewModel (also after rotation), then keeps the ViewModel in sync. */
    private void setUpForm() {
        binding.description.setText(viewModel.getDescription());
        binding.latitude.setText(viewModel.getLatitude());
        binding.longitude.setText(viewModel.getLongitude());
        binding.description.addTextChangedListener(new AfterTextChanged(viewModel::setDescription));
        binding.latitude.addTextChangedListener(new AfterTextChanged(viewModel::setLatitude));
        binding.longitude.addTextChangedListener(new AfterTextChanged(viewModel::setLongitude));

        categoryLabels = getResources().getStringArray(R.array.report_category_labels);
        binding.category.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, categoryLabels));
        // Restored from the ViewModel instead: a system-restored text would filter the list to one item.
        binding.category.setSaveEnabled(false);
        int selected = ReportCategoryLabels.indexOf(viewModel.getCategory());
        if (selected >= 0 && selected < categoryLabels.length) {
            binding.category.setText(categoryLabels[selected], false);
        }
        binding.category.setOnItemClickListener((parent, view, position, id) ->
                viewModel.setCategory(ReportCategoryLabels.codeAt(position)));
    }

    private void showInputErrors(Map<String, ReportInputValidator.Problem> errors) {
        binding.categoryLayout.setError(problemText(errors.get(ReportInputValidator.FIELD_CATEGORY)));
        binding.descriptionLayout.setError(problemText(errors.get(ReportInputValidator.FIELD_DESCRIPTION)));
        binding.latitudeLayout.setError(rangeText(errors.get(ReportInputValidator.FIELD_LATITUDE),
                R.string.new_report_error_latitude_range));
        binding.longitudeLayout.setError(rangeText(errors.get(ReportInputValidator.FIELD_LONGITUDE),
                R.string.new_report_error_longitude_range));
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

    /** The input showing errors for a contract field name, or null for a field not on this screen. */
    @Nullable
    private TextInputLayout layoutFor(String field) {
        switch (field) {
            case ReportInputValidator.FIELD_CATEGORY: return binding.categoryLayout;
            case ReportInputValidator.FIELD_DESCRIPTION: return binding.descriptionLayout;
            case ReportInputValidator.FIELD_LATITUDE: return binding.latitudeLayout;
            case ReportInputValidator.FIELD_LONGITUDE: return binding.longitudeLayout;
            default: return null;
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
        for (ApiError.FieldError fe : error.getFieldErrors()) {
            TextInputLayout layout = fe.getField() == null ? null : layoutFor(fe.getField());
            if (layout != null) layout.setError(fe.getMessage());
        }
    }

    // ---------- photo ----------

    private void onPhotoPicked(@Nullable Uri uri) {
        if (uri != null) viewModel.setPhoto(uri); // null = the user closed the picker
    }

    private void showPhoto(@Nullable NewReportViewModel.PreparedPhoto photo) {
        boolean has = photo != null;
        binding.thumbnail.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.removePhoto.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.addPhoto.setText(has ? R.string.new_report_change_photo : R.string.new_report_add_photo);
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
            showMessage(R.string.new_report_location_denied);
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
            showMessage(R.string.new_report_location_denied);
            return;
        }
        try {
            locationClient.getLastLocation()
                    .addOnSuccessListener(this, this::onLocation)
                    .addOnFailureListener(this, e -> showMessage(R.string.new_report_location_unavailable));
        } catch (SecurityException e) {
            showMessage(R.string.new_report_location_denied);
        }
    }

    private void onLocation(@Nullable Location location) {
        if (location == null) {
            showMessage(R.string.new_report_location_unavailable);
            return;
        }
        // Locale.US: always a decimal point, which the validator and backend expect.
        binding.latitude.setText(String.format(Locale.US, "%.5f", location.getLatitude()));
        binding.longitude.setText(String.format(Locale.US, "%.5f", location.getLongitude()));
        binding.latitudeLayout.setError(null);
        binding.longitudeLayout.setError(null);
        showMessage(R.string.new_report_location_filled);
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
