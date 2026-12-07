package com.ecopulse.water;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Boundary tests for docs/thresholds.md section 2. Plain unit test: no Spring context. */
class WaterQualityClassifierTest {

    private final WaterQualityClassifier classifier = new WaterQualityClassifier();

    // Values that are NORMAL for the other two parameters, so only the one under test decides.
    private static final BigDecimal NORMAL_PH = new BigDecimal("7.0");
    private static final BigDecimal NORMAL_TDS = new BigDecimal("300");
    private static final BigDecimal NORMAL_TURBIDITY = new BigDecimal("1.0");

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    // Both sides of every pH limit: 6.0, 6.5, 8.5, 9.0.
    @ParameterizedTest(name = "pH {0} -> {1}")
    @CsvSource({
            "0,    NEEDS_FURTHER_TESTING",
            "5.99, NEEDS_FURTHER_TESTING",
            "6.0,  CAUTION",
            "6.49, CAUTION",
            "6.5,  NORMAL",
            "7.0,  NORMAL",
            "8.5,  NORMAL",
            "8.51, CAUTION",
            "9.0,  CAUTION",
            "9.01, NEEDS_FURTHER_TESTING",
            "14,   NEEDS_FURTHER_TESTING"
    })
    void phLimits(String ph, WaterLevel expected) {
        WaterFlag flag = classifier.classifyPh(d(ph));
        assertEquals(WaterParameter.PH, flag.parameter());
        assertEquals(expected, flag.level());
        assertEquals(expected, classifier.classify(d(ph), NORMAL_TDS, NORMAL_TURBIDITY));
    }

    // Both sides of every TDS limit: 500, 1000.
    @ParameterizedTest(name = "TDS {0} -> {1}")
    @CsvSource({
            "0,      NORMAL",
            "500,    NORMAL",
            "500.1,  CAUTION",
            "1000,   CAUTION",
            "1000.1, NEEDS_FURTHER_TESTING",
            "5000,   NEEDS_FURTHER_TESTING"
    })
    void tdsLimits(String tds, WaterLevel expected) {
        WaterFlag flag = classifier.classifyTds(d(tds));
        assertEquals(WaterParameter.TDS, flag.parameter());
        assertEquals(expected, flag.level());
        assertEquals(expected, classifier.classify(NORMAL_PH, d(tds), NORMAL_TURBIDITY));
    }

    // Both sides of every turbidity limit: 5, 10.
    @ParameterizedTest(name = "turbidity {0} -> {1}")
    @CsvSource({
            "0,     NORMAL",
            "5,     NORMAL",
            "5.01,  CAUTION",
            "10,    CAUTION",
            "10.01, NEEDS_FURTHER_TESTING",
            "1000,  NEEDS_FURTHER_TESTING"
    })
    void turbidityLimits(String turbidity, WaterLevel expected) {
        WaterFlag flag = classifier.classifyTurbidity(d(turbidity));
        assertEquals(WaterParameter.TURBIDITY, flag.parameter());
        assertEquals(expected, flag.level());
        assertEquals(expected, classifier.classify(NORMAL_PH, NORMAL_TDS, d(turbidity)));
    }

    @Test
    void worstParameterWins_turbidityDecides() {
        // pH CAUTION, TDS NORMAL, turbidity NEEDS_FURTHER_TESTING
        assertEquals(WaterLevel.NEEDS_FURTHER_TESTING, classifier.classify(d("6.2"), d("300"), d("11")));
    }

    @Test
    void worstParameterWins_oneCautionMakesStatusCaution() {
        // pH NORMAL, TDS CAUTION, turbidity NORMAL
        assertEquals(WaterLevel.CAUTION, classifier.classify(d("7.2"), d("700"), d("2")));
    }

    @Test
    void allNormal_isNormal() {
        assertEquals(WaterLevel.NORMAL, classifier.classify(NORMAL_PH, NORMAL_TDS, NORMAL_TURBIDITY));
    }

    @Test
    void classifyReading_usesAllThreeValues() {
        WaterReading reading = new WaterReading(null, d("9.5"), d("300"), d("1"), null, "SIMULATED", null);
        assertEquals(WaterLevel.NEEDS_FURTHER_TESTING, classifier.classify(reading));
    }

    @Test
    void flags_oneEntryPerParameterInOrderWithNotesAndValues() {
        List<WaterFlag> flags = classifier.flags(d("8.7"), d("1200"), d("3.5"));

        assertEquals(3, flags.size());
        assertEquals(WaterParameter.PH, flags.get(0).parameter());
        assertEquals(WaterParameter.TDS, flags.get(1).parameter());
        assertEquals(WaterParameter.TURBIDITY, flags.get(2).parameter());

        assertEquals(d("8.7"), flags.get(0).value());
        assertEquals(WaterLevel.CAUTION, flags.get(0).level());
        assertEquals("Slightly above the recommended 6.5 – 8.5 range.", flags.get(0).note());
        assertEquals(WaterLevel.NEEDS_FURTHER_TESTING, flags.get(1).level());
        assertEquals(WaterLevel.NORMAL, flags.get(2).level());
        flags.forEach(f -> assertTrue(f.note() != null && !f.note().isBlank()));
    }

    @Test
    void phNotes_sayWhichDirection() {
        assertEquals("Slightly below the recommended 6.5 – 8.5 range.", classifier.classifyPh(d("6.2")).note());
        assertEquals("Well below the recommended 6.5 – 8.5 range.", classifier.classifyPh(d("5.5")).note());
        assertEquals("Well above the recommended 6.5 – 8.5 range.", classifier.classifyPh(d("9.5")).note());
    }

    @ParameterizedTest(name = "ph={0} tds={1} turbidity={2} rejected")
    @CsvSource({
            "-0.01, 300,    1",
            "14.01, 300,    1",
            "7,     -1,     1",
            "7,     5000.1, 1",
            "7,     300,    -0.01",
            "7,     300,    1000.01"
    })
    void outOfRange_rejected(String ph, String tds, String turbidity) {
        assertThrows(IllegalArgumentException.class, () -> classifier.classify(d(ph), d(tds), d(turbidity)));
    }

    @Test
    void null_rejected() {
        assertThrows(IllegalArgumentException.class, () -> classifier.classify(null, NORMAL_TDS, NORMAL_TURBIDITY));
    }
}
