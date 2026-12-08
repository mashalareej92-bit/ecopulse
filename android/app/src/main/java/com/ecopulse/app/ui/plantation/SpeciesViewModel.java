package com.ecopulse.app.ui.plantation;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.PlantationLogDto;
import com.ecopulse.app.ui.common.PakistanTime;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;

/** The "log a planting" form of the species screen and its save (P3). Survives rotation. */
public class SpeciesViewModel extends AndroidViewModel {

    private final ApiService api;
    private final MutableLiveData<UiState<PlantationLogDto>> save = new MutableLiveData<>();
    private final MutableLiveData<Map<String, LogInputValidator.Problem>> inputErrors =
            new MutableLiveData<>(Collections.emptyMap());

    // The inputs as typed; the date starts as today in Pakistan.
    @NonNull String treeCount = "";
    @NonNull String location = "";
    @NonNull String notes = "";
    @Nullable LocalDate plantedOn = today();

    public SpeciesViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
    }

    static LocalDate today() {
        return LocalDate.now(PakistanTime.ZONE);
    }

    /** Null when no save is running or waiting to be shown. */
    @NonNull public LiveData<UiState<PlantationLogDto>> getSave() { return save; }
    @NonNull public LiveData<Map<String, LogInputValidator.Problem>> getInputErrors() { return inputErrors; }

    public void save(long speciesId) {
        UiState<PlantationLogDto> running = save.getValue();
        if (running != null && running.getStatus() == UiState.Status.LOADING) return;
        LogInputValidator.Result check =
                LogInputValidator.validate(speciesId, treeCount, location, plantedOn, notes, today());
        inputErrors.setValue(check.getErrors());
        if (!check.isValid()) return;
        save.setValue(UiState.loading());
        // Not cancelled when the screen closes: leaving must not drop the record.
        RetrofitCallback.enqueue(api.createPlantationLog(check.getRequest()), save);
    }

    /** The result has been shown; a rotation must not show it again. */
    public void onSaveShown() {
        save.setValue(null);
    }

    /** After a successful save, so a second tap cannot record the same planting twice. */
    public void clearForm() {
        treeCount = "";
        location = "";
        notes = "";
        plantedOn = today();
    }
}
