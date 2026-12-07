package com.ecopulse.rainwater;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads daily precipitation from the free Open-Meteo forecast API (read-only, no API key).
 * Throws on timeout, HTTP error or an unexpected body; ForecastCache decides what to do then.
 */
@Component
public class OpenMeteoClient implements WeatherClient {

    private static final String BASE_URL = "https://api.open-meteo.com";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final RestClient restClient;

    public OpenMeteoClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT);
        factory.setReadTimeout(TIMEOUT);
        this.restClient = builder.baseUrl(BASE_URL).requestFactory(factory).build();
    }

    @Override
    public ForecastResult fetchDailyRainfall(double lat, double lon, int days) {
        OpenMeteoResponse body = restClient.get()
                .uri(uri -> uri.path("/v1/forecast")
                        .queryParam("latitude", lat)
                        .queryParam("longitude", lon)
                        .queryParam("daily", "precipitation_sum")
                        .queryParam("forecast_days", days)
                        .queryParam("timezone", "UTC")
                        .build())
                .retrieve()
                .body(OpenMeteoResponse.class);

        if (body == null || body.daily() == null || body.daily().time() == null
                || body.daily().precipitationSum() == null
                || body.daily().time().size() != body.daily().precipitationSum().size()) {
            throw new IllegalStateException("Open-Meteo returned an unexpected response");
        }

        List<DailyRainfall> result = new ArrayList<>();
        for (int i = 0; i < body.daily().time().size(); i++) {
            Double mm = body.daily().precipitationSum().get(i);
            // Open-Meteo sends null for a day it has no value for; we count that as no rain.
            BigDecimal value = (mm == null) ? BigDecimal.ZERO : BigDecimal.valueOf(mm);
            result.add(new DailyRainfall(LocalDate.parse(body.daily().time().get(i)), value));
        }
        return new ForecastResult(List.copyOf(result));
    }

    // Only the fields we read from the JSON body.
    record OpenMeteoResponse(Daily daily) {
    }

    record Daily(List<String> time,
                 @JsonProperty("precipitation_sum") List<Double> precipitationSum) {
    }
}
