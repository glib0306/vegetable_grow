package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class SummaryDao {
    private final SQLiteDatabase db;

    public SummaryDao(SQLiteDatabase db) { this.db = db; }

    /** Returns {count, total area, distinct environments} over active locations. */
    public double[] locationTotals() {
        try (Cursor c = db.rawQuery("SELECT COUNT(*), COALESCE(SUM(area_m2), 0), COUNT(DISTINCT environment) " +
                "FROM locations WHERE deleted_at IS NULL", null)) {
            c.moveToFirst();
            return new double[]{c.getInt(0), c.getDouble(1), c.getInt(2)};
        }
    }

    public double totalExpenses() {
        return scalar("SELECT COALESCE(SUM(amount), 0) FROM expenses");
    }

    public double totalRevenue() {
        return scalar("SELECT COALESCE(SUM(quantity_kg * price_per_kg), 0) FROM sales");
    }

    public String getSetting(String key, String fallback) {
        try (Cursor c = db.rawQuery("SELECT value FROM application_settings WHERE key = ?", new String[]{key})) {
            return c.moveToFirst() && !c.isNull(0) ? c.getString(0) : fallback;
        }
    }

    public void putSetting(String key, String value) {
        ContentValues v = new ContentValues();
        v.put("key", key);
        v.put("value", value);
        db.insertWithOnConflict("application_settings", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private double scalar(String sql) {
        try (Cursor c = db.rawQuery(sql, null)) {
            return c.moveToFirst() ? c.getDouble(0) : 0;
        }
    }
}
