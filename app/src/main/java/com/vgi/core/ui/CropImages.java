package com.vgi.core.ui;

import com.vgi.R;

import java.util.Locale;

/** Maps species to the bundled crop photos. Returns 0 when no photo exists. */
public final class CropImages {
    private CropImages() { }

    public static int forName(String commonName) {
        if (commonName == null) return 0;
        String n = commonName.toLowerCase(Locale.ROOT);
        if (n.contains("lettuce")) return R.drawable.crop_lettuce;
        if (n.contains("tomato")) return R.drawable.crop_tomato;
        if (n.contains("cucumber")) return R.drawable.crop_cucumber;
        if (n.contains("sweet pepper")) return R.drawable.crop_bell_pepper;
        if (n.contains("cabbage")) return R.drawable.crop_cabbage;
        if (n.contains("carrot")) return R.drawable.crop_carrot;
        if (n.contains("spinach")) return R.drawable.crop_spinach;
        if (n.equals("onion")) return R.drawable.crop_onion;
        if (n.contains("broccoli")) return R.drawable.crop_broccoli;
        return 0;
    }

    /** Tile colour for a crop category, used where there is no photo. */
    public static int tileFor(String category) {
        if (category == null) return R.drawable.bg_tile_green;
        switch (category) {
            case "Fruit": return R.drawable.bg_tile_red;
            case "Root": case "Tuber": return R.drawable.bg_tile_gold;
            case "Bulb": return R.drawable.bg_tile_purple;
            case "Legume": case "Grain": return R.drawable.bg_tile_teal;
            case "Herb": case "Flower": case "Stem": return R.drawable.bg_tile_blue;
            default: return R.drawable.bg_tile_green;
        }
    }
}
