package com.ecopulse.air;

import com.ecopulse.common.EnvironmentalReading;
import com.ecopulse.station.Station;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Current air quality from the free Open-Meteo Air Quality API (CAMS model, no API key), all stations in
 * one request. Data: Open-Meteo.com (CAMS), CC BY 4.0. Throws on timeout, HTTP error or an unexpected body.
 *
 * Units: Open-Meteo sends pm2_5 and pm10 in µg/m³, the unit of air_reading, so nothing is converted;
 * values are only rounded to the column's 1 decimal. The gases and us_aqi are requested but not stored.
 */
@Component
public class OpenMeteoAirSource implements AirDataSource {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    private static final String CURRENT =
            "pm2_5,pm10,nitrogen_dioxide,ozone,carbon_monoxide,sulphur_dioxide,us_aqi";
    /** The classifier's valid range (docs/thresholds.md). */
    private static final BigDecimal MAX_VALUE = new BigDecimal("1000");

    private final RestClient restClient;

    public OpenMeteoAirSource(RestClient.Builder builder, AirSettings settings) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);
        this.restClient = builder.baseUrl(settings.getBaseUrl()).requestFactory(factory).build();
    }

    @Override
    public List<AirSample> fetch(List<Station> stations) {
        String latitudes = stations.stream().map(s -> s.getLatitude().toPlainString())
                .collect(Collectors.joining(","));
        String longitudes = stations.stream().map(s -> s.getLongitude().toPlainString())
                .collect(Collectors.joining(","));
        JsonNode body = restClient.get()
                .uri(uri -> uri.path("/v1/air-quality")
                        .queryParam("latitude", latitudes)
                        .queryParam("longitude", longitudes)
                        .queryParam("current", CURRENT)
                        .queryParam("timezone", "UTC")
                        .build())
                .retrieve()
                .body(JsonNode.class);
        return parse(body, stations);
    }

    /** Several locations come back as an array in request order, a single one as a plain object. */
    static List<AirSample> parse(JsonNode body, List<Station> stations) {
        int locations = body == null ? 0 : body.isArray() ? body.size() : body.has("current") ? 1 : 0;
        if (locations != stations.size()) {
            throw new IllegalStateException("Open-Meteo returned " + locations + " locations for "
                    + stations.size() + " stations");
        }
        List<AirSample> samples = new ArrayList<>();
        for (int i = 0; i < stations.size(); i++) {
            JsonNode current = (body.isArray() ? body.get(i) : body).path("current");
            Instant time = time(current.path("time"));
            BigDecimal pm25 = value(current.path("pm2_5"));
            BigDecimal pm10 = value(current.path("pm10"));
            if (time != null && pm25 != null && pm10 != null) {
                samples.add(new AirSample(stations.get(i), pm25, pm10, time, EnvironmentalReading.SOURCE_LIVE));
            }
        }
        return samples;
    }

    /** "2026-12-08T17:00" in UTC (we ask for timezone=UTC); null if absent or unreadable. */
    private static Instant time(JsonNode node) {
        if (!node.isTextual()) {
            return null;
        }
        try {
            return LocalDateTime.parse(node.asText()).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Null when missing, not a number, or outside 0 to 1000. */
    private static BigDecimal value(JsonNode node) {
        if (!node.isNumber()) {
            return null;
        }
        BigDecimal value = node.decimalValue().setScale(1, RoundingMode.HALF_UP);
        return value.signum() < 0 || value.compareTo(MAX_VALUE) > 0 ? null : value;
    }
}
