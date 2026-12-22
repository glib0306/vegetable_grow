package com.vgi.data.repository;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;

import com.vgi.core.database.VgiDatabaseHelper;
import com.vgi.data.dao.BatchDao;
import com.vgi.data.dao.LedgerDao;
import com.vgi.data.dao.ObservationDao;
import com.vgi.data.dao.LocationDao;
import com.vgi.data.dao.SummaryDao;
import com.vgi.data.dao.VegetableDao;
import com.vgi.domain.models.BatchDetail;
import com.vgi.domain.models.DashboardSummary;
import com.vgi.domain.models.GrowthObservation;
import com.vgi.domain.models.ExpenseCategory;
import com.vgi.domain.models.FarmLedger;
import com.vgi.domain.models.LedgerEntry;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.PlantingBatch;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.LedgerRules;
import com.vgi.domain.usecases.ObservationRules;
import com.vgi.core.utilities.Formats;
import com.vgi.core.Session;
import com.vgi.data.dao.UserDao;
import com.vgi.domain.models.AccessOverview;
import com.vgi.domain.models.Role;
import com.vgi.domain.models.UserAccount;
import com.vgi.domain.usecases.AccessRules;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single entry point to local data. All database work runs on one background thread;
 * results are delivered on the main thread.
 */
public class VgiRepository {

    public interface Callback<T> {
        void onResult(T value);
        default void onError(Exception e) { }
    }

    private final Context context;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public VgiRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Fetched on every call because a restore replaces the database file. */
    private SQLiteDatabase db() {
        return VgiDatabaseHelper.getInstance(context).getWritableDatabase();
    }

    public ExecutorService ioExecutor() { return io; }

    public <T> void run(Callable<T> work, Callback<T> cb) {
        io.execute(() -> {
            try {
                T value = work.call();
                main.post(() -> cb.onResult(value));
            } catch (Exception e) {
                main.post(() -> cb.onError(e));
            }
        });
    }

