package com.ecopulse.app.ui.rainwater;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.RainwaterResponse;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.util.Collections;
import java.util.Map;

import retrofit2.Call;

/**
 * Rainwater screen state: the form inputs (as typed), client-side field errors and the R1 result.
 * Everything lives here so rotation keeps inputs, errors and the result.
 */
public class RainwaterViewModel extends AndroidViewModel {

    /** Islamabad, used until the user types or fetches another location. */
    static final String DEFAULT_LATITUDE = "33.6844";
    static final String DEFAULT_LONGITUDE = "73.0479";

    private final ApiService api;
    private final MutableLiveData<UiState<RainwaterResponse>> result = new MutableLiveData<>();
    private final MutableLiveData<Map<String, RainwaterInputValidator.Problem>> inputErrors =
            new MutableLiveData<>(Collections.emptyMap());
    private Call<RainwaterResponse> inFlight;

    // Form inputs exactly as typed, so a rotation restores them unchanged.
    private String roofArea = "";
    private String roofType = RainwaterInputValidator.ROOF_TYPES.get(0);
    private String latitude = DEFAULT_LATITUDE;
    private String longitude = DEFAULT_LONGITUDE;
    private boolean manual;
    private String manualRainfall = "";
    private String householdSize = "";
    private String storageDays = "";

    public RainwaterViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
    }

    /** Null until the first Calculate. */
    @NonNull public LiveData<UiState<RainwaterResponse>> getResult() { return result; }
    /** Client-side problems from the last Calculate; empty when the form was valid. */
    @NonNull public LiveData<Map<String, RainwaterInputValidator.Problem>> getInputErrors() { return inputErrors; }

    /** Validates the form; only if it is valid, calls R1. Also used by Retry. */
    public void calculate() {
        RainwaterInputValidator.Result check = RainwaterInputValidator.validate(
                roofArea, roofType, latitude, longitude, manual, manualRainfall, householdSize, storageDays);
        inputErrors.setValue(check.getErrors());
        if (!check.isValid()) return;

        if (inFlight != null) inFlight.cancel();
        inFlight = RetrofitCallback.enqueue(api.calculateRainwater(check.getRequest()), result);
    }

    public String getRoofArea() { return roofArea; }
    public void setRoofArea(String value) { roofArea = value; }
    public String getRoofType() { return roofType; }
    public void setRoofType(String value) { roofType = value; }
    public String getLatitude() { return latitude; }
    public void setLatitude(String value) { latitude = value; }
    public String getLongitude() { return longitude; }
    public void setLongitude(String value) { longitude = value; }
    public boolean isManual() { return manual; }
    public void setManual(boolean value) { manual = value; }
    public String getHouseholdSize() { return householdSize; }
    public void setHouseholdSize(String value) { householdSize = value; }
    public String getStorageDays() { return storageDays; }
    public void setStorageDays(String value) { storageDays = value; }
    public String getManualRainfall() { return manualRainfall; }
    public void setManualRainfall(String value) { manualRainfall = value; }

    @Override
    protected void onCleared() {
        if (inFlight != null) inFlight.cancel();
    }
}
