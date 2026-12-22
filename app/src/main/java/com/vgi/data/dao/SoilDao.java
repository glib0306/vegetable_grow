package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.Fertilizer;
import com.vgi.domain.models.FertilizerApplication;
import com.vgi.domain.models.GrowingMedium;
import com.vgi.domain.models.SoilOverview;
import com.vgi.domain.models.SoilTest;
import com.vgi.domain.models.SoilTexture;

import java.util.ArrayList;
import java.util.List;

/** Soil and growing-media tests (FR-019), fertilizer products and applications (FR-020). */
public class SoilDao {
    private final SQLiteDatabase db;

    public SoilDao(SQLiteDatabase db) { this.db = db; }

    static void put(ContentValues v, String key, double value) {
        if (Double.isNaN(value)) v.putNull(key);
        else v.put(key, value);
    }

    static double d(Cursor c, int i) {
        return c.isNull(i) ? Double.NaN : c.getDouble(i);
    }

    private static String[] args(Object... values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = String.valueOf(values[i]);
        return out;
    }

    // ------------------------------------------------------------------ soil tests

    static final String TEST_COLUMNS = "t.id, t.location_id, l.name, t.test_day, t.medium, t.texture, " +
            "t.sand_pct, t.silt_pct, t.clay_pct, t.ph, t.ec_ds_m, t.moisture_pct, t.organic_matter_pct, " +
            "t.n_ppm, t.p_ppm, t.k_ppm, t.drainage, t.notes";

    static SoilTest readTest(Cursor c) {
        SoilTest t = new SoilTest();
        t.id = c.getLong(0);
        t.locationId = c.getLong(1);
        t.locationName = c.getString(2);
        t.day = c.getLong(3);
        t.medium = GrowingMedium.fromCode(c.getString(4));
        t.texture = SoilTexture.fromCode(c.getString(5));
        t.sandPct = d(c, 6);
        t.siltPct = d(c, 7);
        t.clayPct = d(c, 8);
        t.ph = d(c, 9);
        t.ec = d(c, 10);
        t.moisturePct = d(c, 11);
        t.organicMatterPct = d(c, 12);
        t.nPpm = d(c, 13);
        t.pPpm = d(c, 14);
        t.kPpm = d(c, 15);
        t.drainage = c.getString(16);
        t.notes = c.getString(17);
        return t;
    }

