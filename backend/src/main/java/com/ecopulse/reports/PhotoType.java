package com.ecopulse.reports;

import java.util.Arrays;
import java.util.Optional;

/**
 * The two photo formats M1 accepts. The type is decided by the file's first bytes (its "magic
 * number"), never by the file name or the Content-Type the client declares, which are easy to fake.
 */
public enum PhotoType {

    JPEG("image/jpeg", ".jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    // The full 8-byte PNG signature: 89 50 4E 47 0D 0A 1A 0A.
    PNG("image/png", ".png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

    private final String contentType;
    private final String extension;
    private final byte[] magic;

    PhotoType(String contentType, String extension, byte[] magic) {
        this.contentType = contentType;
        this.extension = extension;
        this.magic = magic;
    }

    public String contentType() { return contentType; }
    public String extension() { return extension; }

    /** JPEG or PNG if the bytes start with its signature, otherwise empty. */
    public static Optional<PhotoType> detect(byte[] bytes) {
        return Arrays.stream(values()).filter(t -> t.matches(bytes)).findFirst();
    }

    /** The type for a stored file name's extension (".jpg" / ".png"), otherwise empty. */
    public static Optional<PhotoType> fromFileName(String name) {
        return Arrays.stream(values()).filter(t -> name.endsWith(t.extension)).findFirst();
    }

    private boolean matches(byte[] bytes) {
        if (bytes == null || bytes.length < magic.length) return false;
        for (int i = 0; i < magic.length; i++) {
            if (bytes[i] != magic[i]) return false;
        }
        return true;
    }
}
