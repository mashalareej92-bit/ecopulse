package com.ecopulse.user;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private static final String DEVICE_HEADER = "X-Device-Id";

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // required = false: a missing header is reported by our own DeviceIdException (MISSING_DEVICE_ID),
    // not by Spring's default error.
    @GetMapping("/me")
    public UserDto getMe(@RequestHeader(value = DEVICE_HEADER, required = false) String deviceId) {
        return userService.getProfile(deviceId);
    }

    // PUT, not POST: it replaces the whole settings block, and repeating it gives the same result.
    @PutMapping("/me/settings")
    public UserDto updateSettings(@RequestHeader(value = DEVICE_HEADER, required = false) String deviceId,
                                  @Valid @RequestBody UpdateSettingsRequest request) {
        return userService.updateSettings(deviceId, request);
    }
}