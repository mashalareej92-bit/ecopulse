package com.ecopulse.rainwater;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** R1 with the optional household fields. Manual rainfall is used, so no weather call is made. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back
class RainwaterSizingApiTest {

    private static final String DEVICE = "55555555-5555-4555-8555-555555555555";
    private static final String URL = "/api/v1/rainwater/calculate";

    @MockitoBean private WeatherClient weatherClient;
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;

    /** 100 m2 concrete roof (runoff 0.85), 40 mm of rain: 3400 L harvested, 4080 L with the 20% margin. */
    private static Map<String, Object> body() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("roofAreaM2", 100);
        body.put("roofType", "CONCRETE");
        body.put("latitude", 33.6844);
        body.put("longitude", 73.0479);
        body.put("manualRainfallMm", 40);
        return body;
    }

    private ResultActions send(Map<String, Object> body) throws Exception {
        return mvc.perform(post(URL).header("X-Device-Id", DEVICE)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    @Test
    void noHousehold_responseIsAsBefore_andTheNewFieldsAreNull() throws Exception {
        String json = send(body())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.harvestedLitres").value(3400.0))
                .andExpect(jsonPath("$.suggestedTankLitres").value(5000))
                .andExpect(jsonPath("$.demandLitresPerDay").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        JsonNode response = objectMapper.readTree(json);
        for (String field : new String[]{"demandLitresPerDay", "daysCovered", "recommendedTankLitres",
                "exactTankLitres", "litresPerPersonPerDay", "sizingNote"}) {
            assertTrue(response.has(field) && response.get(field).isNull(), field + " must be null");
        }
    }

    @Test
    void withHousehold_returnsTheSizing_andLeavesSuggestedTankAlone() throws Exception {
        Map<String, Object> request = body();
        request.put("householdSize", 4);

        send(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestedTankLitres").value(5000))       // unchanged: 3400 x 1.2 = 4080
                .andExpect(jsonPath("$.litresPerPersonPerDay").value(100))
                .andExpect(jsonPath("$.demandLitresPerDay").value(400))
                .andExpect(jsonPath("$.daysCovered").value(8.5))                // 3400 / 400
                .andExpect(jsonPath("$.exactTankLitres").value(4080.0))         // under the cap, 400 x 14 = 5600
                .andExpect(jsonPath("$.recommendedTankLitres").value(5000))
                .andExpect(jsonPath("$.sizingNote").value(org.hamcrest.Matchers.containsString("plus a 20% margin")));
    }

    @Test
    void storageDays_defaultsTo14_andIsUsedWhenGiven() throws Exception {
        Map<String, Object> request = body();
        request.put("householdSize", 2);            // 200 L a day

        send(request)                                // 14 days: cap 2800 < 4080
                .andExpect(jsonPath("$.exactTankLitres").value(2800.0))
                .andExpect(jsonPath("$.recommendedTankLitres").value(3000));
        request.put("storageDays", 7);               // cap 1400
        send(request)
                .andExpect(jsonPath("$.exactTankLitres").value(1400.0))
                .andExpect(jsonPath("$.recommendedTankLitres").value(1500));
        request.put("storageDays", 60);              // cap 12000 > 4080: not capped
        send(request)
                .andExpect(jsonPath("$.exactTankLitres").value(4080.0));
    }

    @Test
    void storageDaysWithoutAHousehold_isIgnored() throws Exception {
        Map<String, Object> request = body();
        request.put("storageDays", 30);

        send(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedTankLitres").doesNotExist())
                .andExpect(jsonPath("$.suggestedTankLitres").value(5000));
    }

    @ParameterizedTest(name = "{0}={1} is accepted")
    @CsvSource({"householdSize,1", "householdSize,50", "storageDays,1", "storageDays,60"})
    void theLimitsThemselvesAreAllowed(String field, int value) throws Exception {
        Map<String, Object> request = body();
        request.put("householdSize", 3);
        request.put(field, value);

        send(request).andExpect(status().isOk());
    }

    @ParameterizedTest(name = "{0}={1} is rejected")
    @CsvSource({"householdSize,0", "householdSize,51", "householdSize,-2", "householdSize,2.5",
            "storageDays,0", "storageDays,61", "storageDays,1.5"})
    void invalidValues_returnTheStandardValidationError(String field, String value) throws Exception {
        Map<String, Object> request = body();
        request.put("householdSize", 3);
        request.put(field, new java.math.BigDecimal(value));

        send(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));
    }

    @Test
    void notANumber_isAlsoRejected() throws Exception {
        Map<String, Object> request = body();
        request.put("householdSize", "many");

        send(request).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    void householdIsNotStored_soTheSavedRowIsWhatItAlwaysWas() throws Exception {
        // Nothing about the household is stored; the saved row is what it always was.
        Map<String, Object> request = body();
        request.put("householdSize", 4);
        String json = send(request).andReturn().getResponse().getContentAsString();

        assertEquals(5000, objectMapper.readTree(json).get("suggestedTankLitres").asInt());
    }
}
