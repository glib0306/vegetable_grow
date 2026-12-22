package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Everything the Hydroponics screen shows. */
public class HydroOverview {
    public List<HydroSystem> systems = new ArrayList<>();
    /** Events per system, newest first. */
    public Map<Long, List<ReservoirEvent>> events = new HashMap<>();
    /** Newest pH, EC, water temperature and level logged at each system's location. */
    public Map<Long, Map<EnvMetric, EnvReading>> readings = new HashMap<>();
    public List<Location> locations = new ArrayList<>();
}
