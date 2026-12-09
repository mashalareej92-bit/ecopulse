package com.ecopulse.app.ui.alerts;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.R;
import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.AlertDto;
import com.ecopulse.app.network.dto.AlertPageDto;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Alerts screen: the newest page of L1, kept so a rotation or a failed reload still shows it, and marking alerts
 * as read (L3, L4) with an optimistic update that is taken back if the call fails.
 */
public class AlertsViewModel extends AndroidViewModel {

    /** The largest page the contract allows; older alerts are only counted. */
    static final int PAGE_SIZE = 100;

    private final ApiService api;
    private final MutableLiveData<UiState<AlertPageDto>> alerts = new MutableLiveData<>();
    @Nullable private AlertPageDto lastPage;
    private Call<AlertPageDto> inFlight;
    private final AlertReadTracker tracker = new AlertReadTracker();
    private final MutableLiveData<Set<Long>> locallyRead = new MutableLiveData<>(Collections.emptySet());
    /** A short message for the user (string resource), shown once. */
    private final MutableLiveData<Integer> message = new MutableLiveData<>();

    public AlertsViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
    }

    @NonNull public LiveData<UiState<AlertPageDto>> getAlerts() { return alerts; }
    @Nullable public AlertPageDto getLastPage() { return lastPage; }
    /** Alerts marked as read here, whether or not the server has confirmed it. */
    @NonNull public LiveData<Set<Long>> getLocallyRead() { return locallyRead; }
    @NonNull public LiveData<Integer> getMessage() { return message; }

    public void consumeMessage() {
        message.setValue(null);
    }

    /** Unread alerts in the list on screen. */
    public int getUnreadCount() {
        return tracker.unreadCount(lastPage == null ? null : lastPage.getItems());
    }

    /** L3, for a tapped row. Already read: nothing happens. */
    public void markRead(@NonNull AlertDto alert) {
        if (!tracker.markRead(alert)) return;
        locallyRead.setValue(tracker.snapshot());
        api.markAlertRead(alert.getId()).enqueue(new MarkCallback(
                Collections.singletonList(alert.getId()), R.string.alerts_mark_failed));
    }

    /** L4. */
    public void markAllRead() {
        List<Long> marked = tracker.markAllRead(lastPage == null ? null : lastPage.getItems());
        if (marked.isEmpty()) return;
        locallyRead.setValue(tracker.snapshot());
        api.markAllAlertsRead().enqueue(new MarkCallback(marked, R.string.alerts_mark_all_failed));
    }

    /** Success changes nothing on screen (it already shows read); a failure takes the marking back. */
    private final class MarkCallback implements Callback<Void> {
        private final List<Long> ids;
        private final int failureMessage;

        MarkCallback(List<Long> ids, int failureMessage) {
            this.ids = ids;
            this.failureMessage = failureMessage;
        }

        @Override
        public void onResponse(@NonNull Call<Void> call, @NonNull Response<Void> response) {
            if (!response.isSuccessful()) failed();
        }

        @Override
        public void onFailure(@NonNull Call<Void> call, @NonNull Throwable t) {
            failed();
        }

        private void failed() {
            tracker.revert(ids);
            locallyRead.setValue(tracker.snapshot());
            message.setValue(failureMessage);
        }
    }

    public void load() {
        if (inFlight != null) inFlight.cancel();
        alerts.setValue(UiState.loading());
        inFlight = api.getAlerts(false, 0, PAGE_SIZE);
        inFlight.enqueue(new RetrofitCallback<AlertPageDto>(alerts) {
            @Override
            public void onResponse(@NonNull Call<AlertPageDto> call, @NonNull Response<AlertPageDto> response) {
                if (!call.isCanceled() && response.isSuccessful() && response.body() != null) {
                    lastPage = response.body();
                    tracker.sync(lastPage.getItems());
                    locallyRead.setValue(tracker.snapshot());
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
