package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.HydroSystem;
import com.vgi.domain.models.ReservoirEvent;

import java.util.ArrayList;
import java.util.List;

/** Hydroponic and aeroponic systems and their reservoir log (FR-012, FR-013). */
public class HydroDao {
    private final SQLiteDatabase db;

    public HydroDao(SQLiteDatabase db) { this.db = db; }

    private static String[] args(Object... values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = String.valueOf(values[i]);
        return out;
    }

    private static String text(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }

    /** Systems at locations that still exist; active first. */
    public List<HydroSystem> systems() {
        List<HydroSystem> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT h.id, h.location_id, l.name, h.name, h.system_type, h.reservoir_litres, h.sites, " +
                "h.mist_on_sec, h.mist_off_sec, h.active, h.notes FROM hydroponic_systems h " +
                "JOIN locations l ON l.id = h.location_id WHERE l.deleted_at IS NULL " +
                "ORDER BY h.active DESC, h.name COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                HydroSystem s = new HydroSystem();
                s.id = c.getLong(0);
                s.locationId = c.getLong(1);
                s.locationName = c.getString(2);
                s.name = c.getString(3);
                s.type = HydroSystem.Type.fromCode(c.getString(4));
                s.reservoirLitres = c.getDouble(5);
                s.sites = c.getInt(6);
                s.mistOnSec = c.getInt(7);
                s.mistOffSec = c.getInt(8);
                s.active = c.getInt(9) != 0;
                s.notes = c.getString(10);
                out.add(s);
            }
        }
        return out;
    }

    public HydroSystem system(long id) {
        for (HydroSystem s : systems()) if (s.id == id) return s;
        return null;
    }

    public long insert(HydroSystem s) {
        ContentValues v = new ContentValues();
        v.put("location_id", s.locationId);
        v.put("name", s.name.trim());
        v.put("system_type", s.type.name());
        v.put("reservoir_litres", s.reservoirLitres);
        v.put("sites", s.sites);
        v.put("mist_on_sec", s.type.misting ? s.mistOnSec : 0);
        v.put("mist_off_sec", s.type.misting ? s.mistOffSec : 0);
        v.put("active", s.active ? 1 : 0);
        v.put("notes", text(s.notes));
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("hydroponic_systems", null, v);
    }

    public void setActive(long id, boolean active) {
        ContentValues v = new ContentValues();
        v.put("active", active ? 1 : 0);
        db.update("hydroponic_systems", v, "id = ?", args(id));
    }

    public void deleteSystem(long id) {
        db.delete("hydroponic_systems", "id = ?", args(id));
    }

    /** Newest first. */
    public List<ReservoirEvent> events(long systemId) {
        List<ReservoirEvent> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, system_id, event_day, kind, litres, recipe, ph_after, ec_after, roots, notes " +
                "FROM reservoir_events WHERE system_id = ? ORDER BY event_day DESC, id DESC", args(systemId))) {
            while (c.moveToNext()) {
                ReservoirEvent e = new ReservoirEvent();
                e.id = c.getLong(0);
                e.systemId = c.getLong(1);
                e.day = c.getLong(2);
                e.kind = ReservoirEvent.Kind.fromCode(c.getString(3));
                e.litres = SoilDao.d(c, 4);
                e.recipe = c.getString(5);
                e.phAfter = SoilDao.d(c, 6);
                e.ecAfter = SoilDao.d(c, 7);
                e.roots = c.getInt(8);
                e.notes = c.getString(9);
                out.add(e);
            }
        }
        return out;
    }

    public long insert(ReservoirEvent e) {
        ContentValues v = new ContentValues();
        v.put("system_id", e.systemId);
        v.put("event_day", e.day);
        v.put("kind", e.kind.name());
        SoilDao.put(v, "litres", e.litres);
        v.put("recipe", text(e.recipe));
        SoilDao.put(v, "ph_after", e.phAfter);
        SoilDao.put(v, "ec_after", e.ecAfter);
        v.put("roots", e.roots);
        v.put("notes", text(e.notes));
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("reservoir_events", null, v);
    }

    public void deleteEvent(long id) {
        db.delete("reservoir_events", "id = ?", args(id));
    }
}
