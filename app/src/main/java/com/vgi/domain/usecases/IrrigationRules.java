package com.vgi.domain.usecases;

import com.vgi.domain.models.IrrigationRecord;
import com.vgi.domain.models.IrrigationSchedule;
import com.vgi.domain.models.WaterOverview;

import java.util.ArrayList;
import java.util.List;

/**
 * Irrigation validation and the crop water-use estimate (FR-021).
 *
 * <p>Crop use follows FAO-56: ETc = Kc × ET0, and 1 mm over 1 m² is 1 litre. The dataset has one
 * Kc per crop (mid-season), so the other stages use common FAO-56 values for vegetables: 0.6 while
 * the crop establishes, halfway to Kc mid while it develops, and 85 % of Kc mid as it matures.
 * Stage comes from the planting and expected harvest dates.
 */
public final class IrrigationRules {
    public static final double KC_INITIAL = 0.6;
    public static final double MAX_LITRES = 100_000;

    private IrrigationRules() { }

    public static String validate(IrrigationRecord r, long today) {
        if (r.day > today) return "The date cannot be in the future.";
        if (!(r.litres > 0)) return "Enter the amount of water in litres.";
        if (r.litres > MAX_LITRES) return "The amount looks too large (over 100 000 litres).";
        if (!Double.isNaN(r.durationMin) && (r.durationMin < 0 || r.durationMin > 1440)) return "The run time must be 0 to 1440 minutes.";
        if (!Double.isNaN(r.moisturePct) && (r.moisturePct < 0 || r.moisturePct > 100)) return "Moisture must be between 0 and 100 %.";
        return null;
    }

    public static String validate(IrrigationSchedule s) {
        if (s.intervalDays < 1 || s.intervalDays > 30) return "Water every 1 to 30 days.";
        if (!(s.litres > 0)) return "Enter the amount of water in litres.";
        if (s.litres > MAX_LITRES) return "The amount looks too large (over 100 000 litres).";
        return null;
    }

    public static String validateEt0(double et0) {
        if (!(et0 > 0) || et0 > 15) return "ET₀ must be between 0.1 and 15 mm per day.";
        return null;
    }

    /** Kc for a crop on a day, from its growth stage. */
    public static double kc(double kcMid, long plantingDay, long harvestDay, long today) {
        double mid = kcMid > 0 ? kcMid : 1.0;
        switch (CropProgress.stage(CropProgress.fraction(plantingDay, harvestDay, today))) {
            case GERMINATION:
            case SEEDLING: return Math.min(KC_INITIAL, mid);
            case VEGETATIVE: return (Math.min(KC_INITIAL, mid) + mid) / 2;
            case FLOWERING:
            case FRUITING: return mid;
            default: return 0.85 * mid;
        }
    }

    /** One crop's share of the estimate. */
    public static final class Demand {
        public WaterOverview.Crop crop;
        public CropProgress.Stage stage;
        public double kc, areaM2, etcMm, litresPerDay;
    }

    /** The estimate for a location: per crop, and the total at the roots in litres per day. */
    public static final class Estimate {
        public final List<Demand> crops = new ArrayList<>();
        public double litresPerDay;
        /** True when the plants' spacing needs more room than the location has, so areas were scaled down. */
        public boolean scaled;
    }

    /**
     * @param locationAreaM2 the location's area; 0 when unknown (then spacing alone sets each crop's area)
     */
    public static Estimate estimate(List<WaterOverview.Crop> crops, double et0, double locationAreaM2, long today) {
        Estimate e = new Estimate();
        if (!(et0 > 0)) return e;
        double total = 0;
        for (WaterOverview.Crop c : crops) {
            Demand d = new Demand();
            d.crop = c;
            d.stage = CropProgress.stage(CropProgress.fraction(c.plantingDay, c.harvestDay, today));
            d.kc = kc(c.kcMid, c.plantingDay, c.harvestDay, today);
            d.areaM2 = c.plants * (c.inRowCm / 100.0) * (c.rowCm / 100.0);
            total += d.areaM2;
            e.crops.add(d);
        }
        double factor = locationAreaM2 > 0 && total > locationAreaM2 ? locationAreaM2 / total : 1;
        e.scaled = factor < 1;
        for (Demand d : e.crops) {
            d.areaM2 *= factor;
            d.etcMm = IrrigationCalculator.cropEvapotranspirationMm(et0, d.kc);
            d.litresPerDay = d.etcMm * d.areaM2;
            e.litresPerDay += d.litresPerDay;
        }
        return e;
    }

    /** Water that reached the roots (applied × method efficiency) in the {@code days} days up to today. */
    public static double effectiveLitres(List<IrrigationRecord> records, long today, int days) {
        double sum = 0;
        for (IrrigationRecord r : records) {
            if (r.day > today - days && r.day <= today) sum += r.litres * r.method.efficiency();
        }
        return sum;
    }

    /** Litres applied on each of the last {@code days} days, oldest first. */
    public static double[] daily(List<IrrigationRecord> records, long today, int days) {
        double[] out = new double[days];
        for (IrrigationRecord r : records) {
            long i = r.day - (today - days + 1);
            if (i >= 0 && i < days) out[(int) i] += r.litres;
        }
        return out;
    }

    /** Plain-language verdict on water at the roots vs the estimate over the same days. */
    public static String adequacy(double effective, double need) {
        if (!(need > 0)) return null;
        double r = effective / need;
        if (r < 0.7) return "Less than the estimated crop use. Check the soil a finger deep before watering more: rain, cool weather or a wet medium also explain a gap.";
        if (r <= 1.3) return "Close to the estimated crop use.";
        return "More than the estimated crop use. Unless it was hot or windy, this risks waterlogging and washing out nutrients.";
    }
}
