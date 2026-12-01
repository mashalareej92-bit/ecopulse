-- =====================================================================
-- Seed data: monitoring stations used by the sensor simulator.
-- These are virtual stations at city-centre coordinates; all their
-- readings are labelled SIMULATED.
-- =====================================================================

INSERT INTO station (name, city, region, latitude, longitude) VALUES
    ('Islamabad Station',  'Islamabad',  'POTOHAR',       33.684400, 73.047900),
    ('Rawalpindi Station', 'Rawalpindi', 'POTOHAR',       33.565100, 73.016900),
    ('Lahore Station',     'Lahore',     'PUNJAB_PLAINS', 31.520400, 74.358700),
    ('Karachi Station',    'Karachi',    'SINDH',         24.860700, 67.001100),
    ('Peshawar Station',   'Peshawar',   'KPK',           34.015100, 71.524900);
