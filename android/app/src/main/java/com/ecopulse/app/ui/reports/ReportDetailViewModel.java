package com.ecopulse.app.ui.reports;

import android.app.Application;
import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.BitmapUtils;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

/**
 * One report (M3) and, if it has one, its photo (M4). The photo goes through Retrofit, not Glide,
 * because every request needs the X-Device-Id header. Download and decode run on a background thread.
 */
public class ReportDetailViewModel extends AndroidViewModel {

    /** Big enough for a phone screen, small enough to never run out of memory. */
    static final int MAX_PHOTO_SIDE = 1600;

    private final ApiService api;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<UiState<ReportDto>> report = new MutableLiveData<>();
    private final MutableLiveData<UiState<Bitmap>> photo = new MutableLiveData<>();
    private long reportId = -1;
    private Call<ReportDto> reportCall;
    private Call<ResponseBody> photoCall;

    public ReportDetailViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
    }

    @NonNull public LiveData<UiState<ReportDto>> getReport() { return report; }
    /** Null while there is no photo to show (report without one, or not loaded yet). */
    @NonNull public LiveData<UiState<Bitmap>> getPhoto() { return photo; }

    /** Loads the report the first time; after rotation the ViewModel already has it. */
    public void start(long id) {
        if (reportId == id) return;
        reportId = id;
        load();
    }

    /** Also used by Retry. */
    public void load() {
        if (reportCall != null) reportCall.cancel();
        if (photoCall != null) photoCall.cancel();
        photo.setValue(null);
        report.setValue(UiState.loading());
        reportCall = api.getReport(reportId);
        reportCall.enqueue(new RetrofitCallback<ReportDto>(report) {
            @Override
            public void onResponse(@NonNull Call<ReportDto> call, @NonNull Response<ReportDto> response) {
                super.onResponse(call, response);
                ReportDto body = response.body();
                if (!call.isCanceled() && response.isSuccessful() && body != null && body.hasPhoto()) {
                    loadPhoto(body.getId());
                }
            }
        });
    }

    private void loadPhoto(long id) {
        Call<ResponseBody> call = api.getReportPhoto(id);
        photoCall = call;
        photo.setValue(UiState.loading());
        executor.execute(() -> {
            try {
                Response<ResponseBody> response = call.execute();
                if (!response.isSuccessful()) {
                    photo.postValue(UiState.error(ErrorParser.fromResponse(response)));
                    return;
                }
                byte[] bytes;
                try (ResponseBody body = response.body()) {
                    if (body == null) {
                        photo.postValue(UiState.error(unknown()));
                        return;
                    }
                    bytes = body.bytes();
                }
                Bitmap bitmap = BitmapUtils.decodeBytes(bytes, MAX_PHOTO_SIDE);
                if (call.isCanceled()) return;
                photo.postValue(bitmap != null ? UiState.success(bitmap) : UiState.error(unknown()));
            } catch (IOException e) {
                if (!call.isCanceled()) photo.postValue(UiState.error(ErrorParser.fromThrowable(e)));
            }
        });
    }

    private static AppError unknown() {
        return new AppError(AppError.CODE_UNKNOWN, ErrorParser.MSG_UNKNOWN, 0, null);
    }

    @Override
    protected void onCleared() {
        if (reportCall != null) reportCall.cancel();
        if (photoCall != null) photoCall.cancel();
        executor.shutdownNow();
    }
}
