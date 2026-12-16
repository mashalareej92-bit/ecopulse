package com.ecopulse.app.ui.rainwater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A choosable place: a monitoring station, a bundled city or area, or a free pin (no name). */
public final class Place {

    public enum Kind { STATION, CITY, PIN }

    /** Null for a pin on the map. */
    @Nullable public final String name;
    public final double latitude;
    public final double longitude;
    @NonNull public final Kind kind;

    public Place(@Nullable String name, double latitude, double longitude, @NonNull Kind kind) {
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.kind = kind;
    }

    /** What the dropdown puts into the text field when the place is chosen. */
    @Override
    @NonNull
    public String toString() {
        return name == null ? "" : name;
    }
}
