package com.ecopulse.app.ui.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.osmdroid.util.MapTileIndex;

/** Plain JVM test with a made-up key: the URL the map requests, and when CARTO is used at all. */
public class CartoVoyagerTileSourceTest {

    @Test
    public void url_isTheKeyed2xTile() {
        String url = new CartoVoyagerTileSource(" test+key ").getTileURLString(MapTileIndex.getTileIndex(12, 2878, 1636));
        assertTrue(url, url.matches(
                "https://[a-d]\\.basemaps\\.cartocdn\\.com/rastertiles/voyager/12/2878/1636@2x\\.png\\?key=test%2Bkey"));
    }

    @Test
    public void tiles_are512px_andZoomMatchesMapnik() {
        CartoVoyagerTileSource source = new CartoVoyagerTileSource("k");
        assertEquals(512, source.getTileSizePixels());
        assertEquals(19, source.getMaximumZoomLevel());
        assertFalse("the key must not be in the cache name", source.name().contains("key"));
    }

    @Test
    public void missingOrBlankKey_meansNoCarto() {
        assertFalse(CartoVoyagerTileSource.hasKey(null));
        assertFalse(CartoVoyagerTileSource.hasKey(""));
        assertFalse(CartoVoyagerTileSource.hasKey("   "));
        assertTrue(CartoVoyagerTileSource.hasKey("abc"));
    }
}
