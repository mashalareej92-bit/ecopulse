package com.ecopulse.app.ui.settings;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import retrofit2.Call;

/**
 * Settings state: the profile (U1), the stations (S1), the form as typed and the save (U2).
 * Everything lives here so a rotation keeps unsaved edits, errors and a running save.
 */
public class SettingsViewModel extends AndroidViewModel {

    private final ApiService api;
    private final MutableLiveData<UiState<UserDto>> user = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<StationDto>>> stations = new MutableLiveData<>();
    private final MutableLiveData<UiState<UserDto>> save = new MutableLiveData<>();
    private final MutableLiveData<Map<String, SettingsInputValidator.Problem>> inputErrors =
            new MutableLiveData<>(Collections.emptyMap());
    @Nullable private SettingsForm form;
    private Map<String, String> serverErrors = Collections.emptyMap();
    private Call<UserDto> userCall;
    private Call<List<StationDto>> stationsCall;
    private Call<UserDto> saveCall;

    public SettingsViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
        load();
    }

    @NonNull public LiveData<UiState<UserDto>> getUser() { return user; }
    @NonNull public LiveData<UiState<List<StationDto>>> getStations() { return stations; }
    /** Null when no save is running or waiting to be shown. */
    @NonNull public LiveData<UiState<UserDto>> getSave() { return save; }
    @NonNull public LiveData<Map<String, SettingsInputValidator.Problem>> getInputErrors() { return inputErrors; }
    @NonNull public Map<String, String> getServerErrors() { return serverErrors; }
    /** Null until the profile has loaded once. */
    @Nullable public SettingsForm getForm() { return form; }

    /** Also used by Retry. */
    public void load() {
        if (userCall != null) userCall.cancel();
        if (stationsCall != null) stationsCall.cancel();
        user.setValue(UiState.loading());
        stations.setValue(UiState.loading());
        userCall = RetrofitCallback.enqueue(api.getMe(), user);
        stationsCall = RetrofitCallback.enqueue(api.getStations(), stations);
    }

    /** Fills the form from the loaded profile, once: later calls keep what the user typed. */
    public void fillForm(@NonNull UserDto profile) {
        if (form == null) form = SettingsForm.from(profile);
    }

    /** Validates; only a valid form is sent (U2). */
    public void save() {
        if (form == null || isSaving()) return;
        SettingsInputValidator.Result check = SettingsInputValidator.validate(
                form.displayName, form.stationId, form.pm25, form.pm10, form.waterAlerts);
        serverErrors = Collections.emptyMap();
        inputErrors.setValue(check.getErrors());
        if (!check.isValid()) return;
        save.setValue(UiState.loading());
        saveCall = RetrofitCallback.enqueue(api.updateSettings(check.getRequest()), save);
    }

    public boolean isSaving() {
        UiState<UserDto> state = save.getValue();
        return state != null && state.getStatus() == UiState.Status.LOADING;
    }

    /** The screen has shown the result of a save, so a rotation must not show it again. */
    public void onSaveShown(@NonNull Map<String, String> fieldMessages) {
        serverErrors = fieldMessages;
        save.setValue(null);
    }

    @Override
    protected void onCleared() {
        if (userCall != null) userCall.cancel();
        if (stationsCall != null) stationsCall.cancel();
        // A running save is left to finish: leaving the screen must not drop the user's change.
    }
}
