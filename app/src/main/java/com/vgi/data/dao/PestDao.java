package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.Diagnosis;
import com.vgi.domain.models.PestOverview;
import com.vgi.domain.models.PestRecord;

import java.util.ArrayList;
import java.util.List;

/** Pest and disease scouting, treatments (FR-023) and symptom-check history (FR-022). */
public class PestDao {
    private final SQLiteDatabase db;

    public PestDao(SQLiteDatabase db) { this.db = db; }

    private static String[] args(Object... values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = String.valueOf(values[i]);
        return out;
    }

    static final String RECORD_COLUMNS = "r.id, r.location_id, l.name, r.batch_id, s.common_name, r.record_day, r.kind, " +
            "r.problem_code, r.problem_name, r.severity, r.incidence_pct, r.pest_count, r.method, r.treatment, r.notes";
    static final String RECORD_FROM = " FROM pest_records r JOIN locations l ON l.id = r.location_id " +
            "LEFT JOIN planting_batches b ON b.id = r.batch_id LEFT JOIN vegetable_species s ON s.id = b.species_id ";

    static PestRecord read(Cursor c) {
        PestRecord r = new PestRecord();
        r.id = c.getLong(0);
        r.locationId = c.getLong(1);
        r.locationName = c.getString(2);
        r.batchId = c.isNull(3) ? null : c.getLong(3);
        r.cropName = c.getString(4);
        r.day = c.getLong(5);
        r.kind = PestRecord.Kind.valueOf(c.getString(6));
        r.problemCode = c.getString(7);
        r.problemName = c.getString(8);
        r.severity = c.getInt(9);
        r.incidencePct = SoilDao.d(c, 10);
        r.count = SoilDao.d(c, 11);
        r.method = c.isNull(12) ? null : PestRecord.Method.fromCode(c.getString(12));
        r.treatment = c.getString(13);
        r.notes = c.getString(14);
        return r;
    }

    public List<PestRecord> records(long locationId) {
        List<PestRecord> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT " + RECORD_COLUMNS + RECORD_FROM +
                "WHERE r.location_id = ? ORDER BY r.record_day DESC, r.id DESC", args(locationId))) {
            while (c.moveToNext()) out.add(read(c));
        }
        return out;
    }

    /** All records from a day on (null = all time), for reports. */
    public List<PestRecord> recordsSince(Long fromDay) {
        List<PestRecord> out = new ArrayList<>();
        String where = fromDay == null ? "" : "WHERE r.record_day >= " + fromDay + " ";
        try (Cursor c = db.rawQuery("SELECT " + RECORD_COLUMNS + RECORD_FROM + where +
                "ORDER BY l.name COLLATE NOCASE, r.record_day DESC, r.id DESC", null)) {
            while (c.moveToNext()) out.add(read(c));
        }
        return out;
    }

    public long insert(PestRecord r) {
        ContentValues v = new ContentValues();
        v.put("location_id", r.locationId);
        if (r.batchId == null) v.putNull("batch_id"); else v.put("batch_id", r.batchId);
        v.put("record_day", r.day);
        v.put("kind", r.kind.name());
        v.put("problem_code", r.problemCode);
        v.put("problem_name", r.problemName.trim());
        v.put("severity", r.severity);
        SoilDao.put(v, "incidence_pct", r.incidencePct);
        SoilDao.put(v, "pest_count", r.count);
        v.put("method", r.method == null ? null : r.method.name());
        v.put("treatment", r.treatment);
        v.put("notes", r.notes);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("pest_records", null, v);
    }

    public void delete(long id) {
        db.delete("pest_records", "id = ?", args(id));
    }

    public List<PestOverview.Crop> crops(long locationId) {
        List<PestOverview.Crop> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT b.id, s.common_name, f.name FROM planting_batches b " +
                "JOIN vegetable_species s ON s.id = b.species_id JOIN vegetable_families f ON f.id = s.family_id " +
                "WHERE b.location_id = ? AND b.status = 'ACTIVE' AND b.deleted_at IS NULL ORDER BY b.planting_day DESC",
                args(locationId))) {
            while (c.moveToNext()) {
                PestOverview.Crop k = new PestOverview.Crop();
                k.batchId = c.getLong(0);
                k.name = c.getString(1);
                k.family = c.getString(2);
                out.add(k);
            }
        }
        return out;
    }

    /** Every species with its family, for the symptom checker when no batch is chosen. */
    public List<PestOverview.Crop> species() {
        List<PestOverview.Crop> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT s.common_name, f.name FROM vegetable_species s " +
                "JOIN vegetable_families f ON f.id = s.family_id ORDER BY s.common_name COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                PestOverview.Crop k = new PestOverview.Crop();
                k.batchId = -1;
                k.name = c.getString(0);
                k.family = c.getString(1);
                out.add(k);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ diagnoses

    public List<Diagnosis> diagnoses(int limit) {
        List<Diagnosis> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, diagnosis_day, crop_name, symptoms, top_code, top_name, score, notes " +
                "FROM diagnoses ORDER BY diagnosis_day DESC, id DESC LIMIT " + limit, null)) {
            while (c.moveToNext()) {
                Diagnosis d = new Diagnosis();
                d.id = c.getLong(0);
                d.day = c.getLong(1);
                d.cropName = c.getString(2);
                d.symptoms = c.getString(3);
                d.topCode = c.getString(4);
                d.topName = c.getString(5);
                d.score = c.isNull(6) ? 0 : c.getDouble(6);
                d.notes = c.getString(7);
                out.add(d);
            }
        }
        return out;
    }

    public long insertDiagnosis(Diagnosis d) {
        ContentValues v = new ContentValues();
        v.put("diagnosis_day", d.day);
        v.put("crop_name", d.cropName);
        v.put("symptoms", d.symptoms);
        v.put("top_code", d.topCode);
        v.put("top_name", d.topName);
        v.put("score", d.score);
        v.put("notes", d.notes);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("diagnoses", null, v);
    }

    public void deleteDiagnosis(long id) {
        db.delete("diagnoses", "id = ?", args(id));
    }
}
