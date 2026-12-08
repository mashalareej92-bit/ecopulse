package com.ecopulse.app.ui.common;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.StationDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.Response;

/**
 * Shared state of the Air and Water screens: the station list (S1), the chosen station, its latest reading
 * and its last 24 hours. When the stations arrive the chosen station (kept across rotation) or the first one
 * is loaded. Subclasses only say which two endpoints to call.
 *
 * @param <T> the reading DTO (AirReadingDto or WaterReadingDto)
 */
public abstract class StationReadingsViewModel<T> extends AndroidViewModel {

    /** The history window of the chart (Q2 / W2 "hours"). */
    public static final int HISTORY_HOURS = 24;

    private final ApiService api;
    private final MutableLiveData<UiState<List<StationDto>>> stations = new MutableLiveData<>();
    private final MutableLiveData<UiState<T>> latest = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<T>>> history = new MutableLiveData<>();
    private long stationId = StationSelection.NONE;
    private Call<List<StationDto>> stationsCall;
    private Call<T> latestCall;
    private Call<List<T>> historyCall;

    protected StationReadingsViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
    }

    /** The latest-reading endpoint (Q1 or W1) for one station. */
    @NonNull protected abstract Call<T> latestCall(@NonNull ApiService api, long stationId);

    /** The history endpoint (Q2 or W2) for one station. */
    @NonNull protected abstract Call<List<T>> historyCall(@NonNull ApiService api, long stationId, int hours);

    @NonNull public LiveData<UiState<List<StationDto>>> getStations() { return stations; }
    /** Null until a station is chosen. */
    @NonNull public LiveData<UiState<T>> getLatest() { return latest; }
    /** Null until a station is chosen. */
    @NonNull public LiveData<UiState<List<T>>> getHistory() { return history; }
    public long getStationId() { return stationId; }

    /** Called from onCreate: loads only the first time, so a rotation keeps everything. */
    public void start() {
        if (stations.getValue() == null) loadStations();
    }

    public void loadStations() {
        if (stationsCall != null) stationsCall.cancel();
        stations.setValue(UiState.loading());
        stationsCall = api.getStations();
        stationsCall.enqueue(new RetrofitCallback<List<StationDto>>(stations) {
            @Override
            public void onResponse(@NonNull Call<List<StationDto>> call,
                                   @NonNull Response<List<StationDto>> response) {
                super.onResponse(call, response);
                if (call.isCanceled() || !response.isSuccessful()) return;
                stationId = StationSelection.pick(response.body(), stationId);
                loadReadings();
            }
        });
    }

    /** Choosing the station already shown does nothing. */
    public void selectStation(long id) {
        if (id == stationId) return;
        stationId = id;
        loadReadings();
    }

    /** Retry for the whole screen: the stations if they failed, otherwise the chosen station's readings. */
    public void retry() {
        UiState<List<StationDto>> s = stations.getValue();
        if (s == null || s.getStatus() != UiState.Status.SUCCESS) {
            loadStations();
        } else {
            loadReadings();
        }
    }

    public void loadReadings() {
        loadLatest();
        loadHistory();
    }

    public void loadLatest() {
        if (stationId == StationSelection.NONE) return;
        if (latestCall != null) latestCall.cancel();
        latest.setValue(UiState.loading());
        latestCall = RetrofitCallback.enqueue(latestCall(api, stationId), latest);
    }

    public void loadHistory() {
        if (stationId == StationSelection.NONE) return;
        if (historyCall != null) historyCall.cancel();
        history.setValue(UiState.loading());
        historyCall = RetrofitCallback.enqueue(historyCall(api, stationId, HISTORY_HOURS), history);
    }

    @Override
    protected void onCleared() {
        if (stationsCall != null) stationsCall.cancel();
        if (latestCall != null) latestCall.cancel();
        if (historyCall != null) historyCall.cancel();
    }
}
