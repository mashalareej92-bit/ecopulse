package com.ecopulse.app.ui.plantation;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.RecommendationsDto;
import com.ecopulse.app.network.dto.RegionDto;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.util.List;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Response;

/** Plantation list: the regions (P1), then the recommendations (P2) for the chosen region and season. */
public class PlantationViewModel extends AndroidViewModel {

    private final ApiService api;
    private final MutableLiveData<UiState<List<RegionDto>>> regions = new MutableLiveData<>();
    private final MutableLiveData<UiState<RecommendationsDto>> recommendations = new MutableLiveData<>();
    @Nullable private String region;
    /** Null until the user picks one: the server then chooses the current or next season. */
    @Nullable private String season;
    /** SANDY, LOAMY or CLAY; null is "not sure" and is not sent. */
    @Nullable private String soil;
    private Call<List<RegionDto>> regionsCall;
    private Call<RecommendationsDto> recommendationsCall;

    public PlantationViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
        loadRegions();
    }

    @NonNull public LiveData<UiState<List<RegionDto>>> getRegions() { return regions; }
    @NonNull public LiveData<UiState<RecommendationsDto>> getRecommendations() { return recommendations; }
    @Nullable public String getRegion() { return region; }
    @Nullable public String getSeason() { return season; }
    @Nullable public String getSoil() { return soil; }

    private void loadRegions() {
        if (regionsCall != null) regionsCall.cancel();
        regions.setValue(UiState.loading());
        regionsCall = api.getPlantationRegions();
        regionsCall.enqueue(new RetrofitCallback<List<RegionDto>>(regions) {
            @Override
            public void onResponse(@NonNull Call<List<RegionDto>> call, @NonNull Response<List<RegionDto>> response) {
                super.onResponse(call, response);
                List<RegionDto> list = response.body();
                if (call.isCanceled() || !response.isSuccessful() || list == null || list.isEmpty()) return;
                if (region == null) region = list.get(0).getCode();
                loadRecommendations();
            }
        });
    }

    public void selectRegion(@NonNull String code) {
        if (code.equals(region)) return;
        region = code;
        loadRecommendations();
    }

    /** null means "not sure". */
    public void selectSoil(@Nullable String value) {
        if (Objects.equals(value, soil)) return;
        soil = value;
        loadRecommendations();
    }

    public void selectSeason(@NonNull String value) {
        if (value.equals(season)) return;
        season = value;
        loadRecommendations();
    }

    /** Retry: the regions if they failed, otherwise the recommendations. */
    public void retry() {
        UiState<List<RegionDto>> state = regions.getValue();
        if (region == null || state == null || state.getStatus() != UiState.Status.SUCCESS) loadRegions();
        else loadRecommendations();
    }

    private void loadRecommendations() {
        if (region == null) return;
        if (recommendationsCall != null) recommendationsCall.cancel();
        recommendations.setValue(UiState.loading());
        recommendationsCall = RetrofitCallback.enqueue(api.getRecommendations(region, season, soil), recommendations);
    }

    @Override
    protected void onCleared() {
        if (regionsCall != null) regionsCall.cancel();
        if (recommendationsCall != null) recommendationsCall.cancel();
    }
}
