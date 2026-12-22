package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.ExpenseCategory;
import com.vgi.domain.models.FarmLedger;
import com.vgi.domain.models.LedgerEntry;
import com.vgi.domain.models.PlantingBatch;

import java.util.List;

/** Harvest records, sales and expenses (FR-027 to FR-029). */
public class LedgerDao {
    private final SQLiteDatabase db;

    public LedgerDao(SQLiteDatabase db) { this.db = db; }

    private static final String BATCH_SQL =
            "SELECT b.id, b.location_id, b.species_id, s.common_name, l.name, b.plant_count, " +
            "b.planting_day, b.expected_harvest_day, b.stage, b.status, " +
            "COALESCE((SELECT SUM(h.quantity_kg - h.rejected_kg) FROM harvest_records h WHERE h.batch_id = b.id), 0), " +
            "COALESCE((SELECT SUM(x.quantity_kg) FROM sales x WHERE x.batch_id = b.id), 0) " +
            "FROM planting_batches b " +
            "JOIN vegetable_species s ON s.id = b.species_id " +
            "JOIN locations l ON l.id = b.location_id " +
            "WHERE b.deleted_at IS NULL ";

    private static PlantingBatch readBatch(Cursor c) {
        PlantingBatch b = new PlantingBatch();
        b.id = c.getLong(0);
        b.locationId = c.getLong(1);
        b.speciesId = c.getLong(2);
        b.speciesName = c.getString(3);
        b.locationName = c.getString(4);
        b.plantCount = c.getInt(5);
        b.plantingEpochDay = c.getLong(6);
        b.expectedHarvestEpochDay = c.isNull(7) ? b.plantingEpochDay : c.getLong(7);
        b.stage = c.getString(8);
        b.status = c.getString(9);
        b.harvestedKg = c.getDouble(10);
        b.soldKg = c.getDouble(11);
        return b;
    }

    /** One batch with its harvested and sold totals, or null if it does not exist. */
    public PlantingBatch batch(long id) {
        try (Cursor c = db.rawQuery(BATCH_SQL + "AND b.id = ?", new String[]{String.valueOf(id)})) {
            return c.moveToFirst() ? readBatch(c) : null;
        }
    }

    /**
     * Active batches on live locations, plus any batch that still has unsold produce.
     * Active first, then newest planting.
     */
    private void batches(List<PlantingBatch> out) {
        try (Cursor c = db.rawQuery(BATCH_SQL +
                "AND ((b.status = 'ACTIVE' AND l.deleted_at IS NULL) OR " +
                "COALESCE((SELECT SUM(h.quantity_kg - h.rejected_kg) FROM harvest_records h WHERE h.batch_id = b.id), 0) > " +
                "COALESCE((SELECT SUM(x.quantity_kg) FROM sales x WHERE x.batch_id = b.id), 0)) " +
                "ORDER BY b.status = 'ACTIVE' DESC, b.planting_day DESC", null)) {
            while (c.moveToNext()) out.add(readBatch(c));
        }
    }

    public FarmLedger load(int recentLimit) {
        FarmLedger l = new FarmLedger();
        try (Cursor c = db.rawQuery("SELECT COALESCE(SUM(quantity_kg), 0), COALESCE(SUM(rejected_kg), 0) FROM harvest_records", null)) {
            c.moveToFirst();
            l.harvestedKg = c.getDouble(0);
            l.rejectedKg = c.getDouble(1);
        }
        try (Cursor c = db.rawQuery("SELECT COALESCE(SUM(quantity_kg), 0), COALESCE(SUM(quantity_kg * price_per_kg), 0) FROM sales", null)) {
            c.moveToFirst();
            l.soldKg = c.getDouble(0);
            l.revenue = c.getDouble(1);
        }
        try (Cursor c = db.rawQuery("SELECT category, SUM(amount) FROM expenses GROUP BY category", null)) {
            while (c.moveToNext()) {
                l.expensesByCategory[ExpenseCategory.fromCode(c.getString(0)).ordinal()] += c.getDouble(1);
            }
        }
        batches(l.batches);
        recent(l.recent, recentLimit);
        return l;
    }

