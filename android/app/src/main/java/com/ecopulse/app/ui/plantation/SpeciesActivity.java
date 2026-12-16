package com.ecopulse.app.ui.plantation;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivitySpeciesBinding;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ApiError;
import com.ecopulse.app.network.dto.PlantationLogDto;
import com.ecopulse.app.network.dto.SpeciesDto;
import com.ecopulse.app.ui.common.UiState;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** One species with a short form to record a planting of it (P3). Open with {@link #intent}. */
public class SpeciesActivity extends AppCompatActivity {

    private static final String EXTRA_ID = "com.ecopulse.app.extra.SPECIES_ID";
    private static final String EXTRA_TITLE = "com.ecopulse.app.extra.SPECIES_TITLE";
    private static final String EXTRA_SCIENTIFIC = "com.ecopulse.app.extra.SPECIES_SCIENTIFIC";
    private static final String EXTRA_DESCRIPTION = "com.ecopulse.app.extra.SPECIES_DESCRIPTION";
    private static final String EXTRA_WATER = "com.ecopulse.app.extra.SPECIES_WATER";
    private static final String DATE_PICKER = "plantedOn";

    private ActivitySpeciesBinding binding;
    private SpeciesViewModel viewModel;

    @NonNull
    public static Intent intent(@NonNull Context context, @NonNull SpeciesDto species) {
        return new Intent(context, SpeciesActivity.class)
                .putExtra(EXTRA_ID, species.getId())
                .putExtra(EXTRA_TITLE, PlantationFormat.title(species.getCommonName(), species.getUrduName()))
                .putExtra(EXTRA_SCIENTIFIC, species.getScientificName())
                .putExtra(EXTRA_DESCRIPTION, species.getDescription())
                .putExtra(EXTRA_WATER, species.getWaterNeed());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivitySpeciesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        viewModel = new ViewModelProvider(this).get(SpeciesViewModel.class);
        showSpecies();
        bindForm();
        long speciesId = getIntent().getLongExtra(EXTRA_ID, -1);
        binding.save.setOnClickListener(v -> save(speciesId));
        viewModel.getInputErrors().observe(this, this::showInputErrors);
        viewModel.getSave().observe(this, state -> renderSave(state, speciesId));
    }

    private void showSpecies() {
        Intent i = getIntent();
        binding.name.setText(i.getStringExtra(EXTRA_TITLE));
        binding.scientificName.setText(i.getStringExtra(EXTRA_SCIENTIFIC));
        binding.water.setText(getString(R.string.plantation_water_need, PlantationFormat.waterNeed(
                i.getStringExtra(EXTRA_WATER),
                getResources().getStringArray(R.array.plantation_water_need_labels))));
        binding.description.setText(i.getStringExtra(EXTRA_DESCRIPTION));
    }

    private void bindForm() {
        binding.treeCount.setText(viewModel.treeCount);
        binding.location.setText(viewModel.location);
        binding.notes.setText(viewModel.notes);
        showDate();
        binding.treeCount.addTextChangedListener(watch(binding.treeCountLayout, v -> {
            viewModel.treeCount = v;
            binding.savedCard.setVisibility(View.GONE);
        }));
        binding.location.addTextChangedListener(watch(binding.locationLayout, v -> viewModel.location = v));
        binding.notes.addTextChangedListener(watch(binding.notesLayout, v -> viewModel.notes = v));
        binding.plantedOn.setOnClickListener(v -> pickDate());
        binding.plantedOnLayout.setEndIconOnClickListener(v -> pickDate());

        // A picker that survived a rotation needs its listener again.
        @SuppressWarnings("unchecked")
        MaterialDatePicker<Long> open =
                (MaterialDatePicker<Long>) getSupportFragmentManager().findFragmentByTag(DATE_PICKER);
        if (open != null) listen(open);
    }

    private void showDate() {
        LocalDate date = viewModel.plantedOn;
        binding.plantedOn.setText(date == null ? "" : PlantationFormat.date(date, Locale.getDefault()));
    }

    private void pickDate() {
        if (getSupportFragmentManager().findFragmentByTag(DATE_PICKER) != null) return;
        // The picker works in UTC midnights; "today" is the date in Pakistan.
        long today = utcMillis(SpeciesViewModel.today());
        LocalDate chosen = viewModel.plantedOn == null ? SpeciesViewModel.today() : viewModel.plantedOn;
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.plantation_planted_on)
                .setSelection(utcMillis(chosen))
                .setCalendarConstraints(new CalendarConstraints.Builder()
                        .setStart(utcMillis(LogInputValidator.EARLIEST))
                        .setEnd(today)
                        .setValidator(DateValidatorPointBackward.before(today + 1))
                        .build())
                .build();
        listen(picker);
        picker.show(getSupportFragmentManager(), DATE_PICKER);
    }

    private void listen(MaterialDatePicker<Long> picker) {
        picker.addOnPositiveButtonClickListener(millis -> {
            viewModel.plantedOn = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate();
            binding.plantedOnLayout.setError(null);
            showDate();
        });
    }

    private static long utcMillis(LocalDate date) {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    private void save(long speciesId) {
        View focused = getCurrentFocus();
        if (focused != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
        }
        viewModel.save(speciesId);
    }

    private void renderSave(@Nullable UiState<PlantationLogDto> state, long speciesId) {
        boolean saving = state != null && state.getStatus() == UiState.Status.LOADING;
        binding.save.setEnabled(!saving);
        binding.saveProgress.setVisibility(saving ? View.VISIBLE : View.GONE);
        if (state == null || saving) return;
        viewModel.onSaveShown();

        PlantationLogDto log = state.getData();
        if (state.getStatus() == UiState.Status.SUCCESS && log != null) {
            viewModel.clearForm();
            binding.treeCount.setText("");
            binding.location.setText("");
            binding.notes.setText("");
            showDate();
            String saved = getResources().getQuantityString(R.plurals.plantation_saved,
                    log.getTreeCount(), log.getTreeCount());
            // Confirmed twice: a card at the top of the page and the usual message at the bottom.
            binding.savedTitle.setText(saved);
            binding.savedCard.setVisibility(View.VISIBLE);
            binding.scroll.smoothScrollTo(0, 0);
            Snackbar.make(binding.main, saved, Snackbar.LENGTH_LONG).show();
            return;
        }
        AppError error = state.getError();
        boolean shownOnFields = false;
        if (error != null) {
            for (ApiError.FieldError fe : error.getFieldErrors()) {
                TextInputLayout layout = fe.getField() == null ? null : layoutFor(fe.getField());
                if (layout != null) {
                    layout.setError(fe.getMessage());
                    shownOnFields = true;
                }
            }
        }
        if (!shownOnFields) {
            Snackbar.make(binding.main, error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN,
                            Snackbar.LENGTH_LONG)
                    .setAction(R.string.action_retry, v -> save(speciesId))
                    .show();
        }
    }

    private void showInputErrors(Map<String, LogInputValidator.Problem> errors) {
        binding.treeCountLayout.setError(text(errors.get(LogInputValidator.FIELD_TREE_COUNT),
                R.string.plantation_error_tree_count));
        binding.locationLayout.setError(text(errors.get(LogInputValidator.FIELD_LOCATION),
                R.string.plantation_error_location));
        binding.plantedOnLayout.setError(text(errors.get(LogInputValidator.FIELD_PLANTED_ON),
                R.string.plantation_error_date));
        binding.notesLayout.setError(text(errors.get(LogInputValidator.FIELD_NOTES),
                R.string.plantation_error_notes));
    }

    @Nullable
    private String text(@Nullable LogInputValidator.Problem problem, int fieldMessage) {
        if (problem == null) return null;
        return getString(problem == LogInputValidator.Problem.REQUIRED
                ? R.string.plantation_error_required : fieldMessage);
    }

    @Nullable
    private TextInputLayout layoutFor(String field) {
        switch (field) {
            case LogInputValidator.FIELD_TREE_COUNT: return binding.treeCountLayout;
            case LogInputValidator.FIELD_LOCATION: return binding.locationLayout;
            case LogInputValidator.FIELD_PLANTED_ON: return binding.plantedOnLayout;
            case LogInputValidator.FIELD_NOTES: return binding.notesLayout;
            default: return null;
        }
    }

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
            binding.scroll.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }
}
