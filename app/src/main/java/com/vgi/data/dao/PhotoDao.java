package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.GrowthPhoto;

import java.util.ArrayList;
import java.util.List;

/** FR-017 growth photos of a batch. */
public class PhotoDao {
    private final SQLiteDatabase db;

    public PhotoDao(SQLiteDatabase db) { this.db = db; }

    public List<GrowthPhoto> list(long batchId) {
        List<GrowthPhoto> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, taken_day, file_name, caption FROM growth_photos WHERE batch_id = ? "
                + "ORDER BY taken_day DESC, id DESC", new String[]{String.valueOf(batchId)})) {
            while (c.moveToNext()) {
                GrowthPhoto p = new GrowthPhoto();
                p.id = c.getLong(0);
                p.batchId = batchId;
                p.day = c.getLong(1);
                p.fileName = c.getString(2);
                p.caption = c.getString(3);
                out.add(p);
            }
        }
        return out;
    }

    public long insert(GrowthPhoto p) {
        ContentValues v = new ContentValues();
        v.put("batch_id", p.batchId);
        v.put("taken_day", p.day);
        v.put("file_name", p.fileName);
        if (p.caption != null && !p.caption.trim().isEmpty()) v.put("caption", p.caption.trim());
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("growth_photos", null, v);
    }

    /** Deletes the row and returns its file name, or null when it did not exist. */
    public String delete(long id) {
        String name = null;
        try (Cursor c = db.rawQuery("SELECT file_name FROM growth_photos WHERE id = ?", new String[]{String.valueOf(id)})) {
            if (c.moveToFirst()) name = c.getString(0);
        }
        db.delete("growth_photos", "id = ?", new String[]{String.valueOf(id)});
        return name;
    }
}
