package com.vgi.data.dao;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.domain.models.VegetableSpecies;

import java.util.ArrayList;
import java.util.List;

public class VegetableDao {
    private static final String COLUMNS = "s.id, s.common_name, s.scientific_name, f.name, s.category, " +
            "s.temp_min_c, s.temp_opt_low_c, s.temp_opt_high_c, s.temp_max_c, s.base_temp_c, " +
            "s.min_light_hours, s.dli_min, s.ph_min, s.ph_max, s.days_to_maturity_min, s.days_to_maturity_max, " +
            "s.in_row_spacing_cm, s.row_spacing_cm, s.min_container_litres, s.water_mm_per_week, s.kc_mid, " +
            "s.yield_kg_m2_min, s.yield_kg_m2_max, s.container_suitable, s.hydroponic_suitable, s.notes";
    private static final String FROM = " FROM vegetable_species s JOIN vegetable_families f ON f.id = s.family_id ";

    private final SQLiteDatabase db;

    public VegetableDao(SQLiteDatabase db) { this.db = db; }

    public List<VegetableSpecies> listAll() {
        return query("SELECT " + COLUMNS + FROM + "WHERE s.deleted_at IS NULL ORDER BY s.common_name COLLATE NOCASE", null);
    }

    public VegetableSpecies findById(long id) {
        List<VegetableSpecies> l = query("SELECT " + COLUMNS + FROM + "WHERE s.id = ?", new String[]{String.valueOf(id)});
        return l.isEmpty() ? null : l.get(0);
    }

    /** Full-text search over common name, scientific name, family and category; prefix matching per word. */
    public List<VegetableSpecies> search(String text) {
        String match = toFtsQuery(text);
        if (match.isEmpty()) return listAll();
        return query("SELECT " + COLUMNS + FROM +
                "WHERE s.deleted_at IS NULL AND s.id IN (SELECT docid FROM vegetable_species_fts WHERE vegetable_species_fts MATCH ?) " +
                "ORDER BY s.common_name COLLATE NOCASE", new String[]{match});
    }

    /** Turns user text into a safe FTS4 query: letters/digits only, each word as a prefix term. */
    static String toFtsQuery(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            String clean = word.replaceAll("[^\\p{L}\\p{N}]", "");
            if (clean.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(clean).append('*');
        }
        return sb.toString();
    }

    public int count() {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM vegetable_species WHERE deleted_at IS NULL", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private List<VegetableSpecies> query(String sql, String[] args) {
        List<VegetableSpecies> out = new ArrayList<>();
        try (Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
                VegetableSpecies s = new VegetableSpecies();
                int i = 0;
                s.id = c.getLong(i++);
                s.commonName = c.getString(i++);
                s.scientificName = c.getString(i++);
                s.family = c.getString(i++);
                s.category = c.getString(i++);
                s.tempMinC = c.getDouble(i++);
                s.tempOptLowC = c.getDouble(i++);
                s.tempOptHighC = c.getDouble(i++);
                s.tempMaxC = c.getDouble(i++);
                s.baseTempC = c.getDouble(i++);
                s.minLightHours = c.getDouble(i++);
                s.dliMin = c.getDouble(i++);
                s.phMin = c.getDouble(i++);
                s.phMax = c.getDouble(i++);
                s.daysToMaturityMin = c.getInt(i++);
                s.daysToMaturityMax = c.getInt(i++);
                s.inRowSpacingCm = c.getDouble(i++);
                s.rowSpacingCm = c.getDouble(i++);
                s.minContainerLitres = c.getDouble(i++);
                s.waterMmPerWeek = c.getDouble(i++);
                s.cropCoefficientMid = c.getDouble(i++);
                s.yieldKgPerM2Min = c.getDouble(i++);
                s.yieldKgPerM2Max = c.getDouble(i++);
                s.containerSuitable = c.getInt(i++) != 0;
                s.hydroponicSuitable = c.getInt(i++) != 0;
                s.notes = c.getString(i);
                out.add(s);
            }
        }
        return out;
    }
}
