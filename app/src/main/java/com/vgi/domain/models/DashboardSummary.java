package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

public class DashboardSummary {
    public int locationCount;
    public double totalAreaM2;
    public int speciesCount;
    public int activeBatchCount;
    public int environmentCount;
    public double totalExpenses;
    public double totalRevenue;
    public final List<PlantingBatch> upcomingHarvests = new ArrayList<>();
}