    public void loadDashboard(Callback<DashboardSummary> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            SummaryDao summary = new SummaryDao(db);
            BatchDao batches = new BatchDao(db);
            DashboardSummary s = new DashboardSummary();
            double[] totals = summary.locationTotals();
            s.locationCount = (int) totals[0];
            s.totalAreaM2 = totals[1];
            s.environmentCount = (int) totals[2];
            s.speciesCount = new VegetableDao(db).count();
            s.activeBatchCount = batches.countActive();
            s.totalExpenses = summary.totalExpenses();
            s.totalRevenue = summary.totalRevenue();
            s.upcomingHarvests.addAll(batches.upcomingHarvests(100));
            return s;
        }, cb);
    }

    public void listLocations(Callback<List<Location>> cb) {
        run(() -> new LocationDao(db()).listAll(), cb);
    }

    public void addLocation(Location l, Callback<Long> cb) {
        write(() -> new LocationDao(db()).insert(l), cb);
    }

    public void deleteLocation(long id, Callback<Boolean> cb) {
        write(() -> {
            new LocationDao(db()).softDelete(id);
            return true;
        }, cb);
    }

    public void searchVegetables(String text, Callback<List<VegetableSpecies>> cb) {
        run(() -> new VegetableDao(db()).search(text), cb);
    }

    public void listVegetables(Callback<List<VegetableSpecies>> cb) {
        run(() -> new VegetableDao(db()).listAll(), cb);
    }

    public void addBatch(PlantingBatch b, Callback<Long> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            if (b.unitId != null) {
                boolean ok = false;
                try (android.database.Cursor c = db.rawQuery("SELECT 1 FROM growing_units WHERE id = ? AND location_id = ?",
                        new String[]{String.valueOf(b.unitId), String.valueOf(b.locationId)})) {
                    ok = c.moveToFirst();
                }
                check(ok ? null : "That growing unit is not part of this location.");
            }
            return new BatchDao(db).insert(b);
        }, cb);
    }

    public void getSetting(String key, String fallback, Callback<String> cb) {
        run(() -> new SummaryDao(db()).getSetting(key, fallback), cb);
    }

    public void putSetting(String key, String value, Callback<Boolean> cb) {
        run(() -> {
            new SummaryDao(db()).putSetting(key, value);
            return true;
        }, cb);
    }

    // ---- Harvest, sales and expenses (FR-027 to FR-029) ----
    // Rules are checked again here, on the database thread, against the stored totals,
    // so a stale screen can never save a sale larger than the unsold stock.

    /** Thrown with a message meant for the user. */
    public static class RuleException extends Exception {
        public RuleException(String message) { super(message); }
    }

    private static void check(String error) throws RuleException {
        if (error != null) throw new RuleException(error);
    }

    public void loadLedger(Callback<FarmLedger> cb) {
        run(() -> new LedgerDao(db()).load(60), cb);
    }

    public void recordHarvest(long batchId, long day, double kg, double rejectedKg, String grade,
                              boolean finalHarvest, Callback<Long> cb) {
        write(() -> {
            LedgerDao dao = new LedgerDao(db());
            PlantingBatch b = dao.batch(batchId);
            if (b == null) throw new RuleException("This batch no longer exists.");
            check(LedgerRules.harvest(kg, rejectedKg, day, b.plantingEpochDay, Formats.todayEpochDay()));
            return dao.insertHarvest(batchId, day, kg, rejectedKg, grade, finalHarvest);
        }, cb);
    }

    public void recordSale(Long batchId, long day, double kg, double pricePerKg, Callback<Long> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            LedgerDao dao = new LedgerDao(db);
            db.beginTransaction();
            try {
                double available = Double.NaN;
                if (batchId != null) {
                    PlantingBatch b = dao.batch(batchId);
                    if (b == null) throw new RuleException("This batch no longer exists.");
                    available = b.availableKg();
                }
                check(LedgerRules.sale(kg, pricePerKg, day, Formats.todayEpochDay(), available));
                long id = dao.insertSale(batchId, day, kg, pricePerKg);
                db.setTransactionSuccessful();
                return id;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }

    public void addExpense(Long locationId, ExpenseCategory category, long day, double amount, String note,
                           Callback<Long> cb) {
        write(() -> {
            check(LedgerRules.expense(amount, day, Formats.todayEpochDay()));
            return new LedgerDao(db()).insertExpense(locationId, category, day, amount, note);
        }, cb);
    }

    public void deleteLedgerEntry(LedgerEntry.Kind kind, long id, Callback<Boolean> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            LedgerDao dao = new LedgerDao(db);
            db.beginTransaction();
            try {
                long batchId = -1;
                if (kind == LedgerEntry.Kind.HARVEST) {
                    double[] info = dao.harvestInfo(id);
                    if (info != null) {
                        batchId = (long) info[0];
                        PlantingBatch b = dao.batch(batchId);
                        if (b != null) check(LedgerRules.deleteHarvest(b.harvestedKg, info[1], b.soldKg));
                    }
                }
                dao.delete(kind, id);
                if (batchId >= 0) dao.reopenIfNoHarvests(batchId);
                db.setTransactionSuccessful();
                return true;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }

    // ---- Batch detail and growth observations (FR-017) ----

    public void loadBatch(long batchId, Callback<BatchDetail> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            BatchDetail d = new BatchDetail();
            d.batch = new LedgerDao(db).batch(batchId);
            if (d.batch == null) throw new RuleException("This batch no longer exists.");
            d.species = new VegetableDao(db).findById(d.batch.speciesId);
            new ObservationDao(db).list(batchId, d.observations);
            String[] loc = {String.valueOf(d.batch.locationId)};
            try (android.database.Cursor c = db.rawQuery("SELECT area_m2 FROM locations WHERE id = ?", loc)) {
                if (c.moveToFirst()) d.locationAreaM2 = c.getDouble(0);
            }
            try (android.database.Cursor c = db.rawQuery("SELECT value FROM sensor_readings WHERE location_id = ? "
                    + "AND metric = 'AIR_TEMP' AND read_day >= ?", new String[]{loc[0], String.valueOf(d.batch.plantingEpochDay)})) {
                while (c.moveToNext()) d.airTemps.add(c.getDouble(0));
            }
            try (android.database.Cursor c = db.rawQuery("SELECT b.plant_count, SUM(h.quantity_kg - h.rejected_kg) "
                    + "FROM planting_batches b JOIN harvest_records h ON h.batch_id = b.id WHERE b.species_id = ? "
                    + "AND b.id <> ? AND b.status <> 'ACTIVE' AND b.deleted_at IS NULL AND b.plant_count > 0 GROUP BY b.id",
                    new String[]{String.valueOf(d.batch.speciesId), String.valueOf(batchId)})) {
                while (c.moveToNext()) if (c.getDouble(1) > 0) d.pastKgPerPlant.add(c.getDouble(1) / c.getInt(0));
            }
            return d;
        }, cb);
    }

    public void addObservation(GrowthObservation o, Callback<Long> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            PlantingBatch b = new LedgerDao(db).batch(o.batchId);
            if (b == null) throw new RuleException("This batch no longer exists.");
            check(ObservationRules.check(o, b.plantingEpochDay, Formats.todayEpochDay()));
            return new ObservationDao(db).insert(o);
        }, cb);
    }

    public void deleteObservation(long id, Callback<Boolean> cb) {
        write(() -> {
            new ObservationDao(db()).delete(id);
            return true;
        }, cb);
    }

    /** Closes a batch without a harvest record (crop failed or was removed), or reopens it. */
    public void setBatchActive(long batchId, boolean active, Callback<Boolean> cb) {
        write(() -> {
            android.content.ContentValues v = new android.content.ContentValues();
            v.put("status", active ? "ACTIVE" : "CLOSED");
            v.put("updated_at", System.currentTimeMillis());
            db().update("planting_batches", v, "id = ?", new String[]{String.valueOf(batchId)});
            return true;
        }, cb);
    }

    // ---- Reports (FR-032) ----

    public void generateReport(com.vgi.data.dao.ReportDao.Type type, com.vgi.domain.models.EnvironmentType env,
                               com.vgi.domain.report.ReportPeriod period, com.vgi.core.export.ReportFiles.Format format,
                               Callback<java.io.File> cb) {
        run(() -> {
            com.vgi.domain.report.Report r = new com.vgi.data.dao.ReportDao(db(), Formats.imperial(context),
                    Formats.todayEpochDay()).build(type, env, period);
            String currency = Formats.currency(context);
            if (!currency.isEmpty()) {
                for (int i = 0; i < r.meta.size(); i++) {
                    r.meta.set(i, r.meta.get(i).replace("money in your own currency", "money in " + currency));
                }
            }
            String slug = type.name().toLowerCase(java.util.Locale.ROOT)
                    + (env != null && type != com.vgi.data.dao.ReportDao.Type.ECONOMIC
                    ? "_" + env.name().toLowerCase(java.util.Locale.ROOT) : "");
            return com.vgi.core.export.ReportFiles.write(context, r, slug, format);
        }, cb);
    }

    public void listReports(Callback<List<java.io.File>> cb) {
        run(() -> com.vgi.core.export.ReportFiles.list(context), cb);
    }

    // ---- Soil and growing media (FR-019), fertilizer (FR-020) ----

    /** @param locationId the location to show, or null for the first one. */
    public void loadSoil(Long locationId, Callback<com.vgi.domain.models.SoilOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.SoilDao dao = new com.vgi.data.dao.SoilDao(db);
            com.vgi.domain.models.SoilOverview o = new com.vgi.domain.models.SoilOverview();
            o.locations = new LocationDao(db).listAll();
            for (Location l : o.locations) if (locationId != null && l.id == locationId) o.location = l;
            if (o.location == null && !o.locations.isEmpty()) o.location = o.locations.get(0);
            o.products = dao.products();
            if (o.location != null) {
                o.tests = dao.tests(o.location.id);
                o.applications = dao.applications(o.location.id);
                o.crops = dao.crops(o.location.id);
            }
            return o;
        }, cb);
    }

    public void addSoilTest(com.vgi.domain.models.SoilTest t, Callback<Long> cb) {
        write(() -> {
            t.texture = com.vgi.domain.usecases.SoilRules.effectiveTexture(t);
            check(com.vgi.domain.usecases.SoilRules.validate(t, Formats.todayEpochDay()));
            return new com.vgi.data.dao.SoilDao(db()).insertTest(t);
        }, cb);
    }

    public void deleteSoilTest(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.SoilDao(db()).deleteTest(id);
            return true;
        }, cb);
    }

    public void addFertilizer(com.vgi.domain.models.Fertilizer f, Callback<Long> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.FertilizerRules.product(f.name, f.nPct, f.p2o5Pct, f.k2oPct, f.stockKg));
            return new com.vgi.data.dao.SoilDao(db()).insertProduct(f);
        }, cb);
    }

    /**
     * Adds stock to a product (and starts tracking stock if it did not). A cost, when given, is
     * also saved as a "Nutrients & fertilizer" expense so it appears in the farm's economics.
     */
    public void addFertilizerStock(long productId, double kg, double cost, Callback<Boolean> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.FertilizerRules.addStock(kg, cost));
            SQLiteDatabase db = db();
            com.vgi.data.dao.SoilDao dao = new com.vgi.data.dao.SoilDao(db);
            db.beginTransaction();
            try {
                com.vgi.domain.models.Fertilizer f = dao.product(productId);
                if (f == null) throw new RuleException("This product no longer exists.");
                if (f.tracksStock()) dao.adjustStock(productId, kg);
                else dao.setStock(productId, kg);
                if (!Double.isNaN(cost) && cost > 0) {
                    new LedgerDao(db).insertExpense(null, ExpenseCategory.NUTRIENTS, Formats.todayEpochDay(), cost,
                            "Fertilizer stock: " + f.name + ", " + Formats.number(kg, kg == Math.rint(kg) ? 0 : 2) + " kg");
                }
                db.setTransactionSuccessful();
                return true;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }

    public void deleteFertilizer(long productId, Callback<Boolean> cb) {
        write(() -> {
            com.vgi.data.dao.SoilDao dao = new com.vgi.data.dao.SoilDao(db());
            int planned = dao.plannedCount(productId);
            if (planned > 0) {
                throw new RuleException("This product has " + planned + " planned application" + (planned == 1 ? "" : "s")
                        + ". Delete or complete " + (planned == 1 ? "it" : "them") + " first.");
            }
            dao.deleteProduct(productId);
            return true;
        }, cb);
    }

    public void recordFertilizer(long productId, long locationId, Long batchId, boolean planned, long day, double kg,
                                 com.vgi.domain.models.FertilizerApplication.Method method, String notes, Callback<Long> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.SoilDao dao = new com.vgi.data.dao.SoilDao(db);
            db.beginTransaction();
            try {
                com.vgi.domain.models.Fertilizer f = dao.product(productId);
                if (f == null) throw new RuleException("This product no longer exists.");
                check(com.vgi.domain.usecases.FertilizerRules.application(kg, day, Formats.todayEpochDay(), planned, f.stockKg));
                long id = dao.insertApplication(productId, locationId, batchId, planned, day, kg, method, notes);
                if (!planned) dao.adjustStock(productId, -kg);
                db.setTransactionSuccessful();
                return id;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }

    /** Marks a planned application as done today and takes it from stock. */
    public void completeFertilizer(long applicationId, Callback<Boolean> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.SoilDao dao = new com.vgi.data.dao.SoilDao(db);
            db.beginTransaction();
            try {
                com.vgi.domain.models.FertilizerApplication a = dao.application(applicationId);
                if (a == null || !a.planned) throw new RuleException("This plan no longer exists.");
                com.vgi.domain.models.Fertilizer f = dao.product(a.fertilizerId);
                if (f == null) throw new RuleException("The product of this plan was deleted.");
                long today = Formats.todayEpochDay();
                check(com.vgi.domain.usecases.FertilizerRules.application(a.quantityKg, today, today, false, f.stockKg));
                dao.markApplied(applicationId, today);
                dao.adjustStock(a.fertilizerId, -a.quantityKg);
                db.setTransactionSuccessful();
                return true;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }

    /** Deletes an application; a done one gives its quantity back to stock (it was entered by mistake). */
    public void deleteFertilizerApplication(long applicationId, Callback<Boolean> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.SoilDao dao = new com.vgi.data.dao.SoilDao(db);
            db.beginTransaction();
            try {
                com.vgi.domain.models.FertilizerApplication a = dao.application(applicationId);
                if (a != null) {
                    dao.deleteApplication(applicationId);
                    if (!a.planned) dao.adjustStock(a.fertilizerId, a.quantityKg);
                }
                db.setTransactionSuccessful();
                return true;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }

    // ---- Pests and diseases (FR-022, FR-023) ----

    private static volatile com.vgi.domain.usecases.ProblemLibrary library;

    /** The offline pest and disease library, read from assets once. */
    public void loadLibrary(Callback<com.vgi.domain.usecases.ProblemLibrary> cb) {
        run(this::library, cb);
    }

    private com.vgi.domain.usecases.ProblemLibrary library() throws java.io.IOException {
        if (library == null) {
            try (java.io.Reader sy = new java.io.InputStreamReader(context.getAssets().open("plant_health/symptoms.tsv"),
                    java.nio.charset.StandardCharsets.UTF_8);
                 java.io.Reader pr = new java.io.InputStreamReader(context.getAssets().open("plant_health/problems.tsv"),
                         java.nio.charset.StandardCharsets.UTF_8)) {
                library = com.vgi.domain.usecases.ProblemLibrary.parse(sy, pr);
            }
        }
        return library;
    }

    /** @param locationId the location to show, or null for the first one. */
    public void loadPests(Long locationId, Callback<com.vgi.domain.models.PestOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.PestDao dao = new com.vgi.data.dao.PestDao(db);
            com.vgi.domain.models.PestOverview o = new com.vgi.domain.models.PestOverview();
            o.locations = new LocationDao(db).listAll();
            for (Location l : o.locations) if (locationId != null && l.id == locationId) o.location = l;
            if (o.location == null && !o.locations.isEmpty()) o.location = o.locations.get(0);
            if (o.location != null) {
                o.records = dao.records(o.location.id);
                o.crops = dao.crops(o.location.id);
            }
            o.diagnoses = dao.diagnoses(20);
            return o;
        }, cb);
    }

    /** Crops for the symptom checker: active plantings first (all locations), then every species. */
    public void listCheckerCrops(Callback<List<com.vgi.domain.models.PestOverview.Crop>> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.PestDao dao = new com.vgi.data.dao.PestDao(db);
            List<com.vgi.domain.models.PestOverview.Crop> out = new java.util.ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (Location l : new LocationDao(db).listAll()) {
                for (com.vgi.domain.models.PestOverview.Crop c : dao.crops(l.id)) {
                    if (seen.add(c.name)) out.add(c);
                }
            }
            for (com.vgi.domain.models.PestOverview.Crop c : dao.species()) if (seen.add(c.name)) out.add(c);
            return out;
        }, cb);
    }

    public void addPestRecord(com.vgi.domain.models.PestRecord r, Callback<Long> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.PestRules.validate(r, Formats.todayEpochDay()));
            return new com.vgi.data.dao.PestDao(db()).insert(r);
        }, cb);
    }

    public void deletePestRecord(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.PestDao(db()).delete(id);
            return true;
        }, cb);
    }

    public void saveDiagnosis(com.vgi.domain.models.Diagnosis d, Callback<Long> cb) {
        write(() -> {
            if (d.symptoms == null || d.symptoms.isEmpty()) throw new RuleException("Tick at least one symptom.");
            return new com.vgi.data.dao.PestDao(db()).insertDiagnosis(d);
        }, cb);
    }

    public void deleteDiagnosis(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.PestDao(db()).deleteDiagnosis(id);
            return true;
        }, cb);
    }

    // ---- Water and irrigation (FR-021) ----

    public static final String SETTING_ET0 = "et0_mm_day";

    /** @param locationId the location to show, or null for the first one. */
    public void loadWater(Long locationId, Callback<com.vgi.domain.models.WaterOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.WaterDao dao = new com.vgi.data.dao.WaterDao(db);
            com.vgi.domain.models.WaterOverview o = new com.vgi.domain.models.WaterOverview();
            o.locations = new LocationDao(db).listAll();
            for (Location l : o.locations) if (locationId != null && l.id == locationId) o.location = l;
            if (o.location == null && !o.locations.isEmpty()) o.location = o.locations.get(0);
            if (o.location != null) {
                o.records = dao.records(o.location.id);
                o.schedules = dao.schedules(o.location.id);
                o.crops = dao.crops(o.location.id);
            }
            String et0 = new SummaryDao(db).getSetting(SETTING_ET0, null);
            o.et0 = et0 == null ? Double.NaN : Double.parseDouble(et0);
            return o;
        }, cb);
    }

    public void setEt0(double et0, Callback<Boolean> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.IrrigationRules.validateEt0(et0));
            new SummaryDao(db()).putSetting(SETTING_ET0, String.valueOf(et0));
            return true;
        }, cb);
    }

    public void addIrrigation(com.vgi.domain.models.IrrigationRecord r, Callback<Long> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.IrrigationRules.validate(r, Formats.todayEpochDay()));
            checkUnit(db(), r.locationId, r.unitId);
            return new com.vgi.data.dao.WaterDao(db()).insert(r);
        }, cb);
    }

    /** A record may name a growing unit only of its own location. */
    private void checkUnit(SQLiteDatabase db, long locationId, long unitId) throws RuleException {
        if (unitId <= 0) return;
        for (com.vgi.domain.models.GrowingUnit u : new com.vgi.data.dao.SiteDao(db).units(locationId)) if (u.id == unitId) return;
        throw new RuleException("This unit is not in the chosen location any more. Choose another unit.");
    }

    /** The growing units of a location, for "which bed or rack?" choices. */
    public void loadUnits(long locationId, Callback<List<com.vgi.domain.models.GrowingUnit>> cb) {
        run(() -> new com.vgi.data.dao.SiteDao(db()).units(locationId), cb);
    }

    public void deleteIrrigation(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.WaterDao(db()).delete(id);
            return true;
        }, cb);
    }

    public void addSchedule(com.vgi.domain.models.IrrigationSchedule s, Callback<Long> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.IrrigationRules.validate(s));
            return new com.vgi.data.dao.WaterDao(db()).insert(s);
        }, cb);
    }

    /** Records the scheduled watering as done today and moves the schedule on. */
    public void completeSchedule(long scheduleId, Callback<Boolean> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.WaterDao dao = new com.vgi.data.dao.WaterDao(db);
            db.beginTransaction();
            try {
                com.vgi.domain.models.IrrigationSchedule s = dao.schedule(scheduleId);
                if (s == null) throw new RuleException("This schedule no longer exists.");
                long today = Formats.todayEpochDay();
                com.vgi.domain.models.IrrigationRecord r = new com.vgi.domain.models.IrrigationRecord();
                r.locationId = s.locationId;
                r.day = today;
                r.method = s.method;
                r.litres = s.litres;
                r.notes = "From schedule: " + s.intervalLabel().toLowerCase(java.util.Locale.ROOT);
                check(com.vgi.domain.usecases.IrrigationRules.validate(r, today));
                dao.insert(r);
                dao.markDone(scheduleId, today);
                db.setTransactionSuccessful();
                return true;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }

    public void setScheduleActive(long id, boolean active, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.WaterDao(db()).setActive(id, active);
            return true;
        }, cb);
    }

    public void deleteSchedule(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.WaterDao(db()).deleteSchedule(id);
            return true;
        }, cb);
    }
    // ------------------------------------------------------------------ environment (FR-024)

    public void loadEnvironment(Long locationId, Callback<com.vgi.domain.models.EnvOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.EnvDao dao = new com.vgi.data.dao.EnvDao(db);
            com.vgi.domain.models.EnvOverview o = new com.vgi.domain.models.EnvOverview();
            o.locations = new LocationDao(db).listAll();
            for (Location l : o.locations) if (locationId != null && l.id == locationId) o.location = l;
            if (o.location == null && !o.locations.isEmpty()) o.location = o.locations.get(0);
            if (o.location != null) {
                o.readings = dao.readings(o.location.id);
                o.crops = dao.crops(o.location.id);
            }
            return o;
        }, cb);
    }

    /** Saves readings taken together as one log entry, all or none. */
    public void addReadings(List<com.vgi.domain.models.EnvReading> log, Callback<Integer> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.EnvRules.validate(log, Formats.todayEpochDay()));
            SQLiteDatabase db = db();
            for (com.vgi.domain.models.EnvReading r : log) checkUnit(db, r.locationId, r.unitId);
            com.vgi.data.dao.EnvDao dao = new com.vgi.data.dao.EnvDao(db);
            long now = System.currentTimeMillis();
            db.beginTransaction();
            try {
                for (com.vgi.domain.models.EnvReading r : log) {
                    r.createdAt = now;
                    dao.insert(r);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            return log.size();
        }, cb);
    }

    public void deleteReadings(List<com.vgi.domain.models.EnvReading> entry, Callback<Boolean> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.EnvDao dao = new com.vgi.data.dao.EnvDao(db);
            db.beginTransaction();
            try {
                for (com.vgi.domain.models.EnvReading r : entry) dao.delete(r.id);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            return true;
        }, cb);
    }
    // ------------------------------------------------------------------ nursery (FR-016)

    public void loadNursery(Callback<com.vgi.domain.models.NurseryOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.NurseryDao dao = new com.vgi.data.dao.NurseryDao(db);
            com.vgi.domain.models.NurseryOverview o = new com.vgi.domain.models.NurseryOverview();
            o.lots = dao.lots();
            o.sowings = dao.sowings();
            o.locations = new LocationDao(db).listAll();
            o.species = new VegetableDao(db).listAll();
            com.vgi.data.dao.EnvDao env = new com.vgi.data.dao.EnvDao(db);
            for (com.vgi.domain.models.Sowing w : o.sowings) {
                if (w.locationId == null || w.status != com.vgi.domain.models.Sowing.Status.GROWING
                        || o.conditions.containsKey(w.locationId)) continue;
                o.conditions.put(w.locationId, com.vgi.domain.usecases.EnvRules.latest(env.readings(w.locationId)));
            }
            return o;
        }, cb);
    }

    public void addSeedLot(com.vgi.domain.models.SeedLot lot, Callback<Long> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.NurseryRules.validate(lot, Formats.todayEpochDay()));
            return new com.vgi.data.dao.NurseryDao(db()).insert(lot);
        }, cb);
    }

    public void deleteSeedLot(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.NurseryDao(db()).deleteLot(id);
            return true;
        }, cb);
    }

    /** Saves a sowing; the seed lot's stock is read again inside the transaction. */
    public void addSowing(com.vgi.domain.models.Sowing w, Callback<Long> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.NurseryDao dao = new com.vgi.data.dao.NurseryDao(db);
            db.beginTransaction();
            try {
                com.vgi.domain.models.SeedLot lot = w.seedLotId == null ? null : dao.lot(w.seedLotId);
                if (w.seedLotId != null && lot == null) throw new RuleException("That seed lot no longer exists.");
                check(com.vgi.domain.usecases.NurseryRules.validate(w, lot, Formats.todayEpochDay()));
                long id = dao.insert(w);
                db.setTransactionSuccessful();
                return id;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }

    public void deleteSowing(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.NurseryDao(db()).deleteSowing(id);
            return true;
        }, cb);
    }

    public void endSowing(long id, Callback<Boolean> cb) {
        write(() -> {
            com.vgi.data.dao.NurseryDao dao = new com.vgi.data.dao.NurseryDao(db());
            com.vgi.domain.models.Sowing w = dao.sowing(id);
            if (w == null) throw new RuleException("This sowing no longer exists.");
            if (w.status != com.vgi.domain.models.Sowing.Status.GROWING) throw new RuleException("This sowing has already left the nursery.");
            dao.setStatus(id, com.vgi.domain.models.Sowing.Status.FAILED);
            return true;
        }, cb);
    }

    public void loadChecks(long sowingId, Callback<List<com.vgi.domain.models.SeedlingCheck>> cb) {
        run(() -> new com.vgi.data.dao.NurseryDao(db()).checks(sowingId), cb);
    }

    public void addCheck(com.vgi.domain.models.SeedlingCheck k, Callback<Long> cb) {
        write(() -> {
            com.vgi.data.dao.NurseryDao dao = new com.vgi.data.dao.NurseryDao(db());
            com.vgi.domain.models.Sowing w = dao.sowing(k.sowingId);
            if (w == null) throw new RuleException("This sowing no longer exists.");
            check(com.vgi.domain.usecases.NurseryRules.validate(k, w, Formats.todayEpochDay()));
            return dao.insert(k);
        }, cb);
    }

    public void deleteCheck(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.NurseryDao(db()).deleteCheck(id);
            return true;
        }, cb);
    }

    /**
     * Moves seedlings out of the nursery: creates a planting batch at the location, dated from sowing so
     * that its stage and expected harvest count the time spent in the nursery, and closes the sowing.
     */
    public void transplant(long sowingId, long locationId, int count, long day, Callback<Long> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.NurseryDao dao = new com.vgi.data.dao.NurseryDao(db);
            db.beginTransaction();
            try {
                com.vgi.domain.models.Sowing w = dao.sowing(sowingId);
                if (w == null) throw new RuleException("This sowing no longer exists.");
                check(com.vgi.domain.usecases.NurseryRules.validateTransplant(w, count, day, Formats.todayEpochDay()));
                Location target = null;
                for (Location l : new LocationDao(db).listAll()) if (l.id == locationId) target = l;
                if (target == null) throw new RuleException("Choose where the seedlings go.");
                com.vgi.domain.models.VegetableSpecies sp = new VegetableDao(db).findById(w.speciesId);
                PlantingBatch b = new PlantingBatch();
                b.locationId = locationId;
                b.speciesId = w.speciesId;
                b.plantCount = count;
                b.plantingEpochDay = w.sownDay;
                b.expectedHarvestEpochDay = w.sownDay + (sp == null ? 90 : sp.averageDaysToMaturity());
                b.stage = com.vgi.domain.usecases.CropProgress.stage(com.vgi.domain.usecases.CropProgress.fraction(
                        b.plantingEpochDay, b.expectedHarvestEpochDay, Formats.todayEpochDay())).name();
                long batchId = new BatchDao(db).insert(b);
                android.content.ContentValues v = new android.content.ContentValues();
                v.put("notes", "From the nursery: sown " + Formats.date(w.sownDay) + ", transplanted " + Formats.date(day));
                db.update("planting_batches", v, "id = ?", new String[]{String.valueOf(batchId)});
                dao.markTransplanted(sowingId, day, count, batchId);
                db.setTransactionSuccessful();
                return batchId;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }
    // ------------------------------------------------------------------ hydroponics (FR-012, FR-013)

    public void loadHydro(Callback<com.vgi.domain.models.HydroOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.HydroDao dao = new com.vgi.data.dao.HydroDao(db);
            com.vgi.data.dao.EnvDao env = new com.vgi.data.dao.EnvDao(db);
            com.vgi.domain.models.HydroOverview o = new com.vgi.domain.models.HydroOverview();
            o.systems = dao.systems();
            o.locations = new LocationDao(db).listAll();
            for (com.vgi.domain.models.HydroSystem s : o.systems) {
                o.events.put(s.id, dao.events(s.id));
                if (!o.readings.containsKey(s.locationId)) {
                    o.readings.put(s.locationId, com.vgi.domain.usecases.EnvRules.latest(env.readings(s.locationId)));
                }
            }
            return o;
        }, cb);
    }

    public void addHydroSystem(com.vgi.domain.models.HydroSystem s, Callback<Long> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.HydroRules.validate(s));
            return new com.vgi.data.dao.HydroDao(db()).insert(s);
        }, cb);
    }

    public void setHydroActive(long id, boolean active, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.HydroDao(db()).setActive(id, active);
            return true;
        }, cb);
    }

    public void deleteHydroSystem(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.HydroDao(db()).deleteSystem(id);
            return true;
        }, cb);
    }

    public void addReservoirEvent(com.vgi.domain.models.ReservoirEvent e, Callback<Long> cb) {
        write(() -> {
            com.vgi.data.dao.HydroDao dao = new com.vgi.data.dao.HydroDao(db());
            com.vgi.domain.models.HydroSystem s = dao.system(e.systemId);
            if (s == null) throw new RuleException("This system no longer exists.");
            check(com.vgi.domain.usecases.HydroRules.validate(e, s, Formats.todayEpochDay()));
            return dao.insert(e);
        }, cb);
    }

    public void deleteReservoirEvent(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.HydroDao(db()).deleteEvent(id);
            return true;
        }, cb);
    }

    // ---- Users, roles and the app lock (FR-035) ----

    /** Like run(), for work that changes farm records: refused for a read-only user. */
    private <T> void write(Callable<T> work, Callback<T> cb) {
        // The public method that called write() names the change in the activity log (FR-035).
        String action = com.vgi.domain.usecases.ActivityLabels.label(new Throwable().getStackTrace()[1].getMethodName());
        run(() -> {
            UserAccount u = currentUser(db());
            if (!u.role.canEdit()) throw new RuleException(AccessRules.READ_ONLY_MESSAGE);
            T result = work.call();
            logActivity(u, action);
            return result;
        }, cb);
    }

    /** Records a saved change. A failure here never undoes the change itself. */
    private void logActivity(UserAccount u, String action) {
        try {
            android.content.ContentValues v = new android.content.ContentValues();
            if (u.id > 0) v.put("user_id", u.id);
            v.put("user_name", u.name);
            v.put("role_code", u.role.name());
            v.put("action", action);
            v.put("created_at", System.currentTimeMillis());
            db().insert("activity_log", null, v);
        } catch (RuntimeException ignored) {
            // The log is a convenience; the record was already saved.
        }
    }

    public static final class Activity {
        public String user, role, action;
        public long at;
    }

    /** The newest {@code limit} entries of the activity log. */
    public void loadActivity(int limit, Callback<List<Activity>> cb) {
        run(() -> {
            List<Activity> out = new java.util.ArrayList<>();
            try (android.database.Cursor c = db().rawQuery("SELECT user_name, role_code, action, created_at FROM activity_log "
                    + "ORDER BY created_at DESC, id DESC LIMIT " + Math.max(1, limit), null)) {
                while (c.moveToNext()) {
                    Activity a = new Activity();
                    a.user = c.getString(0);
                    a.role = c.isNull(1) ? null : Role.fromCode(c.getString(1)).label;
                    a.action = c.getString(2);
                    a.at = c.getLong(3);
                    out.add(a);
                }
            }
            return out;
        }, cb);
    }

    /**
     * The user the app is being used as. Read again every time, because a restore can replace the
     * users table; falls back to the first administrator when the saved user no longer exists.
     */
    private UserAccount currentUser(SQLiteDatabase db) {
        List<UserAccount> all = new UserDao(db).list();
        UserAccount u = AccessRules.find(all, Session.currentId(context));
        if (u == null) {
            for (UserAccount a : all) if (a.role == Role.ADMINISTRATOR) { u = a; break; }
            if (u == null && !all.isEmpty()) u = all.get(0);
            if (u == null) u = new UserAccount(0, "Local owner", Role.ADMINISTRATOR, false);
            else Session.setCurrent(context, u.id);
        }
        Session.setCanEdit(u.role.canEdit());
        return u;
    }

    private void requireAdmin(SQLiteDatabase db) throws RuleException {
        if (!currentUser(db).role.canManageUsers()) throw new RuleException(AccessRules.NOT_ADMIN_MESSAGE);
    }

    public void loadAccess(Callback<AccessOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            AccessOverview a = new AccessOverview();
            a.current = currentUser(db);
            a.users = new UserDao(db).list();
            a.lockOn = Session.lockOn(context);
            return a;
        }, cb);
    }

    public void currentUser(Callback<UserAccount> cb) {
        run(() -> currentUser(db()), cb);
    }

    /** {@code pin} may be null for a user without a PIN. */
    public void addUser(String name, Role role, String pin, Callback<Long> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            requireAdmin(db);
            UserDao dao = new UserDao(db);
            check(AccessRules.validateUser(name, role, 0, dao.list()));
            if (pin != null) check(AccessRules.validatePin(pin, null));
            long id = dao.insert(name, role, pin == null ? null : AccessRules.hashPin(pin));
            logActivity(currentUser(db()), "Added the user " + name.trim() + " (" + role.label + ")");
            return id;
        }, cb);
    }

    public void updateUser(long id, String name, Role role, Callback<Boolean> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            requireAdmin(db);
            UserDao dao = new UserDao(db);
            List<UserAccount> all = dao.list();
            check(AccessRules.find(all, id) == null ? "This user no longer exists." : null);
            check(AccessRules.validateUser(name, role, id, all));
            dao.update(id, name, role);
            logActivity(currentUser(db()), "Changed a user");
            return true;
        }, cb);
    }

    /** An administrator may set anyone's PIN; everyone else only their own. */
    public void setPin(long id, String pin, Callback<Boolean> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            if (currentUser(db).id != id) requireAdmin(db);
            check(AccessRules.validatePin(pin, null));
            new UserDao(db).setPinHash(id, AccessRules.hashPin(pin));
            return true;
        }, cb);
    }

    public void removePin(long id, Callback<Boolean> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            if (currentUser(db).id != id) requireAdmin(db);
            UserDao dao = new UserDao(db);
            List<UserAccount> all = dao.list();
            UserAccount u = AccessRules.find(all, id);
            check(u == null ? "This user no longer exists." : null);
            check(AccessRules.validateRemovePin(u, Session.lockOn(context), all));
            dao.setPinHash(id, null);
            return true;
        }, cb);
    }

    public void deleteUser(long id, Callback<Boolean> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            requireAdmin(db);
            UserDao dao = new UserDao(db);
            List<UserAccount> all = dao.list();
            UserAccount u = AccessRules.find(all, id);
            check(u == null ? "This user no longer exists." : null);
            check(AccessRules.validateDelete(u, currentUser(db).id, Session.lockOn(context), all));
            dao.delete(id);
            logActivity(currentUser(db()), "Removed the user " + u.name);
            return true;
        }, cb);
    }

    /**
     * Starts using the app as another user, or opens the lock. A user with a PIN must give it;
     * a user without one cannot sign in while the lock is on.
     */
    public void signIn(long id, String pin, Callback<UserAccount> cb) {
        run(() -> {
            UserDao dao = new UserDao(db());
            UserAccount u = AccessRules.find(dao.list(), id);
            check(u == null ? "This user no longer exists." : null);
            if (u.hasPin) {
                long wait = Session.waitRemaining(context);
                if (wait > 0) throw new RuleException("Too many wrong PINs. Try again in "
                        + Formats.duration(wait) + ".");
                if (!AccessRules.verifyPin(pin, dao.pinHash(id))) {
                    Session.recordFailure(context);
                    long next = Session.waitRemaining(context);
                    throw new RuleException(next > 0 ? "Wrong PIN. Too many tries; wait "
                            + Formats.duration(next) + "." : "Wrong PIN.");
                }
                Session.clearFailures(context);
            } else if (Session.lockOn(context)) {
                throw new RuleException("This user has no PIN, so they cannot open the app while the lock is on.");
            }
            Session.setCurrent(context, id);
            Session.setCanEdit(u.role.canEdit());
            Session.unlock();
            return u;
        }, cb);
    }

    public void setLock(boolean on, Callback<Boolean> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            requireAdmin(db);
            if (on) {
                List<UserAccount> all = new UserDao(db).list();
                check(AccessRules.validateLockOn(all));
                check(currentUser(db).hasPin ? null : "Set your own PIN first, so you can open the app again.");
                Session.unlock();
            }
            Session.setLockOn(context, on);
            logActivity(currentUser(db()), "Changed the app lock");
            return true;
        }, cb);
    }

    // ---- QR labels (FR-033) ----

    public void loadQrTargets(Callback<List<com.vgi.domain.models.QrTarget>> cb) {
        run(() -> new com.vgi.data.dao.QrDao(db()).list(null, 0), cb);
    }

    /** The record a scanned label points to, or null when it is not on this phone. */
    public void findQrTarget(com.vgi.domain.models.QrTarget.Kind kind, long id, Callback<com.vgi.domain.models.QrTarget> cb) {
        run(() -> new com.vgi.data.dao.QrDao(db()).find(kind, id), cb);
    }

    // ---- Learning (FR-030) ----

    public void loadLearning(Callback<com.vgi.domain.learning.LearningOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.domain.learning.LearningOverview o = new com.vgi.domain.learning.LearningOverview();
            o.user = currentUser(db);
            com.vgi.data.dao.LearningDao dao = new com.vgi.data.dao.LearningDao(db);
            dao.loadResults(o.user.id, o);
            dao.countExercises(o);
            return o;
        }, cb);
    }

    /** Saves a quiz result for the user using the app. Any role may, since it changes no farm records. */
    public void saveQuizResult(String lessonCode, int score, int total, Callback<Long> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            check(com.vgi.domain.learning.Lessons.find(lessonCode) == null ? "Unknown lesson." : null);
            check(total <= 0 || score < 0 || score > total ? "The quiz result is not valid." : null);
            UserAccount u = currentUser(db);
            check(u.id <= 0 ? "No user to save the result for." : null);
            return new com.vgi.data.dao.LearningDao(db).insert(u.id, lessonCode, score, total);
        }, cb);
    }

    public void clearLearning(Callback<Boolean> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            new com.vgi.data.dao.LearningDao(db).clear(currentUser(db).id);
            return true;
        }, cb);
    }

    // ---- Virtual farming (FR-031) ----
    // Games belong to the user playing and change no farm records, so every role may play.

    public void listFarmGames(Callback<List<com.vgi.domain.learning.FarmGame>> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            return new com.vgi.data.dao.FarmGameDao(db).list(currentUser(db).id);
        }, cb);
    }

    public void createFarmGame(com.vgi.domain.learning.FarmGame g, Callback<Long> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            check(new VegetableDao(db).findById(g.speciesId) == null ? "Choose a crop." : null);
            check(g.environment == null ? "Choose an environment." : null);
            check(com.vgi.domain.learning.VirtualFarm.validate(g.areaM2, g.meanTempC, g.pricePerKg));
            UserAccount u = currentUser(db);
            check(u.id <= 0 ? "No user to save the game for." : null);
            g.seed = new java.security.SecureRandom().nextLong();
            return new com.vgi.data.dao.FarmGameDao(db).insert(u.id, g);
        }, cb);
    }

    /** Loads a game and replays its actions; null when it does not exist for this user. */
    public void loadFarmGame(long id, Callback<com.vgi.domain.learning.FarmGame> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.domain.learning.FarmGame g = new com.vgi.data.dao.FarmGameDao(db).find(id, currentUser(db).id);
            if (g == null) return null;
            com.vgi.domain.learning.VirtualFarm.Setup setup = new com.vgi.domain.learning.VirtualFarm.Setup();
            setup.crop = new VegetableDao(db).findById(g.speciesId);
            setup.environment = g.environment;
            setup.areaM2 = g.areaM2;
            setup.meanTempC = g.meanTempC;
            setup.pricePerKg = g.pricePerKg;
            setup.seed = g.seed;
            g.farm = com.vgi.domain.learning.VirtualFarm.replay(setup, g.actions);
            return g;
        }, cb);
    }

    public void saveFarmGame(com.vgi.domain.learning.FarmGame g, Callback<Boolean> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.domain.learning.VirtualFarm f = g.farm;
            Integer score = f.status == com.vgi.domain.learning.VirtualFarm.Status.GROWING ? null : f.score().total;
            new com.vgi.data.dao.FarmGameDao(db).update(g.id, currentUser(db).id, g.actions, f.status, f.day, score);
            return true;
        }, cb);
    }

    public void deleteFarmGame(long id, Callback<Boolean> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            new com.vgi.data.dao.FarmGameDao(db).delete(id, currentUser(db).id);
            return true;
        }, cb);
    }

    // ---- Site profile, growing units and crop history (FR-006 to FR-011, FR-015 rotation) ----

    public void loadSite(long locationId, Callback<com.vgi.domain.models.SiteOverview> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.domain.models.SiteOverview o = new com.vgi.domain.models.SiteOverview();
            for (Location l : new LocationDao(db).listAll()) if (l.id == locationId) o.location = l;
            if (o.location == null) return null;
            com.vgi.data.dao.SiteDao dao = new com.vgi.data.dao.SiteDao(db);
            o.profile = dao.profile(locationId);
            o.units.addAll(dao.units(locationId));
            dao.activity(o.units, locationId, Formats.todayEpochDay() - 29);
            o.history.addAll(dao.history(locationId));
            o.boundary.addAll(dao.boundary(locationId));
            o.species.addAll(new VegetableDao(db).listAll());
            return o;
        }, cb);
    }

    public void saveSiteProfile(com.vgi.domain.models.SiteProfile p, Callback<Boolean> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.SiteRules.validate(p));
            new com.vgi.data.dao.SiteDao(db()).saveProfile(p);
            return true;
        }, cb);
    }

    public void addGrowingUnit(com.vgi.domain.models.GrowingUnit u, Callback<Long> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.SiteRules.validate(u));
            return new com.vgi.data.dao.SiteDao(db()).insertUnit(u);
        }, cb);
    }

    public void deleteGrowingUnit(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.SiteDao(db()).deleteUnit(id);
            return true;
        }, cb);
    }

    /** The rotation warning for planting a crop at a location today, or null. */
    public void rotationWarning(long locationId, VegetableSpecies crop, Callback<String> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            Location here = null;
            for (Location l : new LocationDao(db).listAll()) if (l.id == locationId) here = l;
            if (here == null) return null;
            return com.vgi.domain.usecases.SiteRules.rotationWarning(here.environment,
                    new com.vgi.data.dao.SiteDao(db).history(locationId), crop.family, Formats.todayEpochDay());
        }, cb);
    }

    // ---- Growth photos (FR-017) ----

    public void listPhotos(long batchId, Callback<List<com.vgi.domain.models.GrowthPhoto>> cb) {
        run(() -> new com.vgi.data.dao.PhotoDao(db()).list(batchId), cb);
    }

    /** Copies the picture into private storage, then records it; the copy is removed if saving fails. */
    public void addPhoto(long batchId, android.net.Uri source, String caption, Callback<Long> cb) {
        write(() -> {
            String name = com.vgi.core.export.PhotoStore.importImage(context, source);
            try {
                com.vgi.domain.models.GrowthPhoto p = new com.vgi.domain.models.GrowthPhoto();
                p.batchId = batchId;
                p.day = Formats.todayEpochDay();
                p.fileName = name;
                p.caption = caption;
                return new com.vgi.data.dao.PhotoDao(db()).insert(p);
            } catch (RuntimeException e) {
                com.vgi.core.export.PhotoStore.delete(context, name);
                throw e;
            }
        }, cb);
    }

    public void deletePhoto(long id, Callback<Boolean> cb) {
        write(() -> {
            String name = new com.vgi.data.dao.PhotoDao(db()).delete(id);
            if (name != null) com.vgi.core.export.PhotoStore.delete(context, name);
            return true;
        }, cb);
    }

    // ---- Research trials (SRS 4.6, research reports) ----

    public void listExperiments(Callback<List<com.vgi.domain.models.Experiment>> cb) {
        run(() -> new com.vgi.data.dao.ResearchDao(db()).list(), cb);
    }

    public void loadExperiment(long id, Callback<com.vgi.domain.models.Experiment> cb) {
        run(() -> new com.vgi.data.dao.ResearchDao(db()).load(id), cb);
    }

    public void addExperiment(com.vgi.domain.models.Experiment e, Callback<Long> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.ResearchRules.validate(e));
            return new com.vgi.data.dao.ResearchDao(db()).insert(e);
        }, cb);
    }

    public void closeExperiment(long id, boolean closed, String conclusion, Callback<Boolean> cb) {
        write(() -> {
            check(conclusion != null && conclusion.length() > 1000 ? "The conclusion is too long; keep it under 1,000 characters." : null);
            new com.vgi.data.dao.ResearchDao(db()).close(id, closed, conclusion);
            return true;
        }, cb);
    }

    public void deleteExperiment(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.ResearchDao(db()).delete(id);
            return true;
        }, cb);
    }

    public void addTreatment(long experimentId, String name, String description, boolean control, Callback<Long> cb) {
        write(() -> {
            com.vgi.data.dao.ResearchDao dao = new com.vgi.data.dao.ResearchDao(db());
            com.vgi.domain.models.Experiment e = dao.load(experimentId);
            check(e == null ? "This experiment no longer exists." : null);
            check(com.vgi.domain.usecases.ResearchRules.validateTreatment(name, e.treatments, control));
            return dao.insertTreatment(experimentId, name, description, control);
        }, cb);
    }

    public void deleteTreatment(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.ResearchDao(db()).deleteTreatment(id);
            return true;
        }, cb);
    }

    public void addPlot(long experimentId, long treatmentId, long batchId, Callback<Long> cb) {
        write(() -> {
            com.vgi.data.dao.ResearchDao dao = new com.vgi.data.dao.ResearchDao(db());
            com.vgi.domain.models.Experiment e = dao.load(experimentId);
            check(e == null ? "This experiment no longer exists." : null);
            check(com.vgi.domain.usecases.ResearchRules.validatePlot(e, batchId));
            return dao.insertPlot(treatmentId, batchId);
        }, cb);
    }

    public void deletePlot(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.ResearchDao(db()).deletePlot(id);
            return true;
        }, cb);
    }

    /** Writes the experiment's research report; reading the records needs no edit rights. */
    public void exportExperiment(long id, com.vgi.core.export.ReportFiles.Format format, Callback<java.io.File> cb) {
        run(() -> {
            com.vgi.domain.models.Experiment e = new com.vgi.data.dao.ResearchDao(db()).load(id);
            check(e == null ? "This experiment no longer exists." : null);
            com.vgi.domain.report.Report r = com.vgi.domain.report.ResearchReport.build(e, Formats.todayEpochDay());
            return com.vgi.core.export.ReportFiles.write(context, r, "research", format);
        }, cb);
    }

    /** FR-006 replaces a location's boundary corners. */
    public void saveBoundary(long locationId, List<double[]> points, Callback<Boolean> cb) {
        write(() -> {
            check(points.size() > com.vgi.domain.usecases.FieldGeometry.MAX_POINTS
                    ? "A boundary can have at most " + com.vgi.domain.usecases.FieldGeometry.MAX_POINTS + " corners." : null);
            for (double[] p : points) check(com.vgi.domain.usecases.FieldGeometry.validatePoint(p[0], p[1]));
            new com.vgi.data.dao.SiteDao(db()).saveBoundary(locationId, points);
            return true;
        }, cb);
    }

    // ---- Logger CSV import (FR-025, part) ----

    /** Reads a CSV file for a preview; nothing is saved yet. */
    public void parseLoggerCsv(long locationId, android.net.Uri uri, com.vgi.domain.usecases.LoggerCsv.DateOrder order,
                               Callback<com.vgi.domain.usecases.LoggerCsv.Result> cb) {
        run(() -> {
            try (java.io.InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new RuleException("The chosen file cannot be read.");
                return com.vgi.domain.usecases.LoggerCsv.parse(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8), locationId, Formats.todayEpochDay(), order);
            }
        }, cb);
    }

    /** Saves imported readings in one transaction, skipping any already stored; returns {added, duplicates}. */
    public void importReadings(List<com.vgi.domain.models.EnvReading> readings, Callback<int[]> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.EnvDao dao = new com.vgi.data.dao.EnvDao(db);
            long now = System.currentTimeMillis();
            int added = 0, dup = 0;
            db.beginTransaction();
            try {
                for (com.vgi.domain.models.EnvReading r : readings) {
                    check(com.vgi.domain.usecases.EnvRules.validate(r, Formats.todayEpochDay()));
                    try (android.database.Cursor c = db.rawQuery("SELECT 1 FROM sensor_readings WHERE location_id = ? AND read_day = ? "
                            + "AND read_minute = ? AND metric = ? AND ABS(value - ?) < 1e-9 LIMIT 1", new String[]{
                            String.valueOf(r.locationId), String.valueOf(r.day), String.valueOf(r.minute), r.metric.name(),
                            String.valueOf(r.value)})) {
                        if (c.moveToFirst()) {
                            dup++;
                            continue;
                        }
                    }
                    r.createdAt = now;
                    dao.insert(r);
                    added++;
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            return new int[]{added, dup};
        }, cb);
    }

    // ---- Season planner (FR-015) ----

    /** @param locationId 0 picks the first location */
    public void loadSeasonPlan(long locationId, Callback<com.vgi.domain.models.SeasonPlan> cb) {
        run(() -> {
            SQLiteDatabase db = db();
            com.vgi.domain.models.SeasonPlan o = new com.vgi.domain.models.SeasonPlan();
            o.locations.addAll(new LocationDao(db).listAll());
            for (Location l : o.locations) if (l.id == locationId) o.location = l;
            if (o.location == null && !o.locations.isEmpty()) o.location = o.locations.get(0);
            o.species.addAll(new VegetableDao(db).listAll());
            if (o.location != null) {
                com.vgi.data.dao.PlannerDao dao = new com.vgi.data.dao.PlannerDao(db);
                o.monthly = dao.climate(o.location.id);
                o.plans.addAll(dao.plans(o.location.id));
            }
            return o;
        }, cb);
    }

    public void saveClimate(long locationId, double[] monthly, Callback<Boolean> cb) {
        write(() -> {
            check(com.vgi.domain.usecases.SeasonPlanner.validateMonthly(monthly));
            new com.vgi.data.dao.PlannerDao(db()).saveClimate(locationId, monthly);
            return true;
        }, cb);
    }

    public void addPlans(List<com.vgi.domain.models.SeasonPlan.Planned> plans, Callback<Integer> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.PlannerDao dao = new com.vgi.data.dao.PlannerDao(db);
            db.beginTransaction();
            try {
                for (com.vgi.domain.models.SeasonPlan.Planned p : plans) {
                    check(p.plants < 1 || p.plants > 100_000 ? "The number of plants must be from 1 to 100,000." : null);
                    dao.insert(p);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            return plans.size();
        }, cb);
    }

    public void deletePlan(long id, Callback<Boolean> cb) {
        write(() -> {
            new com.vgi.data.dao.PlannerDao(db()).delete(id);
            return true;
        }, cb);
    }

    /** Turns a planned sowing into a planting batch dated today and links the two. */
    public void plantFromPlan(long planId, Callback<Long> cb) {
        write(() -> {
            SQLiteDatabase db = db();
            com.vgi.data.dao.PlannerDao dao = new com.vgi.data.dao.PlannerDao(db);
            com.vgi.domain.models.SeasonPlan.Planned p = dao.find(planId);
            check(p == null ? "This planned sowing no longer exists." : null);
            check(p.batchId > 0 ? "A batch was already planted from this plan." : null);
            VegetableSpecies s = new VegetableDao(db).findById(p.speciesId);
            PlantingBatch b = new PlantingBatch();
            b.locationId = p.locationId;
            b.speciesId = p.speciesId;
            b.plantCount = p.plants;
            b.plantingEpochDay = Formats.todayEpochDay();
            b.expectedHarvestEpochDay = b.plantingEpochDay + s.averageDaysToMaturity();
            db.beginTransaction();
            try {
                long id = new BatchDao(db).insert(b);
                dao.linkBatch(planId, id);
                db.setTransactionSuccessful();
                return id;
            } finally {
                db.endTransaction();
            }
        }, cb);
    }
}
