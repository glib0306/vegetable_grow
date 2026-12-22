package com.vgi.domain.models;

/**
 * One FR-017 growth record for a batch. Measurements are averages per plant; NaN or -1 means
 * "not measured", so a grower can record only what they checked that day.
 */
public class GrowthObservation {
    public long id;
    public long batchId;
    public long epochDay;
    /** A CropProgress.Stage name. */
    public String stage;
    public double heightCm = Double.NaN;
    public int leafCount = -1;
    public double stemDiameterMm = Double.NaN;
    public int flowerCount = -1;
    public int fruitCount = -1;
    /** 1 (very poor) to 5 (excellent), or -1. */
    public int healthScore = -1;
    public String notes;

    public boolean hasMeasurement() {
        return !Double.isNaN(heightCm) || leafCount >= 0 || !Double.isNaN(stemDiameterMm)
                || flowerCount >= 0 || fruitCount >= 0 || healthScore >= 1;
    }
}