    /** Tests at a location, newest first. */
    public List<SoilTest> tests(long locationId) {
        List<SoilTest> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT " + TEST_COLUMNS + " FROM soil_tests t JOIN locations l ON l.id = t.location_id " +
                "WHERE t.location_id = ? ORDER BY t.test_day DESC, t.id DESC", args(locationId))) {
            while (c.moveToNext()) out.add(readTest(c));
        }
        return out;
    }

    public long insertTest(SoilTest t) {
        ContentValues v = new ContentValues();
        v.put("location_id", t.locationId);
        v.put("test_day", t.day);
        v.put("medium", t.medium.name());
        if (t.texture != null) v.put("texture", t.texture.name());
        put(v, "sand_pct", t.sandPct);
        put(v, "silt_pct", t.siltPct);
        put(v, "clay_pct", t.clayPct);
        put(v, "ph", t.ph);
        put(v, "ec_ds_m", t.ec);
        put(v, "moisture_pct", t.moisturePct);
        put(v, "organic_matter_pct", t.organicMatterPct);
        put(v, "n_ppm", t.nPpm);
        put(v, "p_ppm", t.pPpm);
        put(v, "k_ppm", t.kPpm);
        v.put("drainage", t.drainage);
        v.put("notes", t.notes);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("soil_tests", null, v);
    }

    public void deleteTest(long id) {
        db.delete("soil_tests", "id = ?", args(id));
    }

    // ------------------------------------------------------------------ products

    static Fertilizer readProduct(Cursor c) {
        Fertilizer f = new Fertilizer();
        f.id = c.getLong(0);
        f.name = c.getString(1);
        f.organic = "ORGANIC".equals(c.getString(2));
        f.nPct = c.getDouble(3);
        f.p2o5Pct = c.getDouble(4);
        f.k2oPct = c.getDouble(5);
        f.micronutrients = c.getString(6);
        f.stockKg = d(c, 7);
        f.notes = c.getString(8);
        return f;
    }

    private static final String PRODUCT_SQL = "SELECT id, name, kind, n_pct, p2o5_pct, k2o_pct, micronutrients, stock_kg, notes " +
            "FROM fertilizers WHERE deleted_at IS NULL ";

    public List<Fertilizer> products() {
        List<Fertilizer> out = new ArrayList<>();
        try (Cursor c = db.rawQuery(PRODUCT_SQL + "ORDER BY name COLLATE NOCASE", null)) {
            while (c.moveToNext()) out.add(readProduct(c));
        }
        return out;
    }

    public Fertilizer product(long id) {
        try (Cursor c = db.rawQuery(PRODUCT_SQL + "AND id = ?", args(id))) {
            return c.moveToFirst() ? readProduct(c) : null;
        }
    }

    public long insertProduct(Fertilizer f) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("name", f.name.trim());
        v.put("kind", f.organic ? "ORGANIC" : "MINERAL");
        v.put("n_pct", f.nPct);
        v.put("p2o5_pct", f.p2o5Pct);
        v.put("k2o_pct", f.k2oPct);
        v.put("micronutrients", f.micronutrients);
        put(v, "stock_kg", f.stockKg);
        v.put("notes", f.notes);
        v.put("created_at", now);
        v.put("updated_at", now);
        return db.insertOrThrow("fertilizers", null, v);
    }

    /** Adds (or with a negative delta removes) stock of a product that tracks stock. */
    public void adjustStock(long id, double deltaKg) {
        db.execSQL("UPDATE fertilizers SET stock_kg = MAX(0, stock_kg + ?), updated_at = ? " +
                "WHERE id = ? AND stock_kg IS NOT NULL", new Object[]{deltaKg, System.currentTimeMillis(), id});
    }

    /** Starts tracking stock for a product that did not track it. */
    public void setStock(long id, double kg) {
        ContentValues v = new ContentValues();
        v.put("stock_kg", kg);
        v.put("updated_at", System.currentTimeMillis());
        db.update("fertilizers", v, "id = ?", args(id));
    }

    /** Soft delete: the application history keeps the product's name and grade. */
    public void deleteProduct(long id) {
        ContentValues v = new ContentValues();
        v.put("deleted_at", System.currentTimeMillis());
        db.update("fertilizers", v, "id = ?", args(id));
    }

    public int plannedCount(long productId) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM fertilizer_applications WHERE fertilizer_id = ? AND status = 'PLANNED'",
                args(productId))) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    // ------------------------------------------------------------------ applications

    static final String APP_SQL = "SELECT a.id, a.fertilizer_id, f.name, f.n_pct, f.p2o5_pct, f.k2o_pct, " +
            "a.location_id, l.name, a.batch_id, s.common_name, a.status, a.applied_day, a.quantity_kg, a.method, a.notes " +
            "FROM fertilizer_applications a " +
            "JOIN fertilizers f ON f.id = a.fertilizer_id " +
            "JOIN locations l ON l.id = a.location_id " +
            "LEFT JOIN planting_batches b ON b.id = a.batch_id " +
            "LEFT JOIN vegetable_species s ON s.id = b.species_id ";

    static FertilizerApplication readApplication(Cursor c) {
        FertilizerApplication a = new FertilizerApplication();
        a.id = c.getLong(0);
        a.fertilizerId = c.getLong(1);
        a.fertilizerName = c.getString(2);
        a.nPct = c.getDouble(3);
        a.p2o5Pct = c.getDouble(4);
        a.k2oPct = c.getDouble(5);
        a.locationId = c.getLong(6);
        a.locationName = c.getString(7);
        a.batchId = c.isNull(8) ? null : c.getLong(8);
        a.cropName = c.getString(9);
        a.planned = "PLANNED".equals(c.getString(10));
        a.day = c.getLong(11);
        a.quantityKg = c.getDouble(12);
        a.method = FertilizerApplication.Method.fromCode(c.getString(13));
        a.notes = c.getString(14);
        return a;
    }

    /** Planned first (soonest first), then done (newest first). */
    public List<FertilizerApplication> applications(long locationId) {
        List<FertilizerApplication> out = new ArrayList<>();
        try (Cursor c = db.rawQuery(APP_SQL + "WHERE a.location_id = ? " +
                "ORDER BY a.status = 'PLANNED' DESC, " +
                "CASE WHEN a.status = 'PLANNED' THEN a.applied_day ELSE -a.applied_day END, a.id DESC", args(locationId))) {
            while (c.moveToNext()) out.add(readApplication(c));
        }
        return out;
    }

    public FertilizerApplication application(long id) {
        try (Cursor c = db.rawQuery(APP_SQL + "WHERE a.id = ?", args(id))) {
            return c.moveToFirst() ? readApplication(c) : null;
        }
    }

    public long insertApplication(long productId, long locationId, Long batchId, boolean planned, long day,
                                  double kg, FertilizerApplication.Method method, String notes) {
        ContentValues v = new ContentValues();
        v.put("fertilizer_id", productId);
        v.put("location_id", locationId);
        if (batchId != null) v.put("batch_id", batchId);
        v.put("status", planned ? "PLANNED" : "APPLIED");
        v.put("applied_day", day);
        v.put("quantity_kg", kg);
        if (method != null) v.put("method", method.name());
        v.put("notes", notes);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("fertilizer_applications", null, v);
    }

    public void markApplied(long id, long day) {
        ContentValues v = new ContentValues();
        v.put("status", "APPLIED");
        v.put("applied_day", day);
        db.update("fertilizer_applications", v, "id = ?", args(id));
    }

    public void deleteApplication(long id) {
        db.delete("fertilizer_applications", "id = ?", args(id));
    }

    // ------------------------------------------------------------------ crops

    /** Growing batches at a location with their crop's pH range. */
    public List<SoilOverview.Crop> crops(long locationId) {
        List<SoilOverview.Crop> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT b.id, s.common_name, s.ph_min, s.ph_max FROM planting_batches b " +
                "JOIN vegetable_species s ON s.id = b.species_id " +
                "WHERE b.location_id = ? AND b.status = 'ACTIVE' AND b.deleted_at IS NULL ORDER BY b.planting_day DESC",
                args(locationId))) {
            while (c.moveToNext()) {
                SoilOverview.Crop k = new SoilOverview.Crop();
                k.batchId = c.getLong(0);
                k.name = c.getString(1);
                k.phMin = c.getDouble(2);
                k.phMax = c.getDouble(3);
                out.add(k);
            }
        }
        return out;
    }
}
