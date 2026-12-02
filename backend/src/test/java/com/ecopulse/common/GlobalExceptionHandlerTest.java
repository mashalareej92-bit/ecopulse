package com.ecopulse.common;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Error mapping for cases no real endpoint covers yet. The probe controllers below are nested in a
 * test class, so component scanning skips them; only this test loads them, via @Import.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({GlobalExceptionHandlerTest.ProbeController.class, GlobalExceptionHandlerTest.ValidatedProbeController.class})
class GlobalExceptionHandlerTest {

    /** Spring MVC built-in method validation -> HandlerMethodValidationException. */
    @RestController
    static class ProbeController {
        @GetMapping("/test/probe")
        Map<String, Integer> probe(@RequestParam @Min(1) @Max(168) int hours) {
            return Map.of("hours", hours);
        }
    }

    /** Class-level @Validated -> AOP method validation -> ConstraintViolationException. */
    @RestController
    @Validated
    static class ValidatedProbeController {
        @GetMapping("/test/validated-probe")
        public Map<String, Integer> probe(@RequestParam @Min(1) @Max(168) int hours) {
            return Map.of("hours", hours);
        }
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void wrongMethod_returns405() throws Exception {
        mvc.perform(post("/api/v1/stations"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.path").value("/api/v1/stations"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void probe_validParam_returns200() throws Exception {
        mvc.perform(get("/test/probe").param("hours", "24"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hours").value(24));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/test/probe", "/test/validated-probe"})
    void missingParam_returns400WithFieldError(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("hours"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("is required"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/test/probe", "/test/validated-probe"})
    void typeMismatch_returns400WithFieldError(String path) throws Exception {
        mvc.perform(get(path).param("hours", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("hours"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be a number"));
    }

    // 0 and 169 sit just outside the allowed range 1-168.
    @ParameterizedTest
    @ValueSource(strings = {"0", "169"})
    void outOfRange_builtInValidation_returns400WithFieldError(String hours) throws Exception {
        mvc.perform(get("/test/probe").param("hours", hours))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("hours"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "169"})
    void outOfRange_validatedClass_returns400WithFieldError(String hours) throws Exception {
        mvc.perform(get("/test/validated-probe").param("hours", hours))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("hours"));
    }
}
