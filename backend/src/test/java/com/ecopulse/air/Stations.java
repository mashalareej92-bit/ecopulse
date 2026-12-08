package com.ecopulse.air;

import com.ecopulse.station.Station;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Station stand-ins for tests that need no database: the five seeded ones, in V2 order. */
final class Stations {

    private Stations() {
    }

    static Station station(long id, String name, String latitude, String longitude) {
        Station s = mock(Station.class);
        when(s.getId()).thenReturn(id);
        when(s.getName()).thenReturn(name);
        when(s.getCity()).thenReturn(name);
        when(s.getLatitude()).thenReturn(new BigDecimal(latitude));
        when(s.getLongitude()).thenReturn(new BigDecimal(longitude));
        return s;
    }

    static List<Station> seeded() {
        return List.of(station(1, "Islamabad", "33.684400", "73.047900"),
                station(2, "Rawalpindi", "33.565100", "73.016900"),
                station(3, "Lahore", "31.520400", "74.358700"),
                station(4, "Karachi", "24.860700", "67.001100"),
                station(5, "Peshawar", "34.015100", "71.524900"));
    }
}
