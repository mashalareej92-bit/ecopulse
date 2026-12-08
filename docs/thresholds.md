# EcoPulse Thresholds (air and water classification)

**Status:** Draft v1, 2 Dec 2026 (written by Mashal with Claude, replaces the missing Bilawal task).
**Used by:** `AirQualityClassifier` and `WaterQualityClassifier` (backend), the alert rules, and the health-advice text.
**Rule:** the classifiers must match this file exactly. Any change here must be made in the same PR as the code and tests.

Water data in EcoPulse is **SIMULATED**. Air data is either **LIVE** (Open-Meteo, CAMS model; not a sensor) or
**SIMULATED**, and each reading says which. Water results are an indicator only, never a lab test.

---

## 1. Air quality (PM2.5 and PM10)

Source: US EPA Air Quality Index breakpoints (24-hour average, µg/m³). PM2.5 uses the 2024 update
(effective 6 May 2024). PM10 breakpoints are unchanged by that update.

Each reading is classified **separately for PM2.5 and PM10**; the reading's `category` is the **worse** of the two.
Values are compared after rounding to 1 decimal place (PM2.5) and to a whole number (PM10), as EPA does.

| `category` (API enum) | Label | PM2.5 (µg/m³) | PM10 (µg/m³) |
|---|---|---|---|
| `GOOD` | Good | 0.0 – 9.0 | 0 – 54 |
| `MODERATE` | Moderate | 9.1 – 35.4 | 55 – 154 |
| `UNHEALTHY_SENSITIVE` | Unhealthy for sensitive groups | 35.5 – 55.4 | 155 – 254 |
| `UNHEALTHY` | Unhealthy | 55.5 – 125.4 | 255 – 354 |
| `VERY_UNHEALTHY` | Very unhealthy | 125.5 – 225.4 | 355 – 424 |
| `HAZARDOUS` | Hazardous | ≥ 225.5 | ≥ 425 |

Implementation notes:
- Boundary tests are mandatory: 9.0 → GOOD, 9.1 → MODERATE, 35.4 → MODERATE, 35.5 → UNHEALTHY_SENSITIVE, 55.4 / 55.5, 125.4 / 125.5, 225.4 / 225.5 (and the PM10 equivalents 54 / 55, 154 / 155, 254 / 255, 354 / 355, 424 / 425).
- Negative values and values above 1000 are rejected as invalid input (the simulator never produces them).
- The default alert thresholds in the user profile (`pm25Threshold` = 55.5, `pm10Threshold` = 255.0) are the start of **UNHEALTHY**.

### Air alert rule

An `AIR` alert is created for a user when the latest reading of the user's home station has
`pm25 >= user.pm25Threshold` **or** `pm10 >= user.pm10Threshold`.

| Condition | `severity` |
|---|---|
| category `UNHEALTHY` | `WARNING` |
| category `VERY_UNHEALTHY` or `HAZARDOUS` | `CRITICAL` |
| above the user's threshold but category below `UNHEALTHY` (user lowered the threshold) | `INFO` |

De-duplication: at most one `AIR` alert per user per station per 30 minutes for the same severity.

### Health advice text (`healthAdvice`, list of short sentences)

| Category | Advice |
|---|---|
| `GOOD` | Air quality is satisfactory. Enjoy outdoor activities. |
| `MODERATE` | Acceptable for most people. Unusually sensitive people should consider limiting long outdoor exertion. |
| `UNHEALTHY_SENSITIVE` | Children, older adults and people with heart or lung conditions should reduce prolonged outdoor exertion. |
| `UNHEALTHY` | Everyone should reduce prolonged outdoor exertion. Sensitive groups should stay indoors where possible. Consider a mask outdoors. |
| `VERY_UNHEALTHY` | Avoid outdoor exertion. Keep windows closed. Sensitive groups should stay indoors. |
| `HAZARDOUS` | Stay indoors with windows closed. Avoid all outdoor activity. Wear a well-fitted mask if you must go out. |

