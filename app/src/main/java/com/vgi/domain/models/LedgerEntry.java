package com.vgi.domain.models;

/** One harvest, sale or expense row, shaped for display in the records list. */
public class LedgerEntry {
    public enum Kind { HARVEST, SALE, EXPENSE }

    public Kind kind;
    public long id;
    public long epochDay;
    /** Crop name for harvests and sales; category code for expenses. */
    public String title;
    /** Location name, if any. */
    public String place;
    public String note;
    public String grade;
    public double quantityKg;
    public double rejectedKg;
    /** Money: sale value or expense amount. Zero for harvests. */
    public double amount;
}
