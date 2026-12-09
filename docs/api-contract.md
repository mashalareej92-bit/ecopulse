# EcoPulse REST API Contract — v1

**Status:** Approved 27 Nov 2026 (Mashal, Umaina). Revised 28 Nov 2026: no login, anonymous device profiles (decision #19).
**Base URL:** `http://<host>:8080/api/v1`

> **Change rule:** any change to this file must be made in a PR that lists every affected
> Android class, backend class and diagram. Both developers approve before merge.
> Android and backend must never invent request/response fields that are not in this file.

---

## 1. Conventions

- **Format:** JSON everywhere, except `POST /reports` (multipart) and `GET /reports/{id}/photo` (image bytes).
- **Identity (no login):** on first launch the app generates a random UUID (v4), stores it, and sends
  it on **every request** as the header `X-Device-Id: <uuid>`. The backend finds the profile for that id,
  or creates one the first time it sees it. Exceptions that need no header: `GET /stations`, Swagger UI.
- **Security note:** there is no authentication. Any device on the demo network can call the API.
  This is a stated limitation of the project, not an oversight.
- **Field names:** camelCase.
- **Timestamps:** ISO-8601 UTC, e.g. `2026-12-03T09:15:00Z`. Plain dates: `2026-12-03`.
  Android converts to PKT for display.
- **Decimals:** JSON numbers (not strings).
- **Enums:** UPPER_SNAKE_CASE strings, e.g. `"UNHEALTHY"`, `"WATER_POLLUTION"`.
- **Optional fields** are marked `?`. Absent optional values are sent as `null`, never omitted from responses.

### Paging

Lists that can grow accept `?page=0&size=20` (page starts at 0, size max 100) and return:

```json
{ "items": [], "page": 0, "size": 20, "totalItems": 57, "totalPages": 3 }
```

### Status codes

| Code | Meaning |
|---|---|
| 200 | OK |
| 201 | Created (response has the created object) |
| 204 | No Content |
| 400 | Validation failed / bad parameter |
| 404 | Not found (also used for another device's resource, so ids are never confirmed) |
| 405 | HTTP method not allowed on this path (`METHOD_NOT_ALLOWED`) |
| 413 | Uploaded file too large |
| 415 | Unsupported photo type (`UNSUPPORTED_FILE_TYPE`) or unsupported request `Content-Type` (`UNSUPPORTED_MEDIA_TYPE`) |
| 503 | Open-Meteo unavailable and no cached forecast |

### Error body (all errors, produced only by `GlobalExceptionHandler`)

```json
{
  "timestamp": "2026-12-03T09:15:00Z",
  "status": 400,
  "error": "VALIDATION_FAILED",
  "message": "Request has invalid fields",
  "path": "/api/v1/plantation/logs",
  "fieldErrors": [
    { "field": "treeCount", "message": "must be between 1 and 10000" }
  ]
}
```

`fieldErrors` is an empty array when not applicable.

**Error codes:** `VALIDATION_FAILED`, `MISSING_DEVICE_ID`, `INVALID_DEVICE_ID`, `NOT_FOUND`,
`METHOD_NOT_ALLOWED`, `FILE_TOO_LARGE`, `UNSUPPORTED_FILE_TYPE`, `UNSUPPORTED_MEDIA_TYPE`,
`WEATHER_UNAVAILABLE`, `INTERNAL_ERROR`.

A missing `X-Device-Id` header returns 400 `MISSING_DEVICE_ID`; a value that is not a UUID returns
400 `INVALID_DEVICE_ID`. If X-Device-Id is missing, `MISSING_DEVICE_ID` is returned before any body validation.

Missing, wrongly typed or out-of-range query parameters return 400 `VALIDATION_FAILED` with a
`fieldErrors` entry named after the parameter (e.g. `hours`).

Android shows `message` to the user and highlights the input fields named in `fieldErrors`.

---

## 2. Shared shapes

```json
// StationDto
{ "id": 1, "name": "Islamabad Station", "city": "Islamabad", "region": "POTOHAR",
  "latitude": 33.684400, "longitude": 73.047900 }

// UserDto (the device profile)
{ "id": 7, "displayName": "Mashal",
  "homeStation": { /* StationDto */ }, "pm25Threshold": 55.5, "pm10Threshold": 255.0,
  "waterAlertsEnabled": true, "createdAt": "2026-11-28T10:00:00Z" }
```

`displayName` and `homeStation` are `null` until the user sets them. The device id itself is never
returned by the API. Threshold defaults are placeholders until `docs/thresholds.md` is final.

---

## 3. Endpoints

### User and stations

| ID | Method + path | Request | Success | Errors |
|---|---|---|---|---|
| U1 | `GET /users/me` | — | 200 `UserDto` (profile is created on first call) | 400 device id |
| U2 | `PUT /users/me/settings` | `{displayName?, homeStationId, pm25Threshold, pm10Threshold, waterAlertsEnabled}` | 200 `UserDto` | 400, 404 station |
| S1 | `GET /stations` (no header needed) | — | 200 `[StationDto]` | — |

The app calls U1 once at startup; this creates the profile so every later call has one.

### Dashboard

| ID | Method + path | Request | Success | Errors |
|---|---|---|---|---|
| D1 | `GET /dashboard` | — | 200 `{station, latestAir, latestWater, unreadAlerts, treesPlanted, myReports, totalReports}` | 400 device id |

`station` = user's home station (`StationDto` or `null`); `latestAir` / `latestWater` = same shape as Q1 / W1 or `null`.

### Air quality

| ID | Method + path | Request | Success | Errors |
|---|---|---|---|---|
| Q1 | `GET /air/latest?stationId=` (default: home station) | — | 200 `{id, station, pm25, pm10, category, healthAdvice: [string], source: "LIVE" \| "SIMULATED", recordedAt}` | 400 no station given and no home station, 404 no readings yet |
| Q2 | `GET /air/history?stationId=&hours=24` (hours 1–168) | — | 200 `[AirReadingDto]`, oldest first | 400 |

`category`: `GOOD`, `MODERATE`, `UNHEALTHY_SENSITIVE`, `UNHEALTHY`, `VERY_UNHEALTHY`, `HAZARDOUS`
(breakpoints in `docs/thresholds.md`).

`source` (added with live data; older clients can ignore it):

- `LIVE`: modelled values from the Open-Meteo Air Quality API (CAMS). `recordedAt` is the model's observation
  time (hourly, UTC), so it can be up to about an hour old.
- `SIMULATED`: made up by the backend, either because it is configured so or because the live call failed or
  had no values for that station.

Air quality data: Open-Meteo.com (CAMS), CC BY 4.0. This attribution must be shown wherever live values are.

### Water quality

| ID | Method + path | Request | Success | Errors |
|---|---|---|---|---|
| W1 | `GET /water/latest?stationId=` | — | 200 `{id, station, ph, tdsMgL, turbidityNtu, status, flags: [{parameter, value, level, note}], disclaimer, source: "SIMULATED", recordedAt}` | 400, 404 |
| W2 | `GET /water/history?stationId=&hours=24` | — | 200 `[WaterReadingDto]`, oldest first | 400 |

`status`: `NORMAL`, `CAUTION`, `NEEDS_FURTHER_TESTING`. `flags[].parameter`: `PH`, `TDS`, `TURBIDITY`;
`flags[].level`: same values as `status`. `disclaimer` is always present and must always be displayed.

### Alerts

| ID | Method + path | Request | Success | Errors |
|---|---|---|---|---|
| L1 | `GET /alerts?unreadOnly=false&page=0&size=20` | — | 200 page of `{id, alertType, severity, title, message, read, createdAt}` | 400 device id |
| L2 | `GET /alerts/unread-count` | — | 200 `{count}` | 400 device id |
| L3 | `PATCH /alerts/{id}/read` | — | 204, no body | 400 device id, 400 `{id}` not a number, 404 (not found or not yours) |
| L4 | `PATCH /alerts/read-all` | — | 204, no body | 400 device id |

`alertType`: `AIR`, `WATER`. `severity`: `INFO`, `WARNING`, `CRITICAL`.

**Marking as read (L3, L4):**

- Both take no request body and answer `204 No Content` with an empty body. Both only ever touch the calling
  device's own alerts.
- Both are idempotent: marking an alert that is already read, or calling L4 when nothing is unread (or the device has
  no alerts), is still `204` and changes nothing.
- L3 for an id that does not exist **and** for an alert that belongs to another device returns the same
  `404 NOT_FOUND` (`"Alert {id} not found"`), so the API never confirms that an id exists. The other device's alert
  is left unread.
- A `{id}` that is not a number is `400 VALIDATION_FAILED`, as for any bad path parameter.
- A missing or invalid `X-Device-Id` is `400 MISSING_DEVICE_ID` / `400 INVALID_DEVICE_ID`, before anything else.
- Effect on the other endpoints: L1 then shows `read: true` for those alerts (and `unreadOnly=true` leaves them
  out), and L2's `count` drops accordingly. A new alert is always unread.

### Plantation advisor

| ID | Method + path | Request | Success | Errors |
|---|---|---|---|---|
| P1 | `GET /plantation/regions` | — | 200 `[{code, label}]` | 400 device id |
| P2 | `GET /plantation/recommendations?region=&season=&soil=` (`season` optional; default = current or next planting season; `soil` optional) | — | 200 `{region, season, isPlantingSeasonNow, advice, species: [{id, commonName, urduName, scientificName, description, waterNeed, fit, fitReasons, plantingContext}], rainOutlook?, feasibility}` | 400 bad region/season/soil |
| P3 | `POST /plantation/logs` | `{speciesId, treeCount, locationName, latitude?, longitude?, plantedOn, notes?}` | 201 `PlantationLogDto` | 400, 404 species |
| P4 | `GET /plantation/logs?page=0&size=20` | — | 200 page of `PlantationLogDto` + `totalTrees` | 400 device id |

`region`: `POTOHAR`, `PUNJAB_PLAINS`, `SINDH`, `KPK`, `BALOCHISTAN`, `NORTHERN`.
`season`: `SPRING`, `MONSOON`. `waterNeed`: `LOW`, `MEDIUM`, `HIGH`.
`PlantationLogDto` = `{id, species: {id, commonName}, treeCount, locationName, latitude, longitude, plantedOn, notes, createdAt}`.

**P2 `rainOutlook`** (optional, additive): `{level, totalRainMm7d}` or `null`. `totalRainMm7d` is the
total forecast rain (mm, 2 decimals) for the next 7 days at the user's **home station**, from the same
Open-Meteo forecast and 30-minute cache as the rainwater calculator (`CACHED` data is used when Open-Meteo
is down). `level`: `WET` (total ≥ 10 mm), `MODERATE` (2 mm ≤ total < 10 mm), `DRY` (total < 2 mm).
It is `null` when the user has no home station, or when the forecast is unavailable and nothing is cached.
P2 never fails because of the weather: it still answers 200 (the server logs a warning).
The `region` parameter does not change the outlook; it always describes the home station.

**P2 area-aware fit** (additive; old clients simply ignore the new fields).

- `soil` (optional): `SANDY`, `LOAMY` or `CLAY`, exactly as written. Missing or empty = "not sure": soil has no
  effect on the result. Any other value is a 400 `VALIDATION_FAILED`.
- Per species: `fit` is `GOOD_FIT`, `POSSIBLE` or `NOT_RECOMMENDED_NOW`; `fitReasons` is 1-3 codes, most important
  first (`SEASON_NOW`, `PLAN_AHEAD`, `TOLERATES_POLLUTION`, `SENSITIVE_TO_POLLUTION`, `SUITS_SOIL`, `POOR_SOIL_MATCH`,
  `NEEDS_WATER_DRY_WEEK`, `DROUGHT_HARDY`, `RAIN_EXPECTED`); `plantingContext` is a list (possibly empty) drawn from
  `ROADSIDE`, `HOME_GARDEN`, `PARK`, `WATERSIDE`, always in that order. `species` is sorted best fit first, then by
  `commonName`.
- Score = 60, +10 in season / -10 not yet; polluted air (latest reading category UNHEALTHY_SENSITIVE or worse):
  high-tolerance +15, low-tolerance -35; chosen soil: suits +15, does not suit -20; DRY week: high water need -25,
  low +5; WET week: medium/high +5. Verdict: >= 65 `GOOD_FIT`, >= 40 `POSSIBLE`, otherwise `NOT_RECOMMENDED_NOW`;
  out of season a species is never better than `POSSIBLE`.
- Inputs that are missing are skipped, never an error. Air comes from the **home station's** latest reading and is
  ignored if older than 6 hours; rain is `rainOutlook`. With no home station both are skipped.
- `feasibility`: `{level, summary, homeStationUsed, airQualityUsed, rainOutlookUsed, soilUsed}`. `level` is
  `GOOD_TIME`, `CAUTION` or `PLAN_AHEAD`; `summary` is one plain sentence; the four booleans say which inputs
  actually shaped the answer.
- Pollution tolerance, soil suitability and planting context are indicative attributes of the seeded species
  (migration V6), to be checked with a forest department or nursery. They are guidance, not agronomic advice.

### Rainwater calculator

| ID | Method + path | Request | Success | Errors |
|---|---|---|---|---|
| R1 | `POST /rainwater/calculate` | `{roofAreaM2, roofType, latitude, longitude, forecastDays?, manualRainfallMm?, householdSize?, storageDays?}` | 200 `{id, rainfallMm, dailyRainfall: [{date, mm}], runoffFactor, harvestedLitres, suggestedTankLitres, rainfallSource, forecastFetchedAt, formula, demandLitresPerDay?, daysCovered?, recommendedTankLitres?, exactTankLitres?, litresPerPersonPerDay?, sizingNote?}` (also saves the calculation) | 400, 503 `WEATHER_UNAVAILABLE` |
| R2 | `GET /rainwater/history?page=0&size=20` | — | 200 page of the R1 response shape + `roofAreaM2`, `roofType`, `createdAt` | 400 device id |

`roofType`: `CONCRETE`, `METAL`, `TILE`, `OTHER`. `rainfallSource`: `FORECAST`, `CACHED`, `MANUAL`.
`forecastDays` defaults to 7. When `manualRainfallMm` is sent, Open-Meteo is not called,
`dailyRainfall` is `[]` and `rainfallSource` is `MANUAL`.
Formula: Harvested water (L) = Rainfall (mm) × Roof area (m²) × Runoff factor.

**Tank size for a household (optional, added to R1; older clients are unaffected):**

- `householdSize` (whole number of people, 1–50) switches it on. `storageDays` (whole number, 1–60; default 14) is the
  number of days of household use the tank should cover; without `householdSize` it is ignored. Anything outside the
  ranges, or not a whole number, is `400 VALIDATION_FAILED` with a `fieldErrors` entry named after the field.
- Without `householdSize` the request and response are exactly as before and all six new response fields are `null`.
  `suggestedTankLitres` is never changed: it stays "harvested × 1.2, rounded up to a common tank size".
- With `householdSize` (people):
  - `litresPerPersonPerDay` = 100. This is an **assumption**, not a standard: litres one person uses per day for
    non-drinking household needs (washing, cleaning, toilet flushing, garden). Real use varies with habits and the
    house. The app states it next to the result.
  - `demandLitresPerDay` = people × `litresPerPersonPerDay`.
  - `daysCovered` = `harvestedLitres` ÷ `demandLitresPerDay`, one decimal (half up). How long this rain would last.
  - `exactTankLitres` = the smaller of `harvestedLitres` × 1.2 (the same 20% safety margin as `suggestedTankLitres`) and
    `demandLitresPerDay` × `storageDays`, one decimal. A tank larger than what the household uses in `storageDays` days
    is not worth building, so the second figure is a cap.
  - `recommendedTankLitres` = `exactTankLitres` rounded **up** to the next common tank size: 500, 1000, 1500, 2000, 3000,
    5000, 10000, 20000 L, and above 20000 L the next multiple of 10000. Rounding up means it can sit a little above the
    cap. With no rain expected it is the smallest size, 500 L.
  - `sizingNote`: one plain sentence on why the tank is that size (capped at the storage days, or collected rain plus
    the margin).
- The household fields are answered per request and are **not stored** (no database change). The saved calculation, and
  therefore R2 history, is as before; household values are not part of it.

### Pollution reports and heatmap

| ID | Method + path | Request | Success | Errors |
|---|---|---|---|---|
| M1 | `POST /reports` (multipart/form-data) | part `data` (application/json): `{category, description, latitude, longitude}`; optional part `photo` (JPEG/PNG, ≤ 5 MB) | 201 `ReportDto` | 400, 413 `FILE_TOO_LARGE`, 415 `UNSUPPORTED_FILE_TYPE` |
| M2 | `GET /reports?days=30&minLat=&maxLat=&minLon=&maxLon=` (bounds optional) | — | 200 `[ReportDto]` | 400 |
| M3 | `GET /reports/{id}` | — | 200 `ReportDto` | 404 |
| M4 | `GET /reports/{id}/photo` | — | 200 `image/jpeg` or `image/png` bytes | 404 (no report or no photo) |
| M5 | `GET /reports/heatmap?days=30&cellSizeDeg=0.01` **(not implemented in v1)** | — | 200 `[{centerLat, centerLon, count, intensity}]` | 400 |
| M6 | `GET /reports/mine?page=0&size=20` **(not implemented in v1)** | — | 200 page of `ReportDto` | 400 device id |

**Note:** M5 (server-side heatmap) and M6 (my reports) are not implemented in v1; the app builds the heatmap on the device from M2.

#### Map tiles (not part of this API)

The Android map (osmdroid) loads tiles directly from the tile provider, never through this backend.
With a CARTO key it uses CARTO Voyager; without one, OpenStreetMap Mapnik.

CARTO basemap terms, read December 2026 (<https://carto.com/legal/basemap-terms/>,
<https://docs.carto.com/faqs/carto-basemaps>):

- Raster tiles need an API key (since 25 September 2026).
- Free for non-commercial use, which includes educational and academic use, up to 5 million tile requests a month.
- CARTO and OpenStreetMap must be credited visibly on the map.
- Tiles may be cached on the user's device for at most 30 days.
- Tiles must not be proxied or cached on a server, or downloaded in bulk.
- CARTO may change or withdraw the service.

Risk to note: the key is built into the APK, so anyone who has the app can extract it.

`ReportDto` = `{id, category, description, latitude, longitude, hasPhoto, reporterName, createdAt}`.
`reporterName` = the reporter's `displayName`, or `"Anonymous"` if they have not set one.
`category`: `SMOKE`, `WASTE_BURNING`, `GARBAGE_DUMPING`, `WATER_POLLUTION`, `INDUSTRIAL`, `OTHER`.
`intensity`: `LOW`, `MEDIUM`, `HIGH`.

---

## 4. Validation rules

| Field | Rule |
|---|---|
| `X-Device-Id` (header) | Required except on `GET /stations`; must be a UUID |
| `displayName` | Optional, 2–60 chars |
| `pm25Threshold`, `pm10Threshold` | 1–999, at most 1 decimal place |
| `homeStationId` | Must exist |
| `hours` | 1–168 |
| `treeCount` | Integer 1–10000 |
| `locationName` | 2–120 chars |
| `plantedOn` | Not in the future, not before 2000-01-01 |
| `notes` | ≤ 500 chars |
| `roofAreaM2` | 1–5000 |
| `roofType` | `CONCRETE`, `METAL`, `TILE`, `OTHER` |
| `forecastDays` | 1–16 (Open-Meteo maximum) |
| `manualRainfallMm` | Optional, 0–1000 |
| `householdSize` | Optional, whole number 1–50 |
| `storageDays` | Optional, whole number 1–60 (default 14; ignored without `householdSize`) |
| `latitude` / `longitude` | −90 to 90 / −180 to 180 |
| `description` (report) | 10–1000 chars |
| `category` (report) | One of the report categories above |
| `photo` | JPEG or PNG, ≤ 5 MB |
| `days` | 1–365 |
| `cellSizeDeg` | 0.005–0.1 |
| `page` / `size` | page ≥ 0; size 1–100 |

---

## 5. Method choices (viva notes)

- `POST /rainwater/calculate` is POST, not GET, because it creates a history record and is not idempotent.
- `PATCH /alerts/{id}/read` changes one field of an existing resource, so PATCH, not PUT.
- Another device's alert returns 404, so the API never confirms that the id exists.
- No login (decision #19): a UUID per installation keeps data per person without asking for an account. The trade-off is no protection on a shared network, which is acceptable for a local demo and stated as a limitation.
- `PUT /users/me/settings` replaces the whole settings object, so PUT.
