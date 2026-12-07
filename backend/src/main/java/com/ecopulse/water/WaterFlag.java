package com.ecopulse.water;

import java.math.BigDecimal;

/** One entry of W1's {@code flags[]}: how one parameter of a reading was classified, with a short note. */
public record WaterFlag(
        WaterParameter parameter,
        BigDecimal value,
        WaterLevel level,
        String note) {
}
