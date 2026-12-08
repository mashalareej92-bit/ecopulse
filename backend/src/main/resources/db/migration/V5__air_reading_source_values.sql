-- air_reading.source already exists since V1 (VARCHAR(20) NOT NULL DEFAULT 'SIMULATED'), so existing rows are
-- already SIMULATED. Live readings add the value LIVE; this limits the column to those two.
ALTER TABLE air_reading
    ADD CONSTRAINT ck_air_reading_source CHECK (source IN ('LIVE', 'SIMULATED'));
