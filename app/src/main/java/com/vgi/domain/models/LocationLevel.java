package com.vgi.domain.models;

/** Universal location hierarchy, SRS 3.3. */
public enum LocationLevel {
    ORGANIZATION, FACILITY, CULTIVATION_SITE, GROWING_ZONE, GROWING_UNIT;

    public static LocationLevel fromCode(String code) {
        for (LocationLevel l : values()) if (l.name().equals(code)) return l;
        return CULTIVATION_SITE;
    }
}
