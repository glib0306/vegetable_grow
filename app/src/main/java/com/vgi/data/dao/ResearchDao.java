package com.vgi.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.Experiment;

import java.util.ArrayList;
import java.util.List;

/** Research trials: experiments, treatments and plots, with each plot's results read from its batch. */
public class ResearchDao {
    private final SQLiteDatabase db;

    public ResearchDao(SQLiteDatabase db) { this.db = db; }

    public List<Experiment> list() {
        List<Experiment> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT e.id, e.title, e.factor, e.start_day, e.closed, "
                + "(SELECT COUNT(*) FROM experiment_treatments t WHERE t.experiment_id = e.id), "
                + "(SELECT COUNT(*) FROM experiment_plots p JOIN experiment_treatments t ON t.id = p.treatment_id "
                + " JOIN planting_batches b ON b.id = p.batch_id WHERE t.experiment_id = e.id AND b.deleted_at IS NULL) "
                + "FROM research_experiments e ORDER BY e.closed, e.start_day DESC, e.id DESC", null)) {
            while (c.moveToNext()) {
                Experiment e = new Experiment();
                e.id = c.getLong(0);
                e.title = c.getString(1);
                e.factor = Experiment.Factor.fromCode(c.getString(2));
                e.startDay = c.getLong(3);
                e.closed = c.getInt(4) == 1;
                for (int i = 0; i < c.getInt(5); i++) e.treatments.add(new Experiment.Treatment());
                e.plotCount = c.getInt(6);
                out.add(e);
            }
        }
        return out;
    }

    public Experiment load(long id) {
        Experiment e = null;
        try (Cursor c = db.rawQuery("SELECT id, title, hypothesis, factor, start_day, closed, conclusion "
                + "FROM research_experiments WHERE id = ?", new String[]{String.valueOf(id)})) {
            if (c.moveToFirst()) {
                e = new Experiment();
                e.id = c.getLong(0);
                e.title = c.getString(1);
                e.hypothesis = c.getString(2);
                e.factor = Experiment.Factor.fromCode(c.getString(3));
                e.startDay = c.getLong(4);
                e.closed = c.getInt(5) == 1;
                e.conclusion = c.getString(6);
            }
        }
        if (e == null) return null;
        try (Cursor c = db.rawQuery("SELECT id, name, description, is_control FROM experiment_treatments "
                + "WHERE experiment_id = ? ORDER BY is_control DESC, id", new String[]{String.valueOf(id)})) {
            while (c.moveToNext()) {
                Experiment.Treatment t = new Experiment.Treatment();
                t.id = c.getLong(0);
                t.name = c.getString(1);
                t.description = c.getString(2);
                t.control = c.getInt(3) == 1;
                e.treatments.add(t);
            }
        }
        for (Experiment.Treatment t : e.treatments) t.plots.addAll(plots(t.id));
        for (Experiment.Treatment t : e.treatments) e.plotCount += t.plots.size();
        return e;
    }

    private List<Experiment.Plot> plots(long treatmentId) {
        List<Experiment.Plot> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT p.id, b.id, s.common_name, l.name, b.planting_day, b.plant_count, "
                + "IFNULL((SELECT SUM(quantity_kg - rejected_kg) FROM harvest_records h WHERE h.batch_id = b.id), 0), "
                + "IFNULL((SELECT SUM(rejected_kg) FROM harvest_records h WHERE h.batch_id = b.id), 0), "
                + "(SELECT COUNT(*) FROM harvest_records h WHERE h.batch_id = b.id), "
                + "(SELECT MIN(harvest_day) FROM harvest_records h WHERE h.batch_id = b.id) "
                + "FROM experiment_plots p JOIN planting_batches b ON b.id = p.batch_id "
                + "JOIN vegetable_species s ON s.id = b.species_id JOIN locations l ON l.id = b.location_id "
                + "WHERE p.treatment_id = ? AND b.deleted_at IS NULL ORDER BY b.planting_day, b.id",
                new String[]{String.valueOf(treatmentId)})) {
            while (c.moveToNext()) {
                Experiment.Plot p = new Experiment.Plot();
                p.id = c.getLong(0);
                p.batchId = c.getLong(1);
                p.crop = c.getString(2);
                p.location = c.getString(3);
                p.plantingDay = c.getLong(4);
                p.plants = c.getInt(5);
                p.harvestKg = c.getDouble(6);
                p.rejectedKg = c.getDouble(7);
                p.harvests = c.getInt(8);
                p.firstHarvestDay = c.isNull(9) ? -1 : c.getLong(9);
                out.add(p);
            }
        }
        for (Experiment.Plot p : out) latestObservation(p);
        return out;
    }

    /** The latest value of each measure, each from the newest observation that has it. */
    private void latestObservation(Experiment.Plot p) {
        String[] b = {String.valueOf(p.batchId)};
        try (Cursor c = db.rawQuery("SELECT MAX(observed_day) FROM growth_observations WHERE batch_id = ?", b)) {
            if (c.moveToFirst() && !c.isNull(0)) p.lastObservationDay = c.getLong(0);
        }
        p.heightCm = latest("height_cm", b);
        p.leaves = latest("leaf_count", b);
        p.health = latest("health_score", b);
    }

    private double latest(String column, String[] batch) {
        try (Cursor c = db.rawQuery("SELECT " + column + " FROM growth_observations WHERE batch_id = ? AND " + column
                + " IS NOT NULL ORDER BY observed_day DESC, id DESC LIMIT 1", batch)) {
            return c.moveToFirst() ? c.getDouble(0) : Double.NaN;
        }
    }

    public long insert(Experiment e) {
        ContentValues v = new ContentValues();
        v.put("title", e.title.trim());
        if (e.hypothesis != null && !e.hypothesis.trim().isEmpty()) v.put("hypothesis", e.hypothesis.trim());
        v.put("factor", e.factor.name());
        v.put("start_day", e.startDay);
        v.put("created_at", System.currentTimeMillis());
        return db.insertOrThrow("research_experiments", null, v);
    }

    public void close(long id, boolean closed, String conclusion) {
        ContentValues v = new ContentValues();
        v.put("closed", closed ? 1 : 0);
        if (conclusion == null || conclusion.trim().isEmpty()) v.putNull("conclusion");
        else v.put("conclusion", conclusion.trim());
        db.update("research_experiments", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void delete(long id) {
        db.delete("research_experiments", "id = ?", new String[]{String.valueOf(id)});
    }

    public long insertTreatment(long experimentId, String name, String description, boolean control) {
        ContentValues v = new ContentValues();
        v.put("experiment_id", experimentId);
        v.put("name", name.trim());
        if (description != null && !description.trim().isEmpty()) v.put("description", description.trim());
        v.put("is_control", control ? 1 : 0);
        return db.insertOrThrow("experiment_treatments", null, v);
    }

    public void deleteTreatment(long id) {
        db.delete("experiment_treatments", "id = ?", new String[]{String.valueOf(id)});
    }

    public long insertPlot(long treatmentId, long batchId) {
        ContentValues v = new ContentValues();
        v.put("treatment_id", treatmentId);
        v.put("batch_id", batchId);
        return db.insertOrThrow("experiment_plots", null, v);
    }

    public void deletePlot(long id) {
        db.delete("experiment_plots", "id = ?", new String[]{String.valueOf(id)});
    }
}
