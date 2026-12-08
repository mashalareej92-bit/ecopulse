package com.ecopulse.app.network;

import com.ecopulse.app.network.dto.RainwaterRequest;
import com.ecopulse.app.network.dto.RainwaterResponse;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.UpdateSettingsRequest;
import com.ecopulse.app.network.dto.UserDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;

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
}
