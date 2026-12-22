package com.vgi.domain.models;

/**
 * A vegetable species with the cultivation requirements the engines need.
 * All values are metric: degrees C, cm, litres, mm, kg/m2.
 */
public class VegetableSpecies {
    public long id;
    public String commonName;
    public String scientificName;
    public String family;
    public String category;

    public double tempMinC;      // growth effectively stops below this
    public double tempOptLowC;
    public double tempOptHighC;
    public double tempMaxC;      // heat stress above this
    public double baseTempC;     // base temperature for growing degree days

    public double minLightHours; // direct sun or photoperiod needed
    public double dliMin;        // mol/m2/day
    public double phMin;
    public double phMax;

    public int daysToMaturityMin;
    public int daysToMaturityMax;

    public double inRowSpacingCm;
    public double rowSpacingCm;
    public double minContainerLitres;

    public double waterMmPerWeek;
    public double cropCoefficientMid; // FAO-56 Kc mid-season

    public double yieldKgPerM2Min;
    public double yieldKgPerM2Max;

    public boolean containerSuitable;
    public boolean hydroponicSuitable;

    public String notes;

    public int averageDaysToMaturity() {
        return Math.round((daysToMaturityMin + daysToMaturityMax) / 2f);
    }
}
