package com.ecopulse.app.ui.common;

import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ErrorParser;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * The single place that enqueues a Retrofit call and reports it as UiState.
 * Usage in a ViewModel:
 * <pre>
 *   currentCall = RetrofitCallback.enqueue(api.getMe(), userState);
 *   // in onCleared(): if (currentCall != null) currentCall.cancel();
 * </pre>
 * Posts LOADING immediately, then SUCCESS (2xx) or ERROR (non-2xx / no network).
 * A cancelled call posts nothing.
 */
public class RetrofitCallback<T> implements Callback<T> {

    private final MutableLiveData<UiState<T>> target;

    public RetrofitCallback(@NonNull MutableLiveData<UiState<T>> target) {
        this.target = target;
    }

    /** Posts LOADING, enqueues the call and returns it so the caller can cancel it. */
    @NonNull
    public static <T> Call<T> enqueue(@NonNull Call<T> call,
                                      @NonNull MutableLiveData<UiState<T>> target) {
        target.postValue(UiState.loading());
        call.enqueue(new RetrofitCallback<>(target));
        return call;
    }

    @Override
    public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) {
        if (call.isCanceled()) return;
        if (response.isSuccessful()) {
            target.postValue(UiState.success(response.body()));
        } else {
            target.postValue(UiState.error(ErrorParser.fromResponse(response)));
        }
    }

    @Override
    public void onFailure(@NonNull Call<T> call, @NonNull Throwable t) {
        if (call.isCanceled()) return;
        target.postValue(UiState.error(ErrorParser.fromThrowable(t)));
    }
}
