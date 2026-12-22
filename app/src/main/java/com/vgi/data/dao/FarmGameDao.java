package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.learning.FarmGame;
import com.vgi.domain.learning.VirtualFarm;
import com.vgi.domain.models.EnvironmentType;

import java.util.ArrayList;
import java.util.List;

/** FR-031 saved virtual-farm games (table simulation_sessions). */
public class FarmGameDao {
    private static final String COLS = "g.id, g.species_id, s.common_name, g.environment, g.area_m2, g.mean_temp_c, "
            + "g.price_per_kg, g.seed, g.actions, g.status, g.day, g.score, g.updated_at "
            + "FROM simulation_sessions g JOIN vegetable_species s ON s.id = g.species_id ";

    private final SQLiteDatabase db;

    public FarmGameDao(SQLiteDatabase db) { this.db = db; }

    public List<FarmGame> list(long userId) {
        List<FarmGame> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT " + COLS + "WHERE g.user_id = ? ORDER BY g.updated_at DESC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) out.add(read(c));
        }
        return out;
    }

    public FarmGame find(long id, long userId) {
        try (Cursor c = db.rawQuery("SELECT " + COLS + "WHERE g.id = ? AND g.user_id = ?",
                new String[]{String.valueOf(id), String.valueOf(userId)})) {
            return c.moveToFirst() ? read(c) : null;
        }
    }

    private static FarmGame read(Cursor c) {
        FarmGame g = new FarmGame();
        g.id = c.getLong(0);
        g.speciesId = c.getLong(1);
        g.cropName = c.getString(2);
        g.environment = EnvironmentType.fromCode(c.getString(3));
        g.areaM2 = c.getDouble(4);
        g.meanTempC = c.getDouble(5);
        g.pricePerKg = c.getDouble(6);
        g.seed = c.getLong(7);
        g.actions = c.getString(8);
        g.status = VirtualFarm.Status.valueOf(c.getString(9));
        g.day = c.getInt(10);
        g.score = c.isNull(11) ? null : c.getInt(11);
        g.updatedAt = c.getLong(12);
        return g;
    }

    public long insert(long userId, FarmGame g) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("species_id", g.speciesId);
        v.put("environment", g.environment.name());
        v.put("area_m2", g.areaM2);
        v.put("mean_temp_c", g.meanTempC);
        v.put("price_per_kg", g.pricePerKg);
        v.put("seed", g.seed);
        v.put("created_at", now);
        v.put("updated_at", now);
        return db.insertOrThrow("simulation_sessions", null, v);
    }

    public void update(long id, long userId, String actions, VirtualFarm.Status status, int day, Integer score) {
        ContentValues v = new ContentValues();
        v.put("actions", actions);
        v.put("status", status.name());
        v.put("day", day);
        if (score == null) v.putNull("score");
        else v.put("score", score);
        v.put("updated_at", System.currentTimeMillis());
        db.update("simulation_sessions", v, "id = ? AND user_id = ?", new String[]{String.valueOf(id), String.valueOf(userId)});
    }

    public void delete(long id, long userId) {
        db.delete("simulation_sessions", "id = ? AND user_id = ?", new String[]{String.valueOf(id), String.valueOf(userId)});
    }
}
