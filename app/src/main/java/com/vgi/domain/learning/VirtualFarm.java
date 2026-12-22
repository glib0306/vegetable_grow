package com.vgi.domain.learning;

import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.GrowthSimulator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * FR-031 a teaching game: one crop on a virtual plot, played day by day. Development follows the same
 * degree-day model as Growth Simulation; water, nitrogen, pests and crop health use simple rules chosen
 * to show the lessons' ideas (water by need, split feeding, scout before treating). It is not a forecast,
 * and money is in game credits, not a currency.
 *
 * The weather comes from a seeded random generator that only advances when a day passes, so a game is
 * stored as its setup and the list of actions, and replays exactly.
 */
public class VirtualFarm {

    public enum Action {
        WATER("W"), FERTILIZE("F"), SCOUT("S"), BIOCONTROL("B"), SPRAY("C"), HARVEST("H"), NEXT_DAY("N");

        public final String code;

        Action(String code) { this.code = code; }

        public static Action fromCode(String c) {
            for (Action a : values()) if (a.code.equals(c)) return a;
            return null;
        }
    }

    public enum Status { GROWING, HARVESTED, FAILED }

    public static class Setup {
        public VegetableSpecies crop;
        public EnvironmentType environment;
        public double areaM2;
        public double meanTempC;
        public long seed;
        public double pricePerKg;
    }

    // Prices in credits.
    static final double SEED_COST_PER_M2 = 0.5;
    static final double WATER_COST_PER_L = 0.002;
    static final double FERTILIZER_COST_PER_M2 = 0.3;
    static final double BIO_COST_PER_M2 = 0.4;
    static final double SPRAY_COST_PER_M2 = 0.2;
    public static final int PRE_HARVEST_DAYS = 7;
    public static final int HARVEST_WINDOW_DAYS = 14;
    public static final int MAX_DAYS = 400;

    public final Setup setup;
    private final Random random;
    public final double requiredGdd;
    /** Readily available water in the root zone, mm. */
    public final double rootZoneMm;

    public int day;
    public double gdd;
    public double todayTempC;
    public double rainMm;
    public double water = 70;      // % of the root zone's available water
    public double nitrogen = 60;   // % of what the crop needs
    public double pests = 5;       // pressure, 0–100
    public double health = 100;    // yield potential, %
    public int saturatedDays;
    public int lastScoutDay = -1;
    public double scoutedPests = -1;
    public int lastSprayDay = -1000;
    public int maturityDay = -1;

    public double spent;
    public double waterLitres;
    public int waterings, feeds, scouts, biocontrols, sprays, blindTreatments, goodWaterDays;
    public Status status = Status.GROWING;
    public double harvestKg;
    public double revenue;
    public final List<String> log = new ArrayList<>();

    public VirtualFarm(Setup setup) {
        this.setup = setup;
        this.random = new Random(setup.seed);
        this.requiredGdd = GrowthSimulator.requiredGdd(setup.crop);
        EnvironmentType e = setup.environment;
        rootZoneMm = e.isSoilless() ? 15 : e.isContainerBased() ? 25 : 60;
        spent = SEED_COST_PER_M2 * setup.areaM2;
        todayTempC = setup.meanTempC;
        log.add("Day 0: sowed " + setup.crop.commonName + " on " + fmt(setup.areaM2) + " m² ("
                + e.getDisplayName() + "). Seed cost " + fmt(spent) + " credits.");
    }

    /** Why a new game's setup cannot be used, or null. */
    public static String validate(double areaM2, double meanTempC, double pricePerKg) {
        if (Double.isNaN(areaM2) || areaM2 < 1 || areaM2 > 10000) return "Enter an area from 1 to 10,000 m².";
        if (Double.isNaN(meanTempC) || meanTempC < 0 || meanTempC > 40) return "Enter an average temperature from 0 to 40 °C.";
        if (Double.isNaN(pricePerKg) || pricePerKg < 0 || pricePerKg > 1000) return "Enter a price from 0 to 1,000 credits per kg.";
        return null;
    }

    /** Rebuilds a saved game from its setup and action codes (separated by spaces). */
    public static VirtualFarm replay(Setup setup, String actions) {
        VirtualFarm f = new VirtualFarm(setup);
        if (actions == null) return f;
        for (String code : actions.trim().split("\\s+")) {
            Action a = Action.fromCode(code);
            if (a != null) f.apply(a);
        }
        return f;
    }

