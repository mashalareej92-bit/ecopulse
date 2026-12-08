package com.ecopulse.app.ui.alerts;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.AlertPageDto;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import retrofit2.Call;
import retrofit2.Response;

/** Alerts screen: the newest page of L1, kept so a rotation or a failed reload still shows it. */
public class AlertsViewModel extends AndroidViewModel {

    /** The largest page the contract allows; older alerts are only counted. */
    static final int PAGE_SIZE = 100;

    private final ApiService api;
    private final MutableLiveData<UiState<AlertPageDto>> alerts = new MutableLiveData<>();
    @Nullable private AlertPageDto lastPage;
    private Call<AlertPageDto> inFlight;

    public AlertsViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
    }

    @NonNull public LiveData<UiState<AlertPageDto>> getAlerts() { return alerts; }
    @Nullable public AlertPageDto getLastPage() { return lastPage; }

    public void load() {
        if (inFlight != null) inFlight.cancel();
        alerts.setValue(UiState.loading());
        inFlight = api.getAlerts(false, 0, PAGE_SIZE);
        inFlight.enqueue(new RetrofitCallback<AlertPageDto>(alerts) {
            @Override
            public void onResponse(@NonNull Call<AlertPageDto> call, @NonNull Response<AlertPageDto> response) {
                if (!call.isCanceled() && response.isSuccessful() && response.body() != null) {
                    lastPage = response.body();
                }
                super.onResponse(call, response);
            }
        });
    }

    @Override
    protected void onCleared() {
        if (inFlight != null) inFlight.cancel();
    }
}
