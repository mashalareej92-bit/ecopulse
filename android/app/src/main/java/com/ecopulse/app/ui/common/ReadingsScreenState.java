package com.ecopulse.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.StationDto;

import java.util.List;

/**
 * What the Air and Water screens show for a combination of the three loads (stations, latest reading,
 * 24 h history). Both activities only bind views to this; the decisions are plain Java and unit tested.
 */
public final class ReadingsScreenState {

    /** The upper part of the screen. */
    public enum Main {
        /** Spinner: stations or the latest reading are loading. */
        LOADING,
        /** The message card (see {@link Message}) with Retry. */
        MESSAGE,
        /** The current-reading card. */
        READING
    }

    public enum Message {
        NONE,
        /** errorText says what went wrong. */
        ERROR,
        /** The station list is empty. */
        NO_STATIONS,
        /** The latest reading returned 404: the station has no readings yet. */
        NO_READINGS
    }

    /** The 24 h chart card. */
    public enum History {
        HIDDEN,
        LOADING,
        CHART,
        /** No readings in the window. */
        EMPTY,
        /** historyErrorText says what went wrong; the card offers its own Retry. */
        ERROR
    }

    @NonNull public final Main main;
    @NonNull public final Message message;
    @Nullable public final String errorText;
    /** The station picker can be used (the list has loaded and is not empty). */
    public final boolean pickerEnabled;
    @NonNull public final History history;
    @Nullable public final String historyErrorText;

    private ReadingsScreenState(@NonNull Main main, @NonNull Message message, @Nullable String errorText,
                                boolean pickerEnabled, @NonNull History history,
                                @Nullable String historyErrorText) {
        this.main = main;
        this.message = message;
        this.errorText = errorText;
        this.pickerEnabled = pickerEnabled;
        this.history = history;
        this.historyErrorText = historyErrorText;
    }

    @NonNull
    public static <T> ReadingsScreenState of(@Nullable UiState<List<StationDto>> stations,
                                             @Nullable UiState<T> latest,
                                             @Nullable UiState<List<T>> history) {
        if (stations == null || stations.getStatus() == UiState.Status.LOADING) {
            return new ReadingsScreenState(Main.LOADING, Message.NONE, null, false, History.HIDDEN, null);
        }
        if (stations.getStatus() == UiState.Status.ERROR) {
            return new ReadingsScreenState(Main.MESSAGE, Message.ERROR, text(stations.getError()),
                    false, History.HIDDEN, null);
        }
        List<StationDto> list = stations.getData();
        if (list == null || list.isEmpty()) {
            return new ReadingsScreenState(Main.MESSAGE, Message.NO_STATIONS, null, false, History.HIDDEN, null);
        }

        if (latest == null || latest.getStatus() == UiState.Status.LOADING) {
            return new ReadingsScreenState(Main.LOADING, Message.NONE, null, true, historyOf(history),
                    historyErrorOf(history));
        }
        if (latest.getStatus() == UiState.Status.SUCCESS && latest.getData() != null) {
            return new ReadingsScreenState(Main.READING, Message.NONE, null, true, historyOf(history),
                    historyErrorOf(history));
        }
        // From here the latest reading failed. The history card is hidden: Retry reloads both,
        // and a second error message (or an empty chart) under the first would only repeat it.
        AppError error = latest.getError();
        if (error != null && error.getHttpStatus() == 404) {
            return new ReadingsScreenState(Main.MESSAGE, Message.NO_READINGS, null, true, History.HIDDEN, null);
        }
        // A 200 without a body is treated as an unexpected error.
        return new ReadingsScreenState(Main.MESSAGE, Message.ERROR, text(error), true, History.HIDDEN, null);
    }

    @NonNull
    private static <T> History historyOf(@Nullable UiState<List<T>> history) {
        if (history == null || history.getStatus() == UiState.Status.LOADING) return History.LOADING;
        if (history.getStatus() == UiState.Status.ERROR) return History.ERROR;
        List<T> rows = history.getData();
        return rows == null || rows.isEmpty() ? History.EMPTY : History.CHART;
    }

    @Nullable
    private static <T> String historyErrorOf(@Nullable UiState<List<T>> history) {
        return history != null && history.getStatus() == UiState.Status.ERROR ? text(history.getError()) : null;
    }

    @NonNull
    private static String text(@Nullable AppError error) {
        return error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN;
    }
}