    public double fraction() { return Math.min(1.5, gdd / requiredGdd); }

    public String stage() {
        return fraction() >= 1 ? "Ready to harvest" : GrowthSimulator.stageAt(fraction());
    }

    public boolean outdoors() { return !setup.environment.isControlledClimate(); }

    /** Days until the last spray's pre-harvest interval has passed; 0 when harvest is allowed. */
    public int preHarvestWait() { return Math.max(0, lastSprayDay + PRE_HARVEST_DAYS - day); }

    /**
     * Applies one action. Returns null when it was applied, otherwise why not (the game is unchanged).
     */
    public String apply(Action a) {
        if (status != Status.GROWING) return "The game is over.";
        switch (a) {
            case WATER: {
                if (water > 80) {
                    saturatedDays = 2;
                    event("Watered soil that was still moist (" + fmt(water) + " %): the extra water drains away or "
                            + "waterlogs the roots.");
                }
                double litres = (100 - water) / 100 * rootZoneMm * setup.areaM2;
                litres = Math.max(litres, 0.1 * rootZoneMm * setup.areaM2);
                waterLitres += litres;
                spent += litres * WATER_COST_PER_L;
                water = 100;
                waterings++;
                event("Watered: " + fmt(litres) + " L.");
                return null;
            }
            case FERTILIZE: {
                spent += FERTILIZER_COST_PER_M2 * setup.areaM2;
                feeds++;
                if (nitrogen > 70) {
                    health = Math.max(0, health - 5);
                    event("Fed while nitrogen was still high (" + fmt(nitrogen) + " %): salt burned some roots "
                            + "(health −5).");
                } else {
                    event("Fed a split dose of nitrogen.");
                }
                nitrogen = Math.min(100, nitrogen + 40);
                return null;
            }
            case SCOUT:
                scouts++;
                lastScoutDay = day;
                scoutedPests = pests;
                event("Scouted: pest pressure " + pestWord(pests) + " (" + fmt(pests) + ").");
                return null;
            case BIOCONTROL:
            case SPRAY: {
                if (lastScoutDay < 0 || day - lastScoutDay > 3) blindTreatments++;
                if (a == Action.BIOCONTROL) {
                    spent += BIO_COST_PER_M2 * setup.areaM2;
                    biocontrols++;
                    pests = Math.max(0, pests - 35);
                    event("Released natural enemies: pests fall over the next days without harming beneficials.");
                } else {
                    spent += SPRAY_COST_PER_M2 * setup.areaM2;
                    sprays++;
                    lastSprayDay = day;
                    pests = Math.max(0, pests - 70);
                    event("Sprayed a pesticide: pests fell sharply, beneficial insects too. No harvest for "
                            + PRE_HARVEST_DAYS + " days (pre-harvest interval).");
                }
                return null;
            }
            case HARVEST: {
                if (fraction() < 1) return "Not ready: the crop is at the " + stage().toLowerCase() + " stage ("
                        + Math.round(fraction() * 100) + " % of the way).";
                if (preHarvestWait() > 0) return "Wait " + preHarvestWait() + " more day(s): the pre-harvest interval "
                        + "after spraying has not passed.";
                double perM2 = (setup.crop.yieldKgPerM2Min + setup.crop.yieldKgPerM2Max) / 2;
                harvestKg = setup.areaM2 * perM2 * health / 100;
                revenue = harvestKg * setup.pricePerKg;
                status = Status.HARVESTED;
                event("Harvested " + fmt(harvestKg) + " kg, sold for " + fmt(revenue) + " credits.");
                return null;
            }
            default:
                nextDay();
                return null;
        }
    }

