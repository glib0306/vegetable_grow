package com.vgi.domain.models;

public class Location {
    public long id;
    public Long parentId;
    public LocationLevel level;
    public EnvironmentType environment;
    public String name;
    /** Usable growing area in square metres (always stored metric). */
    public double areaM2;
    public String notes;

    public Location() { }

    public Location(String name, EnvironmentType environment, LocationLevel level, double areaM2) {
        this.name = name;
        this.environment = environment;
        this.level = level;
        this.areaM2 = areaM2;
    }
}
