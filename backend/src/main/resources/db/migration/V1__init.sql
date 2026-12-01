-- =====================================================================
-- EcoPulse schema, version 1 (plan doc section 5, approved 27 Nov 2026)
-- MySQL 8.4. Applied automatically by Flyway on application start.
-- NEVER edit this file after it has been applied: add V3__..., V4__... instead.
-- Enum-like columns are VARCHAR, mapped with @Enumerated(EnumType.STRING).
-- All timestamps are stored in UTC.
-- =====================================================================

-- Monitoring stations (seeded in V2). Readings belong to a station.
CREATE TABLE station (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    name       VARCHAR(100) NOT NULL,
    city       VARCHAR(60)  NOT NULL,
    region     VARCHAR(30)  NOT NULL,
    latitude   DECIMAL(9,6) NOT NULL,
    longitude  DECIMAL(9,6) NOT NULL,
    CONSTRAINT pk_station PRIMARY KEY (id),
    CONSTRAINT uq_station_name UNIQUE (name),
    CONSTRAINT ck_station_latitude CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_station_longitude CHECK (longitude BETWEEN -180 AND 180)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- One anonymous profile per app installation (decision #19: no login).
-- The app generates a random UUID on first launch and sends it as X-Device-Id.
CREATE TABLE users (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    device_id            VARCHAR(64)  NOT NULL,
    display_name         VARCHAR(60)  NULL,
    home_station_id      BIGINT       NULL,
    pm25_threshold       DECIMAL(6,1) NOT NULL DEFAULT 55.5,
    pm10_threshold       DECIMAL(6,1) NOT NULL DEFAULT 255.0,
    water_alerts_enabled BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_device_id UNIQUE (device_id),
    CONSTRAINT fk_users_home_station FOREIGN KEY (home_station_id) REFERENCES station (id),
    CONSTRAINT ck_users_pm25_threshold CHECK (pm25_threshold BETWEEN 1 AND 999),
    CONSTRAINT ck_users_pm10_threshold CHECK (pm10_threshold BETWEEN 1 AND 999)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Simulated air readings (Feature 1).
CREATE TABLE air_reading (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    station_id  BIGINT       NOT NULL,
    pm25        DECIMAL(6,1) NOT NULL,
    pm10        DECIMAL(6,1) NOT NULL,
    category    VARCHAR(40)  NOT NULL,
    source      VARCHAR(20)  NOT NULL DEFAULT 'SIMULATED',
    recorded_at DATETIME(6)  NOT NULL,
    CONSTRAINT pk_air_reading PRIMARY KEY (id),
    CONSTRAINT fk_air_reading_station FOREIGN KEY (station_id) REFERENCES station (id),
    CONSTRAINT ck_air_reading_pm25 CHECK (pm25 >= 0),
    CONSTRAINT ck_air_reading_pm10 CHECK (pm10 >= 0),
    INDEX idx_air_reading_station_time (station_id, recorded_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Simulated water readings (Feature 2).
CREATE TABLE water_reading (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    station_id    BIGINT       NOT NULL,
    ph            DECIMAL(4,2) NOT NULL,
    tds_mg_l      DECIMAL(7,1) NOT NULL,
    turbidity_ntu DECIMAL(6,2) NOT NULL,
    status        VARCHAR(30)  NOT NULL,
    source        VARCHAR(20)  NOT NULL DEFAULT 'SIMULATED',
    recorded_at   DATETIME(6)  NOT NULL,
    CONSTRAINT pk_water_reading PRIMARY KEY (id),
    CONSTRAINT fk_water_reading_station FOREIGN KEY (station_id) REFERENCES station (id),
    CONSTRAINT ck_water_reading_ph CHECK (ph BETWEEN 0 AND 14),
    CONSTRAINT ck_water_reading_tds CHECK (tds_mg_l >= 0),
    CONSTRAINT ck_water_reading_turbidity CHECK (turbidity_ntu >= 0),
    INDEX idx_water_reading_station_time (station_id, recorded_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Alerts for a user. Each alert points at exactly one reading of its own type.
CREATE TABLE alert (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    user_id          BIGINT       NOT NULL,
    alert_type       VARCHAR(10)  NOT NULL,
    severity         VARCHAR(10)  NOT NULL,
    title            VARCHAR(120) NOT NULL,
    message          VARCHAR(500) NOT NULL,
    air_reading_id   BIGINT       NULL,
    water_reading_id BIGINT       NULL,
    is_read          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_alert PRIMARY KEY (id),
    CONSTRAINT fk_alert_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_alert_air_reading FOREIGN KEY (air_reading_id) REFERENCES air_reading (id),
    CONSTRAINT fk_alert_water_reading FOREIGN KEY (water_reading_id) REFERENCES water_reading (id),
    CONSTRAINT ck_alert_exactly_one_reading CHECK (
        (alert_type = 'AIR'   AND air_reading_id IS NOT NULL AND water_reading_id IS NULL)
        OR
        (alert_type = 'WATER' AND water_reading_id IS NOT NULL AND air_reading_id IS NULL)
    ),
    INDEX idx_alert_user_read_time (user_id, is_read, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Native tree species (reference data, seeded later from Bilawal's list).
CREATE TABLE tree_species (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    common_name     VARCHAR(80)  NOT NULL,
    urdu_name       VARCHAR(80)  NULL,
    scientific_name VARCHAR(120) NOT NULL,
    description     VARCHAR(500) NOT NULL,
    water_need      VARCHAR(10)  NOT NULL,
    source_url      VARCHAR(255) NOT NULL,
    CONSTRAINT pk_tree_species PRIMARY KEY (id),
    CONSTRAINT uq_tree_species_common_name UNIQUE (common_name),
    CONSTRAINT uq_tree_species_scientific_name UNIQUE (scientific_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Which species suit which region in which planting season (many-to-many).
CREATE TABLE species_suitability (
    species_id BIGINT      NOT NULL,
    region     VARCHAR(30) NOT NULL,
    season     VARCHAR(10) NOT NULL,
    CONSTRAINT pk_species_suitability PRIMARY KEY (species_id, region, season),
    CONSTRAINT fk_species_suitability_species FOREIGN KEY (species_id) REFERENCES tree_species (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Trees a user has planted (Feature 3).
CREATE TABLE plantation_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL,
    species_id    BIGINT       NOT NULL,
    tree_count    INT          NOT NULL,
    location_name VARCHAR(120) NOT NULL,
    latitude      DECIMAL(9,6) NULL,
    longitude     DECIMAL(9,6) NULL,
    planted_on    DATE         NOT NULL,
    notes         VARCHAR(500) NULL,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_plantation_log PRIMARY KEY (id),
    CONSTRAINT fk_plantation_log_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_plantation_log_species FOREIGN KEY (species_id) REFERENCES tree_species (id),
    CONSTRAINT ck_plantation_log_tree_count CHECK (tree_count BETWEEN 1 AND 10000),
    CONSTRAINT ck_plantation_log_latitude CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_plantation_log_longitude CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    INDEX idx_plantation_log_user_date (user_id, planted_on)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Saved rainwater calculations (Feature 4).
CREATE TABLE rainwater_calculation (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    user_id               BIGINT        NOT NULL,
    roof_area_m2          DECIMAL(8,2)  NOT NULL,
    roof_type             VARCHAR(20)   NOT NULL,
    runoff_factor         DECIMAL(3,2)  NOT NULL,
    latitude              DECIMAL(9,6)  NOT NULL,
    longitude             DECIMAL(9,6)  NOT NULL,
    forecast_days         TINYINT       NOT NULL,
    rainfall_mm           DECIMAL(7,2)  NOT NULL,
    rainfall_source       VARCHAR(10)   NOT NULL,
    harvested_litres      DECIMAL(12,1) NOT NULL,
    suggested_tank_litres INT           NOT NULL,
    created_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_rainwater_calculation PRIMARY KEY (id),
    CONSTRAINT fk_rainwater_calculation_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_rainwater_calculation_area CHECK (roof_area_m2 > 0),
    CONSTRAINT ck_rainwater_calculation_runoff CHECK (runoff_factor BETWEEN 0 AND 1),
    CONSTRAINT ck_rainwater_calculation_days CHECK (forecast_days BETWEEN 0 AND 16),
    CONSTRAINT ck_rainwater_calculation_rainfall CHECK (rainfall_mm >= 0),
    INDEX idx_rainwater_calculation_user_time (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Community pollution reports (Feature 5). Photo file lives on disk; only its path is stored.
CREATE TABLE pollution_report (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    user_id     BIGINT        NOT NULL,
    category    VARCHAR(30)   NOT NULL,
    description VARCHAR(1000) NOT NULL,
    latitude    DECIMAL(9,6)  NOT NULL,
    longitude   DECIMAL(9,6)  NOT NULL,
    photo_path  VARCHAR(255)  NULL,
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_pollution_report PRIMARY KEY (id),
    CONSTRAINT fk_pollution_report_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_pollution_report_latitude CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_pollution_report_longitude CHECK (longitude BETWEEN -180 AND 180),
    INDEX idx_pollution_report_location (latitude, longitude),
    INDEX idx_pollution_report_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
