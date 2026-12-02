package com.ecopulse.app.network;

import androidx.annotation.NonNull;

import com.ecopulse.app.core.DeviceIdStore;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Adds "X-Device-Id: uuid" to every request (contract section 1),
 * except GET .../stations, which the contract says needs no header.
 */
public class DeviceIdInterceptor implements Interceptor {

    public static final String HEADER = "X-Device-Id";

    private final DeviceIdStore deviceIdStore;

    public DeviceIdInterceptor(@NonNull DeviceIdStore deviceIdStore) {
        this.deviceIdStore = deviceIdStore;
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request request = chain.request();
        if (isPublicStationsList(request)) {
            return chain.proceed(request);
        }
        Request withId = request.newBuilder()
                .header(HEADER, deviceIdStore.getDeviceId())
                .build();
        return chain.proceed(withId);
    }

    static boolean isPublicStationsList(Request request) {
        return "GET".equals(request.method())
                && request.url().encodedPath().endsWith("/stations");
    }
}
