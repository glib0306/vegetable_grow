package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.Role;
import com.vgi.domain.models.UserAccount;

import java.util.ArrayList;
import java.util.List;

/** FR-035 local users. */
public class UserDao {
    private final SQLiteDatabase db;

    public UserDao(SQLiteDatabase db) { this.db = db; }

    public List<UserAccount> list() {
        List<UserAccount> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, display_name, role_code, pin_hash IS NOT NULL, created_at "
                + "FROM users ORDER BY CASE role_code WHEN 'ADMINISTRATOR' THEN 0 ELSE 1 END, display_name COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                UserAccount u = new UserAccount(c.getLong(0), c.getString(1), Role.fromCode(c.getString(2)), c.getInt(3) == 1);
                u.createdAt = c.getLong(4);
                out.add(u);
            }
        }
        return out;
    }

    public long insert(String name, Role role, String pinHash) {
        ContentValues v = new ContentValues();
        v.put("display_name", name.trim());
        v.put("role_code", role.name());
        if (pinHash != null) v.put("pin_hash", pinHash);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("users", null, v);
    }

    public void update(long id, String name, Role role) {
        ContentValues v = new ContentValues();
        v.put("display_name", name.trim());
        v.put("role_code", role.name());
        db.update("users", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void setPinHash(long id, String hash) {
        ContentValues v = new ContentValues();
        if (hash == null) v.putNull("pin_hash");
        else v.put("pin_hash", hash);
        db.update("users", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public String pinHash(long id) {
        try (Cursor c = db.rawQuery("SELECT pin_hash FROM users WHERE id = ?", new String[]{String.valueOf(id)})) {
            return c.moveToFirst() && !c.isNull(0) ? c.getString(0) : null;
        }
    }

    public void delete(long id) {
        db.delete("users", "id = ?", new String[]{String.valueOf(id)});
    }
}
