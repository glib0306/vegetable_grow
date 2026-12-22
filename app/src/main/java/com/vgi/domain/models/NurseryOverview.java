package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Everything the Nursery screen shows. */
public class NurseryOverview {
    public List<SeedLot> lots = new ArrayList<>();
    /** Growing first, then by sowing day, newest first. */
    public List<Sowing> sowings = new ArrayList<>();
    public List<Location> locations = new ArrayList<>();
    public List<VegetableSpecies> species = new ArrayList<>();
    /** Newest air temperature and humidity logged at each location where seedlings are kept. */
    public Map<Long, Map<EnvMetric, EnvReading>> conditions = new HashMap<>();
}
