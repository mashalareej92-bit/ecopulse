package com.ecopulse.app.ui.map;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.osmdroid.tileprovider.tilesource.TileSourcePolicy;
import org.osmdroid.tileprovider.tilesource.XYTileSource;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * CARTO Voyager raster tiles: English / Latin place labels, requested as 512 px "@2x" images so they stay
 * sharp on high-density screens. CARTO needs an API key, which is part of every tile URL: never log a URL
 * from this class. Usage terms are summarised in docs/api-contract.md (Map tiles).
 */
public class CartoVoyagerTileSource extends XYTileSource {

    /** Credit CARTO requires on the map; the visible text is R.string.map_attribution_carto. */
    private static final String COPYRIGHT = "© OpenStreetMap contributors © CARTO";
    /** The same maximum as the OSM Mapnik source, so zooming behaves the same with or without a key. */
    private static final int MAX_ZOOM = 19;
    private static final int TILE_SIZE_PX = 512;

    private final String keyQuery;

    public CartoVoyagerTileSource(@NonNull String apiKey) {
        // The name is the cache key, so these tiles are cached apart from Mapnik's.
        super("CartoVoyager2x", 0, MAX_ZOOM, TILE_SIZE_PX, "@2x.png", new String[]{
                        "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
                        "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
                        "https://c.basemaps.cartocdn.com/rastertiles/voyager/",
                        "https://d.basemaps.cartocdn.com/rastertiles/voyager/"},
                COPYRIGHT,
                // CARTO forbids bulk downloading.
                new TileSourcePolicy(2, TileSourcePolicy.FLAG_NO_BULK | TileSourcePolicy.FLAG_NO_PREVENTIVE));
        keyQuery = "?key=" + encode(apiKey.trim());
    }

    /** False for a missing or blank key: the map then uses the plain OSM tiles. */
    public static boolean hasKey(@Nullable String apiKey) {
        return apiKey != null && !apiKey.trim().isEmpty();
    }

    @Override
    public String getTileURLString(long mapTileIndex) {
        return super.getTileURLString(mapTileIndex) + keyQuery;
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError("UTF-8 is always available", e);
        }
    }
}
