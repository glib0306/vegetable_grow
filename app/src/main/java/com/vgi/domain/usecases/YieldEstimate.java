package com.vgi.domain.usecases;

/**
 * FR-028 (first part): expected yield of a batch from its plant count, the crop's spacing and the
 * dataset's yield per m². Environmental records, plant health and history are not used yet.
 */
public final class YieldEstimate {
    private YieldEstimate() { }

    /** Bed area the plants occupy at the crop's recommended spacing, in m². 0 if spacing is unknown. */
    public static double occupiedAreaM2(int plants, double inRowCm, double rowCm) {
        if (plants <= 0 || inRowCm <= 0 || rowCm <= 0) return 0;
        return plants / SpacingCalculator.plantsPerSquareMetre(inRowCm, rowCm, SpacingCalculator.Layout.RECTANGULAR);
    }

    /** {min, max} expected kg, or null when spacing or yield data is missing. */
    public static double[] rangeKg(int plants, double inRowCm, double rowCm, double kgPerM2Min, double kgPerM2Max) {
        double area = occupiedAreaM2(plants, inRowCm, rowCm);
        if (area <= 0 || kgPerM2Max <= 0) return null;
        return new double[]{area * Math.max(0, kgPerM2Min), area * kgPerM2Max};
    }

    // ---- FR-028 forecast from the batch's own records ----

    /** One adjustment of the dataset estimate, with the reason shown to the grower. */
    public static final class Factor {
        public final String name;
        public final double multiplier;
        public final String reason;

        Factor(String name, double multiplier, String reason) {
            this.name = name;
            this.multiplier = multiplier;
            this.reason = reason;
        }
    }

    public static final class Forecast {
        public double[] dataset;            // {min, max} from spacing × typical yield, null when unknown
        public final java.util.List<Factor> factors = new java.util.ArrayList<>();
        public double[] adjusted;           // dataset × every factor
        public double historyKgPerPlant = Double.NaN;
        public int historyBatches;
        public double[] combined;           // adjusted blended with history when there are 2+ past batches
    }

    /** Health score (1–5) to a share of the full yield. A rule of thumb, not a calibrated model. */
    static double healthMultiplier(int score) {
        switch (score) {
            case 5: return 1.0;
            case 4: return 0.9;
            case 3: return 0.75;
            case 2: return 0.5;
            case 1: return 0.25;
            default: return 1.0;
        }
    }

    /**
     * @param locationAreaM2   area of the batch's location (0 when unknown)
     * @param latestHealth     latest health score 1–5, or -1 when none recorded
     * @param airTemps         air temperatures logged at the location since planting
     * @param pastKgPerPlant   marketable kg per plant of earlier finished batches of the same crop
     */
    public static Forecast forecast(int plants, com.vgi.domain.models.VegetableSpecies s, double locationAreaM2,
                                    int latestHealth, java.util.List<Double> airTemps, java.util.List<Double> pastKgPerPlant) {
        Forecast f = new Forecast();
        f.dataset = rangeKg(plants, s.inRowSpacingCm, s.rowSpacingCm, s.yieldKgPerM2Min, s.yieldKgPerM2Max);
        if (f.dataset == null) return f;

        double occupied = occupiedAreaM2(plants, s.inRowSpacingCm, s.rowSpacingCm);
        if (locationAreaM2 > 0 && occupied > locationAreaM2 * 1.05) {
            double m = locationAreaM2 / occupied;
            f.factors.add(new Factor("Crowding", m, "the plants need " + fmt(occupied) + " m² at the crop's spacing but the "
                    + "location has " + fmt(locationAreaM2) + " m², so the yield per m² limits the total"));
        }
        if (latestHealth >= 1) {
            double m = healthMultiplier(latestHealth);
            if (m < 1) f.factors.add(new Factor("Plant health", m, "latest health score " + latestHealth + " of 5"));
        }
        if (airTemps != null && airTemps.size() >= 3) {
            int outside = 0, beyond = 0;
            for (double t : airTemps) {
                if (t < s.tempMinC || t > s.tempMaxC) beyond++;
                else if (t < s.tempOptLowC || t > s.tempOptHighC) outside++;
            }
            double m = Math.max(0.4, 1 - 0.25 * outside / airTemps.size() - 0.5 * beyond / airTemps.size());
            if (m < 0.999) f.factors.add(new Factor("Temperature", m, (outside + beyond) + " of " + airTemps.size()
                    + " logged air temperatures were outside the crop's optimum, " + beyond + " beyond its limits"));
        }
        double m = 1;
        for (Factor x : f.factors) m *= x.multiplier;
        f.adjusted = new double[]{f.dataset[0] * m, f.dataset[1] * m};

        if (pastKgPerPlant != null && !pastKgPerPlant.isEmpty()) {
            double sum = 0;
            for (double v : pastKgPerPlant) sum += v;
            f.historyKgPerPlant = sum / pastKgPerPlant.size();
            f.historyBatches = pastKgPerPlant.size();
            if (f.historyBatches >= 2) {
                // Half from the adjusted dataset estimate, half from your own history.
                double hist = f.historyKgPerPlant * plants;
                f.combined = new double[]{(f.adjusted[0] + hist) / 2, (f.adjusted[1] + hist) / 2};
            }
        }
        return f;
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.US, "%.1f", v);
    }

    /** Harvested kg as a share of the low end of the estimate (1.0 = reached the low estimate). */
    public static double progressToLowEstimate(double harvestedKg, double[] range) {
        if (range == null || range[0] <= 0) return Double.NaN;
        return harvestedKg / range[0];
    }
}
