package com.ecopulse.app.network;

import android.content.Context;

import androidx.annotation.NonNull;

import com.ecopulse.app.BuildConfig;
import com.ecopulse.app.core.DeviceIdStore;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Process-wide Retrofit instance. Base URL comes from BuildConfig.API_BASE_URL
 * (local.properties "api.baseUrl", default http://10.0.2.2:8080/api/v1/).
 */
public final class ApiClient {

    private static volatile ApiClient instance;

    private final ApiService service;

    private ApiClient(Context appContext) {
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(BuildConfig.DEBUG
                ? HttpLoggingInterceptor.Level.BODY
                : HttpLoggingInterceptor.Level.NONE);

        OkHttpClient okHttp = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                // Device id first, so the logger shows the header that is really sent.
                .addInterceptor(new DeviceIdInterceptor(new DeviceIdStore(appContext)))
                .addInterceptor(logging)
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .client(okHttp)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        service = retrofit.create(ApiService.class);
    }

    @NonNull
    public static ApiClient getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (ApiClient.class) {
                if (instance == null) {
                    instance = new ApiClient(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    @NonNull
    public ApiService getService() {
        return service;
    }
}
