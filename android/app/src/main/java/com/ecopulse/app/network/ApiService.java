package com.ecopulse.app.network;

import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.RainwaterRequest;
import com.ecopulse.app.network.dto.RainwaterResponse;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.UpdateSettingsRequest;
import com.ecopulse.app.network.dto.UserDto;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** Retrofit description of the backend (docs/api-contract.md). Paths are relative to API_BASE_URL. */
public interface ApiService {

    /** S1: all stations. No X-Device-Id needed. */
    @GET("stations")
    Call<List<StationDto>> getStations();

    /** U1: this device's profile; the backend creates it on the first call. */
    @GET("users/me")
    Call<UserDto> getMe();

    /** U2: replace this device's settings. */
    @PUT("users/me/settings")
    Call<UserDto> updateSettings(@Body UpdateSettingsRequest request);

    /** R1: calculate harvestable rainwater; the backend also saves it to this device's history. */
    @POST("rainwater/calculate")
    Call<RainwaterResponse> calculateRainwater(@Body RainwaterRequest request);

    /**
     * M1: new pollution report. data = CreateReportRequest as JSON with Content-Type application/json;
     * photo = optional JPEG/PNG part named "photo" (null to send none).
     */
    @Multipart
    @POST("reports")
    Call<ReportDto> createReport(@Part("data") RequestBody data, @Nullable @Part MultipartBody.Part photo);

    /** M2: reports of the last {@code days} days (1-365), newest first. */
    @GET("reports")
    Call<List<ReportDto>> getReports(@Query("days") int days);

    /** M3: one report; 404 if it does not exist. */
    @GET("reports/{id}")
    Call<ReportDto> getReport(@Path("id") long id);

    /** M4: the report's photo bytes (image/jpeg or image/png); 404 if there is none. */
    @GET("reports/{id}/photo")
    Call<ResponseBody> getReportPhoto(@Path("id") long id);
}
