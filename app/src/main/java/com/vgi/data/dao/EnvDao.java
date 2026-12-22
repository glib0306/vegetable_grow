package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.EnvMetric;
import com.vgi.domain.models.EnvOverview;
import com.vgi.domain.models.EnvReading;

import java.util.ArrayList;
import java.util.List;

/** Environmental readings (FR-024), stored in sensor_readings. */
public class EnvDao {
    private final SQLiteDatabase db;

    public EnvDao(SQLiteDatabase db) { this.db = db; }

    private static String[] args(Object... values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = String.valueOf(values[i]);
        return out;
    }

    /** Readings at a location, newest first. Unknown metric codes (from a newer version) are skipped. */
    public List<EnvReading> readings(long locationId) {
        List<EnvReading> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT r.id, r.location_id, l.name, r.read_day, r.read_minute, r.metric, r.value, " +
                "r.source, r.notes, r.created_at, r.unit_id, u.name FROM sensor_readings r JOIN locations l ON l.id = r.location_id " +
                "LEFT JOIN growing_units u ON u.id = r.unit_id " +
                "WHERE r.location_id = ? ORDER BY r.read_day DESC, r.read_minute DESC, r.created_at DESC, r.id",
                args(locationId))) {
            while (c.moveToNext()) {
                EnvReading r = new EnvReading();
                r.id = c.getLong(0);
                r.locationId = c.getLong(1);
                r.locationName = c.getString(2);
                r.day = c.getLong(3);
                r.minute = c.getInt(4);
                r.metric = EnvMetric.fromCode(c.getString(5));
                if (r.metric == null) continue;
                r.value = c.getDouble(6);
                r.source = c.getString(7);
                r.notes = c.getString(8);
                r.createdAt = c.getLong(9);
                r.unitId = c.isNull(10) ? 0 : c.getLong(10);
                r.unitName = c.getString(11);
                out.add(r);
            }
        }
        return out;
    }

    public long insert(EnvReading r) {
        ContentValues v = new ContentValues();
        v.put("location_id", r.locationId);
        v.put("read_day", r.day);
        v.put("read_minute", r.minute);
        v.put("metric", r.metric.name());
        v.put("value", r.value);
        v.put("source", r.source == null ? EnvReading.SOURCE_MANUAL : r.source);
        v.put("notes", r.notes);
        v.put("created_at", r.createdAt);
        if (r.unitId > 0) v.put("unit_id", r.unitId);
        return db.insertOrThrow("sensor_readings", null, v);
    }

    public void delete(long id) {
        db.delete("sensor_readings", "id = ?", args(id));
    }

    /** Needs of the crops growing at a location. */
    public List<EnvOverview.Crop> crops(long locationId) {
        List<EnvOverview.Crop> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT s.common_name, MAX(s.temp_min_c), MAX(s.temp_opt_low_c), MAX(s.temp_opt_high_c), " +
                "MAX(s.temp_max_c), MAX(s.dli_min), MAX(s.ph_min), MAX(s.ph_max) FROM planting_batches b " +
                "JOIN vegetable_species s ON s.id = b.species_id " +
                "WHERE b.location_id = ? AND b.status = 'ACTIVE' AND b.deleted_at IS NULL " +
                "GROUP BY s.id ORDER BY s.common_name", args(locationId))) {
            while (c.moveToNext()) {
                EnvOverview.Crop k = new EnvOverview.Crop();
                k.name = c.getString(0);
                k.tempMin = c.getDouble(1);
                k.tempOptLow = c.getDouble(2);
                k.tempOptHigh = c.getDouble(3);
                k.tempMax = c.getDouble(4);
                k.dliMin = c.getDouble(5);
                k.phMin = c.getDouble(6);
                k.phMax = c.getDouble(7);
                out.add(k);
            }
        }
        return out;
    }
}
