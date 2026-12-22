package com.vgi.feature.locations;

import com.vgi.R;
import com.vgi.domain.models.EnvironmentType;

/** Icon and tile colour for each cultivation environment. */
public final class EnvStyle {
    private EnvStyle() { }

    public static int icon(EnvironmentType t) {
        switch (t) {
            case GREENHOUSE: return R.drawable.ic_greenhouse;
            case APARTMENT_BALCONY: return R.drawable.ic_grid;
            case ROOFTOP_GARDEN: return R.drawable.ic_sun;
            case INDOOR_GARDEN: return R.drawable.ic_home;
            case VERTICAL_FARM: return R.drawable.ic_chart;
            case HYDROPONICS: return R.drawable.ic_drop;
            case AEROPONICS: return R.drawable.ic_flask;
            case CONTAINER_GARDEN: return R.drawable.ic_box;
            case RESEARCH_FACILITY: return R.drawable.ic_school;
            default: return R.drawable.ic_barn;
        }
    }

    public static int tile(EnvironmentType t) {
        switch (t) {
            case GREENHOUSE: case VERTICAL_FARM: return R.drawable.bg_tile_teal;
            case APARTMENT_BALCONY: case HYDROPONICS: case RESEARCH_FACILITY: return R.drawable.bg_tile_blue;
            case ROOFTOP_GARDEN: return R.drawable.bg_tile_gold;
            case INDOOR_GARDEN: case AEROPONICS: return R.drawable.bg_tile_purple;
            case CONTAINER_GARDEN: return R.drawable.bg_tile_red;
            default: return R.drawable.bg_tile_green;
        }
    }
}