---

## 2. Water quality (pH, TDS, turbidity)

Source of the limits: WHO drinking-water guidance and the Pakistan drinking-water standards (PSQCA / Pakistan
National Standards for Drinking Water Quality): pH 6.5 – 8.5, TDS below 1000 mg/L (taste is generally best below
about 500 mg/L), turbidity below 5 NTU.

The three levels (`NORMAL`, `CAUTION`, `NEEDS_FURTHER_TESTING`) are **EcoPulse's own simplification** around those
limits so that a non-expert can read them. They are not part of any standard. State this in the report and viva.

| Parameter (`flags[].parameter`) | `NORMAL` | `CAUTION` | `NEEDS_FURTHER_TESTING` |
|---|---|---|---|
| `PH` | 6.5 ≤ pH ≤ 8.5 | 6.0 ≤ pH < 6.5 or 8.5 < pH ≤ 9.0 | pH < 6.0 or pH > 9.0 |
| `TDS` (mg/L) | ≤ 500 | 500 < TDS ≤ 1000 | > 1000 |
| `TURBIDITY` (NTU) | ≤ 5 | 5 < turbidity ≤ 10 | > 10 |

Overall `status` of a reading = the **worst** level among the three parameters
(`NEEDS_FURTHER_TESTING` > `CAUTION` > `NORMAL`).

Each reading returns one `flags[]` entry per parameter: `{parameter, value, level, note}`. `note` is a short sentence,
for example "Slightly above the recommended 6.5 – 8.5 range."

Valid input ranges (reject outside): pH 0 – 14, TDS 0 – 5000 mg/L, turbidity 0 – 1000 NTU.

### Water alert rule

If the user has `waterAlertsEnabled = true` and the latest reading at the home station has `status` other than
`NORMAL`, create a `WATER` alert: `CAUTION` → severity `WARNING`, `NEEDS_FURTHER_TESTING` → `CRITICAL`.
Same de-duplication rule as air (30 minutes).

### Disclaimer (always displayed, returned in the `disclaimer` field)

"These values are simulated indicators, not a laboratory test. Do not use them to decide whether water is safe to
drink. If the status is Caution or Needs further testing, have the water tested by an accredited laboratory."

---

## 3. Simulator ranges (what the simulated data looks like)

Values are generated per station with a slow random walk plus a daily pattern, so charts look realistic.
Occasional spikes are deliberate, so alerts can be demonstrated.

| Quantity | Typical range | Spike range (about 1 reading in 20) |
|---|---|---|
| PM2.5 | 15 – 80 µg/m³ (Karachi and Lahore higher) | up to 180 |
| PM10 | 40 – 200 µg/m³ | up to 400 |
| pH | 6.8 – 8.2 | 5.8 – 9.2 |
| TDS | 150 – 450 mg/L | up to 1200 |
| Turbidity | 0.5 – 4 NTU | up to 12 |

Every simulated row has `source = SIMULATED`, and the app must show a visible "SIMULATED" label.

---

## 4. Sources (for the report)

- US EPA, "Final Updates to the Air Quality Index (AQI) for Particulate Matter" fact sheet, Feb 2024.
  https://www.epa.gov/system/files/documents/2024-02/pm-naaqs-air-quality-index-fact-sheet.pdf
- 40 CFR Part 58, Appendix G, Table 2 (AQI breakpoints, including PM10).
  https://www.law.cornell.edu/cfr/text/40/appendix-G_to_part_58
- Pakistan Environmental Protection Agency, National Standards for Drinking Water Quality (S.R.O. 1064(I)/2010),
  and PSQCA drinking-water standard: pH 6.5 – 8.5, TDS below 1000 mg/L, turbidity below 5 NTU.
  https://faolex.fao.org/docs/pdf/pak206474.pdf
- WHO, Guidelines for Drinking-water Quality (pH, TDS and turbidity guidance).