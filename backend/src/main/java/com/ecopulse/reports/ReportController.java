package com.ecopulse.reports;

import com.ecopulse.user.CurrentUser;
import com.ecopulse.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    // M1. @CurrentUser first, so a missing X-Device-Id is reported before the parts are validated.
    // "data" must be sent with Content-Type application/json; "photo" is optional.
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ReportDto create(@CurrentUser User user,
                            @Valid @RequestPart("data") ReportRequest data,
                            @RequestPart(value = "photo", required = false) MultipartFile photo) {
        return reportService.create(user, data, photo);
    }

    // M2. The four bounds are all-or-nothing; ReportService checks that and min <= max.
    @GetMapping
    public List<ReportDto> list(@CurrentUser User user,
                                @RequestParam(defaultValue = "30")
                                @Min(value = 1, message = "must be between 1 and 365")
                                @Max(value = 365, message = "must be between 1 and 365") int days,
                                @RequestParam(required = false)
                                @DecimalMin(value = "-90", message = "must be between -90 and 90")
                                @DecimalMax(value = "90", message = "must be between -90 and 90") BigDecimal minLat,
                                @RequestParam(required = false)
                                @DecimalMin(value = "-90", message = "must be between -90 and 90")
                                @DecimalMax(value = "90", message = "must be between -90 and 90") BigDecimal maxLat,
                                @RequestParam(required = false)
                                @DecimalMin(value = "-180", message = "must be between -180 and 180")
                                @DecimalMax(value = "180", message = "must be between -180 and 180") BigDecimal minLon,
                                @RequestParam(required = false)
                                @DecimalMin(value = "-180", message = "must be between -180 and 180")
                                @DecimalMax(value = "180", message = "must be between -180 and 180") BigDecimal maxLon) {
        return reportService.list(days, minLat, maxLat, minLon, maxLon);
    }

    // M3. Reports are public; the header is still required, as on every endpoint except S1.
    @GetMapping("/{id}")
    public ReportDto get(@CurrentUser User user, @PathVariable Long id) {
        return reportService.get(id);
    }

    // M4. Content-Type comes from the stored file's real type (image/jpeg or image/png).
    @GetMapping("/{id}/photo")
    public ResponseEntity<byte[]> getPhoto(@CurrentUser User user, @PathVariable Long id) {
        StoredPhoto photo = reportService.getPhoto(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .contentLength(photo.bytes().length)
                .body(photo.bytes());
    }
}
