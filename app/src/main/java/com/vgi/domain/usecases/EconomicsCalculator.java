package com.vgi.domain.usecases;

/** Agricultural economics (FR-029). Currency-agnostic. */
public final class EconomicsCalculator {

    public static final class Result {
        public final double totalCost;
        public final double revenue;
        public final double grossProfit;
        public final double netProfit;
        public final double costPerKg;
        public final double marginPercent;

        Result(double totalCost, double revenue, double grossProfit, double netProfit,
               double costPerKg, double marginPercent) {
            this.totalCost = totalCost;
            this.revenue = revenue;
            this.grossProfit = grossProfit;
            this.netProfit = netProfit;
            this.costPerKg = costPerKg;
            this.marginPercent = marginPercent;
        }
    }

    private EconomicsCalculator() { }

    /**
     * @param directCosts  seed, fertilizer, water, media, packaging and other variable costs
     * @param overheadCosts labour, electricity, equipment depreciation, transport and fixed costs
     * @param soldKg        marketable quantity sold
     * @param pricePerKg    average sale price
     * @param producedKg    total marketable harvest, used for cost per kg (may exceed soldKg)
     */
    public static Result calculate(double directCosts, double overheadCosts, double soldKg,
                                   double pricePerKg, double producedKg) {
        if (directCosts < 0 || overheadCosts < 0 || soldKg < 0 || pricePerKg < 0 || producedKg < 0) {
            throw new IllegalArgumentException("Values must not be negative");
        }
        double revenue = soldKg * pricePerKg;
        double gross = revenue - directCosts;
        double total = directCosts + overheadCosts;
        double net = revenue - total;
        double perKg = producedKg > 0 ? total / producedKg : Double.NaN;
        double margin = revenue > 0 ? net / revenue * 100.0 : Double.NaN;
        return new Result(total, revenue, gross, net, perKg, margin);
    }

    /** Break-even price per kg for the produced quantity. */
    public static double breakEvenPrice(double totalCost, double producedKg) {
        SpacingCalculator.requirePositive(producedKg, "producedKg");
        return totalCost / producedKg;
    }
}
