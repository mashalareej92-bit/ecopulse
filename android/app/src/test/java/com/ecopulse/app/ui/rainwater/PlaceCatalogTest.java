package com.ecopulse.app.ui.rainwater;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

/** Plain JVM test: place search, parsing of the bundled list, the default selection and coordinate text. */
public class PlaceCatalogTest {

    private static Place station(String name) { return new Place(name, 33.7, 73.0, Place.Kind.STATION); }
    private static Place city(String name) { return new Place(name, 31.5, 74.3, Place.Kind.CITY); }

    private static final List<Place> ALL = Arrays.asList(
            station("Islamabad Station"), city("Lahore"), city("Rawalpindi"), city("Mingora (Swat)"));

    @Test
    public void filterIsCaseInsensitiveContains() {
        assertEquals(2, PlaceCatalog.filter(ALL, "pindi").size() + PlaceCatalog.filter(ALL, "LAHORE").size());
        List<Place> hits = PlaceCatalog.filter(ALL, "ISLAM");
        assertEquals(1, hits.size());
        assertEquals("Islamabad Station", hits.get(0).name);
        assertEquals("Mingora (Swat)", PlaceCatalog.filter(ALL, "swat").get(0).name);
    }

    @Test
    public void filterMatchesInTheMiddleNotOnlyThePrefix() {
        assertEquals("Rawalpindi", PlaceCatalog.filter(ALL, "alpin").get(0).name);
    }

    @Test
    public void blankOrNullQueryKeepsEverythingInOrder() {
        assertEquals(ALL, PlaceCatalog.filter(ALL, null));
        assertEquals(ALL, PlaceCatalog.filter(ALL, ""));
        assertEquals(ALL, PlaceCatalog.filter(ALL, "   "));
    }

    @Test
    public void queryIsTrimmedAndNoMatchGivesEmpty() {
        assertEquals(1, PlaceCatalog.filter(ALL, "  lahore ").size());
        assertTrue(PlaceCatalog.filter(ALL, "zzz").isEmpty());
    }

    @Test
    public void stationsComeBeforeBundledPlaces() {
        List<Place> all = PlaceCatalog.combine(Arrays.asList(station("S1"), station("S2")),
                Arrays.asList(city("C1")));
        assertEquals("S1", all.get(0).name);
        assertEquals("S2", all.get(1).name);
        assertEquals("C1", all.get(2).name);
    }

    @Test
    public void stationsOrBundledMayBeMissing() {
        assertEquals(1, PlaceCatalog.combine(Collections.<Place>emptyList(), Arrays.asList(city("C"))).size());
        assertEquals(1, PlaceCatalog.combine(Arrays.asList(station("S")), Collections.<Place>emptyList()).size());
    }

    @Test
    public void parsesTheBundledFormatAndSkipsBadRows() {
        String json = "[{\"name\":\"Lahore\",\"lat\":31.52,\"lon\":74.35},"
                + "{\"name\":\"\",\"lat\":1,\"lon\":1},{\"lat\":1,\"lon\":1},"
                + "{\"name\":\"Nowhere\",\"lat\":120,\"lon\":10},{\"name\":\"NoLon\",\"lat\":1}]";
        List<Place> places = PlaceCatalog.parseBundled(json);
        assertEquals(1, places.size());
        assertEquals("Lahore", places.get(0).name);
        assertEquals(31.52, places.get(0).latitude, 0.0);
    }

    @Test
    public void unreadableBundledListIsEmptyNotACrash() {
        assertTrue(PlaceCatalog.parseBundled(null).isEmpty());
        assertTrue(PlaceCatalog.parseBundled("not json").isEmpty());
        assertTrue(PlaceCatalog.parseBundled("").isEmpty());
    }

    @Test
    public void theShippedListHasAboutFortyValidPakistaniPlaces() throws IOException {
        String json = new String(Files.readAllBytes(Paths.get("src/main/assets/places_pk.json")),
                StandardCharsets.UTF_8);
        List<Place> places = PlaceCatalog.parseBundled(json);
        assertTrue(places.size() >= 40);
        for (Place p : places) {
            assertTrue(p.name, p.latitude > 23 && p.latitude < 37.5 && p.longitude > 60 && p.longitude < 78);
        }
        assertEquals(1, PlaceCatalog.filter(places, "karachi").size());
        assertFalse(PlaceCatalog.filter(places, "islamabad").isEmpty());
    }

    @Test
    public void rememberedSelectionWinsThenHomeStationThenIslamabad() {
        Place remembered = city("Lahore");
        Place home = station("Home");
        assertSame(remembered, PlaceCatalog.initial(remembered, home));
        assertSame(home, PlaceCatalog.initial(null, home));
        assertSame(PlaceCatalog.ISLAMABAD, PlaceCatalog.initial(null, null));
    }

    @Test
    public void coordinatesUseADecimalPointAndFourDecimals() {
        Locale old = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("de", "DE"));
            assertEquals("33.6844, 73.0479", PlaceCatalog.coordinates(33.6844, 73.0479));
            assertEquals("33.6844", PlaceCatalog.decimal(33.68440001));
            assertEquals("-12.5000, 0.0000", PlaceCatalog.coordinates(-12.5, 0));
        } finally {
            Locale.setDefault(old);
        }
    }

    @Test
    public void validPointRejectsOutOfRangeAndNaN() {
        assertTrue(PlaceCatalog.validPoint(90, 180));
        assertFalse(PlaceCatalog.validPoint(90.1, 0));
        assertFalse(PlaceCatalog.validPoint(0, -180.1));
        assertFalse(PlaceCatalog.validPoint(Double.NaN, 0));
    }

    @Test
    public void aPinHasNoNameAndIsNotSearchable() {
        Place pin = new Place(null, 30, 70, Place.Kind.PIN);
        assertEquals("", pin.toString());
        assertTrue(PlaceCatalog.filter(Arrays.asList(pin), "").isEmpty());
    }
}
