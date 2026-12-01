package com.ecopulse.common;

public class DeviceIdException extends RuntimeException {

    private final String code;

    private DeviceIdException(String code, String message) {
        super(message);
        this.code = code;
    }

    public static DeviceIdException missing() {
        return new DeviceIdException("MISSING_DEVICE_ID", "X-Device-Id header is required");
    }

    public static DeviceIdException invalid() {
        return new DeviceIdException("INVALID_DEVICE_ID", "X-Device-Id must be a valid UUID");
    }

    public String getCode() {
        return code;
    }
}