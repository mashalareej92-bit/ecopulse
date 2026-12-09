package com.ecopulse.plantation;

import com.ecopulse.user.CurrentUser;
import com.ecopulse.user.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** P1 to P3. The log history (P4) is not part of this version. */
@RestController
@RequestMapping("/api/v1/plantation")
public class PlantationController {

    private final PlantationService plantationService;

    public PlantationController(PlantationService plantationService) {
        this.plantationService = plantationService;
    }

    // P1
    @GetMapping("/regions")
    public List<RegionDto> getRegions(@CurrentUser User user) {
        return plantationService.getRegions();
    }

    // P2. An unknown or missing region, or an unknown season, becomes 400 VALIDATION_FAILED.
    // The rain outlook is added outside the species query's transaction, so a slow forecast
    // never holds a database connection.
    @GetMapping("/recommendations")
    public RecommendationsDto getRecommendations(@CurrentUser User user,
                                                 @RequestParam Region region,
                                                 @RequestParam(required = false) Season season) {
        return plantationService.getRecommendations(region, season)
                .withRainOutlook(plantationService.rainOutlook(user));
    }

    // P3
    @PostMapping("/logs")
    @ResponseStatus(HttpStatus.CREATED)
    public PlantationLogDto createLog(@CurrentUser User user, @Valid @RequestBody PlantationLogRequest request) {
        return plantationService.createLog(user, request);
    }
}
