package com.ecopulse.plantation;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the soil and planting-place sets are kept in one column. */
class CsvEnumSetsTest {

    private final CsvEnumSets.SoilSet soils = new CsvEnumSets.SoilSet();

    @Test
    void roundTrips_inAStableOrder() {
        assertEquals("SANDY,LOAMY,CLAY",
                soils.convertToDatabaseColumn(EnumSet.of(Soil.CLAY, Soil.SANDY, Soil.LOAMY)));
        assertEquals(Set.of(Soil.LOAMY, Soil.CLAY), soils.convertToEntityAttribute("LOAMY,CLAY"));
        assertEquals(Set.of(PlantingContext.ROADSIDE, PlantingContext.PARK),
                new CsvEnumSets.ContextSet().convertToEntityAttribute("ROADSIDE, PARK"));
    }

    @Test
    void emptyAndMissing_areTheEmptySet() {
        assertEquals("", soils.convertToDatabaseColumn(Set.of()));
        assertEquals("", soils.convertToDatabaseColumn(null));
        assertTrue(soils.convertToEntityAttribute("").isEmpty());
        assertTrue(soils.convertToEntityAttribute("  ").isEmpty());
        assertTrue(soils.convertToEntityAttribute(null).isEmpty());
    }

    @Test
    void anUnknownName_isIgnored_ratherThanBreakingTheRead() {
        assertEquals(Set.of(Soil.SANDY), soils.convertToEntityAttribute("SANDY,ROCKY"));
    }
}
