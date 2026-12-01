package com.ecopulse.user;

import com.ecopulse.common.DeviceIdException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class CurrentUserResolver {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private final UserRepository userRepository;

    public CurrentUserResolver(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** Validates the X-Device-Id header value, then finds or creates the matching user. */
    public User resolve(String deviceIdHeader) {
        String deviceId = validate(deviceIdHeader);
        return userRepository.findByDeviceId(deviceId)
                .orElseGet(() -> createUser(deviceId));
    }

    private String validate(String value) {
        if (value == null || value.isBlank()) {
            throw DeviceIdException.missing();
        }
        String trimmed = value.trim();
        if (!UUID_PATTERN.matcher(trimmed).matches()) {
            throw DeviceIdException.invalid();
        }
        return trimmed.toLowerCase();
    }

    private User createUser(String deviceId) {
        try {
            return userRepository.saveAndFlush(new User(deviceId));
        } catch (DataIntegrityViolationException e) {
            // Two first requests with the same new ID arrived together; the other one won. Read its row.
            return userRepository.findByDeviceId(deviceId).orElseThrow(() -> e);
        }
    }
}