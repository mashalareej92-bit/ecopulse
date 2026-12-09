# EcoPulse Thresholds (air and water classification)

**Status:** v1, 2 Dec 2026 (written by Mashal with Claude, replaces the missing Bilawal task). Checked against the
classifiers, `AlertRules`, the simulators and the planting/tank code on 9 Dec 2026; sections 1 and 2 matched exactly.
**Used by:** `AirQualityClassifier` and `WaterQualityClassifier` (backend), `AlertRules`, the health-advice text, and the
simulators (section 3).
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

The comparison uses the stored values as they are (1 decimal), not rounded further. Air alerts are always on; only water
alerts have an on/off switch (`waterAlertsEnabled`). Alerts are created only for users whose **home station** is the
reading's station, once, when a new reading is stored (live or simulated). A user with no home station gets none.

De-duplication: at most one `AIR` alert per user per station per 30 minutes for the same severity. The 30 minutes are
counted back from the reading's own time; an alert exactly 30 minutes later is allowed. A different severity is a
separate alert. Live readings only change about once an hour (Open-Meteo repeats an observation until the next hour), and
a repeated observation is not stored again, so it cannot alert twice.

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
Same de-duplication rule as air (30 minutes, per severity). Users with `waterAlertsEnabled = false` get no `WATER` alerts.

### Disclaimer (always displayed, returned in the `disclaimer` field)

"These values are simulated indicators, not a laboratory test. Do not use them to decide whether water is safe to
drink. If the status is Caution or Needs further testing, have the water tested by an accredited laboratory."

---

## 3. Simulator ranges (what the simulated data looks like)

Every simulated row has `source = SIMULATED`, and the app must show a visible "SIMULATED" label. Simulated values are
generated per station and are only a demonstration, never a measurement.

### Water (always simulated; `WaterReadingSimulator`)

One new reading per station **every 2 minutes**. When the backend starts and a station has no readings, it writes 24
hourly readings for the last day so charts have data at once (these are calm and never alerted on).

**Normal drift.** Each of pH, TDS and turbidity follows its own slow, smooth random walk that is pulled gently back to the
middle of its range, so a chart drifts instead of jumping. TDS is slightly higher in the afternoon and turbidity slightly
higher in the morning (daily pattern, Pakistan time), plus a tiny amount of sensor noise.

| Quantity | Typical range (all `NORMAL`) |
|---|---|
| pH | 6.8 – 8.2 |
| TDS | 150 – 450 mg/L |
| Turbidity | 0.5 – 4 NTU |

**Caution bump.** Roughly **every 10 hours per station on average** (random, so sometimes sooner, sometimes much later),
one parameter of that station is pulled smoothly away from normal and back over **30 to 60 minutes** (a half sine, so the
chart shows a bump, not a spike). The reading's `status` is whatever the classifier says for the values at that moment.
The parameter is chosen 40% pH, 30% TDS, 30% turbidity, with these peaks:

| Parameter | Peak of a Caution bump (`CAUTION`) | Peak of a severe event (`NEEDS_FURTHER_TESTING`) |
|---|---|---|
| pH | 6.2 – 6.45 or 8.55 – 8.8 | 5.9 – 5.98 or 9.05 – 9.15 |
| TDS | 520 – 700 mg/L | 1020 – 1150 mg/L |
| Turbidity | 5.3 – 7 NTU | 10.3 – 11.5 NTU |

**Rare severe events.** About 1 event in 8 (12%) peaks just past the Caution band, at `NEEDS_FURTHER_TESTING`; the other
88% peak at `CAUTION`. With about one event per 10 hours per station, a severe one is roughly one per 80 hours per station.
Events only start while readings are 10 minutes or less apart, so the start-up history is never an event.
Because the climb is gradual, a bump can pass through `NORMAL` before it reaches `CAUTION`; the alert rule (section 2)
fires on the first stored reading that is not `NORMAL`, and the 30-minute de-duplication keeps one bump from raising a
flood of alerts.

(Earlier versions spiked a single reading to the limits about once in 20 readings, roughly every 40 minutes per station.
That is no longer the case.)

### Air (simulated only when `ecopulse.air.source=simulated`, or as the fallback when the live call fails)

| Quantity | Typical range | Spike (about 1 reading in 20) |
|---|---|---|
| PM2.5 | 15 – 80 µg/m³ (Karachi and Lahore 30 – 110) | 100 up to 180 |
| PM10 | 40 – 200 µg/m³ (Karachi and Lahore 60 – 200) | 250 up to 400 |

