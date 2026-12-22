package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.learning.LearningOverview;
import com.vgi.domain.learning.Lesson;

/** FR-030 quiz results and the record counts behind the practical exercises. */
public class LearningDao {
    private final SQLiteDatabase db;

    public LearningDao(SQLiteDatabase db) { this.db = db; }

    public void loadResults(long userId, LearningOverview into) {
        try (Cursor c = db.rawQuery("SELECT lesson_code, MAX(score * 1.0 / total), COUNT(*), MAX(taken_at), "
                + "(SELECT total FROM learning_progress p2 WHERE p2.user_id = p.user_id AND p2.lesson_code = p.lesson_code "
                + " ORDER BY score * 1.0 / total DESC, taken_at DESC LIMIT 1), "
                + "(SELECT score FROM learning_progress p2 WHERE p2.user_id = p.user_id AND p2.lesson_code = p.lesson_code "
                + " ORDER BY score * 1.0 / total DESC, taken_at DESC LIMIT 1) "
                + "FROM learning_progress p WHERE user_id = ? GROUP BY lesson_code", new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                LearningOverview.Result r = new LearningOverview.Result();
                r.attempts = c.getInt(2);
                r.lastTakenAt = c.getLong(3);
                r.total = c.getInt(4);
                r.best = c.getInt(5);
                into.results.put(c.getString(0), r);
            }
        }
    }

    public void countExercises(LearningOverview into) {
        for (Lesson.Exercise e : Lesson.Exercise.values()) into.exerciseCounts.put(e, count(sql(e)));
    }

    private static String sql(Lesson.Exercise e) {
        switch (e) {
            case PLANT_BATCH: return "SELECT COUNT(*) FROM planting_batches WHERE deleted_at IS NULL";
            case OBSERVATION: return "SELECT COUNT(*) FROM growth_observations";
            case SOIL_TEST: return "SELECT COUNT(*) FROM soil_tests";
            case FERTILIZER_APPLIED: return "SELECT COUNT(*) FROM fertilizer_applications WHERE status <> 'PLANNED'";
            case WATERING: return "SELECT COUNT(*) FROM irrigation_records";
            case RESERVOIR_EVENT: return "SELECT COUNT(*) FROM reservoir_events";
            case SCOUTING: return "SELECT COUNT(*) FROM pest_records";
            default: return "SELECT COUNT(*) FROM harvest_records";
        }
    }

    private int count(String sql) {
        try (Cursor c = db.rawQuery(sql, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public long insert(long userId, String lessonCode, int score, int total) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("lesson_code", lessonCode);
        v.put("score", score);
        v.put("total", total);
        v.put("taken_at", System.currentTimeMillis());
        return db.insertOrThrow("learning_progress", null, v);
    }

    public void clear(long userId) {
        db.delete("learning_progress", "user_id = ?", new String[]{String.valueOf(userId)});
    }
}
