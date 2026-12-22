package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.LocationLevel;

import java.util.ArrayList;
import java.util.List;

public class LocationDao {
    private final SQLiteDatabase db;

    public LocationDao(SQLiteDatabase db) { this.db = db; }

    public long insert(Location l) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        if (l.parentId != null) v.put("parent_id", l.parentId);
        v.put("level", l.level.name());
        v.put("environment", l.environment.name());
        v.put("name", l.name.trim());
        v.put("area_m2", l.areaM2);
        v.put("notes", l.notes);
        v.put("created_at", now);
        v.put("updated_at", now);
        return db.insertOrThrow("locations", null, v);
    }

    /** Soft delete (SRS 8.8). */
    public void softDelete(long id) {
        ContentValues v = new ContentValues();
        long now = System.currentTimeMillis();
        v.put("deleted_at", now);
        v.put("updated_at", now);
        db.update("locations", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public List<Location> listAll() {
        List<Location> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, parent_id, level, environment, name, area_m2, notes " +
                "FROM locations WHERE deleted_at IS NULL ORDER BY environment, name COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                Location l = new Location();
                l.id = c.getLong(0);
                l.parentId = c.isNull(1) ? null : c.getLong(1);
                l.level = LocationLevel.fromCode(c.getString(2));
                l.environment = EnvironmentType.fromCode(c.getString(3));
                l.name = c.getString(4);
                l.areaM2 = c.getDouble(5);
                l.notes = c.getString(6);
                out.add(l);
            }
        }
        return out;
    }
}
