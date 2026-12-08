package com.ecopulse.app.ui.map;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;
import retrofit2.Response;

/**
 * Map screen state: the period (days), the display mode, the camera, and the reports from M2.
 * Kept here so rotation keeps the camera, the mode and what is drawn.
 */
public class MapViewModel extends AndroidViewModel {

    public enum Mode { MARKERS, HEATMAP }

    static final int DEFAULT_DAYS = 30;
    static final double DEFAULT_ZOOM = 12.0;
    /** Islamabad: the view when there are no reports to centre on. */
    static final double DEFAULT_LAT = 33.6844;
    static final double DEFAULT_LON = 73.0479;

    private final ApiService api;
    private final MutableLiveData<UiState<List<ReportDto>>> reports = new MutableLiveData<>();
    private Call<List<ReportDto>> inFlight;

    private int days = DEFAULT_DAYS;
    private Mode mode = Mode.MARKERS;
    /** Last successful list, so the map keeps its markers if a later reload fails. */
    private List<ReportDto> lastReports = Collections.emptyList();
    private boolean hasLoadedOnce;

    // Camera: null until the screen saves one (onPause) or the first load centres the map.
    @Nullable private double[] camera; // {lat, lon, zoom}
    private boolean autoCenterPending = true;

    public MapViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
        load();
    }

    @NonNull public LiveData<UiState<List<ReportDto>>> getReports() { return reports; }

    /** Also used by Retry and when the period changes. */
    public void load() {
        if (inFlight != null) inFlight.cancel();
        reports.setValue(UiState.loading());
        inFlight = api.getReports(days);
        inFlight.enqueue(new RetrofitCallback<List<ReportDto>>(reports) {
            @Override
            public void onResponse(@NonNull Call<List<ReportDto>> call, @NonNull Response<List<ReportDto>> response) {
                if (!call.isCanceled() && response.isSuccessful()) {
                    List<ReportDto> body = response.body();
                    lastReports = body == null ? Collections.emptyList() : body;
                    hasLoadedOnce = true;
                }
                super.onResponse(call, response);
            }
        });
    }

    public int getDays() { return days; }

    /** Changing the period reloads; choosing the current one does nothing. */
    public void setDays(int value) {
        if (value == days) return;
        days = value;
        load();
    }

    @NonNull public Mode getMode() { return mode; }
    public void setMode(@NonNull Mode value) { mode = value; }

    @NonNull public List<ReportDto> getLastReports() { return lastReports; }
    /** False until one M2 call has succeeded (so "no reports" is not claimed before we know). */
    public boolean hasLoadedOnce() { return hasLoadedOnce; }

    @Nullable public double[] getCamera() { return camera; }

    public void saveCamera(double lat, double lon, double zoom) {
        camera = new double[]{lat, lon, zoom};
    }

    /** True once: the first successful load centres the map on its reports. */
    public boolean consumeAutoCenter() {
        boolean value = autoCenterPending;
        autoCenterPending = false;
        return value;
    }

    /** The user moved the map (or picked their location) before the first load: do not jump away. */
    public void cancelAutoCenter() { autoCenterPending = false; }

    @Override
    protected void onCleared() {
        if (inFlight != null) inFlight.cancel();
    }
}
