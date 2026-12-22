package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.SeedLot;
import com.vgi.domain.models.SeedlingCheck;
import com.vgi.domain.models.Sowing;

import java.util.ArrayList;
import java.util.List;

/** Seed lots, nursery sowings and seedling checks (FR-016). */
public class NurseryDao {
    private final SQLiteDatabase db;

    public NurseryDao(SQLiteDatabase db) { this.db = db; }

    private static String[] args(Object... values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = String.valueOf(values[i]);
        return out;
    }

    private static String text(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }

    // ------------------------------------------------------------------ seed lots

    private static final String LOT_SELECT = "SELECT l.id, l.species_id, s.common_name, l.variety, l.supplier, l.lot_code, " +
            "l.seeds_received, l.seeds_received - COALESCE((SELECT SUM(w.seeds_sown) FROM nursery_sowings w " +
            "WHERE w.seed_lot_id = l.id), 0), l.received_day, l.use_by_day, l.claimed_germination_pct, l.notes " +
            "FROM seed_lots l JOIN vegetable_species s ON s.id = l.species_id ";

    private static SeedLot lot(Cursor c) {
        SeedLot l = new SeedLot();
        l.id = c.getLong(0);
        l.speciesId = c.getLong(1);
        l.speciesName = c.getString(2);
        l.variety = c.getString(3);
        l.supplier = c.getString(4);
        l.lotCode = c.getString(5);
        l.seedsReceived = c.getInt(6);
        l.seedsLeft = c.getInt(7);
        l.receivedDay = c.getLong(8);
        l.useByDay = c.isNull(9) ? null : c.getLong(9);
        l.claimedGerminationPct = SoilDao.d(c, 10);
        l.notes = c.getString(11);
        return l;
    }

    /** Lots not deleted, by crop then newest first. */
    public List<SeedLot> lots() {
        List<SeedLot> out = new ArrayList<>();
        try (Cursor c = db.rawQuery(LOT_SELECT + "WHERE l.deleted_at IS NULL ORDER BY s.common_name, l.received_day DESC, l.id DESC", null)) {
            while (c.moveToNext()) out.add(lot(c));
        }
        return out;
    }

    public SeedLot lot(long id) {
        try (Cursor c = db.rawQuery(LOT_SELECT + "WHERE l.id = ?", args(id))) {
            return c.moveToFirst() ? lot(c) : null;
        }
    }

    public long insert(SeedLot l) {
        ContentValues v = new ContentValues();
        v.put("species_id", l.speciesId);
        v.put("variety", text(l.variety));
        v.put("supplier", text(l.supplier));
        v.put("lot_code", text(l.lotCode));
        v.put("seeds_received", l.seedsReceived);
        v.put("received_day", l.receivedDay);
        v.put("use_by_day", l.useByDay);
        SoilDao.put(v, "claimed_germination_pct", l.claimedGerminationPct);
        v.put("notes", text(l.notes));
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("seed_lots", null, v);
    }

