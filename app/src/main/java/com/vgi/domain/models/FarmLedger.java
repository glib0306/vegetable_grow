package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/** Totals and recent records for the Harvest & Sales screen. */
public class FarmLedger {
    public double harvestedKg;
    public double rejectedKg;
    public double soldKg;
    public double revenue;
    /** Indexed by ExpenseCategory.ordinal(). */
    public final double[] expensesByCategory = new double[ExpenseCategory.values().length];
    /** Every batch that is still active or has produce recorded against it. */
    public final List<PlantingBatch> batches = new ArrayList<>();
    public final List<LedgerEntry> recent = new ArrayList<>();

    public double marketableKg() { return harvestedKg - rejectedKg; }

    public double totalExpenses() {
        double t = 0;
        for (double v : expensesByCategory) t += v;
        return t;
    }

    public double net() { return revenue - totalExpenses(); }

    /** Expenses folded into the four cost groups the profitability calculator uses. */
    public double expenses(ExpenseCategory... cats) {
        double t = 0;
        for (ExpenseCategory c : cats) t += expensesByCategory[c.ordinal()];
        return t;
    }
}