    private void recent(List<LedgerEntry> out, int limit) {
        String sql =
                "SELECT 'HARVEST', h.id, h.harvest_day, s.common_name, l.name, NULL, h.grade, h.quantity_kg, h.rejected_kg, 0, h.created_at " +
                "FROM harvest_records h JOIN planting_batches b ON b.id = h.batch_id " +
                "JOIN vegetable_species s ON s.id = b.species_id JOIN locations l ON l.id = b.location_id " +
                "UNION ALL " +
                "SELECT 'SALE', x.id, x.sold_day, s.common_name, l.name, NULL, NULL, x.quantity_kg, 0, x.quantity_kg * x.price_per_kg, x.created_at " +
                "FROM sales x LEFT JOIN planting_batches b ON b.id = x.batch_id " +
                "LEFT JOIN vegetable_species s ON s.id = b.species_id LEFT JOIN locations l ON l.id = b.location_id " +
                "UNION ALL " +
                "SELECT 'EXPENSE', e.id, e.spent_day, e.category, l.name, e.note, NULL, 0, 0, e.amount, e.created_at " +
                "FROM expenses e LEFT JOIN locations l ON l.id = e.location_id " +
                "ORDER BY 3 DESC, 11 DESC LIMIT ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(limit)})) {
            while (c.moveToNext()) {
                LedgerEntry e = new LedgerEntry();
                e.kind = LedgerEntry.Kind.valueOf(c.getString(0));
                e.id = c.getLong(1);
                e.epochDay = c.getLong(2);
                e.title = c.getString(3);
                e.place = c.getString(4);
                e.note = c.getString(5);
                e.grade = c.getString(6);
                e.quantityKg = c.getDouble(7);
                e.rejectedKg = c.getDouble(8);
                e.amount = c.getDouble(9);
                out.add(e);
            }
        }
    }

    /** Saves a harvest; if {@code finalHarvest}, the batch is closed in the same transaction. */
    public long insertHarvest(long batchId, long day, double quantityKg, double rejectedKg, String grade, boolean finalHarvest) {
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("batch_id", batchId);
            v.put("harvest_day", day);
            v.put("quantity_kg", quantityKg);
            v.put("rejected_kg", rejectedKg);
            if (grade != null && !grade.isEmpty()) v.put("grade", grade);
            v.put("created_at", System.currentTimeMillis());
            long id = db.insertOrThrow("harvest_records", null, v);
            if (finalHarvest) {
                ContentValues b = new ContentValues();
                b.put("status", "HARVESTED");
                b.put("updated_at", System.currentTimeMillis());
                db.update("planting_batches", b, "id = ?", new String[]{String.valueOf(batchId)});
            }
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    public long insertSale(Long batchId, long day, double quantityKg, double pricePerKg) {
        ContentValues v = new ContentValues();
        if (batchId != null) v.put("batch_id", batchId);
        else v.putNull("batch_id");
        v.put("sold_day", day);
        v.put("quantity_kg", quantityKg);
        v.put("price_per_kg", pricePerKg);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("sales", null, v);
    }

    public long insertExpense(Long locationId, ExpenseCategory category, long day, double amount, String note) {
        ContentValues v = new ContentValues();
        if (locationId != null) v.put("location_id", locationId);
        else v.putNull("location_id");
        v.put("category", category.name());
        v.put("amount", amount);
        v.put("spent_day", day);
        if (note != null && !note.trim().isEmpty()) v.put("note", note.trim());
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("expenses", null, v);
    }

    /** Returns {batch id, marketable kg} of a harvest record, or null. */
    public double[] harvestInfo(long harvestId) {
        try (Cursor c = db.rawQuery("SELECT batch_id, quantity_kg - rejected_kg FROM harvest_records WHERE id = ?",
                new String[]{String.valueOf(harvestId)})) {
            return c.moveToFirst() ? new double[]{c.getLong(0), c.getDouble(1)} : null;
        }
    }

    /** A closed batch whose last harvest was deleted becomes active again. */
    public void reopenIfNoHarvests(long batchId) {
        ContentValues b = new ContentValues();
        b.put("status", "ACTIVE");
        b.put("updated_at", System.currentTimeMillis());
        db.update("planting_batches", b, "id = ? AND status = 'HARVESTED' AND NOT EXISTS " +
                "(SELECT 1 FROM harvest_records h WHERE h.batch_id = planting_batches.id)", new String[]{String.valueOf(batchId)});
    }

    public void delete(LedgerEntry.Kind kind, long id) {
        String table = kind == LedgerEntry.Kind.HARVEST ? "harvest_records"
                : kind == LedgerEntry.Kind.SALE ? "sales" : "expenses";
        db.delete(table, "id = ?", new String[]{String.valueOf(id)});
    }
}
