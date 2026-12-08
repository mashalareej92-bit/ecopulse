package com.ecopulse.reports;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Keeps photos as files in one folder (property ecopulse.photos.dir, default uploads/photos relative
 * to the working directory; created on startup). Files are named "<random UUID>.jpg|.png".
 * Path traversal is blocked twice: a name must match that exact pattern, and the resolved path
 * must still be inside the folder.
 */
@Component
public class LocalPhotoStorage implements PhotoStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalPhotoStorage.class);

    private static final Pattern VALID_NAME =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png)");

    private final Path directory;

    public LocalPhotoStorage(@Value("${ecopulse.photos.dir:uploads/photos}") Path directory) {
        this.directory = directory.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.directory);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create photo folder " + this.directory, e);
        }
        log.info("Report photos are stored in {}", this.directory);
    }

    @Override
    public String save(byte[] bytes, String extension) {
        if (!".jpg".equals(extension) && !".png".equals(extension)) {
            throw new IllegalArgumentException("Unsupported photo extension: " + extension);
        }
        String name = UUID.randomUUID() + extension;
        try {
            // CREATE_NEW: never overwrite an existing file, even in the (practically impossible) UUID clash.
            Files.write(resolve(name).orElseThrow(), bytes, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store photo", e);
        }
        return name;
    }

    @Override
    public Optional<StoredPhoto> load(String name) {
        Optional<Path> path = resolve(name).filter(Files::isRegularFile);
        if (path.isEmpty()) return Optional.empty();
        try {
            String contentType = PhotoType.fromFileName(name).orElseThrow().contentType();
            return Optional.of(new StoredPhoto(Files.readAllBytes(path.get()), contentType));
        } catch (IOException e) {
            log.warn("Could not read photo {}", name, e);
            return Optional.empty();
        }
    }

    @Override
    public boolean exists(String name) {
        return resolve(name).filter(Files::isRegularFile).isPresent();
    }

    @Override
    public void delete(String name) {
        resolve(name).ifPresent(path -> {
            try {
                Files.deleteIfExists(path);
            } catch (IOException e) {
                log.warn("Could not delete photo {}", name, e);
            }
        });
    }

    /** The file for a stored name, or empty if the name is not one we could have generated. */
    private Optional<Path> resolve(String name) {
        if (name == null || !VALID_NAME.matcher(name).matches()) return Optional.empty();
        Path path = directory.resolve(name).normalize();
        return path.getParent().equals(directory) ? Optional.of(path) : Optional.empty();
    }
}