    private void nextDay() {
        day++;
        EnvironmentType e = setup.environment;
        todayTempC = setup.meanTempC + random.nextGaussian() * (outdoors() ? 3 : 1);
        rainMm = outdoors() && random.nextDouble() < 0.15 ? 3 + random.nextDouble() * 12 : 0;
        double pestRoll = random.nextDouble();
        double outbreakRoll = random.nextDouble();

        double frac = fraction();
        double dayGdd = GrowthSimulator.dailyGdd(setup.crop, todayTempC);
        gdd += dayGdd;

        // Water: crop use (ET₀ × Kc), then rain.
        double et0 = e.referenceEt0() * Math.max(0.4, Math.min(1.6, 1 + (todayTempC - 20) * 0.04));
        double use = et0 * kc(frac);
        water -= use / rootZoneMm * 100;
        if (rainMm > 0) {
            water += rainMm / rootZoneMm * 100;
            if (water > 100) saturatedDays = Math.max(saturatedDays, 1);
            event("Rain: " + fmt(rainMm) + " mm.");
        }
        water = Math.max(0, Math.min(100, water));

        // Nitrogen is used as the crop grows; most is needed in the middle of the season.
        nitrogen = Math.max(0, nitrogen - dayGdd / requiredGdd * 100 * 1.1);

        // Pests: grow faster when warm and when the crop is stressed; natural enemies hold them back
        // unless a recent spray killed them too.
        boolean warm = todayTempC >= 18 && todayTempC <= 30;
        pests += pestRoll * (warm ? 3 : 1.5) + (health < 60 ? 1 : 0);
        if (outbreakRoll < 0.03) {
            pests += 15;
            event("Pests are spreading fast in the area.");
        }
        if (day - lastSprayDay > 21) pests -= 0.6;
        pests = Math.max(0, Math.min(100, pests));

        // Health.
        double loss = 0;
        if (water < 25) loss += 3;
        else if (water < 40) loss += 1;
        if (saturatedDays > 0) {
            loss += 1.5;
            saturatedDays--;
        }
        if (nitrogen < 20) loss += 1.5;
        else if (nitrogen < 40) loss += 0.5;
        if (pests > 40) loss += (pests - 40) / 15;
        VegetableSpecies c = setup.crop;
        if (todayTempC < c.tempMinC || todayTempC > c.tempMaxC) loss += 2;
        else if (todayTempC < c.tempOptLowC || todayTempC > c.tempOptHighC) loss += 0.3;
        if (fraction() >= 1 && maturityDay < 0) {
            maturityDay = day;
            event("The crop is ready to harvest. It stays at its best for about " + HARVEST_WINDOW_DAYS + " days.");
        }
        if (maturityDay >= 0 && day - maturityDay > HARVEST_WINDOW_DAYS) loss += 2;
        health = Math.max(0, health - loss);

        if (water >= 40 && water <= 95 && saturatedDays == 0) goodWaterDays++;
        if (water < 25) event("Plants are wilting: the root zone is nearly dry.");
        if (health <= 0 || day >= MAX_DAYS) {
            status = Status.FAILED;
            event(health <= 0 ? "The crop died." : "The season ended before a harvest.");
        }
    }

    /** FAO-56 style crop coefficient: low while small, full at canopy cover, lower near maturity. */
    double kc(double frac) {
        double mid = setup.crop.cropCoefficientMid > 0 ? setup.crop.cropCoefficientMid : 1.0;
        if (frac < 0.2) return 0.4;
        if (frac < 0.5) return 0.4 + (frac - 0.2) / 0.3 * (mid - 0.4);
        if (frac < 0.9) return mid;
        return 0.8 * mid;
    }

    private void event(String text) {
        log.add("Day " + day + ": " + text);
    }

    // ---- Result ----

    public static class Score {
        public int yield, water, ipm, economics, total;
        public double profit;
    }

    public Score score() {
        Score s = new Score();
        s.profit = revenue - spent;
        if (status == Status.HARVESTED) s.yield = (int) Math.round(50 * health / 100);
        s.water = day == 0 ? 0 : (int) Math.round(20.0 * goodWaterDays / day);
        s.ipm = Math.max(0, 15 - 5 * sprays - 3 * blindTreatments);
        if (status != Status.HARVESTED) s.ipm = Math.min(s.ipm, 5);
        s.economics = revenue <= 0 ? 0 : (int) Math.round(15 * Math.max(0, Math.min(1, s.profit / revenue)));
        s.total = s.yield + s.water + s.ipm + s.economics;
        return s;
    }

    public static String pestWord(double p) {
        return p < 15 ? "low" : p < 40 ? "moderate" : p < 70 ? "high" : "severe";
    }

    static String fmt(double v) {
        return Math.abs(v - Math.rint(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.US, "%.1f", v);
    }
}
