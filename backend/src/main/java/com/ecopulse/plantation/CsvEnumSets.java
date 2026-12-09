package com.ecopulse.plantation;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Reads and writes a set of enum values stored in one VARCHAR column as "A,B,C" (empty set = ""). */
final class CsvEnumSets {

    private CsvEnumSets() {
    }

    static <E extends Enum<E>> String write(Set<E> values) {
        return values == null ? "" : values.stream().sorted().map(Enum::name).collect(Collectors.joining(","));
    }

    /** Unknown names are ignored, so a value added later by hand cannot break reading. */
    static <E extends Enum<E>> Set<E> read(String text, Class<E> type) {
        if (text == null || text.isBlank()) {
            return Collections.emptySet();
        }
        Set<E> result = EnumSet.noneOf(type);
        Arrays.stream(text.split(",")).map(String::trim).forEach(name -> {
            try {
                result.add(Enum.valueOf(type, name));
            } catch (IllegalArgumentException ignored) {
                // not one of ours
            }
        });
        return result;
    }

    @Converter
    static class SoilSet implements AttributeConverter<Set<Soil>, String> {
        @Override public String convertToDatabaseColumn(Set<Soil> values) { return write(values); }
        @Override public Set<Soil> convertToEntityAttribute(String text) { return read(text, Soil.class); }
    }

    @Converter
    static class ContextSet implements AttributeConverter<Set<PlantingContext>, String> {
        @Override public String convertToDatabaseColumn(Set<PlantingContext> values) { return write(values); }
        @Override public Set<PlantingContext> convertToEntityAttribute(String text) {
            return read(text, PlantingContext.class);
        }
    }
}
