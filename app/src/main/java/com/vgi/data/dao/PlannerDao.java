package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.SeasonPlan;

import java.util.ArrayList;
import java.util.List;

/** FR-015 monthly climate and planned sowings. */
public class PlannerDao {
    private final SQLiteDatabase db;

    public PlannerDao(SQLiteDatabase db) { this.db = db; }

    /** 12 means, or null unless all 12 months are stored. */
    public double[] climate(long locationId) {
        double[] m = new double[12];
        int n = 0;
        try (Cursor c = db.rawQuery("SELECT month, mean_temp_c FROM climate_months WHERE location_id = ?",
                new String[]{String.valueOf(locationId)})) {
            while (c.moveToNext()) {
                m[c.getInt(0) - 1] = c.getDouble(1);
                n++;
            }
        }
        return n == 12 ? m : null;
    }

    public void saveClimate(long locationId, double[] monthly) {
        db.beginTransaction();
        try {
            db.delete("climate_months", "location_id = ?", new String[]{String.valueOf(locationId)});
            for (int i = 0; i < 12; i++) {
                ContentValues v = new ContentValues();
                v.put("location_id", locationId);
                v.put("month", i + 1);
                v.put("mean_temp_c", monthly[i]);
                db.insertOrThrow("climate_months", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<SeasonPlan.Planned> plans(long locationId) {
        List<SeasonPlan.Planned> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT p.id, p.species_id, s.common_name, p.sow_day, p.plants, p.note, "
                + "IFNULL((SELECT b.id FROM planting_batches b WHERE b.id = p.batch_id AND b.deleted_at IS NULL), 0) "
                + "FROM planned_plantings p JOIN vegetable_species s ON s.id = p.species_id "
                + "WHERE p.location_id = ? ORDER BY p.sow_day, p.id", new String[]{String.valueOf(locationId)})) {
            while (c.moveToNext()) {
                SeasonPlan.Planned p = new SeasonPlan.Planned();
                p.id = c.getLong(0);
                p.locationId = locationId;
                p.speciesId = c.getLong(1);
                p.crop = c.getString(2);
                p.sowDay = c.getLong(3);
                p.plants = c.getInt(4);
                p.note = c.getString(5);
                p.batchId = c.getLong(6);
                out.add(p);
            }
        }
        return out;
    }

    public long insert(SeasonPlan.Planned p) {
        ContentValues v = new ContentValues();
        v.put("location_id", p.locationId);
        v.put("species_id", p.speciesId);
        v.put("sow_day", p.sowDay);
        v.put("plants", p.plants);
        if (p.note != null && !p.note.trim().isEmpty()) v.put("note", p.note.trim());
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("planned_plantings", null, v);
    }

    public SeasonPlan.Planned find(long id) {
        try (Cursor c = db.rawQuery("SELECT location_id FROM planned_plantings WHERE id = ?", new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst()) return null;
            for (SeasonPlan.Planned p : plans(c.getLong(0))) if (p.id == id) return p;
        }
        return null;
    }

    public void linkBatch(long planId, long batchId) {
        ContentValues v = new ContentValues();
        v.put("batch_id", batchId);
        db.update("planned_plantings", v, "id = ?", new String[]{String.valueOf(planId)});
    }

    public void delete(long id) {
        db.delete("planned_plantings", "id = ?", new String[]{String.valueOf(id)});
    }
}
