package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.PlantingBatch;

import java.util.ArrayList;
import java.util.List;

public class BatchDao {
    private final SQLiteDatabase db;

    public BatchDao(SQLiteDatabase db) { this.db = db; }

    public long insert(PlantingBatch b) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("location_id", b.locationId);
        if (b.unitId != null) v.put("unit_id", b.unitId);
        v.put("species_id", b.speciesId);
        v.put("plant_count", b.plantCount);
        v.put("planting_day", b.plantingEpochDay);
        v.put("expected_harvest_day", b.expectedHarvestEpochDay);
        v.put("stage", b.stage == null ? "GERMINATION" : b.stage);
        v.put("created_at", now);
        v.put("updated_at", now);
        return db.insertOrThrow("planting_batches", null, v);
    }

    public int countActive() {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM planting_batches b JOIN locations l ON l.id = b.location_id " +
                "WHERE b.status = 'ACTIVE' AND b.deleted_at IS NULL AND l.deleted_at IS NULL", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** Active batches ordered by expected harvest, soonest first. */
    public List<PlantingBatch> upcomingHarvests(int limit) {
        List<PlantingBatch> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT b.id, b.location_id, b.species_id, s.common_name, l.name, b.plant_count, " +
                "b.planting_day, b.expected_harvest_day, b.stage " +
                "FROM planting_batches b " +
                "JOIN vegetable_species s ON s.id = b.species_id " +
                "JOIN locations l ON l.id = b.location_id " +
                "WHERE b.status = 'ACTIVE' AND b.deleted_at IS NULL AND l.deleted_at IS NULL " +
                "ORDER BY b.expected_harvest_day LIMIT ?", new String[]{String.valueOf(limit)})) {
            while (c.moveToNext()) {
                PlantingBatch b = new PlantingBatch();
                b.id = c.getLong(0);
                b.locationId = c.getLong(1);
                b.speciesId = c.getLong(2);
                b.speciesName = c.getString(3);
                b.locationName = c.getString(4);
                b.plantCount = c.getInt(5);
                b.plantingEpochDay = c.getLong(6);
                b.expectedHarvestEpochDay = c.getLong(7);
                b.stage = c.getString(8);
                out.add(b);
            }
        }
        return out;
    }
}
