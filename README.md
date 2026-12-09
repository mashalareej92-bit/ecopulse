# EcoPulse

EcoPulse is an Android app with a Spring Boot backend. It shows air quality (live or simulated) and simulated water quality,
sends threshold alerts, suggests trees to plant, estimates rainwater harvest, and maps
community pollution reports. There is no login: each installation is an anonymous device profile.

The API is defined in [docs/api-contract.md](docs/api-contract.md), which is the source of truth
for both apps.

## Prerequisites

| Tool | Version |
|---|---|
| JDK | 21 or newer, up to 25 |
| Maven | 3.9+ (or use the one bundled with your IDE) |
| MySQL | 8.4 |
| Android Studio | Recent stable release (includes the Android SDK and Gradle) |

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

### 2. Add your local password

Copy `backend/src/main/resources/application-local.yml.example` to `application-local.yml` in the
same folder. Its only setting is the database password:

```yaml
spring:
  datasource:
    password: choose-a-password
```

`application-local.yml` is git-ignored. Never commit it.

### 3. Run

Run `com.ecopulse.EcoPulseApplication` from your IDE, or from `backend/`:

```bash
mvn spring-boot:run
```

The API listens on `http://localhost:8080/api/v1`, and Swagger UI is at
`http://localhost:8080/swagger-ui.html`. Run the tests with `mvn test`. They use an in-memory
H2 database, so MySQL is not needed for them.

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

To run offline or for a demo with frequent readings, without editing any file:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--ecopulse.air.source=simulated
```

## Android setup

1. Open the `android/` folder in Android Studio.
2. Set the backend address in `android/local.properties` (git-ignored, created by Android Studio):

   ```properties
   # Emulator: 10.0.2.2 is the emulator's alias for your laptop's localhost
   api.baseUrl=http://10.0.2.2:8080/api/v1/

   # Real phone on the same Wi-Fi: use your laptop's IP address instead
   # api.baseUrl=http://192.168.1.20:8080/api/v1/
   ```

   If you leave it out, the emulator address is used. The trailing `/` is required by Retrofit.
3. Run the `app` configuration. Plain `http` is allowed only in debug builds.

### Map tiles (CARTO key, optional)

The reports map uses CARTO Voyager tiles, which have English place labels and are sharp on phone screens.
CARTO requires a free API key:

1. Request one at <https://carto.com/basemaps/apikey> (an email address is needed, no CARTO account).
2. Add it to `android/local.properties`, then rebuild:

   ```properties
   carto.apiKey=your-key-here
   ```

Without a key the app still builds and works: the map falls back to plain OpenStreetMap tiles, which label
many places in Urdu and look softer. `local.properties` is git-ignored; never put the key in a committed file.
The CARTO usage terms are in [docs/api-contract.md](docs/api-contract.md), under "Map tiles".

### Emulator cannot reach the backend (timeout)

If the app shows "Cannot reach the server" and Logcat shows a 10 s SocketTimeoutException to 10.0.2.2,
Windows Firewall is dropping the emulator's traffic. Workaround that needs no firewall change:

1. Start the backend, then run once per emulator start:
   `adb reverse tcp:8080 tcp:8080`   (adb is in <Android SDK>\platform-tools)
2. In android/local.properties set: `api.baseUrl=http://localhost:8080/api/v1/`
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
├── docs/        API contract, ERD, UML, test documentation
└── postman/     Postman collection and environment
```

## Branch rules

- Do all work on a feature branch, e.g. `feature/air-quality`. Never commit directly to `main`.
- Merge to `main` only when the feature works end to end (backend, Android and tests).
- Any change to `docs/api-contract.md` follows the change rule at the top of that file.
- Never force-push.