A slow random walk, multiplied by a daily factor of 0.8 – 1.2 (highest about 07:00, lowest about 19:00 Pakistan time).
In simulated mode a reading is stored every 2 minutes. In live mode (the default) values come from Open-Meteo and are
**modelled for the area**, about every 30 minutes; each stored row says `source = LIVE`.

---

## 4. Other assumptions (not classifier thresholds, but numbers the app uses)

### 4.1 Alert notifications on the phone

The phone does **not** get instant push. There is no Firebase and no server-side sending. The app uses Android
WorkManager to ask `GET /alerts` for unread alerts about **every 15 minutes** (the minimum Android allows for periodic
work), when there is a network connection, and once more whenever the app is **opened** (at most once a minute).
Android may delay the 15-minute check, especially in battery saver. A live air alert can therefore reach the phone more
than an hour after the air changed: up to an hour for the hourly Open-Meteo data, plus up to 15 minutes of polling.

### 4.2 Household tank sizing (rainwater calculator, R1)

These are **assumptions**, not standards or measurements, and the app states them next to the result:

- `litresPerPersonPerDay` = **100** litres of non-drinking household use per person per day (washing, cleaning, toilet
  flushing, garden). Real use varies with habits and the house.
- `storageDays` defaults to **14** (range 1 to 60): how many days of use the tank should cover.
- Roof runoff factors: `CONCRETE` 0.85, `METAL` 0.95, `TILE` 0.80, `OTHER` 0.70 (typical values for a simple estimate).
- Safety margin on collected rain: **20%** (harvested × 1.2).
- Tank sizes offered: 500, 1000, 1500, 2000, 3000, 5000, 10000, 20000 litres, then multiples of 10000.

Formulas: demand per day = people × 100; days covered = harvested ÷ demand per day; exact tank = the smaller of
(harvested × 1.2) and (demand per day × storage days); recommended tank = exact tank rounded **up** to the next size above.

### 4.3 Planting advice fit scores (P2)

Each species gets a score starting at **60**; the score decides the verdict. Only inputs that are available are used, and
anything missing has no effect.

| Input | Rule | Points |
|---|---|---|
| Season (existing logic) | planting season now / not yet | +10 / −10 |
| Air at the home station | latest reading no older than 6 hours, category `UNHEALTHY_SENSITIVE` or worse: species with HIGH pollution tolerance / LOW tolerance | +15 / −35 |
| Soil | only if the user chose Sandy, Loamy or Clay: soil suits / does not suit the species | +15 / −20 |
| Rain outlook (7-day forecast, home station) | `DRY`: HIGH water need / LOW water need | −25 / +5 |
| Rain outlook | `WET`: MEDIUM or HIGH water need | +5 |

Verdict: score **65 or more** = `GOOD_FIT`; **40 or more** = `POSSIBLE`; otherwise `NOT_RECOMMENDED_NOW`. Outside the
planting season a species is never better than `POSSIBLE`. Each species shows up to three reasons: the season reason
plus the two rules that moved the score most. The overall `feasibility` summary says which inputs were really used.

Honesty notes:

- **Soil is the user's own choice.** The app does not detect it. "Not sure" means soil is ignored.
- **Air and rain are real data, but only with a home station**, and air is modelled area data (section 3), not a sensor at
  the planting spot. Without a home station, or if air or weather data is unavailable, those inputs are skipped and the
  screen says so; the advice still works.
- Each species' pollution tolerance, soil suitability and planting places (migration V6) are **indicative values written
  from general knowledge, not agronomic advice**. Check with a forest department or a local nursery before planting.
- The point values and the "polluted" cut-off above are EcoPulse's own simple choices, not a published standard.

---

## 5. Sources (for the report)

- US EPA, "Final Updates to the Air Quality Index (AQI) for Particulate Matter" fact sheet, Feb 2024.
  https://www.epa.gov/system/files/documents/2024-02/pm-naaqs-air-quality-index-fact-sheet.pdf
- 40 CFR Part 58, Appendix G, Table 2 (AQI breakpoints, including PM10).
  https://www.law.cornell.edu/cfr/text/40/appendix-G_to_part_58
- Pakistan Environmental Protection Agency, National Standards for Drinking Water Quality (S.R.O. 1064(I)/2010),
  and PSQCA drinking-water standard: pH 6.5 – 8.5, TDS below 1000 mg/L, turbidity below 5 NTU.
  https://faolex.fao.org/docs/pdf/pak206474.pdf
- WHO, Guidelines for Drinking-water Quality (pH, TDS and turbidity guidance).
- Open-Meteo Air Quality API (CAMS European Air Quality and global atmospheric composition forecasts), CC BY 4.0.
  https://open-meteo.com/en/docs/air-quality-api