# EcoPulse

EcoPulse is an Android app with a Spring Boot backend. It shows air quality (live or simulated) and simulated water quality,
sends threshold alerts, suggests trees to plant, estimates rainwater harvest, and maps
community pollution reports. There is no login: each installation is an anonymous device profile.

The API is defined in [docs/api-contract.md](docs/api-contract.md), which is the source of truth
for both apps.

## Prerequisites

| Tool | Version |
|---|---|
| JDK | 21 or newer, up to 25 (the backend is built for Java 21) |
| Maven | 3.9+ (or use the one bundled with your IDE) |
| MySQL | 8.4 |
| Android Studio | Recent stable release (includes the Android SDK, Gradle and its own JDK, the "jbr") |
| Internet | Needed for live air data, the rain forecast, and map tiles. Everything else works offline |

## Backend setup

### 1. Create the database and user

Run once in the MySQL client as `root`:

```sql
CREATE DATABASE ecopulse CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'ecopulse_app'@'localhost' IDENTIFIED BY 'choose-a-password';
GRANT ALL PRIVILEGES ON ecopulse.* TO 'ecopulse_app'@'localhost';
FLUSH PRIVILEGES;
```

You don't need to create any tables. Flyway creates and seeds them from
`backend/src/main/resources/db/migration` the first time the app starts.

### 2. Add your local settings (`application-local.yml`)

Copy `backend/src/main/resources/application-local.yml.example` to `application-local.yml` in the
same folder. It must contain the database password you chose in step 1:

```yaml
spring:
  datasource:
    password: choose-a-password
```

Optionally, say where pollution-report photos are kept. The default is `uploads/photos` inside `backend/`
(created on start-up, git-ignored). To put them elsewhere, add to the same file:

```yaml
ecopulse:
  photos:
    dir: C:/ecopulse-photos
```

`application-local.yml` is git-ignored. Never commit it.

### 3. Run

Run `com.ecopulse.EcoPulseApplication` from your IDE, or from `backend/`:

```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

The `local` profile is what loads `application-local.yml`. It is already the default in `application.yml`, so
plain `mvn spring-boot:run` does the same; the flag only makes it explicit. (The quotes matter in PowerShell.)

The API listens on port 8080 on all network interfaces: `http://localhost:8080/api/v1`. Swagger UI is at
`http://localhost:8080/swagger-ui.html`. On the first start Flyway creates the tables and seeds the five stations and the
tree species, and the backend writes 24 hours of simulated water history so the charts have data.

### Air data: live or simulated

Air quality data: Open-Meteo.com (CAMS), CC BY 4.0.

