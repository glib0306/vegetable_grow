package com.vgi.domain.report;

/** Date filter for harvest and economic reports, in epoch days (inclusive). */
public enum ReportPeriod {
    ALL_TIME("All time"),
    LAST_30_DAYS("Last 30 days"),
    LAST_90_DAYS("Last 90 days"),
    THIS_YEAR("This calendar year");

    private final String label;

    ReportPeriod(String label) { this.label = label; }

    public String label() { return label; }

    /** First day included, given today's epoch day. */
    public long fromDay(long today) {
        switch (this) {
            case LAST_30_DAYS: return today - 29;
            case LAST_90_DAYS: return today - 89;
            case THIS_YEAR: {
                // java.time needs API 26; minSdk is 24, so use a UTC calendar.
                java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
                c.clear();
                c.setTimeInMillis(today * 86_400_000L);
                int year = c.get(java.util.Calendar.YEAR);
                c.clear();
                c.set(year, java.util.Calendar.JANUARY, 1);
                return Math.floorDiv(c.getTimeInMillis(), 86_400_000L);
            }
            default: return Long.MIN_VALUE / 2;
        }
    }

    public boolean includes(long day, long today) {
        return day >= fromDay(today) && day <= today;
    }
}
