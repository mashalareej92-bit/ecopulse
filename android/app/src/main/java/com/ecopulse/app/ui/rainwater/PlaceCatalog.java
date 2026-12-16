package com.ecopulse.app.ui.rainwater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The places the Rainwater location chooser offers, and the plain logic around them: parsing the bundled list,
 * ordering (stations first), search, the default selection and coordinate text. Plain Java, unit tested.
 */
public final class PlaceCatalog {

    /** Islamabad, the fallback selection (same point the form always started with). */
    public static final Place ISLAMABAD = new Place("Islamabad", 33.6844, 73.0479, Place.Kind.CITY);

    private PlaceCatalog() { }

    private static final class Row {
        @SerializedName("name") String name;
        @SerializedName("lat") Double lat;
        @SerializedName("lon") Double lon;
    }

    /**
     * Parses assets/places_pk.json. The coordinates in that file are APPROXIMATE city-centre points, good
     * enough for a rainfall forecast, not for surveying. Rows without a name or a valid point are skipped; a
     * file that cannot be read gives an empty list, so the chooser still has the stations.
     */
    @NonNull
    public static List<Place> parseBundled(@Nullable String json) {
        List<Place> places = new ArrayList<>();
        if (json == null) return places;
        Row[] rows;
        try {
            rows = new Gson().fromJson(json, Row[].class);
        } catch (JsonSyntaxException e) {
            return places;
        }
        if (rows == null) return places;
        for (Row row : rows) {
            if (row == null || row.name == null || row.name.trim().isEmpty() || row.lat == null || row.lon == null
                    || !validPoint(row.lat, row.lon)) {
                continue;
            }
            places.add(new Place(row.name.trim(), row.lat, row.lon, Place.Kind.CITY));
        }
        return places;
    }

    /** The full list: stations first, then the bundled places. */
    @NonNull
    public static List<Place> combine(@NonNull List<Place> stations, @NonNull List<Place> bundled) {
        List<Place> all = new ArrayList<>(stations.size() + bundled.size());
        all.addAll(stations);
        all.addAll(bundled);
        return all;
    }

    /** Case-insensitive "contains" on the name; a blank query keeps everything. Order is kept. */
    @NonNull
    public static List<Place> filter(@NonNull List<Place> places, @Nullable String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Place> out = new ArrayList<>();
        for (Place place : places) {
            if (place.name == null) continue;
            if (q.isEmpty() || place.name.toLowerCase(Locale.ROOT).contains(q)) out.add(place);
        }
        return out;
    }

    /**
     * The selection to start with: the remembered one, else the home station, else Islamabad.
     * (A later arrival of the home station only replaces Islamabad, never a remembered or chosen place.)
     */
    @NonNull
    public static Place initial(@Nullable Place remembered, @Nullable Place homeStation) {
        if (remembered != null) return remembered;
        if (homeStation != null) return homeStation;
        return ISLAMABAD;
    }

    public static boolean validPoint(double latitude, double longitude) {
        return latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180
                && !Double.isNaN(latitude) && !Double.isNaN(longitude);
    }

    /** "33.6844, 73.0479": a decimal point whatever the device language, four decimals (about 11 m). */
    @NonNull
    public static String coordinates(double latitude, double longitude) {
        return decimal(latitude) + ", " + decimal(longitude);
    }

    /** One coordinate as the form always sent it: Locale.US, four decimals. */
    @NonNull
    public static String decimal(double value) {
        return String.format(Locale.US, "%.4f", value);
    }
}
