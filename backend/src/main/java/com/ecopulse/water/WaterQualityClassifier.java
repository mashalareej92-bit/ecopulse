package com.ecopulse.water;

import com.ecopulse.common.ReadingClassifier;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Classifies water readings with the table in docs/thresholds.md section 2.
 * Each parameter gets its own level; the reading's status is the worst of the three.
 * If thresholds.md changes, change the limits below and WaterQualityClassifierTest in the same PR.
 */
@Component
public class WaterQualityClassifier implements ReadingClassifier<WaterReading, WaterLevel> {

    // pH: NORMAL 6.5-8.5, CAUTION 6.0-<6.5 or >8.5-9.0, otherwise NEEDS_FURTHER_TESTING.
    private static final BigDecimal PH_CAUTION_LOW = new BigDecimal("6.0");
    private static final BigDecimal PH_NORMAL_LOW = new BigDecimal("6.5");
    private static final BigDecimal PH_NORMAL_HIGH = new BigDecimal("8.5");
    private static final BigDecimal PH_CAUTION_HIGH = new BigDecimal("9.0");

    // TDS (mg/L) and turbidity (NTU): upper limits (inclusive) of NORMAL and CAUTION.
    private static final BigDecimal TDS_NORMAL_MAX = new BigDecimal("500");
    private static final BigDecimal TDS_CAUTION_MAX = new BigDecimal("1000");
    private static final BigDecimal TURBIDITY_NORMAL_MAX = new BigDecimal("5");
    private static final BigDecimal TURBIDITY_CAUTION_MAX = new BigDecimal("10");

    // Valid input ranges; anything outside is rejected.
    private static final BigDecimal PH_MAX = new BigDecimal("14");
    private static final BigDecimal TDS_MAX = new BigDecimal("5000");
    private static final BigDecimal TURBIDITY_MAX = new BigDecimal("1000");

    private static final String PH_RANGE = "the recommended 6.5 – 8.5 range";

    @Override
    public WaterLevel classify(WaterReading reading) {
        return classify(reading.getPh(), reading.getTdsMgL(), reading.getTurbidityNtu());
    }

    /** Used by the simulator, which needs the status before it creates the reading. */
    public WaterLevel classify(BigDecimal ph, BigDecimal tdsMgL, BigDecimal turbidityNtu) {
        return worst(flags(ph, tdsMgL, turbidityNtu));
    }

    /** The {@code flags[]} of W1, always in the order PH, TDS, TURBIDITY. */
    public List<WaterFlag> flags(BigDecimal ph, BigDecimal tdsMgL, BigDecimal turbidityNtu) {
        return List.of(classifyPh(ph), classifyTds(tdsMgL), classifyTurbidity(turbidityNtu));
    }

    public List<WaterFlag> flags(WaterReading reading) {
        return flags(reading.getPh(), reading.getTdsMgL(), reading.getTurbidityNtu());
    }

    public WaterFlag classifyPh(BigDecimal ph) {
        check("ph", ph, PH_MAX);
        if (ph.compareTo(PH_NORMAL_LOW) >= 0 && ph.compareTo(PH_NORMAL_HIGH) <= 0) {
            return flag(WaterParameter.PH, ph, WaterLevel.NORMAL, "Within " + PH_RANGE + ".");
        }
        boolean low = ph.compareTo(PH_NORMAL_LOW) < 0;
        boolean caution = low ? ph.compareTo(PH_CAUTION_LOW) >= 0 : ph.compareTo(PH_CAUTION_HIGH) <= 0;
        String direction = low ? "below " : "above ";
        return caution
                ? flag(WaterParameter.PH, ph, WaterLevel.CAUTION, "Slightly " + direction + PH_RANGE + ".")
                : flag(WaterParameter.PH, ph, WaterLevel.NEEDS_FURTHER_TESTING, "Well " + direction + PH_RANGE + ".");
    }

    public WaterFlag classifyTds(BigDecimal tdsMgL) {
        check("tdsMgL", tdsMgL, TDS_MAX);
        if (tdsMgL.compareTo(TDS_NORMAL_MAX) <= 0) {
            return flag(WaterParameter.TDS, tdsMgL, WaterLevel.NORMAL, "At or below 500 mg/L.");
        }
        if (tdsMgL.compareTo(TDS_CAUTION_MAX) <= 0) {
            return flag(WaterParameter.TDS, tdsMgL, WaterLevel.CAUTION,
                    "Above 500 mg/L; taste may be affected, but below the 1000 mg/L limit.");
        }
        return flag(WaterParameter.TDS, tdsMgL, WaterLevel.NEEDS_FURTHER_TESTING, "Above the 1000 mg/L limit.");
    }

    public WaterFlag classifyTurbidity(BigDecimal turbidityNtu) {
        check("turbidityNtu", turbidityNtu, TURBIDITY_MAX);
        if (turbidityNtu.compareTo(TURBIDITY_NORMAL_MAX) <= 0) {
            return flag(WaterParameter.TURBIDITY, turbidityNtu, WaterLevel.NORMAL, "At or below the 5 NTU limit.");
        }
        if (turbidityNtu.compareTo(TURBIDITY_CAUTION_MAX) <= 0) {
            return flag(WaterParameter.TURBIDITY, turbidityNtu, WaterLevel.CAUTION,
                    "Above the 5 NTU limit; the water may look cloudy.");
        }
        return flag(WaterParameter.TURBIDITY, turbidityNtu, WaterLevel.NEEDS_FURTHER_TESTING,
                "Well above the 5 NTU limit (over 10 NTU).");
    }

    private static WaterLevel worst(List<WaterFlag> flags) {
        WaterLevel worst = WaterLevel.NORMAL;
        for (WaterFlag f : flags) {
            worst = worst.worse(f.level());
        }
        return worst;
    }

    private static WaterFlag flag(WaterParameter parameter, BigDecimal value, WaterLevel level, String note) {
        return new WaterFlag(parameter, value, level, note);
    }

    private static void check(String name, BigDecimal value, BigDecimal max) {
        if (value == null || value.signum() < 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException(name + " must be between 0 and " + max + ", was " + value);
        }
    }
}
