package com.ecopulse.app.ui.reports;

import android.app.Application;
import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.BitmapUtils;
import com.ecopulse.app.ui.common.ImageDownscale;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;
import com.google.gson.Gson;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;

/**
 * New-report form state: inputs as typed, the prepared photo, field errors and the M1 result.
 * Everything lives here so rotation keeps it. The photo is shrunk once, when it is picked.
 */
public class NewReportViewModel extends AndroidViewModel {

    /** Islamabad, used until the user types or fetches another location. */
    static final String DEFAULT_LATITUDE = "33.6844";
    static final String DEFAULT_LONGITUDE = "73.0479";

    static final int MAX_PHOTO_SIDE = 1600;
    static final int JPEG_QUALITY = 85;
    static final int THUMBNAIL_SIDE = 480;
    /** Backend limit is 5 MB; stay well under it. */
    static final long MAX_PHOTO_BYTES = 4L * 1024 * 1024;

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final MediaType JPEG = MediaType.get("image/jpeg");

    /** A picked photo after shrinking: the bytes to upload and a small preview. */
    public static final class PreparedPhoto {
        final byte[] jpeg;
        final Bitmap thumbnail;

        PreparedPhoto(byte[] jpeg, Bitmap thumbnail) {
            this.jpeg = jpeg;
            this.thumbnail = thumbnail;
        }

        public Bitmap getThumbnail() { return thumbnail; }
    }

    private final ApiService api;
    private final ContentResolver contentResolver;
    private final Gson gson = new Gson();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final MutableLiveData<UiState<ReportDto>> result = new MutableLiveData<>();
    private final MutableLiveData<Map<String, ReportInputValidator.Problem>> inputErrors =
            new MutableLiveData<>(Collections.emptyMap());
    private final MutableLiveData<PreparedPhoto> photo = new MutableLiveData<>();
    private final MutableLiveData<Boolean> photoProcessing = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> photoFailed = new MutableLiveData<>(false);
    private Call<ReportDto> inFlight;
    // Counts picks/removals; read on the worker thread to drop results of an outdated pick.
    private volatile int photoRequest;

    // Form inputs exactly as typed.
    private String category;
    private String description = "";
    private String latitude = DEFAULT_LATITUDE;
    private String longitude = DEFAULT_LONGITUDE;

    public NewReportViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
        contentResolver = application.getContentResolver();
    }

    @NonNull public LiveData<UiState<ReportDto>> getResult() { return result; }
    @NonNull public LiveData<Map<String, ReportInputValidator.Problem>> getInputErrors() { return inputErrors; }
    /** Null when no photo is attached. */
    @NonNull public LiveData<PreparedPhoto> getPhoto() { return photo; }
    @NonNull public LiveData<Boolean> getPhotoProcessing() { return photoProcessing; }
    /** True when the last picked image could not be read; cleared by photoFailureShown(). */
    @NonNull public LiveData<Boolean> getPhotoFailed() { return photoFailed; }

    /** Shrinks the picked image off the main thread: longest side 1600 px, JPEG quality 85. */
    public void setPhoto(@NonNull Uri uri) {
        int request = ++photoRequest;
        photoProcessing.setValue(true);
        executor.execute(() -> {
            PreparedPhoto prepared = prepare(uri);
            if (request != photoRequest) return; // a newer pick or Remove came in meanwhile
            photoProcessing.postValue(false);
            if (prepared == null) {
                photoFailed.postValue(true);
            } else {
                photo.postValue(prepared);
            }
        });
    }

    public void removePhoto() {
        photoRequest++;
        photoProcessing.setValue(false);
        photo.setValue(null);
    }

    public void photoFailureShown() { photoFailed.setValue(false); }

    @Nullable
    private PreparedPhoto prepare(Uri uri) {
        Bitmap bitmap = BitmapUtils.decodeUri(contentResolver, uri, MAX_PHOTO_SIDE);
        if (bitmap == null) return null;
        try {
            byte[] jpeg = BitmapUtils.toJpeg(bitmap, JPEG_QUALITY, MAX_PHOTO_BYTES);
            int[] size = ImageDownscale.scaledSize(bitmap.getWidth(), bitmap.getHeight(), THUMBNAIL_SIDE);
            Bitmap thumbnail = Bitmap.createScaledBitmap(bitmap, size[0], size[1], true);
            if (thumbnail != bitmap) bitmap.recycle();
            return new PreparedPhoto(jpeg, thumbnail);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    /** Validates; only if valid, sends M1. Ignored while a submit is already running (no duplicates). */
    public void submit() {
        UiState<ReportDto> current = result.getValue();
        if (current != null && current.getStatus() == UiState.Status.LOADING) return;

        ReportInputValidator.Result check =
                ReportInputValidator.validate(category, description, latitude, longitude);
        inputErrors.setValue(check.getErrors());
        if (!check.isValid()) return;

        RequestBody data = RequestBody.create(gson.toJson(check.getRequest()), JSON);
        PreparedPhoto attached = photo.getValue();
        MultipartBody.Part photoPart = attached == null ? null
                : MultipartBody.Part.createFormData("photo", "photo.jpg", RequestBody.create(attached.jpeg, JPEG));

        // setValue, not postValue: LOADING is visible at once, so a double tap cannot send twice.
        result.setValue(UiState.loading());
        inFlight = api.createReport(data, photoPart);
        inFlight.enqueue(new RetrofitCallback<>(result));
    }

    @Nullable public String getCategory() { return category; }
    public void setCategory(@Nullable String value) { category = value; }
    public String getDescription() { return description; }
    public void setDescription(String value) { description = value; }
    public String getLatitude() { return latitude; }
    public void setLatitude(String value) { latitude = value; }
    public String getLongitude() { return longitude; }
    public void setLongitude(String value) { longitude = value; }

    @Override
    protected void onCleared() {
        if (inFlight != null) inFlight.cancel();
        executor.shutdownNow();
    }
}
