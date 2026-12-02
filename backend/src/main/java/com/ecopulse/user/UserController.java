package com.ecopulse.user;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // @CurrentUser comes from X-Device-Id (see CurrentUserArgumentResolver). It is always the
    // FIRST parameter, so a missing header is reported before the body is validated.
    @GetMapping("/me")
    public UserDto getMe(@CurrentUser User user) {
        return userService.getProfile(user);
    }

    // PUT, not POST: it replaces the whole settings block, and repeating it gives the same result.
    @PutMapping("/me/settings")
    public UserDto updateSettings(@CurrentUser User user,
                                  @Valid @RequestBody UpdateSettingsRequest request) {
        return userService.updateSettings(user, request);
    }
}
