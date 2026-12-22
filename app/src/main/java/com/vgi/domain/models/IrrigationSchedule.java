package com.vgi.domain.models;

/** A repeating watering plan for a location (FR-021 irrigation schedules). */
public class IrrigationSchedule {
    public long id;
    public long locationId;
    public IrrigationMethod method = IrrigationMethod.MANUAL;
    public int intervalDays = 1;
    public double litres;
    /** First day it is due. */
    public long startDay;
    /** Day it was last marked done, or null. */
    public Long lastDoneDay;
    public boolean active = true;
    public String notes;

    /** Next day it is due: the start day until first done, then the last done day plus the interval. */
    public long dueDay() {
        return lastDoneDay == null ? startDay : lastDoneDay + intervalDays;
    }

    public String intervalLabel() {
        return intervalDays == 1 ? "Every day" : "Every " + intervalDays + " days";
    }
}
