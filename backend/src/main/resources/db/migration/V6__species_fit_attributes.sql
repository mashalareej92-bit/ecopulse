-- Fit attributes of the plant species, for the area-aware planting advice (P2: ranking, reasons, "where to plant").
--
-- The values are INDICATIVE general guidance, from widely known characteristics of each species. They are not
-- agronomic advice and have not been checked on the ground: verify with a forest department or a local nursery.
--
--   pollution_tolerance: how well the species copes with polluted (dusty, smoky) air: LOW, MEDIUM or HIGH.
--   soil_suitability:    soils it does well in, a comma-separated set of SANDY, LOAMY, CLAY. Empty means unknown.
--   planting_context:    places it suits, a comma-separated set of ROADSIDE, HOME_GARDEN, PARK, WATERSIDE.
--
-- Safe on an existing database: the columns have defaults, so existing rows stay valid (MEDIUM, unknown, unknown)
-- until the UPDATEs below fill them. Species are matched by scientific_name (unique), never by id.

ALTER TABLE tree_species ADD COLUMN pollution_tolerance VARCHAR(10) NOT NULL DEFAULT 'MEDIUM';
ALTER TABLE tree_species ADD COLUMN soil_suitability VARCHAR(40) NOT NULL DEFAULT '';
ALTER TABLE tree_species ADD COLUMN planting_context VARCHAR(80) NOT NULL DEFAULT '';

ALTER TABLE tree_species
    ADD CONSTRAINT ck_tree_species_pollution_tolerance CHECK (pollution_tolerance IN ('LOW', 'MEDIUM', 'HIGH'));

UPDATE tree_species SET pollution_tolerance = 'HIGH',   soil_suitability = 'SANDY,LOAMY',      planting_context = 'ROADSIDE,HOME_GARDEN,PARK'  WHERE scientific_name = 'Azadirachta indica';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'ROADSIDE,PARK,WATERSIDE'    WHERE scientific_name = 'Dalbergia sissoo';
UPDATE tree_species SET pollution_tolerance = 'HIGH',   soil_suitability = 'SANDY,LOAMY,CLAY', planting_context = 'ROADSIDE,PARK'              WHERE scientific_name = 'Vachellia nilotica';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'PARK'                       WHERE scientific_name = 'Senegalia modesta';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'ROADSIDE,HOME_GARDEN,PARK'  WHERE scientific_name = 'Cassia fistula';
UPDATE tree_species SET pollution_tolerance = 'HIGH',   soil_suitability = 'SANDY,LOAMY,CLAY', planting_context = 'ROADSIDE,PARK'              WHERE scientific_name = 'Pongamia pinnata';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'LOAMY,CLAY',       planting_context = 'HOME_GARDEN,PARK,WATERSIDE' WHERE scientific_name = 'Syzygium cumini';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'LOAMY',            planting_context = 'HOME_GARDEN,PARK'          WHERE scientific_name = 'Mangifera indica';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'HOME_GARDEN'               WHERE scientific_name = 'Psidium guajava';
UPDATE tree_species SET pollution_tolerance = 'LOW',    soil_suitability = 'SANDY,LOAMY',      planting_context = 'HOME_GARDEN'               WHERE scientific_name = 'Citrus limon';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'HOME_GARDEN'               WHERE scientific_name = 'Moringa oleifera';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY,CLAY', planting_context = 'HOME_GARDEN,PARK'          WHERE scientific_name = 'Ziziphus mauritiana';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'LOAMY,CLAY',       planting_context = 'ROADSIDE,PARK,WATERSIDE'    WHERE scientific_name = 'Terminalia arjuna';
UPDATE tree_species SET pollution_tolerance = 'HIGH',   soil_suitability = 'SANDY,LOAMY,CLAY', planting_context = 'ROADSIDE,PARK'              WHERE scientific_name = 'Albizia lebbeck';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'ROADSIDE,HOME_GARDEN,PARK'  WHERE scientific_name = 'Bauhinia variegata';
UPDATE tree_species SET pollution_tolerance = 'HIGH',   soil_suitability = 'SANDY,LOAMY,CLAY', planting_context = 'ROADSIDE,PARK,WATERSIDE'    WHERE scientific_name = 'Ficus religiosa';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'PARK'                       WHERE scientific_name = 'Olea europaea subsp. cuspidata';
UPDATE tree_species SET pollution_tolerance = 'LOW',    soil_suitability = 'SANDY,LOAMY',      planting_context = 'PARK'                       WHERE scientific_name = 'Pinus roxburghii';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY',            planting_context = 'ROADSIDE,PARK'              WHERE scientific_name = 'Prosopis cineraria';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY,CLAY', planting_context = 'ROADSIDE,PARK'              WHERE scientific_name = 'Salvadora persica';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'HOME_GARDEN'               WHERE scientific_name = 'Punica granatum';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY',      planting_context = 'HOME_GARDEN,ROADSIDE'      WHERE scientific_name = 'Lawsonia inermis';
UPDATE tree_species SET pollution_tolerance = 'HIGH',   soil_suitability = 'SANDY,LOAMY',      planting_context = 'ROADSIDE,PARK,HOME_GARDEN'  WHERE scientific_name = 'Dodonaea viscosa';
UPDATE tree_species SET pollution_tolerance = 'MEDIUM', soil_suitability = 'SANDY,LOAMY,CLAY', planting_context = 'WATERSIDE,HOME_GARDEN,PARK' WHERE scientific_name = 'Vitex negundo';
