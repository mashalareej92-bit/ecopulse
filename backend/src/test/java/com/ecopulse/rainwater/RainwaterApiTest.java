package com.ecopulse.rainwater;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back
class RainwaterApiTest {

    private static final String DEVICE = "44444444-4444-4444-4444-444444444444";
    private static final String HEADER = "X-Device-Id";
    private static final String URL = "/api/v1/rainwater/calculate";
    private static final String FORMULA = "Harvested water (L) = Rainfall (mm) x Roof area (m2) x Runoff factor";

    // Replaces OpenMeteoClient: tests never use the internet.
    @MockitoBean private WeatherClient weatherClient;

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ForecastCache forecastCache;
    @Autowired private RainwaterCalculationRepository repository;

    @BeforeEach
    void emptyCache() {
        forecastCache.clear();
    }

    /** Islamabad, 100 m2 concrete roof: a valid body each test can change one field of. */
    private static Map<String, Object> validBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("roofAreaM2", 100);
        body.put("roofType", "CONCRETE");
        body.put("latitude", 33.6844);
        body.put("longitude", 73.0479);
        return body;
    }

    private ResultActions postBody(Map<String, Object> body) throws Exception {
        return mvc.perform(post(URL).header(HEADER, DEVICE)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    @Test
    void forecast_success_calculatesSavesAndReturnsContractShape() throws Exception {
        when(weatherClient.fetchDailyRainfall(33.6844, 73.0479, 7)).thenReturn(new ForecastResult(List.of(
                new DailyRainfall(LocalDate.of(2026, 12, 7), new BigDecimal("5.0")),
                new DailyRainfall(LocalDate.of(2026, 12, 8), BigDecimal.ZERO),
                new DailyRainfall(LocalDate.of(2026, 12, 9), new BigDecimal("15.0")))));
        long before = repository.count();

        // 20 mm x 100 m2 x 0.85 = 1700 L; x 1.2 = 2040 -> 3000 L tank.
        String json = postBody(validBody())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.rainfallMm").value(20.0))
                .andExpect(jsonPath("$.dailyRainfall.length()").value(3))
                .andExpect(jsonPath("$.dailyRainfall[0].date").value("2026-12-07"))
                .andExpect(jsonPath("$.dailyRainfall[0].mm").value(5.0))
                .andExpect(jsonPath("$.runoffFactor").value(0.85))
                .andExpect(jsonPath("$.harvestedLitres").value(1700.0))
                .andExpect(jsonPath("$.suggestedTankLitres").value(3000))
                .andExpect(jsonPath("$.rainfallSource").value("FORECAST"))
                .andExpect(jsonPath("$.forecastFetchedAt").value(notNullValue()))
                .andExpect(jsonPath("$.formula").value(FORMULA))
                .andReturn().getResponse().getContentAsString();

        assertEquals(before + 1, repository.count());
        Long id = objectMapper.readTree(json).get("id").asLong();
        RainwaterCalculation saved = repository.findById(id).orElseThrow();
        assertEquals(RainfallSource.FORECAST, saved.getRainfallSource());
        assertEquals(7, saved.getForecastDays());
        assertEquals(0, new BigDecimal("1700.0").compareTo(saved.getHarvestedLitres()));
    }

    @Test
    void secondCall_sameLocation_isCached() throws Exception {
        when(weatherClient.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt())).thenReturn(new ForecastResult(
                List.of(new DailyRainfall(LocalDate.of(2026, 12, 7), new BigDecimal("2.0")))));

        postBody(validBody()).andExpect(jsonPath("$.rainfallSource").value("FORECAST"));
        postBody(validBody()).andExpect(status().isOk())
                .andExpect(jsonPath("$.rainfallSource").value("CACHED"))
                .andExpect(jsonPath("$.dailyRainfall.length()").value(1));
    }

    @Test
    void manualRainfall_neverCallsWeather() throws Exception {
        Map<String, Object> body = validBody();
        body.put("roofType", "METAL");
        body.put("manualRainfallMm", 20);

        postBody(body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.rainfallMm").value(20.0))
                .andExpect(jsonPath("$.dailyRainfall.length()").value(0))
                .andExpect(jsonPath("$.runoffFactor").value(0.95))
                .andExpect(jsonPath("$.harvestedLitres").value(1900.0))
                .andExpect(jsonPath("$.suggestedTankLitres").value(3000))
                .andExpect(jsonPath("$.rainfallSource").value("MANUAL"))
                .andExpect(jsonPath("$.forecastFetchedAt").value(nullValue()))
                .andExpect(jsonPath("$.formula").value(FORMULA));

        verify(weatherClient, never()).fetchDailyRainfall(anyDouble(), anyDouble(), anyInt());
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of("roofAreaM2", 0),
                Arguments.of("roofAreaM2", 5001),
                Arguments.of("roofType", "GLASS"),
                Arguments.of("roofType", null),
                Arguments.of("latitude", 91),
                Arguments.of("longitude", -181),
                Arguments.of("forecastDays", 0),
                Arguments.of("forecastDays", 17),
                Arguments.of("manualRainfallMm", -1),
                Arguments.of("manualRainfallMm", 1001));
    }

    @ParameterizedTest(name = "{0}={1} -> 400")
    @MethodSource("invalidFields")
    void validationErrors_name_theField(String field, Object value) throws Exception {
        Map<String, Object> body = validBody();
        body.put(field, value);

        postBody(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));

        verify(weatherClient, never()).fetchDailyRainfall(anyDouble(), anyDouble(), anyInt());
    }

    @Test
    void missingHeader_isReportedBeforeBodyValidation() throws Exception {
        Map<String, Object> body = validBody();
        body.put("roofAreaM2", 0); // invalid on purpose: the header error must still win

        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @Test
    void weatherDown_andNothingCached_returns503() throws Exception {
        when(weatherClient.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt()))
                .thenThrow(new RuntimeException("connect timed out"));
        long before = repository.count();

        postBody(validBody())
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("WEATHER_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value(notNullValue()))
                .andExpect(jsonPath("$.path").value(URL))
                .andExpect(jsonPath("$.fieldErrors.length()").value(0));

        assertEquals(before, repository.count());
    }
}
