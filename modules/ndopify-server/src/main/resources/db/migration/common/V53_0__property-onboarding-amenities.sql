ALTER TABLE T_ONBOARDING_DRAFT
    ADD COLUMN furniture_type VARCHAR(30) DEFAULT NULL,
    ADD COLUMN water_meter BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN dedicated_water_meter BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN water_tank BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN water_well BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN electricity_meter BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN dedicated_electricity_meter BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN generator_set BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN solar_panel BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN road_paved BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN track_accessible_by_car BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN track_inaccessible_by_car BOOLEAN NOT NULL DEFAULT false;
