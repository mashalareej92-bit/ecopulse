package com.ecopulse.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.AppError;

/**
 * One value of a screen's state, exposed by ViewModels as LiveData&lt;UiState&lt;T&gt;&gt;.
 * LOADING has no data, SUCCESS has data (may be null for 204), ERROR has an AppError.
 */
public final class UiState<T> {

    public enum Status { LOADING, SUCCESS, ERROR }

    @NonNull private final Status status;
    @Nullable private final T data;
    @Nullable private final AppError error;

    private UiState(@NonNull Status status, @Nullable T data, @Nullable AppError error) {
        this.status = status;
        this.data = data;
        this.error = error;
    }

    @NonNull
    public static <T> UiState<T> loading() {
        return new UiState<>(Status.LOADING, null, null);
    }

    @NonNull
    public static <T> UiState<T> success(@Nullable T data) {
        return new UiState<>(Status.SUCCESS, data, null);
    }

    @NonNull
    public static <T> UiState<T> error(@NonNull AppError error) {
        return new UiState<>(Status.ERROR, null, error);
    }

    @NonNull public Status getStatus() { return status; }
    @Nullable public T getData() { return data; }
    @Nullable public AppError getError() { return error; }
}
