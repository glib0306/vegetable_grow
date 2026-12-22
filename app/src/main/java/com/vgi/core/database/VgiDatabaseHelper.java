package com.vgi.core.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Local SQLite database (SRS section 8). Schema changes go through {@link #onUpgrade} as numbered,
 * versioned migrations; never edit an already-released migration.
 */
public class VgiDatabaseHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "vgi.db";
    public static final int DB_VERSION = 17;
    private static final String TAG = "VgiDatabase";

    private static volatile VgiDatabaseHelper instance;
    private final Context appContext;

    public static VgiDatabaseHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (VgiDatabaseHelper.class) {
                if (instance == null) instance = new VgiDatabaseHelper(context.getApplicationContext());
            }
        }
        return instance;
    }

    /** Closes and drops the singleton, used before restoring a backup over the database file. */
    public static synchronized void reset() {
        if (instance != null) {
            instance.close();
            instance = null;
        }
    }

    private VgiDatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.appContext = context;
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.beginTransaction();
        try {
            for (String sql : Schema.V1) db.execSQL(sql);
            // A new install gets every migration, so it matches an upgraded install exactly.
            for (String sql : Schema.MIGRATION_2) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_3) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_4) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_5) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_6) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_7) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_8) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_9) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_10) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_11) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_12) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_13) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_14) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_15) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_16) db.execSQL(sql);
            for (String sql : Schema.MIGRATION_17) db.execSQL(sql);
            seedReferenceData(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Versioned migrations, applied in order. SQLiteOpenHelper runs this inside one
        // transaction, so a failed migration leaves the old database untouched.
        if (oldVersion < 2) {
            for (String sql : Schema.MIGRATION_2) db.execSQL(sql);
        }
        if (oldVersion < 3) {
            for (String sql : Schema.MIGRATION_3) db.execSQL(sql);
        }
        if (oldVersion < 4) {
            for (String sql : Schema.MIGRATION_4) db.execSQL(sql);
        }
        if (oldVersion < 5) {
            for (String sql : Schema.MIGRATION_5) db.execSQL(sql);
        }
        if (oldVersion < 6) {
            for (String sql : Schema.MIGRATION_6) db.execSQL(sql);
        }
        if (oldVersion < 7) {
            for (String sql : Schema.MIGRATION_7) db.execSQL(sql);
        }
        if (oldVersion < 8) {
            for (String sql : Schema.MIGRATION_8) db.execSQL(sql);
        }
        if (oldVersion < 9) {
            for (String sql : Schema.MIGRATION_9) db.execSQL(sql);
        }
        if (oldVersion < 10) {
            for (String sql : Schema.MIGRATION_10) db.execSQL(sql);
        }
        if (oldVersion < 11) {
            for (String sql : Schema.MIGRATION_11) db.execSQL(sql);
        }
        if (oldVersion < 12) {
            for (String sql : Schema.MIGRATION_12) db.execSQL(sql);
        }
        if (oldVersion < 13) {
            for (String sql : Schema.MIGRATION_13) db.execSQL(sql);
        }
        if (oldVersion < 14) {
            for (String sql : Schema.MIGRATION_14) db.execSQL(sql);
        }
        if (oldVersion < 15) {
            for (String sql : Schema.MIGRATION_15) db.execSQL(sql);
        }
        if (oldVersion < 16) {
            for (String sql : Schema.MIGRATION_16) db.execSQL(sql);
        }
        if (oldVersion < 17) {
            for (String sql : Schema.MIGRATION_17) db.execSQL(sql);
        }
    }

    private void seedReferenceData(SQLiteDatabase db) {
        long now = System.currentTimeMillis();
        String[][] roles = {
                {"ADMINISTRATOR", "Administrator"}, {"FARM_OWNER", "Farm owner"},
                {"FARMER", "Farmer"}, {"GREENHOUSE_OPERATOR", "Greenhouse operator"},
                {"APARTMENT_GARDENER", "Apartment gardener"}, {"RESEARCHER", "Researcher"},
                {"STUDENT", "Student"}, {"READ_ONLY", "Read-only"}};
        for (String[] r : roles) {
            ContentValues v = new ContentValues();
            v.put("code", r[0]);
            v.put("name", r[1]);
            db.insertOrThrow("roles", null, v);
        }
        ContentValues owner = new ContentValues();
        owner.put("display_name", "Local owner");
        owner.put("role_code", "ADMINISTRATOR");
        owner.put("created_at", now);
        db.insertOrThrow("users", null, owner);

        putSetting(db, "units", "METRIC");
        putSetting(db, "theme", "SYSTEM");
        putSetting(db, "currency", "USD");

        seedSpecies(db, now);
    }

    private static void putSetting(SQLiteDatabase db, String key, String value) {
        ContentValues v = new ContentValues();
        v.put("key", key);
        v.put("value", value);
        db.insertWithOnConflict("application_settings", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Loads assets/vegetable_data/species.tsv (25 tab-separated columns). */
    private void seedSpecies(SQLiteDatabase db, long now) {
        Map<String, Long> families = new HashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                appContext.getAssets().open("vegetable_data/species.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().isEmpty() || line.startsWith("#")) continue;
                String[] c = line.split("\t", -1);
                if (c.length != 25) {
                    Log.w(TAG, "Skipping malformed species row: " + line);
                    continue;
                }
                Long familyId = families.get(c[2]);
                if (familyId == null) {
                    ContentValues f = new ContentValues();
                    f.put("name", c[2]);
                    familyId = db.insertOrThrow("vegetable_families", null, f);
                    families.put(c[2], familyId);
                }
                ContentValues v = new ContentValues();
                v.put("common_name", c[0]);
                v.put("scientific_name", c[1]);
                v.put("family_id", familyId);
                v.put("category", c[3]);
                v.put("temp_min_c", d(c[4]));
                v.put("temp_opt_low_c", d(c[5]));
                v.put("temp_opt_high_c", d(c[6]));
                v.put("temp_max_c", d(c[7]));
                v.put("base_temp_c", d(c[8]));
                v.put("min_light_hours", d(c[9]));
                v.put("dli_min", d(c[10]));
                v.put("ph_min", d(c[11]));
                v.put("ph_max", d(c[12]));
                v.put("days_to_maturity_min", Integer.parseInt(c[13]));
                v.put("days_to_maturity_max", Integer.parseInt(c[14]));
                v.put("in_row_spacing_cm", d(c[15]));
                v.put("row_spacing_cm", d(c[16]));
                v.put("min_container_litres", d(c[17]));
                v.put("water_mm_per_week", d(c[18]));
                v.put("kc_mid", d(c[19]));
                v.put("yield_kg_m2_min", d(c[20]));
                v.put("yield_kg_m2_max", d(c[21]));
                v.put("container_suitable", Integer.parseInt(c[22]));
                v.put("hydroponic_suitable", Integer.parseInt(c[23]));
                v.put("notes", c[24]);
                v.put("created_at", now);
                v.put("updated_at", now);
                long id = db.insertOrThrow("vegetable_species", null, v);

                ContentValues fts = new ContentValues();
                fts.put("docid", id);
                fts.put("common_name", c[0]);
                fts.put("scientific_name", c[1]);
                fts.put("family", c[2]);
                fts.put("category", c[3]);
                db.insertOrThrow("vegetable_species_fts", null, fts);
            }
        } catch (IOException e) {
            // Missing asset must not prevent the app from starting; the list will simply be empty.
            Log.e(TAG, "Could not load vegetable dataset", e);
        }
    }

    private static double d(String s) {
        return Double.parseDouble(s.trim());
    }
}
