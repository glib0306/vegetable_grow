package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.GrowingUnit;
import com.vgi.domain.models.SiteOverview;
import com.vgi.domain.models.SiteProfile;

import java.util.ArrayList;
import java.util.List;

/** FR-006 to FR-011 site profiles, growing units and the crop history of a location. */
public class SiteDao {
    private final SQLiteDatabase db;

    public SiteDao(SQLiteDatabase db) { this.db = db; }

    public SiteProfile profile(long locationId) {
        SiteProfile p = new SiteProfile();
        p.locationId = locationId;
        try (Cursor c = db.rawQuery("SELECT sun_hours, exposure, wind, drainage, water_storage_l, light_watts, light_hours, "
                + "kwh_price, max_load_kg_m2, notes FROM site_profiles WHERE location_id = ?", new String[]{String.valueOf(locationId)})) {
            if (!c.moveToFirst()) return p;
            p.sunHours = SoilDao.d(c, 0);
            p.exposure = c.isNull(1) ? null : SiteProfile.Exposure.valueOf(c.getString(1));
            p.wind = c.isNull(2) ? null : SiteProfile.Wind.valueOf(c.getString(2));
            p.drainage = c.isNull(3) ? null : SiteProfile.Drainage.valueOf(c.getString(3));
            p.waterStorageL = SoilDao.d(c, 4);
            p.lightWatts = SoilDao.d(c, 5);
            p.lightHours = SoilDao.d(c, 6);
            p.kwhPrice = SoilDao.d(c, 7);
            p.maxLoadKgM2 = SoilDao.d(c, 8);
            p.notes = c.getString(9);
        }
        return p;
    }

    public void saveProfile(SiteProfile p) {
        ContentValues v = new ContentValues();
        v.put("location_id", p.locationId);
        SoilDao.put(v, "sun_hours", p.sunHours);
        putEnum(v, "exposure", p.exposure);
        putEnum(v, "wind", p.wind);
        putEnum(v, "drainage", p.drainage);
        SoilDao.put(v, "water_storage_l", p.waterStorageL);
        SoilDao.put(v, "light_watts", p.lightWatts);
        SoilDao.put(v, "light_hours", p.lightHours);
        SoilDao.put(v, "kwh_price", p.kwhPrice);
        SoilDao.put(v, "max_load_kg_m2", p.maxLoadKgM2);
        if (p.notes == null || p.notes.trim().isEmpty()) v.putNull("notes");
        else v.put("notes", p.notes.trim());
        v.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict("site_profiles", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private static void putEnum(ContentValues v, String key, Enum<?> e) {
        if (e == null) v.putNull(key);
        else v.put(key, e.name());
    }

    public List<GrowingUnit> units(long locationId) {
        List<GrowingUnit> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT u.id, u.kind, u.name, u.length_m, u.width_m, u.volume_l, u.quantity, u.levels, u.media, u.notes, "
                + "(SELECT COUNT(*) FROM planting_batches b WHERE b.unit_id = u.id AND b.deleted_at IS NULL), "
                + "(SELECT COUNT(*) FROM planting_batches b WHERE b.unit_id = u.id AND b.deleted_at IS NULL AND b.status = 'ACTIVE'), "
                + "IFNULL((SELECT SUM(h.quantity_kg - h.rejected_kg) FROM harvest_records h JOIN planting_batches b ON b.id = h.batch_id "
                + " WHERE b.unit_id = u.id AND b.deleted_at IS NULL), 0) "
                + "FROM growing_units u WHERE u.location_id = ? ORDER BY u.name COLLATE NOCASE", new String[]{String.valueOf(locationId)})) {
            while (c.moveToNext()) {
                GrowingUnit u = new GrowingUnit();
                u.id = c.getLong(0);
                u.locationId = locationId;
                u.kind = GrowingUnit.Kind.fromCode(c.getString(1));
                u.name = c.getString(2);
                u.lengthM = SoilDao.d(c, 3);
                u.widthM = SoilDao.d(c, 4);
                u.volumeL = SoilDao.d(c, 5);
                u.quantity = c.getInt(6);
                u.levels = c.getInt(7);
                u.media = c.getString(8);
                u.notes = c.getString(9);
                u.batches = c.getInt(10);
                u.activeBatches = c.getInt(11);
                u.marketableKg = c.getDouble(12);
                out.add(u);
            }
        }
        return out;
    }

