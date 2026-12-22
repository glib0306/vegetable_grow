package com.vgi.domain.usecases;

/**
 * Validation for harvest, sale and expense records (FR-027 to FR-029). Each method returns
 * null when the record is acceptable, otherwise a message for the user.
 */
public final class LedgerRules {
    /** Small tolerance so 0.1 + 0.2 kg style rounding never blocks a legitimate sale. */
    private static final double EPS = 1e-6;

    private LedgerRules() { }

    public static String harvest(double quantityKg, double rejectedKg, long day, long plantingDay, long today) {
        if (Double.isNaN(quantityKg) || quantityKg <= 0) return "Enter the harvested weight in kg.";
        if (Double.isNaN(rejectedKg) || rejectedKg < 0) return "Rejected weight cannot be negative.";
        if (rejectedKg > quantityKg + EPS) return "Rejected weight cannot be more than the harvested weight.";
        if (day > today) return "The harvest date cannot be in the future.";
        if (day < plantingDay) return "The harvest date is before this batch was planted.";
        return null;
    }

    /**
     * @param availableKg unsold marketable produce of the linked batch, or NaN when the sale is
     *                    not linked to a batch (for example produce bought in or from before VGI).
     */
    public static String sale(double quantityKg, double pricePerKg, long day, long today, double availableKg) {
        if (Double.isNaN(quantityKg) || quantityKg <= 0) return "Enter the quantity sold in kg.";
        if (Double.isNaN(pricePerKg) || pricePerKg < 0) return "Enter a price per kg of 0 or more.";
        if (day > today) return "The sale date cannot be in the future.";
        if (!Double.isNaN(availableKg) && quantityKg > availableKg + EPS) {
            return String.format(java.util.Locale.US,
                    "Only %.2f kg of this batch is harvested and unsold.", Math.max(0, availableKg));
        }
        return null;
    }

    public static String expense(double amount, long day, long today) {
        if (Double.isNaN(amount) || amount <= 0) return "Enter an amount greater than 0.";
        if (day > today) return "The expense date cannot be in the future.";
        return null;
    }

    /**
     * Deleting a harvest must not leave a batch with more sold than harvested.
     * @return null if the delete is allowed.
     */
    public static String deleteHarvest(double batchMarketableKg, double harvestMarketableKg, double batchSoldKg) {
        if (batchSoldKg > batchMarketableKg - harvestMarketableKg + EPS) {
            return "Sales of this batch depend on this harvest. Delete those sales first.";
        }
        return null;
    }
}
