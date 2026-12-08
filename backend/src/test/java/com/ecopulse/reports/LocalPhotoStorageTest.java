package com.ecopulse.reports;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plain unit test on a JUnit temp folder: no Spring, nothing written to backend/uploads. */
class LocalPhotoStorageTest {

    private static final String UUID_NAME = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png)";

    @TempDir Path root;
    private Path photos;
    private LocalPhotoStorage storage;

    @BeforeEach
    void setUp() {
        photos = root.resolve("photos");
        storage = new LocalPhotoStorage(photos);
    }

    @Test
    void createsTheFolderOnStartup() {
        assertTrue(Files.isDirectory(photos));

        new LocalPhotoStorage(root.resolve("a/b/c"));
        assertTrue(Files.isDirectory(root.resolve("a/b/c")), "missing parent folders are created too");
    }

    @Test
    void saveThenLoad_roundTripsBytesAndContentType() {
        byte[] png = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 9, 8, 7};

        String pngName = storage.save(png, ".png");
        String jpgName = storage.save(jpg, ".jpg");

        StoredPhoto loadedPng = storage.load(pngName).orElseThrow();
        assertArrayEquals(png, loadedPng.bytes());
        assertEquals("image/png", loadedPng.contentType());
        StoredPhoto loadedJpg = storage.load(jpgName).orElseThrow();
        assertArrayEquals(jpg, loadedJpg.bytes());
        assertEquals("image/jpeg", loadedJpg.contentType());
        assertTrue(storage.exists(pngName));
        assertTrue(Files.isRegularFile(photos.resolve(pngName)));
    }

    @Test
    void namesAreRandomUuids_withTheGivenExtension() {
        String a = storage.save(new byte[]{1}, ".png");
        String b = storage.save(new byte[]{1}, ".png");

        assertTrue(a.matches(UUID_NAME), a);
        assertTrue(b.matches(UUID_NAME), b);
        assertTrue(a.endsWith(".png"));
        assertNotEquals(a, b);
    }

    @ParameterizedTest
    @ValueSource(strings = {".exe", ".gif", "png", "/../../evil.png", "\\..\\evil.jpg", ".jpg/../../x", ""})
    void save_rejectsAnyOtherExtension(String extension) {
        assertThrows(IllegalArgumentException.class, () -> storage.save(new byte[]{1}, extension));
        try (var files = Files.list(root)) {
            // Nothing was written anywhere under the temp root except the (empty) photo folder.
            assertEquals(1, files.count());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void loadAndExists_cannotEscapeTheFolder() throws Exception {
        // A real file right next to the photo folder that an attacker would like to read.
        Path secret = root.resolve("secret.png");
        Files.write(secret, new byte[]{42});
        Path nested = Files.createDirectories(photos.resolve("sub"));
        Files.write(nested.resolve("11111111-1111-1111-1111-111111111111.png"), new byte[]{1});

        for (String name : new String[]{
                "../secret.png", "..\\secret.png", secret.toString(), "/etc/passwd",
                "sub/11111111-1111-1111-1111-111111111111.png", "secret.png", "", null}) {
            assertEquals(Optional.empty(), storage.load(name), String.valueOf(name));
            assertFalse(storage.exists(name), String.valueOf(name));
        }
    }

    @Test
    void delete_removesOnlyItsOwnFile_andIgnoresBadNames() throws Exception {
        Path outside = root.resolve("keep.png");
        Files.write(outside, new byte[]{1});
        String name = storage.save(new byte[]{1}, ".jpg");

        storage.delete("../keep.png");
        storage.delete(null);
        storage.delete(name);

        assertTrue(Files.exists(outside));
        assertFalse(storage.exists(name));
    }

    @Test
    void unknownValidName_isEmpty() {
        assertEquals(Optional.empty(), storage.load("22222222-2222-2222-2222-222222222222.jpg"));
    }
}