    public long insertUnit(GrowingUnit u) {
        ContentValues v = new ContentValues();
        v.put("location_id", u.locationId);
        v.put("kind", u.kind.name());
        v.put("name", u.name.trim());
        SoilDao.put(v, "length_m", u.lengthM);
        SoilDao.put(v, "width_m", u.widthM);
        SoilDao.put(v, "volume_l", u.volumeL);
        v.put("quantity", u.quantity);
        v.put("levels", u.levels);
        if (u.media != null && !u.media.trim().isEmpty()) v.put("media", u.media.trim());
        if (u.notes != null && !u.notes.trim().isEmpty()) v.put("notes", u.notes.trim());
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("growing_units", null, v);
    }

    public void deleteUnit(long id) {
        db.delete("growing_units", "id = ?", new String[]{String.valueOf(id)});
    }

    /** Every batch planted at the location, newest first, with its plant family. */
    public List<SiteOverview.Planting> history(long locationId) {
        List<SiteOverview.Planting> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT b.id, s.common_name, f.name, b.planting_day, b.plant_count, b.status, "
                + "(SELECT name FROM growing_units u WHERE u.id = b.unit_id) "
                + "FROM planting_batches b JOIN vegetable_species s ON s.id = b.species_id "
                + "JOIN vegetable_families f ON f.id = s.family_id "
                + "WHERE b.location_id = ? AND b.deleted_at IS NULL ORDER BY b.planting_day DESC, b.id DESC",
                new String[]{String.valueOf(locationId)})) {
            while (c.moveToNext()) {
                SiteOverview.Planting p = new SiteOverview.Planting();
                p.batchId = c.getLong(0);
                p.crop = c.getString(1);
                p.family = c.getString(2);
                p.plantingDay = c.getLong(3);
                p.plants = c.getInt(4);
                p.active = c.isNull(5) || "ACTIVE".equals(c.getString(5));
                p.unit = c.getString(6);
                out.add(p);
            }
        }
        return out;
    }

    /** Fills each unit's watering since {@code sinceDay} and its reading entries (FR-011). */
    public void activity(List<GrowingUnit> units, long locationId, long sinceDay) {
        if (units.isEmpty()) return;
        java.util.Map<Long, GrowingUnit> byId = new java.util.HashMap<>();
        for (GrowingUnit u : units) byId.put(u.id, u);
        try (Cursor c = db.rawQuery("SELECT unit_id, SUM(litres), COUNT(*) FROM irrigation_records "
                + "WHERE location_id = ? AND unit_id IS NOT NULL AND irrigated_day >= ? GROUP BY unit_id",
                new String[]{String.valueOf(locationId), String.valueOf(sinceDay)})) {
            while (c.moveToNext()) {
                GrowingUnit u = byId.get(c.getLong(0));
                if (u == null) continue;
                u.recentLitres = c.getDouble(1);
                u.recentWaterings = c.getInt(2);
            }
        }
        try (Cursor c = db.rawQuery("SELECT unit_id, COUNT(DISTINCT created_at), MAX(read_day) FROM sensor_readings "
                + "WHERE location_id = ? AND unit_id IS NOT NULL GROUP BY unit_id",
                new String[]{String.valueOf(locationId)})) {
            while (c.moveToNext()) {
                GrowingUnit u = byId.get(c.getLong(0));
                if (u == null) continue;
                u.readingEntries = c.getInt(1);
                u.lastReadingDay = c.getLong(2);
            }
        }
    }

    public List<double[]> boundary(long locationId) {
        List<double[]> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT lat, lon FROM field_boundaries WHERE location_id = ? ORDER BY seq",
                new String[]{String.valueOf(locationId)})) {
            while (c.moveToNext()) out.add(new double[]{c.getDouble(0), c.getDouble(1)});
        }
        return out;
    }

    /** Replaces the whole outline in one transaction. */
    public void saveBoundary(long locationId, List<double[]> points) {
        db.beginTransaction();
        try {
            db.delete("field_boundaries", "location_id = ?", new String[]{String.valueOf(locationId)});
            for (int i = 0; i < points.size(); i++) {
                ContentValues v = new ContentValues();
                v.put("location_id", locationId);
                v.put("seq", i);
                v.put("lat", points.get(i)[0]);
                v.put("lon", points.get(i)[1]);
                db.insertOrThrow("field_boundaries", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
