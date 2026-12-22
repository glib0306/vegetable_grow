package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.IrrigationMethod;
import com.vgi.domain.models.IrrigationRecord;
import com.vgi.domain.models.IrrigationSchedule;
import com.vgi.domain.models.WaterOverview;

import java.util.ArrayList;
import java.util.List;

/** Irrigation records and schedules (FR-021). */
public class WaterDao {
    private final SQLiteDatabase db;

    public WaterDao(SQLiteDatabase db) { this.db = db; }

    private static String[] args(Object... values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = String.valueOf(values[i]);
        return out;
    }

    public List<IrrigationRecord> records(long locationId) {
        List<IrrigationRecord> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT r.id, r.location_id, l.name, r.irrigated_day, r.method, r.litres, " +
                "r.duration_min, r.moisture_pct, r.notes, r.unit_id, u.name FROM irrigation_records r JOIN locations l ON l.id = r.location_id " +
                "LEFT JOIN growing_units u ON u.id = r.unit_id " +
                "WHERE r.location_id = ? ORDER BY r.irrigated_day DESC, r.id DESC", args(locationId))) {
            while (c.moveToNext()) {
                IrrigationRecord r = new IrrigationRecord();
                r.id = c.getLong(0);
                r.locationId = c.getLong(1);
                r.locationName = c.getString(2);
                r.day = c.getLong(3);
                r.method = IrrigationMethod.fromCode(c.getString(4));
                r.litres = c.getDouble(5);
                r.durationMin = SoilDao.d(c, 6);
                r.moisturePct = SoilDao.d(c, 7);
                r.notes = c.getString(8);
                r.unitId = c.isNull(9) ? 0 : c.getLong(9);
                r.unitName = c.getString(10);
                out.add(r);
            }
        }
        return out;
    }

    public long insert(IrrigationRecord r) {
        ContentValues v = new ContentValues();
        v.put("location_id", r.locationId);
        v.put("irrigated_day", r.day);
        v.put("method", r.method.name());
        v.put("litres", r.litres);
        SoilDao.put(v, "duration_min", r.durationMin);
        SoilDao.put(v, "moisture_pct", r.moisturePct);
        v.put("notes", r.notes);
        if (r.unitId > 0) v.put("unit_id", r.unitId);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("irrigation_records", null, v);
    }

    public void delete(long id) {
        db.delete("irrigation_records", "id = ?", args(id));
    }

    // ------------------------------------------------------------------ schedules

    public List<IrrigationSchedule> schedules(long locationId) {
        List<IrrigationSchedule> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, location_id, method, interval_days, litres, start_day, last_done_day, active, notes " +
                "FROM irrigation_schedules WHERE location_id = ? ORDER BY active DESC, id", args(locationId))) {
            while (c.moveToNext()) {
                IrrigationSchedule s = new IrrigationSchedule();
                s.id = c.getLong(0);
                s.locationId = c.getLong(1);
                s.method = IrrigationMethod.fromCode(c.getString(2));
                s.intervalDays = c.getInt(3);
                s.litres = c.getDouble(4);
                s.startDay = c.getLong(5);
                s.lastDoneDay = c.isNull(6) ? null : c.getLong(6);
                s.active = c.getInt(7) != 0;
                s.notes = c.getString(8);
                out.add(s);
            }
        }
        return out;
    }

    public IrrigationSchedule schedule(long id) {
        try (Cursor c = db.rawQuery("SELECT location_id FROM irrigation_schedules WHERE id = ?", args(id))) {
            if (!c.moveToFirst()) return null;
            for (IrrigationSchedule s : schedules(c.getLong(0))) if (s.id == id) return s;
        }
        return null;
    }

    public long insert(IrrigationSchedule s) {
        ContentValues v = new ContentValues();
        v.put("location_id", s.locationId);
        v.put("method", s.method.name());
        v.put("interval_days", s.intervalDays);
        v.put("litres", s.litres);
        v.put("start_day", s.startDay);
        v.put("active", s.active ? 1 : 0);
        v.put("notes", s.notes);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("irrigation_schedules", null, v);
    }

    public void markDone(long id, long day) {
        ContentValues v = new ContentValues();
        v.put("last_done_day", day);
        db.update("irrigation_schedules", v, "id = ?", args(id));
    }

    public void setActive(long id, boolean active) {
        ContentValues v = new ContentValues();
        v.put("active", active ? 1 : 0);
        db.update("irrigation_schedules", v, "id = ?", args(id));
    }

    public void deleteSchedule(long id) {
        db.delete("irrigation_schedules", "id = ?", args(id));
    }

    /** Active plantings with spacing and Kc, newest first. */
    public List<WaterOverview.Crop> crops(long locationId) {
        List<WaterOverview.Crop> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT b.id, s.common_name, b.plant_count, b.planting_day, " +
                "COALESCE(b.expected_harvest_day, b.planting_day + s.days_to_maturity_max), s.kc_mid, " +
                "s.in_row_spacing_cm, s.row_spacing_cm FROM planting_batches b " +
                "JOIN vegetable_species s ON s.id = b.species_id " +
                "WHERE b.location_id = ? AND b.status = 'ACTIVE' AND b.deleted_at IS NULL ORDER BY b.planting_day DESC",
                args(locationId))) {
            while (c.moveToNext()) {
                WaterOverview.Crop k = new WaterOverview.Crop();
                k.batchId = c.getLong(0);
                k.name = c.getString(1);
                k.plants = c.getInt(2);
                k.plantingDay = c.getLong(3);
                k.harvestDay = c.getLong(4);
                k.kcMid = c.isNull(5) ? 1.0 : c.getDouble(5);
                k.inRowCm = c.getDouble(6);
                k.rowCm = c.getDouble(7);
                out.add(k);
            }
        }
        return out;
    }
}
