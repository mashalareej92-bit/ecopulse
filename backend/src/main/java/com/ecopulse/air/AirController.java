package com.ecopulse.air;

import com.ecopulse.user.CurrentUser;
import com.ecopulse.user.User;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/air")
public class AirController {

    private final AirService airService;

    public AirController(AirService airService) {
        this.airService = airService;
    }

    // Q1. Without stationId the user's home station is used.
    @GetMapping("/latest")
    public AirReadingDto getLatest(@CurrentUser User user,
                                   @RequestParam(required = false) Long stationId) {
        return airService.getLatest(user, stationId);
    }

    // Q2. A bad "hours" becomes 400 VALIDATION_FAILED in GlobalExceptionHandler (HandlerMethodValidationException).
    @GetMapping("/history")
    public List<AirReadingDto> getHistory(@CurrentUser User user,
                                          @RequestParam(required = false) Long stationId,
                                          @RequestParam(defaultValue = "24")
                                          @Min(value = 1, message = "must be between 1 and 168")
                                          @Max(value = 168, message = "must be between 1 and 168") int hours) {
        return airService.getHistory(user, stationId, hours);
    }
}
