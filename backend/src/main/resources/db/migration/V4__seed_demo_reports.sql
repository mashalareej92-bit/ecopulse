-- =====================================================================================
-- V4: DEMO DATA for the presentation. Not real reports.
--
-- One demo user ("Demo Reporter") and 30 pollution reports from the last 10 days, so the
-- reports list, the 7/30/90-day map views and the on-device heatmap have something to show:
--   * three tight clusters (all points within about 300 m, each inside one 0.01 degree heatmap
--     cell, so each shows as HIGH): Islamabad (7), Rawalpindi (6), Lahore (6);
--   * 11 scattered single reports in Islamabad, Rawalpindi, Lahore, Karachi and Peshawar.
-- Times are relative to when this migration runs (UTC), 2 to 220 hours back; 26 rows fall
-- in the last 7 days, 4 are 7 to 10 days old. No photos (photo_path NULL, so hasPhoto is false).
--
-- V3 is reserved for another developer's species seed; spring.flyway.out-of-order lets it
-- still be applied after this one. Plain SQL for MySQL 8.4 (Flyway runs it on one connection,
-- so the @demo_user session variable is available to the INSERT below).
-- To remove the demo data later, write a new migration; never edit this one.
-- =====================================================================================

-- The demo user. Skipped if that device id already exists, so the migration can never fail on
-- the unique key. created_at is set explicitly in UTC: the column default uses the session
-- time zone, which is not necessarily UTC.
INSERT INTO users (device_id, display_name, created_at)
SELECT '00000000-0000-4000-8000-000000000001', 'Demo Reporter', UTC_TIMESTAMP(6)
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE device_id = '00000000-0000-4000-8000-000000000001');

SET @demo_user = (SELECT id FROM users WHERE device_id = '00000000-0000-4000-8000-000000000001');

INSERT INTO pollution_report (user_id, category, description, latitude, longitude, photo_path, created_at)
VALUES
    -- Islamabad cluster (G-9 / G-10 Markaz area, about 33.6844, 73.0479)
    (@demo_user, 'WASTE_BURNING',   'Shopkeepers burning cardboard and plastic behind the market every evening.', 33.684400, 73.047900, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR)),
    (@demo_user, 'SMOKE',           'Thick smoke drifting over the street from a pile of burning leaves and rubbish.', 33.685100, 73.047200, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 9 HOUR)),
    (@demo_user, 'GARBAGE_DUMPING', 'Overflowing garbage bins left uncollected for three days near the bus stop.', 33.683800, 73.048600, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 20 HOUR)),
    (@demo_user, 'WASTE_BURNING',   'Plastic waste set on fire in the empty plot next to the park.', 33.684700, 73.046900, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 45 HOUR)),
    (@demo_user, 'SMOKE',           'Smoke from a tandoor and burning tyres makes it hard to breathe on the footpath.', 33.683600, 73.047600, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 70 HOUR)),
    (@demo_user, 'GARBAGE_DUMPING', 'Construction debris and household waste dumped on the green belt.', 33.685300, 73.048400, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 130 HOUR)),
    (@demo_user, 'WASTE_BURNING',   'Night-time burning of mixed waste behind the shops, strong chemical smell.', 33.684100, 73.048800, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 200 HOUR)),
    -- Rawalpindi cluster (Raja Bazaar area, about 33.5651, 73.0169)
    (@demo_user, 'WATER_POLLUTION', 'Dark, foul-smelling water flowing into the nullah from a drain pipe.', 33.565100, 73.016900, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 HOUR)),
    (@demo_user, 'GARBAGE_DUMPING', 'Heaps of rotting vegetables and plastic bags dumped along the bazaar lane.', 33.565800, 73.016200, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 16 HOUR)),
    (@demo_user, 'SMOKE',           'Generator exhaust filling the narrow street with black smoke.', 33.564500, 73.017500, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 33 HOUR)),
    (@demo_user, 'WATER_POLLUTION', 'Sewage overflowing from a blocked manhole onto the road.', 33.565500, 73.017800, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 58 HOUR)),
    (@demo_user, 'WASTE_BURNING',   'Shop waste burned in the open at closing time, smoke enters nearby homes.', 33.564300, 73.016300, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 96 HOUR)),
    (@demo_user, 'GARBAGE_DUMPING', 'Garbage thrown directly into the nullah under the small bridge.', 33.566000, 73.017100, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 175 HOUR)),
    -- Lahore cluster (near 31.5204, 74.3587; kept north of 31.52 so it stays in one 0.01 degree heatmap cell)
    (@demo_user, 'INDUSTRIAL',      'Small factory releasing grey smoke from a low chimney all afternoon.', 31.520400, 74.358700, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 HOUR)),
    (@demo_user, 'SMOKE',           'Brick kiln smoke visible over the rooftops, eyes burning outside.', 31.521100, 74.358000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 12 HOUR)),
    (@demo_user, 'INDUSTRIAL',      'Dyeing unit washing coloured water into the street drain.', 31.521800, 74.359400, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 27 HOUR)),
    (@demo_user, 'WASTE_BURNING',   'Rubber offcuts being burned in the open behind a workshop.', 31.520700, 74.357800, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 52 HOUR)),
    (@demo_user, 'INDUSTRIAL',      'Metal workshop grinding dust and fumes spreading into the lane.', 31.522200, 74.358400, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 110 HOUR)),
    (@demo_user, 'OTHER',           'Loud diesel engines and dust from trucks parked here all night.', 31.521400, 74.359600, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 190 HOUR)),
    -- Scattered: Islamabad, Rawalpindi, Lahore, Karachi, Peshawar
    (@demo_user, 'OTHER',           'Stray dust storm from an uncovered construction site near the market.', 33.729400, 73.075600, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 7 HOUR)),
    (@demo_user, 'INDUSTRIAL',      'Industrial area unit venting smoke without any filter.', 33.656000, 73.037000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 40 HOUR)),
    (@demo_user, 'WATER_POLLUTION', 'Oily film on standing water near the Saddar car workshops.', 33.597300, 73.047900, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 24 HOUR)),
    (@demo_user, 'GARBAGE_DUMPING', 'Plastic and medical waste dumped on the bank of Nullah Leh.', 33.615000, 73.055000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 85 HOUR)),
    (@demo_user, 'WATER_POLLUTION', 'Untreated waste water entering the Ravi river from an outlet.', 31.595000, 74.300000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 14 HOUR)),
    (@demo_user, 'INDUSTRIAL',      'Chemical smell and smoke from factories in the industrial estate.', 31.469700, 74.341000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 150 HOUR)),
    (@demo_user, 'WATER_POLLUTION', 'Lyari river full of black sewage and floating plastic.', 24.870000, 66.995000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 30 HOUR)),
    (@demo_user, 'INDUSTRIAL',      'Tannery waste water discharged into an open channel in Korangi.', 24.830000, 67.120000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 64 HOUR)),
    (@demo_user, 'GARBAGE_DUMPING', 'Plastic bottles and food waste left all over the beach.', 24.813800, 67.030000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 220 HOUR)),
    (@demo_user, 'SMOKE',           'Heavy traffic smoke and dust along the ring road at rush hour.', 34.005000, 71.560000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 18 HOUR)),
    (@demo_user, 'OTHER',           'Strong burning smell at night, source not clear, many residents coughing.', 33.980000, 71.430000, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 120 HOUR));
