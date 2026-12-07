package com.ecopulse.rainwater;

import com.ecopulse.user.CurrentUser;
import com.ecopulse.user.User;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rainwater")
public class RainwaterController {

    private final RainwaterService rainwaterService;

    public RainwaterController(RainwaterService rainwaterService) {
        this.rainwaterService = rainwaterService;
    }

    // R1. POST, not GET: every call saves a calculation to the user's history.
    // @CurrentUser first, so a missing X-Device-Id is reported before the body is validated.
    @PostMapping("/calculate")
    public RainwaterResponse calculate(@CurrentUser User user,
                                       @Valid @RequestBody RainwaterRequest request) {
        return rainwaterService.calculate(user, request);
    }
}
