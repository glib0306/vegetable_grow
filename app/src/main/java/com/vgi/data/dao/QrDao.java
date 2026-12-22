package com.vgi.data.dao;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.core.utilities.Formats;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.HydroSystem;
import com.vgi.domain.models.QrTarget;
import com.vgi.domain.models.QrTarget.Kind;

import java.util.ArrayList;
import java.util.List;

/** FR-033 every record that can carry a QR label, read from the tables that hold it. */
public class QrDao {
    private final SQLiteDatabase db;

    public QrDao(SQLiteDatabase db) { this.db = db; }

    /** {@code kind} null lists every kind; {@code id} 0 lists every record of the kind. */
    public List<QrTarget> list(Kind kind, long id) {
        List<QrTarget> out = new ArrayList<>();
        if (kind == null || kind == Kind.LOCATION) {
            try (Cursor c = q("SELECT id, name, environment, area_m2 FROM locations WHERE deleted_at IS NULL", "id", id, "name")) {
                while (c.moveToNext()) {
                    out.add(new QrTarget(Kind.LOCATION, c.getLong(0), c.getString(1),
                            EnvironmentType.fromCode(c.getString(2)).getDisplayName()
                                    + (c.getDouble(3) > 0 ? " · " + Formats.compact(c.getDouble(3), 1) + " m²" : "")));
                }
            }
        }
        if (kind == null || kind == Kind.BATCH) {
            try (Cursor c = q("SELECT b.id, s.common_name, b.plant_count, l.name, b.planting_day, b.status, b.location_id "
                    + "FROM planting_batches b JOIN vegetable_species s ON s.id = b.species_id "
                    + "JOIN locations l ON l.id = b.location_id WHERE b.deleted_at IS NULL AND l.deleted_at IS NULL",
                    "b.id", id, "b.planting_day DESC")) {
                while (c.moveToNext()) {
                    QrTarget t = new QrTarget(Kind.BATCH, c.getLong(0), c.getString(1) + " · " + c.getInt(2) + " plants",
                            c.getString(3) + " · planted " + Formats.date(c.getLong(4))
                                    + ("ACTIVE".equals(c.getString(5)) ? "" : " · closed"));
                    t.parentId = c.getLong(6);
                    out.add(t);
                }
            }
        }
        if (kind == null || kind == Kind.HARVEST) {
            try (Cursor c = q("SELECT h.id, s.common_name, h.harvest_day, h.quantity_kg, h.grade, h.batch_id, l.name "
                    + "FROM harvest_records h JOIN planting_batches b ON b.id = h.batch_id "
                    + "JOIN vegetable_species s ON s.id = b.species_id JOIN locations l ON l.id = b.location_id "
                    + "WHERE b.deleted_at IS NULL", "h.id", id, "h.harvest_day DESC")) {
                while (c.moveToNext()) {
                    QrTarget t = new QrTarget(Kind.HARVEST, c.getLong(0), c.getString(1) + " harvest · "
                            + Formats.compact(c.getDouble(3), 2) + " kg",
                            Formats.date(c.getLong(2)) + " · " + c.getString(6)
                                    + (c.isNull(4) ? "" : " · grade " + c.getString(4)));
                    t.parentId = c.getLong(5);
                    out.add(t);
                }
            }
        }
        if (kind == null || kind == Kind.SEED_LOT) {
            try (Cursor c = q("SELECT l.id, s.common_name, l.variety, l.supplier, l.lot_code, l.received_day "
                    + "FROM seed_lots l JOIN vegetable_species s ON s.id = l.species_id WHERE l.deleted_at IS NULL",
                    "l.id", id, "l.received_day DESC")) {
                while (c.moveToNext()) {
                    StringBuilder sub = new StringBuilder("Received " + Formats.date(c.getLong(5)));
                    if (!c.isNull(3)) sub.append(" · ").append(c.getString(3));
                    if (!c.isNull(4)) sub.append(" · lot ").append(c.getString(4));
                    out.add(new QrTarget(Kind.SEED_LOT, c.getLong(0),
                            c.getString(1) + (c.isNull(2) ? "" : " '" + c.getString(2) + "'") + " seeds", sub.toString()));
                }
            }
        }
        if (kind == null || kind == Kind.SYSTEM) {
            try (Cursor c = q("SELECT h.id, h.name, h.system_type, l.name, h.location_id FROM hydroponic_systems h "
                    + "JOIN locations l ON l.id = h.location_id WHERE l.deleted_at IS NULL", "h.id", id, "h.name")) {
                while (c.moveToNext()) {
                    QrTarget t = new QrTarget(Kind.SYSTEM, c.getLong(0), c.getString(1),
                            HydroSystem.Type.fromCode(c.getString(2)).label() + " · " + c.getString(3));
                    t.parentId = c.getLong(4);
                    out.add(t);
                }
            }
        }
        if (kind == null || kind == Kind.SPECIES) {
            try (Cursor c = q("SELECT id, common_name, scientific_name FROM vegetable_species", "id", id, "common_name")) {
                while (c.moveToNext()) {
                    out.add(new QrTarget(Kind.SPECIES, c.getLong(0), c.getString(1), c.getString(2)));
                }
            }
        }
        return out;
    }

    public QrTarget find(Kind kind, long id) {
        List<QrTarget> found = list(kind, id);
        return found.isEmpty() ? null : found.get(0);
    }

    private Cursor q(String sql, String idColumn, long id, String order) {
        if (id > 0) {
            String glue = sql.contains(" WHERE ") ? " AND " : " WHERE ";
            return db.rawQuery(sql + glue + idColumn + " = ? ORDER BY " + order, new String[]{String.valueOf(id)});
        }
        return db.rawQuery(sql + " ORDER BY " + order, null);
    }
}
