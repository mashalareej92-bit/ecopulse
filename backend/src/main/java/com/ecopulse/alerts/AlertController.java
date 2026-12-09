package com.ecopulse.alerts;

import com.ecopulse.common.PageResponse;
import com.ecopulse.user.CurrentUser;
import com.ecopulse.user.User;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** L1 to L4. */
@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    // L1
    @GetMapping
    public PageResponse<AlertDto> getAlerts(@CurrentUser User user,
                                            @RequestParam(defaultValue = "false") boolean unreadOnly,
                                            @RequestParam(defaultValue = "0")
                                            @Min(value = 0, message = "must be 0 or greater") int page,
                                            @RequestParam(defaultValue = "20")
                                            @Min(value = 1, message = "must be between 1 and 100")
                                            @Max(value = 100, message = "must be between 1 and 100") int size) {
        return alertService.getAlerts(user, unreadOnly, page, size);
    }

    // L2
    @GetMapping("/unread-count")
    public UnreadCountDto getUnreadCount(@CurrentUser User user) {
        return alertService.getUnreadCount(user);
    }

    // L3. PATCH, not PUT: it changes one field. A non-numeric id is a 400 from GlobalExceptionHandler.
    @PatchMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@CurrentUser User user, @PathVariable Long id) {
        alertService.markRead(user, id);
    }

    // L4
    @PatchMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(@CurrentUser User user) {
        alertService.markAllRead(user);
    }
}
