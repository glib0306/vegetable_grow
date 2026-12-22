package com.vgi.domain.models;

/** One look at a sowing (FR-016 seedling development): seedlings up, size and quality. */
public class SeedlingCheck {
    public static final String[] QUALITY = {"", "Poor", "Weak", "Fair", "Good", "Excellent"};
    public static final String[] QUALITY_HINT = {"",
            "Poor: many damped off, yellow or badly stretched",
            "Weak: thin, pale or leggy",
            "Fair: uneven, some leggy",
            "Good: sturdy and green, a few uneven",
            "Excellent: sturdy, dark green, even, roots fill the cell"};

    public long id;
    public long sowingId;
    public long day;
    public int germinated;
    /** True leaves on a typical seedling, -1 when not recorded. */
    public int trueLeaves = -1;
    public double heightCm = Double.NaN;
    /** 1–5, 0 when not scored. */
    public int quality;
    public String notes;
}
