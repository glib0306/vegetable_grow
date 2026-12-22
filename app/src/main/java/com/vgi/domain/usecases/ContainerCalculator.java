package com.vgi.domain.usecases;

/** Container volume and capacity (FR-014, SRS 6.2). Dimensions in cm, volumes in litres. */
public final class ContainerCalculator {

    private ContainerCalculator() { }

    public static double rectangularLitres(double lengthCm, double widthCm, double depthCm) {
        SpacingCalculator.requirePositive(lengthCm, "lengthCm");
        SpacingCalculator.requirePositive(widthCm, "widthCm");
        SpacingCalculator.requirePositive(depthCm, "depthCm");
        return lengthCm * widthCm * depthCm / 1000.0;
    }

    public static double cylindricalLitres(double diameterCm, double depthCm) {
        SpacingCalculator.requirePositive(diameterCm, "diameterCm");
        SpacingCalculator.requirePositive(depthCm, "depthCm");
        double r = diameterCm / 2.0;
        return Math.PI * r * r * depthCm / 1000.0;
    }

    /** Tapered round pot (frustum of a cone). */
    public static double taperedLitres(double topDiameterCm, double bottomDiameterCm, double depthCm) {
        SpacingCalculator.requirePositive(topDiameterCm, "topDiameterCm");
        SpacingCalculator.requirePositive(bottomDiameterCm, "bottomDiameterCm");
        SpacingCalculator.requirePositive(depthCm, "depthCm");
        double r1 = topDiameterCm / 2.0;
        double r2 = bottomDiameterCm / 2.0;
        return Math.PI * depthCm * (r1 * r1 + r1 * r2 + r2 * r2) / 3.0 / 1000.0;
    }

    /** How many plants of a species fit by root volume (media fills ~90% of a container). */
    public static int plantsByVolume(double containerLitres, double minLitresPerPlant) {
        SpacingCalculator.requirePositive(minLitresPerPlant, "minLitresPerPlant");
        if (containerLitres <= 0) return 0;
        return (int) Math.floor(containerLitres * 0.9 / minLitresPerPlant + 1e-9);
    }

    /** Wet growing-media mass in kg, useful for balcony and rooftop load awareness (not certification). */
    public static double wetMediaMassKg(double litres, double wetDensityKgPerLitre) {
        return litres * 0.9 * wetDensityKgPerLitre;
    }
}
