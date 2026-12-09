package com.ecopulse.app.network;

import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.AirReadingDto;
import com.ecopulse.app.network.dto.AlertPageDto;
import com.ecopulse.app.network.dto.PlantationLogDto;
import com.ecopulse.app.network.dto.PlantationLogRequest;
import com.ecopulse.app.network.dto.RainwaterRequest;
import com.ecopulse.app.network.dto.RecommendationsDto;
import com.ecopulse.app.network.dto.RegionDto;
import com.ecopulse.app.network.dto.RainwaterResponse;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.UnreadCountDto;
import com.ecopulse.app.network.dto.UpdateSettingsRequest;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.network.dto.WaterReadingDto;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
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

    /** Q1: newest air reading at the station; 404 if it has none yet. */
    @GET("air/latest")
    Call<AirReadingDto> getAirLatest(@Query("stationId") long stationId);

    /** Q2: air readings of the last {@code hours} hours (1-168), oldest first. */
    @GET("air/history")
    Call<List<AirReadingDto>> getAirHistory(@Query("stationId") long stationId, @Query("hours") int hours);

    /** W1: newest water reading at the station; 404 if it has none yet. */
    @GET("water/latest")
    Call<WaterReadingDto> getWaterLatest(@Query("stationId") long stationId);

    /** W2: water readings of the last {@code hours} hours (1-168), oldest first. */
    @GET("water/history")
    Call<List<WaterReadingDto>> getWaterHistory(@Query("stationId") long stationId, @Query("hours") int hours);

    /** L1: this device's alerts, newest first (page from 0, size 1-100). */
    @GET("alerts")
    Call<AlertPageDto> getAlerts(@Query("unreadOnly") boolean unreadOnly, @Query("page") int page,
                                 @Query("size") int size);

    /** L2: number of unread alerts. */
    @GET("alerts/unread-count")
    Call<UnreadCountDto> getUnreadAlertCount();

    /** L3: mark one alert as read (204). 404 if it does not exist or is not this device's. */
    @PATCH("alerts/{id}/read")
    Call<Void> markAlertRead(@Path("id") long id);

    /** L4: mark all of this device's alerts as read (204). */
    @PATCH("alerts/read-all")
    Call<Void> markAllAlertsRead();

    /** P1: the planting regions. */
    @GET("plantation/regions")
    Call<List<RegionDto>> getPlantationRegions();

    /** P2: species for a region; a null season is left out, and the server picks the current or next one. */
    @GET("plantation/recommendations")
    Call<RecommendationsDto> getRecommendations(@Query("region") String region,
                                                @Nullable @Query("season") String season,
                                                @Nullable @Query("soil") String soil);

    /** P3: record a planting. */
    @POST("plantation/logs")
    Call<PlantationLogDto> createPlantationLog(@Body PlantationLogRequest request);
}