By default the backend reads current PM2.5 and PM10 for all stations from the
[Open-Meteo Air Quality API](https://open-meteo.com/en/docs/air-quality-api), in one request every 30 minutes.
No API key is needed; the free tier is for non-commercial use, under 10,000 calls a day. If the call fails, or
has no values for a station, a simulated reading is stored instead and a `WARN` is logged. Every reading's
`source` field says `LIVE` or `SIMULATED`. Water readings are always simulated.

Settings (in `application.yml`):

| Setting | Default | Meaning |
|---|---|---|
| `ecopulse.air.source` | `live` | `live`, or `simulated` to never call Open-Meteo |
| `ecopulse.air.poll-interval` | `30m` | live mode; shorter values are raised to 30 minutes |
| `ecopulse.air.base-url` | `https://air-quality-api.open-meteo.com` | API address |

To run offline or for a demo with frequent readings (a new simulated reading every 2 minutes), without editing any file:

```bash
mvn spring-boot:run "-Dspring-boot.run.arguments=--ecopulse.air.source=simulated"
```

Or set it once in `application-local.yml`:

```yaml
ecopulse:
  air:
    source: simulated
```

Any other value than `live` or `simulated` stops the backend at start-up with a clear message. To switch off all
background readings (air and water), set `ecopulse.simulator.enabled` to `false`; this is what the tests do.

## Android setup

1. Open the `android/` folder in Android Studio. It creates `android/local.properties` (git-ignored) with `sdk.dir`,
   the path of your Android SDK. If you build from the command line without Android Studio, add it yourself:

   ```properties
   # Windows: backslashes are doubled and the colon is escaped
   sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
   ```
2. Set the backend address in the same file. Which value depends on how the app reaches your laptop:

   ```properties
   # Emulator: 10.0.2.2 is the emulator's alias for your laptop's localhost (this is the default)
   api.baseUrl=http://10.0.2.2:8080/api/v1/

   # Real phone on USB: forward the port first (see "Emulator cannot reach the backend" below),
   # then use the phone's own localhost
   # api.baseUrl=http://127.0.0.1:8080/api/v1/

   # Real phone on the same Wi-Fi: your laptop's IP address (allow port 8080 in Windows Firewall)
   # api.baseUrl=http://192.168.1.20:8080/api/v1/
   ```

   If you leave it out, the emulator address is used. The trailing `/` is required by Retrofit.
   Rebuild after changing it.
3. Run the `app` configuration. Plain `http` is allowed only in debug builds.

### Gradle needs the right Java on Windows (JAVA_HOME)

Android Studio uses its own JDK, so builds from the IDE just work. From a terminal, Gradle uses whatever `JAVA_HOME`
points at, and a wrong or old JDK (for example Java 8) fails with a confusing "unsupported class file" or "Java version"
error. Point `JAVA_HOME` at Android Studio's bundled JDK for that terminal:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"     # use your own install folder
```

(In Git Bash: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.) To make it permanent for Gradle only,
add `org.gradle.java.home=C:/Program Files/Android/Android Studio/jbr` to `%USERPROFILE%\.gradle\gradle.properties`,
not to the project's `gradle.properties`.

### Map tiles (CARTO key, optional)

The reports map uses CARTO Voyager tiles, which have English place labels and are sharp on phone screens.
CARTO requires a free API key:

1. Request one at <https://carto.com/basemaps/apikey> (an email address is needed, no CARTO account).
2. Add it to `android/local.properties`, then rebuild:

   ```properties
   carto.apiKey=your-key-here
   ```

Without a key (`carto.apiKey` empty or missing) the app still builds and works: the map falls back to plain
OpenStreetMap tiles, which label many places in Urdu and look softer. `local.properties` is git-ignored; never put the key in a committed file.
The CARTO usage terms are in [docs/api-contract.md](docs/api-contract.md), under "Map tiles".

### Emulator cannot reach the backend (timeout), and using a phone over USB

If the app shows "Cannot reach the server" and Logcat shows a 10 s SocketTimeoutException to 10.0.2.2,
Windows Firewall is dropping the emulator's traffic. Workaround that needs no firewall change. It is also the way to
use a real phone over a USB cable:

1. Start the backend, then run once per emulator start or cable connection:
   `adb reverse tcp:8080 tcp:8080`   (adb is in <Android SDK>\platform-tools)
2. In android/local.properties set: `api.baseUrl=http://127.0.0.1:8080/api/v1/` (`localhost` works too)
3. Rebuild and run the app.

### Alert notifications (polling, not push)

The app can show a notification when a new air or water alert arrives for your home station. This is **local
polling**, not instant push: there is no Firebase and no server-side sending.

- A background job (Android WorkManager) asks the API for unread alerts about **every 15 minutes**, when the phone
  has a network connection. Android decides the exact time and may delay it, especially in battery saver.
- The app also checks once when you **open it** (at most once a minute), so a demo does not need a 15-minute wait.
- Which alerts count as new is decided by alert id, against the last one notified. The first check after
  installing only records where things stand, so old alerts are not announced.
- More than three new alerts at once become one "N new environmental alerts" notification.
- Android 13 and later ask for permission: once, after you set a home station. If you say no, Settings explains how
  to change it. The Notifications switch in Settings turns the checks off completely. It is stored on the phone only.
- Warning and critical alerts use the high-importance channel "EcoPulse urgent alerts"; information alerts use
  "EcoPulse alerts". Both can be tuned in the phone's notification settings.

Because air alerts follow the hourly Open-Meteo data (see "Air data"), a live air alert can reach the phone more than
an hour after it started, plus up to 15 minutes of polling.

## Running the tests

Backend (from `backend/`; uses an in-memory H2 database, so MySQL is not needed):

```bash
mvn test
```

Android (from `android/`, with `JAVA_HOME` set as above; these are plain JVM unit tests, no emulator needed):

```powershell
.\gradlew.bat testDebugUnitTest
```

The Android build and tests do not need the backend to be running. Reports are written to
`backend/target/surefire-reports` and `android/app/build/reports/tests`. The migrations are not applied by the
normal backend tests (they build the schema from the entities); a dedicated test runs the real migration files on H2.
The first real MySQL start is where a new migration is applied to your database.

## Data sources

| Data | Where it comes from |
|---|---|
| Air quality | **Live** by default: [Open-Meteo](https://open-meteo.com/en/docs/air-quality-api) CAMS model, CC BY 4.0. These are modelled values for the area around each station, not readings from a sensor at the station. If Open-Meteo fails, or `ecopulse.air.source=simulated`, readings are simulated and say `SIMULATED` |
| Water quality | **Simulated by design.** There is no public real-time source for drinking-water quality, so values are generated by a simulator, with an occasional Caution event so alerts can be shown. The app always labels them simulated and shows a "not a lab test" disclaimer |
| Rain forecast | Open-Meteo forecast, used by the rainwater calculator and the planting advice |
| Pollution reports | **User-generated.** Written (with an optional photo) by people using the app; the 30 demo reports in migration V4 are made-up demo data |
| Map | CARTO Voyager tiles with a key, otherwise OpenStreetMap tiles; both © OpenStreetMap contributors |

Licence and attribution details are in [docs/api-contract.md](docs/api-contract.md), under "Data sources, attribution and
licences". The classification rules, simulator behaviour and the assumptions behind the tank size and planting advice are
in [docs/thresholds.md](docs/thresholds.md).

## How planting advice is calculated

The Plantation screen ranks tree species for your **home station** and says why. Each species starts at 60 points
and gains or loses points for four things:

- **Season and region**: planting season now (+10) or not yet (-10).
- **Air**: if the home station's latest reading (no older than 6 hours) is unhealthy for sensitive groups or worse,
  species that tolerate pollution gain and sensitive ones lose.
- **Soil**: only if you pick Sandy, Loamy or Clay. "Not sure" means soil is ignored.
- **Rain**: the 7-day forecast for the home station. In a dry week thirsty species lose points.

The score becomes Good fit, Possible or Not recommended now, with up to three reasons and a "best planted in" line.

What this is and is not:

- Soil is **your choice**; the app does not detect it. Air and rain are real data, but only if you have set a home
  station. Without one, those two are skipped and the screen says so. A weather or air outage never breaks the page.
- Each species' pollution tolerance, soil suitability and planting places are **indicative values** written into
  migration V6. They are not agronomic advice; check with your forest department or a local nursery before planting.
- The existing disclaimer on the screen stays.

## Repository layout

```
EcoPulse/
├── android/     Android app (Java, Retrofit, osmdroid)
├── backend/     Spring Boot REST API (Java, JPA, Flyway, MySQL)
├── docs/        API contract (api-contract.md), thresholds and assumptions (thresholds.md); erd/ and tests/ are empty so far
└── postman/     Postman collection and environment (its Login and Register requests are left over from an earlier
                 plan; there is no login, so they do not work)
```

## Branch rules

- Do all work on a feature branch, e.g. `feature/air-quality`. Never commit directly to `main`.
- Merge to `main` only when the feature works end to end (backend, Android and tests).
- Any change to `docs/api-contract.md` follows the change rule at the top of that file.
- Never force-push.
