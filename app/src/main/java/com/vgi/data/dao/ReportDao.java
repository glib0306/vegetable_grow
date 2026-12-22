package com.vgi.data.dao;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vgi.core.utilities.Formats;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.ExpenseCategory;
import com.vgi.domain.report.Report;
import com.vgi.domain.report.ReportPeriod;
import com.vgi.domain.usecases.CropProgress;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Builds FR-032 reports from the local database. Every number comes from saved records. */
public class ReportDao {

    public enum Type {
        FARM("Farm and locations report"),
        GROWTH("Growth report"),
        HARVEST("Harvest report"),
        ECONOMIC("Economic report"),
        SOIL("Soil and fertilizer report"),
        PESTS("Pest and disease report"),
        WATER("Irrigation and water use report"),
        ENVIRONMENT("Environmental readings report"),
        HYDRO("Hydroponics and aeroponics report");

        public final String title;

        Type(String title) { this.title = title; }
    }

    private final SQLiteDatabase db;
    private final boolean imperial;
    private final long today;

    public ReportDao(SQLiteDatabase db, boolean imperial, long today) {
        this.db = db;
        this.imperial = imperial;
        this.today = today;
    }

    /** ISO date (yyyy-MM-dd): sorts correctly and reads the same in every locale. */
    public static String iso(long epochDay) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(epochDay * 86_400_000L));
    }

    private static Double round(double v, int places) {
        double p = Math.pow(10, places);
        return Math.round(v * p) / p;
    }

    private Double area(double m2) { return round(imperial ? m2 * Formats.SQFT_PER_M2 : m2, imperial ? 0 : 1); }

    private String areaHeader() { return imperial ? "Area (ft²)" : "Area (m²)"; }

    private static String stage(String code) {
        try { return CropProgress.label(CropProgress.Stage.valueOf(code)); } catch (Exception e) { return code; }
    }

    private static String status(String code) {
        if ("HARVESTED".equals(code)) return "Harvested";
        if ("CLOSED".equals(code)) return "Closed";
        return "Growing";
    }

    /** SQL condition on alias l (locations) for the environment filter. */
    private static String envClause(EnvironmentType env) {
        return env == null ? "" : " AND l.environment = '" + env.name() + "'";
    }

    public Report build(Type type, EnvironmentType env, ReportPeriod period) {
        Report r = new Report(env != null && type != Type.ECONOMIC ? env.getDisplayName() + " — " + type.title : type.title);
        r.meta.add("Generated " + iso(today) + " on this device, offline");
        if (type != Type.FARM && type != Type.GROWTH) r.meta.add("Period: " + period.label()
                + (period == ReportPeriod.ALL_TIME ? "" : " (" + iso(period.fromDay(today)) + " to " + iso(today) + ")"));
        if (type != Type.ECONOMIC) r.meta.add("Locations: " + (env == null ? "all environments" : env.getDisplayName() + " only"));
        else r.meta.add("Scope: whole farm (expenses may not belong to a single environment)");
        if (type == Type.SOIL) r.meta.add("Soil EC is in dS/m (= mS/cm); N, P and K in ppm as reported by the test method; "
                + "fertilizer grades are N-P2O5-K2O in % by weight");
        if (type == Type.PESTS) r.meta.add("Severity: 1 trace, 2 light, 3 moderate, 4 heavy, 5 severe. "
                + "Symptom checks are a match against the app's library, not a confirmed diagnosis");
        if (type == Type.WATER) r.meta.add("Water in litres. \"At the roots\" applies typical method efficiencies: drip 90 %, "
                + "sprinkler 75 %, manual 60 %, hydroponic 95 %");
        if (type == Type.ENVIRONMENT) r.meta.add("Readings typed in by hand from the grower's own meters. "
                + "Each value is a spot reading at the time shown; the unit of each measure is in its own column");
        if (type == Type.HYDRO) r.meta.add("Volumes in litres; pH and EC (mS/cm) as measured after each event. "
                + "Solution readings logged in Environment are in the environmental readings report");
        if (type != Type.PESTS && type != Type.WATER && type != Type.ENVIRONMENT && type != Type.HYDRO) r.meta.add("Units: kilograms; " + (imperial ? "square feet" : "square metres") + "; money in your own currency");
        switch (type) {
            case FARM: farm(r, env); break;
            case GROWTH: growth(r, env); break;
            case HARVEST: harvest(r, env, period); break;
            case SOIL: soil(r, env, period); break;
            case PESTS: pests(r, env, period); break;
            case WATER: water(r, env, period); break;
            case ENVIRONMENT: environment(r, env, period); break;
            case HYDRO: hydro(r, env, period); break;
            default: economic(r, period);
        }
        return r;
    }

    // ------------------------------------------------------------------ farm

    private void farm(Report r, EnvironmentType env) {
        Report.Table locs = r.table("Locations", "Name", "Environment", "Level", areaHeader(), "Active batches", "Notes");
        double totalArea = 0;
        int count = 0;
        try (Cursor c = db.rawQuery("SELECT l.name, l.environment, l.level, l.area_m2, l.notes, " +
                "(SELECT COUNT(*) FROM planting_batches b WHERE b.location_id = l.id AND b.status = 'ACTIVE' AND b.deleted_at IS NULL) " +
                "FROM locations l WHERE l.deleted_at IS NULL" + envClause(env) + " ORDER BY l.environment, l.name", null)) {
            while (c.moveToNext()) {
                count++;
                totalArea += c.getDouble(3);
                String level = c.getString(2);
                locs.row(c.getString(0), EnvironmentType.fromCode(c.getString(1)).getDisplayName(),
                        level == null ? null : level.charAt(0) + level.substring(1).toLowerCase(Locale.ROOT).replace('_', ' '),
                        area(c.getDouble(3)), c.getInt(5), c.getString(4));
            }
        }
        locs.emptyText = "No locations registered" + (env == null ? "." : " for this environment.");

        Report.Table batches = batches(r, env);
        int active = 0;
        double harvested = 0;
        for (Object[] row : batches.rows) {
            if ("Growing".equals(row[5])) active++;
            harvested += (Double) row[7];
        }
        Report.Table sum = new Report.Table("Summary", "Item", "Value");
        sum.row("Locations", count);
        sum.row("Growing " + (imperial ? "area (ft²)" : "area (m²)"), area(totalArea));
        sum.row("Batches (all)", batches.rows.size());
        sum.row("Batches growing", active);
        sum.row("Marketable harvest (kg)", round(harvested, 2));
        r.tables.add(0, sum);
    }

    /** All batches on live locations, with harvest and sales totals. */
    private Report.Table batches(Report r, EnvironmentType env) {
        Report.Table t = r.table("Batches", "Crop", "Location", "Plants", "Planted", "Expected harvest", "Status",
                "Stage", "Harvested (kg)", "Sold (kg)");
        try (Cursor c = db.rawQuery("SELECT s.common_name, l.name, b.plant_count, b.planting_day, b.expected_harvest_day, " +
                "b.status, b.stage, " +
                "COALESCE((SELECT SUM(h.quantity_kg - h.rejected_kg) FROM harvest_records h WHERE h.batch_id = b.id), 0), " +
                "COALESCE((SELECT SUM(x.quantity_kg) FROM sales x WHERE x.batch_id = b.id), 0) " +
                "FROM planting_batches b JOIN vegetable_species s ON s.id = b.species_id " +
                "JOIN locations l ON l.id = b.location_id " +
                "WHERE b.deleted_at IS NULL AND l.deleted_at IS NULL" + envClause(env) +
                " ORDER BY b.planting_day DESC", null)) {
            while (c.moveToNext()) {
                t.row(c.getString(0), c.getString(1), c.getInt(2), iso(c.getLong(3)),
                        c.isNull(4) ? null : iso(c.getLong(4)), status(c.getString(5)), stage(c.getString(6)),
                        round(c.getDouble(7), 2), round(c.getDouble(8), 2));
            }
        }
        t.emptyText = "No planting batches.";
        return t;
    }

    // ------------------------------------------------------------------ growth

    private void growth(Report r, EnvironmentType env) {
        batches(r, env);
        Report.Table obs = r.table("Observations", "Crop", "Location", "Date", "Day", "Stage", "Height (cm)",
                "Leaves", "Stem (mm)", "Flowers", "Fruits", "Health (1-5)", "Notes");
        try (Cursor c = db.rawQuery("SELECT s.common_name, l.name, o.observed_day, o.observed_day - b.planting_day, o.stage, " +
                "o.height_cm, o.leaf_count, o.stem_diameter_mm, o.flower_count, o.fruit_count, o.health_score, o.notes " +
                "FROM growth_observations o JOIN planting_batches b ON b.id = o.batch_id " +
                "JOIN vegetable_species s ON s.id = b.species_id JOIN locations l ON l.id = b.location_id " +
                "WHERE b.deleted_at IS NULL AND l.deleted_at IS NULL" + envClause(env) +
                " ORDER BY s.common_name, l.name, o.observed_day", null)) {
            while (c.moveToNext()) {
                obs.row(c.getString(0), c.getString(1), iso(c.getLong(2)), c.getInt(3), stage(c.getString(4)),
                        c.isNull(5) ? null : (Object) round(c.getDouble(5), 1), c.isNull(6) ? null : (Object) c.getInt(6),
                        c.isNull(7) ? null : (Object) round(c.getDouble(7), 1), c.isNull(8) ? null : (Object) c.getInt(8),
                        c.isNull(9) ? null : (Object) c.getInt(9), c.isNull(10) ? null : (Object) c.getInt(10), c.getString(11));
            }
        }
        obs.emptyText = "No growth observations recorded.";
    }

    // ------------------------------------------------------------------ harvest

    private void harvest(Report r, EnvironmentType env, ReportPeriod period) {
        long from = period.fromDay(today);
        Report.Table h = new Report.Table("Harvests", "Date", "Crop", "Location", "Harvested (kg)", "Rejected (kg)",
                "Marketable (kg)", "Grade");
        // Per crop: harvests, picked, rejected, plants in the harvested batches.
        Map<String, double[]> crops = new LinkedHashMap<>();
        Map<String, java.util.Set<Long>> cropBatches = new java.util.HashMap<>();
        Map<Long, Integer> batchPlants = new java.util.HashMap<>();
        try (Cursor c = db.rawQuery("SELECT h.harvest_day, s.common_name, l.name, h.quantity_kg, h.rejected_kg, h.grade, " +
                "b.id, b.plant_count FROM harvest_records h JOIN planting_batches b ON b.id = h.batch_id " +
                "JOIN vegetable_species s ON s.id = b.species_id JOIN locations l ON l.id = b.location_id " +
                "WHERE h.harvest_day BETWEEN ? AND ?" + envClause(env) + " ORDER BY h.harvest_day, h.id",
                new String[]{String.valueOf(from), String.valueOf(today)})) {
            while (c.moveToNext()) {
                double q = c.getDouble(3), rej = c.getDouble(4);
                String crop = c.getString(1);
                h.row(iso(c.getLong(0)), crop, c.getString(2), round(q, 2), round(rej, 2), round(q - rej, 2), c.getString(5));
                double[] a = crops.get(crop);
                if (a == null) crops.put(crop, a = new double[3]);
                a[0]++;
                a[1] += q;
                a[2] += rej;
                java.util.Set<Long> ids = cropBatches.get(crop);
                if (ids == null) cropBatches.put(crop, ids = new java.util.HashSet<>());
                ids.add(c.getLong(6));
                batchPlants.put(c.getLong(6), c.getInt(7));
            }
        }
        Report.Table byCrop = r.table("By crop", "Crop", "Harvests", "Harvested (kg)", "Post-harvest loss (%)",
                "Marketable (kg)", "Plants", "Marketable per plant (kg)");
        for (Map.Entry<String, double[]> e : crops.entrySet()) {
            double[] a = e.getValue();
            int plants = 0;
            for (long id : cropBatches.get(e.getKey())) plants += batchPlants.get(id);
            double marketable = a[1] - a[2];
            byCrop.row(e.getKey(), (int) a[0], round(a[1], 2), a[1] > 0 ? round(a[2] / a[1] * 100, 1) : null,
                    round(marketable, 2), plants, plants > 0 ? round(marketable / plants, 3) : null);
        }
        byCrop.emptyText = "No harvests in this period.";
        r.tables.add(h);
        h.emptyText = "No harvests in this period.";
    }

    // ------------------------------------------------------------------ economics

    private void economic(Report r, ReportPeriod period) {
        String from = String.valueOf(period.fromDay(today)), to = String.valueOf(today);
        Report.Table sales = new Report.Table("Sales", "Date", "Crop", "Location", "Quantity (kg)", "Price per kg", "Value");
        double revenue = 0, soldKg = 0;
        try (Cursor c = db.rawQuery("SELECT x.sold_day, s.common_name, l.name, x.quantity_kg, x.price_per_kg " +
                "FROM sales x LEFT JOIN planting_batches b ON b.id = x.batch_id " +
                "LEFT JOIN vegetable_species s ON s.id = b.species_id LEFT JOIN locations l ON l.id = b.location_id " +
                "WHERE x.sold_day BETWEEN ? AND ? ORDER BY x.sold_day, x.id", new String[]{from, to})) {
            while (c.moveToNext()) {
                double v = c.getDouble(3) * c.getDouble(4);
                revenue += v;
                soldKg += c.getDouble(3);
                sales.row(iso(c.getLong(0)), c.isNull(1) ? "Not linked to a batch" : c.getString(1), c.getString(2),
                        round(c.getDouble(3), 2), round(c.getDouble(4), 2), round(v, 2));
            }
        }
        sales.emptyText = "No sales in this period.";

        Report.Table exp = new Report.Table("Expenses", "Date", "Category", "Location", "Amount", "Note");
        double[] byCat = new double[ExpenseCategory.values().length];
        double spent = 0;
        try (Cursor c = db.rawQuery("SELECT e.spent_day, e.category, l.name, e.amount, e.note FROM expenses e " +
                "LEFT JOIN locations l ON l.id = e.location_id WHERE e.spent_day BETWEEN ? AND ? ORDER BY e.spent_day, e.id",
                new String[]{from, to})) {
            while (c.moveToNext()) {
                ExpenseCategory cat = ExpenseCategory.fromCode(c.getString(1));
                byCat[cat.ordinal()] += c.getDouble(3);
                spent += c.getDouble(3);
                exp.row(iso(c.getLong(0)), cat.label(), c.isNull(2) ? "Whole farm" : c.getString(2),
                        round(c.getDouble(3), 2), c.getString(4));
            }
        }
        exp.emptyText = "No expenses in this period.";

        Report.Table sum = r.table("Summary", "Item", "Value");
        sum.row("Revenue", round(revenue, 2));
        sum.row("Expenses", round(spent, 2));
        sum.row("Net result", round(revenue - spent, 2));
        sum.row("Margin (%)", revenue > 0 ? round((revenue - spent) / revenue * 100, 1) : null);
        sum.row("Sold (kg)", round(soldKg, 2));
        sum.row("Average price per kg", soldKg > 0 ? round(revenue / soldKg, 2) : null);

        Report.Table cats = r.table("Expenses by category", "Category", "Amount", "Share (%)");
        for (ExpenseCategory c : ExpenseCategory.values()) {
            double v = byCat[c.ordinal()];
            if (v > 0) cats.row(c.label(), round(v, 2), round(v / spent * 100, 1));
        }
        cats.emptyText = "No expenses in this period.";
        r.tables.add(sales);
        r.tables.add(exp);
    }

    // ------------------------------------------------------------------ soil and fertilizer

    private static Object num(Cursor c, int i, int places) {
        return c.isNull(i) ? null : (Object) round(c.getDouble(i), places);
    }

    private void soil(Report r, EnvironmentType env, ReportPeriod period) {
        String from = String.valueOf(period.fromDay(today)), to = String.valueOf(today);

        Report.Table tests = r.table("Soil and medium tests", "Date", "Location", "Medium", "Texture", "pH", "EC (dS/m)",
                "Moisture (%)", "Organic matter (%)", "N (ppm)", "P (ppm)", "K (ppm)", "Drainage", "Notes");
        try (Cursor c = db.rawQuery("SELECT t.test_day, l.name, t.medium, t.texture, t.ph, t.ec_ds_m, t.moisture_pct, " +
                "t.organic_matter_pct, t.n_ppm, t.p_ppm, t.k_ppm, t.drainage, t.notes " +
                "FROM soil_tests t JOIN locations l ON l.id = t.location_id " +
                "WHERE l.deleted_at IS NULL AND t.test_day BETWEEN ? AND ?" + envClause(env) +
                " ORDER BY l.name, t.test_day", new String[]{from, to})) {
            while (c.moveToNext()) {
                com.vgi.domain.models.SoilTexture tex = com.vgi.domain.models.SoilTexture.fromCode(c.getString(3));
                tests.row(iso(c.getLong(0)), c.getString(1),
                        com.vgi.domain.models.GrowingMedium.fromCode(c.getString(2)).label(), tex == null ? null : tex.label(),
                        num(c, 4, 2), num(c, 5, 2), num(c, 6, 1), num(c, 7, 1), num(c, 8, 1), num(c, 9, 1), num(c, 10, 1),
                        com.vgi.domain.models.SoilTest.drainageLabel(c.getString(11)), c.getString(12));
            }
        }
        tests.emptyText = "No soil or medium tests in this period.";

        Report.Table apps = r.table("Fertilizer applied", "Date", "Location", "Crop", "Product", "Grade",
                "Quantity (kg)", "N (g)", "P2O5 (g)", "K2O (g)", "Method");
        // Per location: area, applications, N, P2O5, K2O grams.
        Map<String, double[]> perLocation = new LinkedHashMap<>();
        try (Cursor c = db.rawQuery("SELECT a.applied_day, l.name, s.common_name, f.name, f.n_pct, f.p2o5_pct, f.k2o_pct, " +
                "a.quantity_kg, a.method, l.area_m2 FROM fertilizer_applications a " +
                "JOIN fertilizers f ON f.id = a.fertilizer_id JOIN locations l ON l.id = a.location_id " +
                "LEFT JOIN planting_batches b ON b.id = a.batch_id LEFT JOIN vegetable_species s ON s.id = b.species_id " +
                "WHERE l.deleted_at IS NULL AND a.status = 'APPLIED' AND a.applied_day BETWEEN ? AND ?" + envClause(env) +
                " ORDER BY a.applied_day, a.id", new String[]{from, to})) {
            while (c.moveToNext()) {
                double kg = c.getDouble(7), n = c.getDouble(4), p = c.getDouble(5), k = c.getDouble(6);
                double gn = com.vgi.domain.usecases.FertilizerRules.nutrientGrams(kg, n),
                        gp = com.vgi.domain.usecases.FertilizerRules.nutrientGrams(kg, p),
                        gk = com.vgi.domain.usecases.FertilizerRules.nutrientGrams(kg, k);
                com.vgi.domain.models.FertilizerApplication.Method m =
                        com.vgi.domain.models.FertilizerApplication.Method.fromCode(c.getString(8));
                apps.row(iso(c.getLong(0)), c.getString(1), c.isNull(2) ? "Whole location" : c.getString(2), c.getString(3),
                        grade(n, p, k), round(kg, 2), round(gn, 1), round(gp, 1), round(gk, 1), m == null ? null : m.label());
                double[] a = perLocation.get(c.getString(1));
                if (a == null) perLocation.put(c.getString(1), a = new double[]{c.getDouble(9), 0, 0, 0, 0});
                a[1]++;
                a[2] += gn;
                a[3] += gp;
                a[4] += gk;
            }
        }
        apps.emptyText = "No fertilizer applied in this period.";

        String per = imperial ? "per 100 ft²" : "per m²";
        Report.Table totals = new Report.Table("Nutrients applied by location", "Location", areaHeader(), "Applications",
                "N (g " + per + ")", "P2O5 (g " + per + ")", "K2O (g " + per + ")");
        for (Map.Entry<String, double[]> e : perLocation.entrySet()) {
            double[] a = e.getValue();
            // Grams per m², or per 100 ft² (9.29 m²) in imperial units.
            double unitArea = a[0] <= 0 ? Double.NaN : imperial ? a[0] * Formats.SQFT_PER_M2 / 100 : a[0];
            totals.row(e.getKey(), area(a[0]), (int) a[1],
                    Double.isNaN(unitArea) ? null : (Object) round(a[2] / unitArea, 1),
                    Double.isNaN(unitArea) ? null : (Object) round(a[3] / unitArea, 1),
                    Double.isNaN(unitArea) ? null : (Object) round(a[4] / unitArea, 1));
        }
        totals.emptyText = "No fertilizer applied in this period.";
        r.tables.add(1, totals);

        Report.Table plans = r.table("Planned applications", "Due", "Location", "Crop", "Product", "Quantity (kg)", "Method");
        try (Cursor c = db.rawQuery("SELECT a.applied_day, l.name, s.common_name, f.name, a.quantity_kg, a.method " +
                "FROM fertilizer_applications a JOIN fertilizers f ON f.id = a.fertilizer_id " +
                "JOIN locations l ON l.id = a.location_id LEFT JOIN planting_batches b ON b.id = a.batch_id " +
                "LEFT JOIN vegetable_species s ON s.id = b.species_id " +
                "WHERE l.deleted_at IS NULL AND a.status = 'PLANNED'" + envClause(env) + " ORDER BY a.applied_day, a.id", null)) {
            while (c.moveToNext()) {
                com.vgi.domain.models.FertilizerApplication.Method m =
                        com.vgi.domain.models.FertilizerApplication.Method.fromCode(c.getString(5));
                plans.row(iso(c.getLong(0)) + (c.getLong(0) < today ? " (overdue)" : ""), c.getString(1),
                        c.isNull(2) ? "Whole location" : c.getString(2), c.getString(3), round(c.getDouble(4), 2),
                        m == null ? null : m.label());
            }
        }
        plans.emptyText = "No planned applications.";

        Report.Table stock = r.table("Fertilizer inventory", "Product", "Type", "Grade (N-P2O5-K2O)", "Micronutrients", "Stock (kg)");
        try (Cursor c = db.rawQuery("SELECT name, kind, n_pct, p2o5_pct, k2o_pct, micronutrients, stock_kg FROM fertilizers " +
                "WHERE deleted_at IS NULL ORDER BY name COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                stock.row(c.getString(0), "ORGANIC".equals(c.getString(1)) ? "Organic" : "Mineral",
                        grade(c.getDouble(2), c.getDouble(3), c.getDouble(4)), c.getString(5),
                        c.isNull(6) ? "Not tracked" : (Object) round(c.getDouble(6), 2));
            }
        }
        stock.emptyText = "No fertilizer products in the inventory.";
    }

    private static String grade(double n, double p, double k) {
        com.vgi.domain.models.Fertilizer f = new com.vgi.domain.models.Fertilizer();
        f.nPct = n;
        f.p2o5Pct = p;
        f.k2oPct = k;
        return f.grade();
    }

    // ------------------------------------------------------------------ pests and diseases

    private void pests(Report r, EnvironmentType env, ReportPeriod period) {
        String from = String.valueOf(period.fromDay(today)), to = String.valueOf(today);
        String base = " FROM pest_records p JOIN locations l ON l.id = p.location_id " +
                "LEFT JOIN planting_batches b ON b.id = p.batch_id LEFT JOIN vegetable_species s ON s.id = b.species_id " +
                "WHERE l.deleted_at IS NULL AND p.record_day BETWEEN ? AND ?" + envClause(env);

        Report.Table summary = r.table("Summary by problem", "Problem", "Locations", "Sightings", "Highest severity",
                "Treatments", "Last seen");
        try (Cursor c = db.rawQuery("SELECT p.problem_name, COUNT(DISTINCT p.location_id), " +
                "SUM(p.kind = 'OBSERVATION'), MAX(CASE WHEN p.kind = 'OBSERVATION' AND p.severity > 0 THEN p.severity END), " +
                "SUM(p.kind = 'TREATMENT'), MAX(CASE WHEN p.kind = 'OBSERVATION' THEN p.record_day END)" + base +
                " GROUP BY lower(trim(p.problem_name)) ORDER BY 3 DESC, 1 COLLATE NOCASE", new String[]{from, to})) {
            while (c.moveToNext()) {
                summary.row(c.getString(0), c.getLong(1), c.getLong(2), c.isNull(3) ? null : (Object) c.getLong(3),
                        c.getLong(4), c.isNull(5) ? null : iso(c.getLong(5)));
            }
        }
        summary.emptyText = "No pest or disease records in this period.";

        Report.Table seen = r.table("Scouting records", "Date", "Location", "Crop", "Problem", "Severity",
                "Plants affected (%)", "Count", "Notes");
        try (Cursor c = db.rawQuery("SELECT p.record_day, l.name, s.common_name, p.problem_name, p.severity, " +
                "p.incidence_pct, p.pest_count, p.notes" + base + " AND p.kind = 'OBSERVATION' ORDER BY l.name, p.record_day",
                new String[]{from, to})) {
            while (c.moveToNext()) {
                seen.row(iso(c.getLong(0)), c.getString(1), c.getString(2), c.getString(3),
                        c.getInt(4) > 0 ? (Object) c.getLong(4) : null, num(c, 5, 1), num(c, 6, 1), c.getString(7));
            }
        }
        seen.emptyText = "No scouting records in this period.";

        Report.Table treated = r.table("Treatments", "Date", "Location", "Crop", "Problem", "Method", "What was done", "Notes");
        try (Cursor c = db.rawQuery("SELECT p.record_day, l.name, s.common_name, p.problem_name, p.method, p.treatment, p.notes" +
                base + " AND p.kind = 'TREATMENT' ORDER BY l.name, p.record_day", new String[]{from, to})) {
            while (c.moveToNext()) {
                com.vgi.domain.models.PestRecord.Method m = c.isNull(4) ? null
                        : com.vgi.domain.models.PestRecord.Method.fromCode(c.getString(4));
                treated.row(iso(c.getLong(0)), c.getString(1), c.getString(2), c.getString(3),
                        m == null ? null : m.label(), c.getString(5), c.getString(6));
            }
        }
        treated.emptyText = "No treatments in this period.";

        Report.Table checks = r.table("Symptom checks (whole farm)", "Date", "Crop", "Signs ticked", "Best match", "Match");
        try (Cursor c = db.rawQuery("SELECT diagnosis_day, crop_name, symptoms, top_name, score FROM diagnoses " +
                "WHERE diagnosis_day BETWEEN ? AND ? ORDER BY diagnosis_day, id", new String[]{from, to})) {
            while (c.moveToNext()) {
                boolean match = !c.isNull(3);
                checks.row(iso(c.getLong(0)), c.getString(1), (long) c.getString(2).split(",").length,
                        match ? c.getString(3) : "No match", match ? com.vgi.domain.usecases.SymptomMatcher.confidence(c.getDouble(4)) : null);
            }
        }
        checks.emptyText = "No saved symptom checks in this period.";
    }

    // ------------------------------------------------------------------ irrigation

    private void water(Report r, EnvironmentType env, ReportPeriod period) {
        String from = String.valueOf(period.fromDay(today)), to = String.valueOf(today);
        String base = " FROM irrigation_records w JOIN locations l ON l.id = w.location_id " +
                "WHERE l.deleted_at IS NULL AND w.irrigated_day BETWEEN ? AND ?" + envClause(env);

        Report.Table sum = r.table("Water by location", "Location", areaHeader(), "Waterings", "Applied (L)",
                "At the roots (L)", imperial ? "Applied per ft² (L)" : "Applied per m² (L)", "First", "Last");
        try (Cursor c = db.rawQuery("SELECT l.name, l.area_m2, COUNT(*), SUM(w.litres), " +
                "SUM(w.litres * CASE w.method WHEN 'DRIP' THEN 0.9 WHEN 'SPRINKLER' THEN 0.75 WHEN 'HYDROPONIC' THEN 0.95 ELSE 0.6 END), " +
                "MIN(w.irrigated_day), MAX(w.irrigated_day)" + base + " GROUP BY l.id ORDER BY l.name COLLATE NOCASE",
                new String[]{from, to})) {
            while (c.moveToNext()) {
                double area = c.getDouble(1), applied = c.getDouble(3);
                double perArea = area > 0 ? applied / (imperial ? area * Formats.SQFT_PER_M2 : area) : Double.NaN;
                sum.row(c.getString(0), area(area), c.getLong(2), round(applied, 1), round(c.getDouble(4), 1),
                        Double.isNaN(perArea) ? null : (Object) round(perArea, 2), iso(c.getLong(5)), iso(c.getLong(6)));
            }
        }
        sum.emptyText = "No watering recorded in this period.";

        Report.Table method = r.table("Water by method", "Method", "Waterings", "Applied (L)");
        try (Cursor c = db.rawQuery("SELECT w.method, COUNT(*), SUM(w.litres)" + base + " GROUP BY w.method ORDER BY 3 DESC",
                new String[]{from, to})) {
            while (c.moveToNext()) {
                method.row(com.vgi.domain.models.IrrigationMethod.fromCode(c.getString(0)).label(), c.getLong(1), round(c.getDouble(2), 1));
            }
        }
        method.emptyText = "No watering recorded in this period.";

        Report.Table all = r.table("Watering records", "Date", "Location", "Method", "Litres", "Run time (min)",
                "Moisture before (%)", "Notes");
        try (Cursor c = db.rawQuery("SELECT w.irrigated_day, l.name, w.method, w.litres, w.duration_min, w.moisture_pct, w.notes" +
                base + " ORDER BY l.name, w.irrigated_day, w.id", new String[]{from, to})) {
            while (c.moveToNext()) {
                all.row(iso(c.getLong(0)), c.getString(1), com.vgi.domain.models.IrrigationMethod.fromCode(c.getString(2)).label(),
                        round(c.getDouble(3), 1), num(c, 4, 0), num(c, 5, 0), c.getString(6));
            }
        }
        all.emptyText = "No watering recorded in this period.";

        Report.Table plans = r.table("Active schedules", "Location", "Method", "Every (days)", "Litres each time", "Next due");
        try (Cursor c = db.rawQuery("SELECT l.name, s.method, s.interval_days, s.litres, " +
                "COALESCE(s.last_done_day + s.interval_days, s.start_day) FROM irrigation_schedules s " +
                "JOIN locations l ON l.id = s.location_id WHERE s.active = 1 AND l.deleted_at IS NULL" + envClause(env) +
                " ORDER BY l.name COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                plans.row(c.getString(0), com.vgi.domain.models.IrrigationMethod.fromCode(c.getString(1)).label(), c.getLong(2),
                        round(c.getDouble(3), 1), iso(c.getLong(4)));
            }
        }
        plans.emptyText = "No active schedules.";
    }
    // ------------------------------------------------------------------ environment (FR-024)

    private void environment(Report r, EnvironmentType env, ReportPeriod period) {
        String from = String.valueOf(period.fromDay(today)), to = String.valueOf(today);
        String base = " FROM sensor_readings e JOIN locations l ON l.id = e.location_id " +
                "WHERE l.deleted_at IS NULL AND e.read_day BETWEEN ? AND ?" + envClause(env);
        // Measures in the app's order (air, light, root zone) rather than by code.
        StringBuilder order = new StringBuilder("CASE e.metric");
        for (com.vgi.domain.models.EnvMetric m : com.vgi.domain.models.EnvMetric.values()) {
            order.append(" WHEN '").append(m.name()).append("' THEN ").append(m.ordinal());
        }
        order.append(" ELSE 99 END");

        Report.Table sum = r.table("Summary by location and measure", "Location", "Measure", "Unit", "Readings",
                "Lowest", "Average", "Highest", "First", "Last");
        try (Cursor c = db.rawQuery("SELECT l.name, e.metric, COUNT(*), MIN(e.value), AVG(e.value), MAX(e.value), " +
                "MIN(e.read_day), MAX(e.read_day)" + base + " GROUP BY l.id, e.metric ORDER BY l.name COLLATE NOCASE, " + order,
                new String[]{from, to})) {
            while (c.moveToNext()) {
                com.vgi.domain.models.EnvMetric m = com.vgi.domain.models.EnvMetric.fromCode(c.getString(1));
                if (m == null) continue;
                int places = Math.max(m.decimals, 1);
                sum.row(c.getString(0), m.label(), m.unit(), c.getLong(2), round(c.getDouble(3), m.decimals),
                        round(c.getDouble(4), places), round(c.getDouble(5), m.decimals), iso(c.getLong(6)), iso(c.getLong(7)));
            }
        }
        sum.emptyText = "No readings in this period.";

        Report.Table all = r.table("Readings", "Date", "Time", "Location", "Measure", "Value", "Unit", "Source", "Notes");
        try (Cursor c = db.rawQuery("SELECT e.read_day, e.read_minute, l.name, e.metric, e.value, e.source, e.notes" + base +
                " ORDER BY l.name COLLATE NOCASE, e.read_day, e.read_minute, " + order, new String[]{from, to})) {
            while (c.moveToNext()) {
                com.vgi.domain.models.EnvMetric m = com.vgi.domain.models.EnvMetric.fromCode(c.getString(3));
                if (m == null) continue;
                int minute = c.getInt(1);
                all.row(iso(c.getLong(0)), String.format(Locale.US, "%02d:%02d", minute / 60, minute % 60), c.getString(2),
                        m.label(), round(c.getDouble(4), m.decimals), m.unit(),
                        "MANUAL".equals(c.getString(5)) ? "By hand" : c.getString(5), c.getString(6));
            }
        }
        all.emptyText = "No readings in this period.";
    }

    // ------------------------------------------------------------------ hydroponics

    private void hydro(Report r, EnvironmentType env, ReportPeriod period) {
        String from = String.valueOf(period.fromDay(today)), to = String.valueOf(today);
        Report.Table sys = r.table("Systems", "System", "Type", "Location", "Reservoir L", "Plant sites", "Misting on/off s",
                "Active", "Last full change", "Changes in period", "Top-ups in period", "Litres added in period");
        try (Cursor c = db.rawQuery("SELECT h.name, h.system_type, l.name, h.reservoir_litres, h.sites, h.mist_on_sec, "
                + "h.mist_off_sec, h.active, "
                + "(SELECT MAX(event_day) FROM reservoir_events e WHERE e.system_id = h.id AND e.kind = 'CHANGE'), "
                + "(SELECT COUNT(*) FROM reservoir_events e WHERE e.system_id = h.id AND e.kind = 'CHANGE' AND e.event_day BETWEEN ? AND ?), "
                + "(SELECT COUNT(*) FROM reservoir_events e WHERE e.system_id = h.id AND e.kind = 'TOP_UP' AND e.event_day BETWEEN ? AND ?), "
                + "(SELECT IFNULL(SUM(litres), 0) FROM reservoir_events e WHERE e.system_id = h.id AND e.event_day BETWEEN ? AND ?) "
                + "FROM hydroponic_systems h JOIN locations l ON l.id = h.location_id WHERE l.deleted_at IS NULL" + envClause(env)
                + " ORDER BY l.name COLLATE NOCASE, h.name COLLATE NOCASE", new String[]{from, to, from, to, from, to})) {
            while (c.moveToNext()) {
                com.vgi.domain.models.HydroSystem.Type t = com.vgi.domain.models.HydroSystem.Type.fromCode(c.getString(1));
                sys.row(c.getString(0), t.label(), c.getString(2), round(c.getDouble(3), 1), c.getInt(4) > 0 ? c.getInt(4) : null,
                        t.misting && c.getInt(5) > 0 ? c.getInt(5) + " / " + c.getInt(6) : null, c.getInt(7) == 1 ? "yes" : "paused",
                        c.isNull(8) ? null : iso(c.getLong(8)), c.getLong(9), c.getLong(10), round(c.getDouble(11), 1));
            }
        }
        sys.emptyText = "No hydroponic or aeroponic systems registered" + (env == null ? "." : " for this environment.");

        Report.Table log = r.table("Reservoir log", "Date", "System", "What was done", "Litres", "Nutrient and dose",
                "pH after", "EC after", "Roots", "Notes");
        try (Cursor c = db.rawQuery("SELECT e.event_day, h.name, e.kind, e.litres, e.recipe, e.ph_after, e.ec_after, e.roots, e.notes "
                + "FROM reservoir_events e JOIN hydroponic_systems h ON h.id = e.system_id JOIN locations l ON l.id = h.location_id "
                + "WHERE l.deleted_at IS NULL AND e.event_day BETWEEN ? AND ?" + envClause(env)
                + " ORDER BY e.event_day, e.id", new String[]{from, to})) {
            while (c.moveToNext()) {
                int roots = c.getInt(7);
                log.row(iso(c.getLong(0)), c.getString(1), com.vgi.domain.models.ReservoirEvent.Kind.fromCode(c.getString(2)).label(),
                        c.isNull(3) ? null : round(c.getDouble(3), 1), c.getString(4),
                        c.isNull(5) ? null : round(c.getDouble(5), 1), c.isNull(6) ? null : round(c.getDouble(6), 2),
                        roots > 0 && roots < com.vgi.domain.models.ReservoirEvent.ROOTS.length ? com.vgi.domain.models.ReservoirEvent.ROOTS[roots] : null,
                        c.getString(8));
            }
        }
        log.emptyText = "No reservoir events in this period.";
    }
}
