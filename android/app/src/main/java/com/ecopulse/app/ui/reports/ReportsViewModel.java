package com.ecopulse.app.ui.reports;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.util.List;

import retrofit2.Call;

/** Reports list state: M2 for the last 30 days. Reloaded by the screen in onResume. */
public class ReportsViewModel extends AndroidViewModel {

    static final int DAYS = 30;

    private final ApiService api;
    private final MutableLiveData<UiState<List<ReportDto>>> reports = new MutableLiveData<>();
    private Call<List<ReportDto>> inFlight;
    private boolean scrollToTop;

    public ReportsViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
    }

    @NonNull public LiveData<UiState<List<ReportDto>>> getReports() { return reports; }

    /** Also used by Retry. A newer load replaces one still running. */
    public void load() {
        if (inFlight != null) inFlight.cancel();
        inFlight = RetrofitCallback.enqueue(api.getReports(DAYS), reports);
    }

    /** After a new report is submitted, the next list shown should start at the top (newest). */
    public void requestScrollToTop() { scrollToTop = true; }

    /** True once after requestScrollToTop(). */
    public boolean consumeScrollToTop() {
        boolean value = scrollToTop;
        scrollToTop = false;
        return value;
    }

    @Override
    protected void onCleared() {
        if (inFlight != null) inFlight.cancel();
    }
}
