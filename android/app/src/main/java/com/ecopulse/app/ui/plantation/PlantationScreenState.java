package com.ecopulse.app.ui.plantation;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.RecommendationsDto;
import com.ecopulse.app.network.dto.RegionDto;
import com.ecopulse.app.ui.common.UiState;

import java.util.List;

/** What the Plantation screen shows for the regions (P1) and recommendations (P2) loads. Plain Java. */
public final class PlantationScreenState {

    public enum View {
        LOADING,
        /** errorText says why; Retry. */
        ERROR,
        /** The advice and a list of species. */
        LIST,
        /** The advice, but no species for this region and season. */
        EMPTY
    }

    @NonNull public final View view;
    @Nullable public final String errorText;
    /** The region and season filters can be used. */
    public final boolean filtersEnabled;
    /** Non-null for LIST and EMPTY. */
    @Nullable public final RecommendationsDto data;

    private PlantationScreenState(@NonNull View view, @Nullable String errorText, boolean filtersEnabled,
                                  @Nullable RecommendationsDto data) {
        this.view = view;
        this.errorText = errorText;
        this.filtersEnabled = filtersEnabled;
        this.data = data;
    }

    @NonNull
    public static PlantationScreenState of(@Nullable UiState<List<RegionDto>> regions,
                                           @Nullable UiState<RecommendationsDto> recommendations) {
        if (regions == null || regions.getStatus() == UiState.Status.LOADING) {
            return new PlantationScreenState(View.LOADING, null, false, null);
        }
        if (regions.getStatus() == UiState.Status.ERROR || regions.getData() == null
                || regions.getData().isEmpty()) {
            return new PlantationScreenState(View.ERROR, text(regions.getError()), false, null);
        }
        if (recommendations == null || recommendations.getStatus() == UiState.Status.LOADING) {
            return new PlantationScreenState(View.LOADING, null, true, null);
        }
        RecommendationsDto data = recommendations.getData();
        if (recommendations.getStatus() == UiState.Status.ERROR || data == null) {
            return new PlantationScreenState(View.ERROR, text(recommendations.getError()), true, null);
        }
        return new PlantationScreenState(data.getSpecies().isEmpty() ? View.EMPTY : View.LIST, null, true, data);
    }

    @NonNull
    private static String text(@Nullable AppError error) {
        return error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN;
    }
}
