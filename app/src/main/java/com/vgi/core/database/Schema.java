package com.vgi.core.database;

/** SQL for schema version 1. Measurements are stored metric; days are epoch days; times are epoch ms. */
final class Schema {
    private Schema() { }

    static final String[] V1 = {
        // Universal location hierarchy (SRS 3.3) as one self-referencing table.
        "CREATE TABLE locations (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "parent_id INTEGER REFERENCES locations(id) ON DELETE CASCADE," +
            "level TEXT NOT NULL," +
            "environment TEXT NOT NULL," +
            "name TEXT NOT NULL CHECK(length(trim(name)) > 0)," +
            "area_m2 REAL NOT NULL DEFAULT 0 CHECK(area_m2 >= 0)," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL," +
            "updated_at INTEGER NOT NULL," +
            "deleted_at INTEGER)",
        "CREATE INDEX idx_locations_parent ON locations(parent_id)",
        "CREATE INDEX idx_locations_env ON locations(environment)",

        "CREATE TABLE vegetable_families (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "name TEXT NOT NULL UNIQUE)",

        "CREATE TABLE vegetable_species (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "common_name TEXT NOT NULL," +
            "scientific_name TEXT NOT NULL," +
            "family_id INTEGER NOT NULL REFERENCES vegetable_families(id)," +
            "category TEXT," +
            "temp_min_c REAL, temp_opt_low_c REAL, temp_opt_high_c REAL, temp_max_c REAL, base_temp_c REAL," +
            "min_light_hours REAL, dli_min REAL, ph_min REAL, ph_max REAL," +
            "days_to_maturity_min INTEGER, days_to_maturity_max INTEGER," +
            "in_row_spacing_cm REAL, row_spacing_cm REAL, min_container_litres REAL," +
            "water_mm_per_week REAL, kc_mid REAL," +
            "yield_kg_m2_min REAL, yield_kg_m2_max REAL," +
            "container_suitable INTEGER NOT NULL DEFAULT 0," +
            "hydroponic_suitable INTEGER NOT NULL DEFAULT 0," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL," +
            "updated_at INTEGER NOT NULL," +
            "deleted_at INTEGER)",
        "CREATE INDEX idx_species_family ON vegetable_species(family_id)",
        "CREATE VIRTUAL TABLE vegetable_species_fts USING fts4(common_name, scientific_name, family, category)",

        "CREATE TABLE planting_batches (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "species_id INTEGER NOT NULL REFERENCES vegetable_species(id)," +
            "plant_count INTEGER NOT NULL CHECK(plant_count > 0)," +
            "planting_day INTEGER NOT NULL," +
            "expected_harvest_day INTEGER," +
            "stage TEXT NOT NULL DEFAULT 'GERMINATION'," +
            "status TEXT NOT NULL DEFAULT 'ACTIVE'," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL," +
            "updated_at INTEGER NOT NULL," +
            "deleted_at INTEGER)",
        "CREATE INDEX idx_batches_location ON planting_batches(location_id)",
        "CREATE INDEX idx_batches_harvest ON planting_batches(status, expected_harvest_day)",

        "CREATE TABLE growth_observations (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "batch_id INTEGER NOT NULL REFERENCES planting_batches(id) ON DELETE CASCADE," +
            "observed_day INTEGER NOT NULL," +
            "stage TEXT," +
            "height_cm REAL, leaf_count INTEGER, stem_diameter_mm REAL," +
            "flower_count INTEGER, fruit_count INTEGER, health_score INTEGER," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_obs_batch ON growth_observations(batch_id)",

        "CREATE TABLE irrigation_records (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "irrigated_day INTEGER NOT NULL," +
            "method TEXT NOT NULL," +
            "litres REAL NOT NULL CHECK(litres >= 0)," +
            "created_at INTEGER NOT NULL)",

        "CREATE TABLE harvest_records (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "batch_id INTEGER NOT NULL REFERENCES planting_batches(id) ON DELETE CASCADE," +
            "harvest_day INTEGER NOT NULL," +
            "quantity_kg REAL NOT NULL CHECK(quantity_kg >= 0)," +
            "rejected_kg REAL NOT NULL DEFAULT 0 CHECK(rejected_kg >= 0)," +
            "grade TEXT," +
            "created_at INTEGER NOT NULL)",

