package com.vgi.domain.learning;

import com.vgi.domain.models.EnvironmentType;

/** FR-031 a saved virtual-farm game: its setup and the actions played so far. */
public class FarmGame {
    public long id;
    public long speciesId;
    public String cropName;
    public EnvironmentType environment;
    public double areaM2;
    public double meanTempC;
    public double pricePerKg;
    public long seed;
    public String actions = "";
    public VirtualFarm.Status status = VirtualFarm.Status.GROWING;
    public int day;
    /** Null until the game ends. */
    public Integer score;
    public long updatedAt;
    /** The replayed game, filled when one game is loaded. */
    public VirtualFarm farm;
}
