package com.vgi.domain.models;

/** Expense categories stored in expenses.category by name(). */
public enum ExpenseCategory {
    SEEDS("Seeds & plants"),
    NUTRIENTS("Nutrients & fertilizer"),
    WATER("Water"),
    ENERGY("Energy"),
    LABOUR("Labour"),
    EQUIPMENT("Equipment & materials"),
    OTHER("Other");

    private final String label;

    ExpenseCategory(String label) { this.label = label; }

    public String label() { return label; }

    /** Unknown or missing codes count as OTHER, so old or edited rows never break the screen. */
    public static ExpenseCategory fromCode(String code) {
        if (code != null) {
            for (ExpenseCategory c : values()) if (c.name().equals(code)) return c;
        }
        return OTHER;
    }
}