        "CREATE TABLE expenses (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER REFERENCES locations(id) ON DELETE SET NULL," +
            "category TEXT NOT NULL," +
            "amount REAL NOT NULL CHECK(amount >= 0)," +
            "spent_day INTEGER NOT NULL," +
            "note TEXT," +
            "created_at INTEGER NOT NULL)",

        "CREATE TABLE sales (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "batch_id INTEGER REFERENCES planting_batches(id) ON DELETE SET NULL," +
            "quantity_kg REAL NOT NULL CHECK(quantity_kg >= 0)," +
            "price_per_kg REAL NOT NULL CHECK(price_per_kg >= 0)," +
            "sold_day INTEGER NOT NULL," +
            "created_at INTEGER NOT NULL)",

        "CREATE TABLE roles (code TEXT PRIMARY KEY, name TEXT NOT NULL)",
        "CREATE TABLE users (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "display_name TEXT NOT NULL," +
            "role_code TEXT NOT NULL REFERENCES roles(code)," +
            "pin_hash TEXT," +
            "created_at INTEGER NOT NULL)",

        "CREATE TABLE application_settings (key TEXT PRIMARY KEY, value TEXT)",

        "CREATE TABLE backup_history (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "action TEXT NOT NULL," +
            "file_path TEXT NOT NULL," +
            "size_bytes INTEGER," +
            "sha256 TEXT," +
            "created_at INTEGER NOT NULL)",
    };

    /** Version 2: soil and growing-media tests (FR-019), fertilizer inventory and applications (FR-020). */
    static final String[] MIGRATION_2 = {
        "CREATE TABLE soil_tests (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "test_day INTEGER NOT NULL," +
            "medium TEXT NOT NULL," +
            "texture TEXT," +
            "sand_pct REAL, silt_pct REAL, clay_pct REAL," +
            "ph REAL CHECK(ph IS NULL OR (ph >= 0 AND ph <= 14))," +
            "ec_ds_m REAL CHECK(ec_ds_m IS NULL OR ec_ds_m >= 0)," +
            "moisture_pct REAL, organic_matter_pct REAL," +
            "n_ppm REAL, p_ppm REAL, k_ppm REAL," +
            "drainage TEXT," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_soil_location ON soil_tests(location_id, test_day)",

        "CREATE TABLE fertilizers (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "name TEXT NOT NULL CHECK(length(trim(name)) > 0)," +
            "kind TEXT NOT NULL," +
            "n_pct REAL NOT NULL DEFAULT 0 CHECK(n_pct >= 0 AND n_pct <= 100)," +
            "p2o5_pct REAL NOT NULL DEFAULT 0 CHECK(p2o5_pct >= 0 AND p2o5_pct <= 100)," +
            "k2o_pct REAL NOT NULL DEFAULT 0 CHECK(k2o_pct >= 0 AND k2o_pct <= 100)," +
            "micronutrients TEXT," +
            "stock_kg REAL CHECK(stock_kg IS NULL OR stock_kg >= 0)," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL," +
            "updated_at INTEGER NOT NULL," +
            "deleted_at INTEGER)",

        "CREATE TABLE fertilizer_applications (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "fertilizer_id INTEGER NOT NULL REFERENCES fertilizers(id)," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "batch_id INTEGER REFERENCES planting_batches(id) ON DELETE SET NULL," +
            "status TEXT NOT NULL DEFAULT 'APPLIED'," +
            "applied_day INTEGER NOT NULL," +
            "quantity_kg REAL NOT NULL CHECK(quantity_kg > 0)," +
            "method TEXT," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_fert_app_location ON fertilizer_applications(location_id, status, applied_day)",
        "CREATE INDEX idx_fert_app_product ON fertilizer_applications(fertilizer_id)",
    };

    /** Version 3: pest and disease scouting and treatments (FR-023), symptom-check history (FR-022). */
    static final String[] MIGRATION_3 = {
        "CREATE TABLE pest_records (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "batch_id INTEGER REFERENCES planting_batches(id) ON DELETE SET NULL," +
            "record_day INTEGER NOT NULL," +
            "kind TEXT NOT NULL CHECK(kind IN ('OBSERVATION','TREATMENT'))," +
            "problem_code TEXT," +
            "problem_name TEXT NOT NULL CHECK(length(trim(problem_name)) > 0)," +
            "severity INTEGER NOT NULL DEFAULT 0 CHECK(severity BETWEEN 0 AND 5)," +
            "incidence_pct REAL CHECK(incidence_pct IS NULL OR (incidence_pct >= 0 AND incidence_pct <= 100))," +
            "pest_count REAL CHECK(pest_count IS NULL OR pest_count >= 0)," +
            "method TEXT," +
            "treatment TEXT," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_pest_location ON pest_records(location_id, record_day)",

        "CREATE TABLE diagnoses (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "diagnosis_day INTEGER NOT NULL," +
            "crop_name TEXT," +
            "symptoms TEXT NOT NULL," +
            "top_code TEXT," +
            "top_name TEXT," +
            "score REAL," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
    };

    /** Version 4: irrigation details on the existing records, and irrigation schedules (FR-021). */
    static final String[] MIGRATION_4 = {
        "ALTER TABLE irrigation_records ADD COLUMN duration_min REAL",
        "ALTER TABLE irrigation_records ADD COLUMN moisture_pct REAL",
        "ALTER TABLE irrigation_records ADD COLUMN notes TEXT",
        "CREATE INDEX idx_irrigation_location ON irrigation_records(location_id, irrigated_day)",

        "CREATE TABLE irrigation_schedules (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "method TEXT NOT NULL," +
            "interval_days INTEGER NOT NULL CHECK(interval_days BETWEEN 1 AND 30)," +
            "litres REAL NOT NULL CHECK(litres > 0)," +
            "start_day INTEGER NOT NULL," +
            "last_done_day INTEGER," +
            "active INTEGER NOT NULL DEFAULT 1," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
    };
    /** FR-024: readings typed in by hand now; the device and source columns are ready for sensors (FR-025). */
    static final String[] MIGRATION_5 = {
        "CREATE TABLE sensor_readings (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "read_day INTEGER NOT NULL," +
            "read_minute INTEGER NOT NULL CHECK(read_minute BETWEEN 0 AND 1439)," +
            "metric TEXT NOT NULL," +
            "value REAL NOT NULL," +
            "source TEXT NOT NULL DEFAULT 'MANUAL'," +
            "device_id INTEGER," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_readings_location ON sensor_readings(location_id, read_day)",
    };
    /** FR-016 nursery: seed lots, sowings followed until transplanting, and seedling checks. */
    static final String[] MIGRATION_6 = {
        "CREATE TABLE seed_lots (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "species_id INTEGER NOT NULL REFERENCES vegetable_species(id)," +
            "variety TEXT, supplier TEXT, lot_code TEXT," +
            "seeds_received INTEGER NOT NULL CHECK(seeds_received > 0)," +
            "received_day INTEGER NOT NULL," +
            "use_by_day INTEGER," +
            "claimed_germination_pct REAL," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL," +
            "deleted_at INTEGER)",

        "CREATE TABLE nursery_sowings (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "species_id INTEGER NOT NULL REFERENCES vegetable_species(id)," +
            "seed_lot_id INTEGER REFERENCES seed_lots(id)," +
            "location_id INTEGER REFERENCES locations(id) ON DELETE SET NULL," +
            "sown_day INTEGER NOT NULL," +
            "seeds_sown INTEGER NOT NULL CHECK(seeds_sown > 0)," +
            "container TEXT," +
            "planned_transplant_day INTEGER NOT NULL," +
            "status TEXT NOT NULL DEFAULT 'GROWING'," +
            "transplanted_day INTEGER," +
            "transplanted_count INTEGER NOT NULL DEFAULT 0," +
            "batch_id INTEGER REFERENCES planting_batches(id) ON DELETE SET NULL," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_sowings_lot ON nursery_sowings(seed_lot_id)",

        "CREATE TABLE seedling_checks (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "sowing_id INTEGER NOT NULL REFERENCES nursery_sowings(id) ON DELETE CASCADE," +
            "check_day INTEGER NOT NULL," +
            "germinated INTEGER NOT NULL CHECK(germinated >= 0)," +
            "true_leaves INTEGER," +
            "height_cm REAL," +
            "quality INTEGER NOT NULL DEFAULT 0 CHECK(quality BETWEEN 0 AND 5)," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_checks_sowing ON seedling_checks(sowing_id, check_day)",
    };
    /** FR-012 / FR-013: hydroponic and aeroponic systems and their reservoir log. */
    static final String[] MIGRATION_7 = {
        "CREATE TABLE hydroponic_systems (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "name TEXT NOT NULL," +
            "system_type TEXT NOT NULL," +
            "reservoir_litres REAL NOT NULL CHECK(reservoir_litres > 0)," +
            "sites INTEGER NOT NULL DEFAULT 0," +
            "mist_on_sec INTEGER NOT NULL DEFAULT 0," +
            "mist_off_sec INTEGER NOT NULL DEFAULT 0," +
            "active INTEGER NOT NULL DEFAULT 1," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",

        "CREATE TABLE reservoir_events (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "system_id INTEGER NOT NULL REFERENCES hydroponic_systems(id) ON DELETE CASCADE," +
            "event_day INTEGER NOT NULL," +
            "kind TEXT NOT NULL," +
            "litres REAL," +
            "recipe TEXT," +
            "ph_after REAL," +
            "ec_after REAL," +
            "roots INTEGER NOT NULL DEFAULT 0," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_reservoir_system ON reservoir_events(system_id, event_day)",
    };

    /** v8: FR-030 quiz results, one row per attempt and user. */
    static final String[] MIGRATION_8 = {
        "CREATE TABLE learning_progress (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE," +
            "lesson_code TEXT NOT NULL," +
            "score INTEGER NOT NULL CHECK(score >= 0)," +
            "total INTEGER NOT NULL CHECK(total > 0 AND score <= total)," +
            "taken_at INTEGER NOT NULL)",
        "CREATE INDEX idx_learning_user ON learning_progress(user_id, lesson_code)",
    };

    /** v9: FR-031 virtual farming games, stored as their setup and action list (SRS table simulation_sessions). */
    static final String[] MIGRATION_9 = {
        "CREATE TABLE simulation_sessions (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE," +
            "species_id INTEGER NOT NULL REFERENCES vegetable_species(id)," +
            "environment TEXT NOT NULL," +
            "area_m2 REAL NOT NULL CHECK(area_m2 > 0)," +
            "mean_temp_c REAL NOT NULL," +
            "price_per_kg REAL NOT NULL CHECK(price_per_kg >= 0)," +
            "seed INTEGER NOT NULL," +
            "actions TEXT NOT NULL DEFAULT ''," +
            "status TEXT NOT NULL DEFAULT 'GROWING'," +
            "day INTEGER NOT NULL DEFAULT 0," +
            "score INTEGER," +
            "created_at INTEGER NOT NULL," +
            "updated_at INTEGER NOT NULL)",
        "CREATE INDEX idx_simulation_user ON simulation_sessions(user_id, updated_at)",
    };

    /** v10: FR-006 to FR-011 site profiles and the growing units inside a location. */
    static final String[] MIGRATION_10 = {
        "CREATE TABLE site_profiles (" +
            "location_id INTEGER PRIMARY KEY REFERENCES locations(id) ON DELETE CASCADE," +
            "sun_hours REAL," +
            "exposure TEXT," +
            "wind TEXT," +
            "drainage TEXT," +
            "water_storage_l REAL," +
            "light_watts REAL," +
            "light_hours REAL," +
            "kwh_price REAL," +
            "max_load_kg_m2 REAL," +
            "notes TEXT," +
            "updated_at INTEGER NOT NULL)",
        "CREATE TABLE growing_units (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "kind TEXT NOT NULL," +
            "name TEXT NOT NULL," +
            "length_m REAL," +
            "width_m REAL," +
            "volume_l REAL," +
            "quantity INTEGER NOT NULL DEFAULT 1 CHECK(quantity >= 1)," +
            "levels INTEGER NOT NULL DEFAULT 1 CHECK(levels >= 1)," +
            "media TEXT," +
            "notes TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_units_location ON growing_units(location_id)",
    };

    /** v11: FR-017 growth photos of a batch; the pictures are files in the app's private storage. */
    static final String[] MIGRATION_11 = {
        "CREATE TABLE growth_photos (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "batch_id INTEGER NOT NULL REFERENCES planting_batches(id) ON DELETE CASCADE," +
            "taken_day INTEGER NOT NULL," +
            "file_name TEXT NOT NULL," +
            "caption TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_photos_batch ON growth_photos(batch_id, taken_day)",
    };

    /** v12: research trials (SRS tables research_experiments; plots link treatments to planting batches). */
    static final String[] MIGRATION_12 = {
        "CREATE TABLE research_experiments (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "title TEXT NOT NULL CHECK(length(trim(title)) > 0)," +
            "hypothesis TEXT," +
            "factor TEXT NOT NULL," +
            "start_day INTEGER NOT NULL," +
            "closed INTEGER NOT NULL DEFAULT 0," +
            "conclusion TEXT," +
            "created_at INTEGER NOT NULL)",
        "CREATE TABLE experiment_treatments (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "experiment_id INTEGER NOT NULL REFERENCES research_experiments(id) ON DELETE CASCADE," +
            "name TEXT NOT NULL," +
            "description TEXT," +
            "is_control INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE experiment_plots (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "treatment_id INTEGER NOT NULL REFERENCES experiment_treatments(id) ON DELETE CASCADE," +
            "batch_id INTEGER NOT NULL REFERENCES planting_batches(id) ON DELETE CASCADE," +
            "UNIQUE(treatment_id, batch_id))",
        "CREATE INDEX idx_treatments_experiment ON experiment_treatments(experiment_id)",
        "CREATE INDEX idx_plots_treatment ON experiment_plots(treatment_id)",
    };

    /** v13: FR-006 field boundaries, the corners of a location's outline in order. */
    static final String[] MIGRATION_13 = {
        "CREATE TABLE field_boundaries (" +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "seq INTEGER NOT NULL," +
            "lat REAL NOT NULL CHECK(lat BETWEEN -90 AND 90)," +
            "lon REAL NOT NULL CHECK(lon BETWEEN -180 AND 180)," +
            "PRIMARY KEY(location_id, seq))",
    };

    /** v14: FR-007, FR-011 a batch may grow in one growing unit (zone, bed, rack…) of its location. */
    static final String[] MIGRATION_14 = {
        "ALTER TABLE planting_batches ADD COLUMN unit_id INTEGER REFERENCES growing_units(id) ON DELETE SET NULL",
        "CREATE INDEX idx_batches_unit ON planting_batches(unit_id)",
    };

    /** v15: FR-015 a location's monthly mean temperatures, and the season plan (planned sowings). */
    static final String[] MIGRATION_15 = {
        "CREATE TABLE climate_months (" +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "month INTEGER NOT NULL CHECK(month BETWEEN 1 AND 12)," +
            "mean_temp_c REAL NOT NULL CHECK(mean_temp_c BETWEEN -40 AND 45)," +
            "PRIMARY KEY(location_id, month))",
        "CREATE TABLE planned_plantings (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "location_id INTEGER NOT NULL REFERENCES locations(id) ON DELETE CASCADE," +
            "species_id INTEGER NOT NULL REFERENCES vegetable_species(id)," +
            "sow_day INTEGER NOT NULL," +
            "plants INTEGER NOT NULL CHECK(plants > 0)," +
            "note TEXT," +
            "batch_id INTEGER REFERENCES planting_batches(id) ON DELETE SET NULL," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_plans_location ON planned_plantings(location_id, sow_day)",
    };

    /** v16: FR-035 who changed what and when. The user's name is copied so the log survives removing a user. */
    static final String[] MIGRATION_16 = {
        "CREATE TABLE activity_log (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
            "user_id INTEGER," +
            "user_name TEXT NOT NULL," +
            "role_code TEXT," +
            "action TEXT NOT NULL," +
            "created_at INTEGER NOT NULL)",
        "CREATE INDEX idx_activity_time ON activity_log(created_at)",
    };

    /** v17: FR-006/FR-011 watering and readings may name the growing unit (bed, container, rack) they were for. */
    static final String[] MIGRATION_17 = {
        "ALTER TABLE irrigation_records ADD COLUMN unit_id INTEGER REFERENCES growing_units(id) ON DELETE SET NULL",
        "ALTER TABLE sensor_readings ADD COLUMN unit_id INTEGER REFERENCES growing_units(id) ON DELETE SET NULL",
        "CREATE INDEX idx_irrigation_unit ON irrigation_records(unit_id)",
        "CREATE INDEX idx_readings_unit ON sensor_readings(unit_id)",
    };
}
