package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.GrowthObservation;

import java.util.List;

/** FR-017 growth observations (table growth_observations). */
public class ObservationDao {
    private final SQLiteDatabase db;

    public ObservationDao(SQLiteDatabase db) { this.db = db; }

    /** Oldest first, so charts can draw them in order. */
    public void list(long batchId, List<GrowthObservation> out) {
        try (Cursor c = db.rawQuery("SELECT id, batch_id, observed_day, stage, height_cm, leaf_count, stem_diameter_mm, " +
                "flower_count, fruit_count, health_score, notes FROM growth_observations WHERE batch_id = ? " +
                "ORDER BY observed_day, id", new String[]{String.valueOf(batchId)})) {
            while (c.moveToNext()) {
                GrowthObservation o = new GrowthObservation();
                o.id = c.getLong(0);
                o.batchId = c.getLong(1);
                o.epochDay = c.getLong(2);
                o.stage = c.getString(3);
                o.heightCm = c.isNull(4) ? Double.NaN : c.getDouble(4);
                o.leafCount = c.isNull(5) ? -1 : c.getInt(5);
                o.stemDiameterMm = c.isNull(6) ? Double.NaN : c.getDouble(6);
                o.flowerCount = c.isNull(7) ? -1 : c.getInt(7);
                o.fruitCount = c.isNull(8) ? -1 : c.getInt(8);
                o.healthScore = c.isNull(9) ? -1 : c.getInt(9);
                o.notes = c.getString(10);
                out.add(o);
            }
        }
    }

    /** Saves the observation and, if it is the newest for the batch, copies its stage onto the batch. */
    public long insert(GrowthObservation o) {
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("batch_id", o.batchId);
            v.put("observed_day", o.epochDay);
            v.put("stage", o.stage);
            if (!Double.isNaN(o.heightCm)) v.put("height_cm", o.heightCm);
            if (o.leafCount >= 0) v.put("leaf_count", o.leafCount);
            if (!Double.isNaN(o.stemDiameterMm)) v.put("stem_diameter_mm", o.stemDiameterMm);
            if (o.flowerCount >= 0) v.put("flower_count", o.flowerCount);
            if (o.fruitCount >= 0) v.put("fruit_count", o.fruitCount);
            if (o.healthScore >= 1) v.put("health_score", o.healthScore);
            if (o.notes != null && !o.notes.trim().isEmpty()) v.put("notes", o.notes.trim());
            v.put("created_at", System.currentTimeMillis());
            long id = db.insertOrThrow("growth_observations", null, v);
            syncBatchStage(o.batchId);
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    public void delete(long id) {
        db.beginTransaction();
        try {
            long batchId = -1;
            try (Cursor c = db.rawQuery("SELECT batch_id FROM growth_observations WHERE id = ?", new String[]{String.valueOf(id)})) {
                if (c.moveToFirst()) batchId = c.getLong(0);
            }
            db.delete("growth_observations", "id = ?", new String[]{String.valueOf(id)});
            if (batchId >= 0) syncBatchStage(batchId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** planting_batches.stage follows the newest observation, or GERMINATION if none remain. */
    private void syncBatchStage(long batchId) {
        String stage = "GERMINATION";
        try (Cursor c = db.rawQuery("SELECT stage FROM growth_observations WHERE batch_id = ? AND stage IS NOT NULL " +
                "ORDER BY observed_day DESC, id DESC LIMIT 1", new String[]{String.valueOf(batchId)})) {
            if (c.moveToFirst()) stage = c.getString(0);
        }
        ContentValues b = new ContentValues();
        b.put("stage", stage);
        b.put("updated_at", System.currentTimeMillis());
        db.update("planting_batches", b, "id = ?", new String[]{String.valueOf(batchId)});
    }
}
