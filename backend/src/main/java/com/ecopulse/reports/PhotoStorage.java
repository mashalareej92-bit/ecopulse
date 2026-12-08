package com.ecopulse.reports;

import java.util.Optional;

/**
 * Where report photos are kept. The database stores only the name save() returns.
 * Implementations choose the names themselves and must never use a name or path from the client.
 */
public interface PhotoStorage {

    /** Stores the bytes under a new random name with this extension (".jpg" or ".png") and returns the name. */
    String save(byte[] bytes, String extension);

    /** The photo, or empty if the name is unknown, invalid or the file is gone. */
    Optional<StoredPhoto> load(String name);

    boolean exists(String name);

    /** Best effort; does nothing for an unknown or invalid name. */
    void delete(String name);
}
