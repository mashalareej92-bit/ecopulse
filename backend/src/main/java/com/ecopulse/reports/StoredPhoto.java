package com.ecopulse.reports;

/** A photo read back from storage: its bytes and image/jpeg or image/png. */
public record StoredPhoto(byte[] bytes, String contentType) {
}