    /** Removes a lot; one that seeds were sown from is hidden instead, so its sowings keep their history. */
    public void deleteLot(long id) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM nursery_sowings WHERE seed_lot_id = ?", args(id))) {
            c.moveToFirst();
            if (c.getInt(0) == 0) {
                db.delete("seed_lots", "id = ?", args(id));
                return;
            }
        }
        ContentValues v = new ContentValues();
        v.put("deleted_at", System.currentTimeMillis());
        db.update("seed_lots", v, "id = ?", args(id));
    }

    // ------------------------------------------------------------------ sowings

    private static final String SOWING_SELECT = "SELECT w.id, w.species_id, s.common_name, w.seed_lot_id, " +
            "l.variety, l.lot_code, w.location_id, loc.name, w.sown_day, w.seeds_sown, w.container, " +
            "w.planned_transplant_day, w.status, w.transplanted_day, w.transplanted_count, w.batch_id, w.notes, " +
            "(SELECT c.germinated FROM seedling_checks c WHERE c.sowing_id = w.id ORDER BY c.check_day DESC, c.id DESC LIMIT 1), " +
            "(SELECT MIN(c.check_day) FROM seedling_checks c WHERE c.sowing_id = w.id AND c.germinated > 0), " +
            "(SELECT c.quality FROM seedling_checks c WHERE c.sowing_id = w.id AND c.quality > 0 " +
            "ORDER BY c.check_day DESC, c.id DESC LIMIT 1) " +
            "FROM nursery_sowings w JOIN vegetable_species s ON s.id = w.species_id " +
            "LEFT JOIN seed_lots l ON l.id = w.seed_lot_id " +
            "LEFT JOIN locations loc ON loc.id = w.location_id AND loc.deleted_at IS NULL ";

    private static Sowing sowing(Cursor c) {
        Sowing w = new Sowing();
        w.id = c.getLong(0);
        w.speciesId = c.getLong(1);
        w.speciesName = c.getString(2);
        w.seedLotId = c.isNull(3) ? null : c.getLong(3);
        if (w.seedLotId != null) {
            StringBuilder b = new StringBuilder();
            if (c.getString(4) != null) b.append("'").append(c.getString(4)).append("'");
            if (c.getString(5) != null) b.append(b.length() > 0 ? " · " : "").append("lot ").append(c.getString(5));
            w.seedLotLabel = b.length() == 0 ? "from the seed inventory" : b.toString();
        }
        w.locationId = c.isNull(6) ? null : c.getLong(6);
        w.locationName = c.getString(7);
        if (w.locationName == null) w.locationId = null;
        w.sownDay = c.getLong(8);
        w.seedsSown = c.getInt(9);
        w.container = c.getString(10);
        w.plannedTransplantDay = c.getLong(11);
        try {
            w.status = Sowing.Status.valueOf(c.getString(12));
        } catch (RuntimeException e) {
            w.status = Sowing.Status.GROWING;
        }
        w.transplantedDay = c.isNull(13) ? null : c.getLong(13);
        w.transplantedCount = c.getInt(14);
        w.batchId = c.isNull(15) ? null : c.getLong(15);
        w.notes = c.getString(16);
        w.germinated = c.isNull(17) ? -1 : c.getInt(17);
        w.firstEmergenceDay = c.isNull(18) ? null : c.getLong(18);
        w.quality = c.isNull(19) ? 0 : c.getInt(19);
        return w;
    }

    /** In the nursery first, then the rest; newest sowing first within each. */
    public List<Sowing> sowings() {
        List<Sowing> out = new ArrayList<>();
        try (Cursor c = db.rawQuery(SOWING_SELECT + "ORDER BY CASE w.status WHEN 'GROWING' THEN 0 ELSE 1 END, " +
                "w.sown_day DESC, w.id DESC", null)) {
            while (c.moveToNext()) out.add(sowing(c));
        }
        return out;
    }

    public Sowing sowing(long id) {
        try (Cursor c = db.rawQuery(SOWING_SELECT + "WHERE w.id = ?", args(id))) {
            return c.moveToFirst() ? sowing(c) : null;
        }
    }

    public long insert(Sowing w) {
        ContentValues v = new ContentValues();
        v.put("species_id", w.speciesId);
        v.put("seed_lot_id", w.seedLotId);
        v.put("location_id", w.locationId);
        v.put("sown_day", w.sownDay);
        v.put("seeds_sown", w.seedsSown);
        v.put("container", text(w.container));
        v.put("planned_transplant_day", w.plannedTransplantDay);
        v.put("status", Sowing.Status.GROWING.name());
        v.put("notes", text(w.notes));
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("nursery_sowings", null, v);
    }

    public void markTransplanted(long id, long day, int count, long batchId) {
        ContentValues v = new ContentValues();
        v.put("status", Sowing.Status.TRANSPLANTED.name());
        v.put("transplanted_day", day);
        v.put("transplanted_count", count);
        v.put("batch_id", batchId);
        db.update("nursery_sowings", v, "id = ?", args(id));
    }

    public void setStatus(long id, Sowing.Status status) {
        ContentValues v = new ContentValues();
        v.put("status", status.name());
        db.update("nursery_sowings", v, "id = ?", args(id));
    }

    public void deleteSowing(long id) {
        db.delete("nursery_sowings", "id = ?", args(id));
    }

    // ------------------------------------------------------------------ checks

    /** Newest first. */
    public List<SeedlingCheck> checks(long sowingId) {
        List<SeedlingCheck> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, sowing_id, check_day, germinated, true_leaves, height_cm, quality, notes " +
                "FROM seedling_checks WHERE sowing_id = ? ORDER BY check_day DESC, id DESC", args(sowingId))) {
            while (c.moveToNext()) {
                SeedlingCheck k = new SeedlingCheck();
                k.id = c.getLong(0);
                k.sowingId = c.getLong(1);
                k.day = c.getLong(2);
                k.germinated = c.getInt(3);
                k.trueLeaves = c.isNull(4) ? -1 : c.getInt(4);
                k.heightCm = SoilDao.d(c, 5);
                k.quality = c.getInt(6);
                k.notes = c.getString(7);
                out.add(k);
            }
        }
        return out;
    }

    public long insert(SeedlingCheck k) {
        ContentValues v = new ContentValues();
        v.put("sowing_id", k.sowingId);
        v.put("check_day", k.day);
        v.put("germinated", k.germinated);
        if (k.trueLeaves >= 0) v.put("true_leaves", k.trueLeaves);
        SoilDao.put(v, "height_cm", k.heightCm);
        v.put("quality", k.quality);
        v.put("notes", text(k.notes));
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("seedling_checks", null, v);
    }

    public void deleteCheck(long id) {
        db.delete("seedling_checks", "id = ?", args(id));
    }
}
