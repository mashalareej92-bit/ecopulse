package com.ecopulse.app.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Plain JVM test: the My Area alert presets, the avatar initials and the short phone ID. */
public class MyAreaLogicTest {

    @Test
    public void presetsFillTheDocumentedLevels() {
        assertEquals("35.5", AlertPreset.SENSITIVE.pm25());
        assertEquals("155", AlertPreset.SENSITIVE.pm10());
        assertEquals("55.5", AlertPreset.NORMAL.pm25());
        assertEquals("255", AlertPreset.NORMAL.pm10());
        assertNull(AlertPreset.CUSTOM.pm25());
    }

    @Test
    public void storedLevelsSelectThePresetTheyMatch() {
        assertEquals(AlertPreset.NORMAL, AlertPreset.of("55.5", "255"));
        assertEquals(AlertPreset.SENSITIVE, AlertPreset.of("35.5", "155"));
    }

    @Test
    public void levelsAreComparedAsNumbers() {
        assertEquals(AlertPreset.NORMAL, AlertPreset.of("55.50", " 255.0 "));
        assertEquals(AlertPreset.SENSITIVE, AlertPreset.of("35.500", "155"));
    }

    @Test
    public void anythingElseIsCustom() {
        assertEquals(AlertPreset.CUSTOM, AlertPreset.of("40", "200"));
        assertEquals(AlertPreset.CUSTOM, AlertPreset.of("55.5", "200")); // only one of the two matches
        assertEquals(AlertPreset.CUSTOM, AlertPreset.of("", ""));
        assertEquals(AlertPreset.CUSTOM, AlertPreset.of(null, "255"));
        assertEquals(AlertPreset.CUSTOM, AlertPreset.of("abc", "255"));
    }

    @Test
    public void initialsComeFromTheFirstTwoWords() {
        assertEquals("MA", ProfileText.initials("Mashal Areej"));
        assertEquals("M", ProfileText.initials("mashal"));
        assertEquals("AB", ProfileText.initials("  ali   bin  tariq "));
    }

    @Test
    public void noUsableNameMeansNoInitials() {
        assertNull(ProfileText.initials(null));
        assertNull(ProfileText.initials(""));
        assertNull(ProfileText.initials("   "));
        assertNull(ProfileText.initials("!!! ---"));
    }

    @Test
    public void deviceIdIsShownShort() {
        assertEquals("3f2b...9d", ProfileText.shortDeviceId("3f2b6a1c-77aa-4c1e-8d10-0123456789d".replace("789d", "89d")));
        assertEquals("3f2b...9d", ProfileText.shortDeviceId("3f2b0000000000009d"));
        assertEquals("abc", ProfileText.shortDeviceId("abc"));
        assertEquals("", ProfileText.shortDeviceId(null));
    }
}
