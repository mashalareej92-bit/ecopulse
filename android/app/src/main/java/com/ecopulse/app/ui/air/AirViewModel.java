package com.ecopulse.app.ui.air;

import android.app.Application;

import androidx.annotation.NonNull;

import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.AirReadingDto;
import com.ecopulse.app.ui.common.StationReadingsViewModel;

import java.util.List;

import retrofit2.Call;

/** Air screen: stations, then Q1 (latest) and Q2 (24 h history) for the chosen station. */
public class AirViewModel extends StationReadingsViewModel<AirReadingDto> {

    public AirViewModel(@NonNull Application application) {
        super(application);
    }

    @NonNull
    @Override
    protected Call<AirReadingDto> latestCall(@NonNull ApiService api, long stationId) {
        return api.getAirLatest(stationId);
    }

    @NonNull
    @Override
    protected Call<List<AirReadingDto>> historyCall(@NonNull ApiService api, long stationId, int hours) {
        return api.getAirHistory(stationId, hours);
    }
}
