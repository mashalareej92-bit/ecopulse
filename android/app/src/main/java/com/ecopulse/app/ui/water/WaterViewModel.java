package com.ecopulse.app.ui.water;

import android.app.Application;

import androidx.annotation.NonNull;

import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.WaterReadingDto;
import com.ecopulse.app.ui.common.StationReadingsViewModel;

import java.util.List;

import retrofit2.Call;

/** Water screen: stations, then W1 (latest) and W2 (24 h history); also which parameter the chart shows. */
public class WaterViewModel extends StationReadingsViewModel<WaterReadingDto> {

    /** "PH", "TDS" or "TURBIDITY" (WaterLevelStyle.PARAMETERS); kept here so a rotation keeps it. */
    private String chartParameter = WaterLevelStyle.PARAMETERS.get(0);

    public WaterViewModel(@NonNull Application application) {
        super(application);
    }

    @NonNull public String getChartParameter() { return chartParameter; }

    public void setChartParameter(@NonNull String parameter) {
        if (WaterLevelStyle.PARAMETERS.contains(parameter)) chartParameter = parameter;
    }

    @NonNull
    @Override
    protected Call<WaterReadingDto> latestCall(@NonNull ApiService api, long stationId) {
        return api.getWaterLatest(stationId);
    }

    @NonNull
    @Override
    protected Call<List<WaterReadingDto>> historyCall(@NonNull ApiService api, long stationId, int hours) {
        return api.getWaterHistory(stationId, hours);
    }
}
