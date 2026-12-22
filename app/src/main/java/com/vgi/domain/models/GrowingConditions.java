package com.vgi.domain.models;

/** Conditions of a growing site, measured or entered by the user. NaN means unknown. */
public class GrowingConditions {
    public EnvironmentType environment = EnvironmentType.OUTDOOR_FARM;
    public double avgTempC = Double.NaN;
    public double minTempC = Double.NaN;
    public double maxTempC = Double.NaN;
    public double lightHours = Double.NaN;
    public double dli = Double.NaN;
    public double ph = Double.NaN;
    public double availableAreaM2 = Double.NaN;
    public double containerLitres = Double.NaN;
    public int seasonDaysRemaining = -1;
}
