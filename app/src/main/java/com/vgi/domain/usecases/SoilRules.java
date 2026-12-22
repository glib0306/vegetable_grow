package com.vgi.domain.usecases;

import com.vgi.domain.models.GrowingMedium;
import com.vgi.domain.models.SoilOverview;
import com.vgi.domain.models.SoilTest;
import com.vgi.domain.models.SoilTexture;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Soil and growing-media rules (FR-019): validation, USDA texture classification and plain-language
 * findings. Thresholds are general guides; a lab report for the same sample takes precedence.
 */
public final class SoilRules {
    private SoilRules() { }

    public enum Level { GOOD, INFO, WARN, BAD }

    public static final class Finding {
        public final Level level;
        public final String title, text;

        Finding(Level level, String title, String text) {
            this.level = level;
            this.title = title;
            this.text = text;
        }

        @Override public String toString() { return level + ": " + title + " – " + text; }
    }

    // ------------------------------------------------------------------ validation

    /** @return null when the test can be saved, otherwise a message for the user. */
    public static String validate(SoilTest t, long today) {
        if (t.day > today) return "The test date cannot be in the future.";
        int given = (Double.isNaN(t.sandPct) ? 0 : 1) + (Double.isNaN(t.siltPct) ? 0 : 1) + (Double.isNaN(t.clayPct) ? 0 : 1);
        if (given > 0) {
            if (!t.medium.isSoil()) return "Sand, silt and clay percentages apply to soil only.";
            if (given < 3) return "Enter sand, silt and clay together, or leave all three empty.";
            if (out(t.sandPct, 0, 100) || out(t.siltPct, 0, 100) || out(t.clayPct, 0, 100)) {
                return "Sand, silt and clay must each be between 0 and 100 %.";
            }
            double sum = t.sandPct + t.siltPct + t.clayPct;
            if (Math.abs(sum - 100) > 1) {
                return String.format(Locale.US, "Sand, silt and clay must add up to 100 %% (now %s %%).", trim(sum));
            }
        }
        if (t.texture != null && !t.medium.isSoil()) return "Texture classes apply to soil only.";
        if (out(t.ph, 2, 11)) return "pH must be between 2 and 11.";
        if (out(t.ec, 0, 50)) return "EC must be between 0 and 50 dS/m.";
        if (out(t.moisturePct, 0, 100)) return "Moisture must be between 0 and 100 %.";
        if (out(t.organicMatterPct, 0, 100)) return "Organic matter must be between 0 and 100 %.";
        if (out(t.nPpm, 0, 20000) || out(t.pPpm, 0, 20000) || out(t.kPpm, 0, 20000)) {
            return "Nutrient levels must be between 0 and 20,000 ppm.";
        }
        boolean any = t.texture != null || given > 0 || t.drainage != null || t.hasNutrients()
                || !Double.isNaN(t.ph) || !Double.isNaN(t.ec) || !Double.isNaN(t.moisturePct)
                || !Double.isNaN(t.organicMatterPct);
        if (!any) return "Enter at least one measurement or observation.";
        return null;
    }

    private static boolean out(double v, double min, double max) {
        return !Double.isNaN(v) && (v < min || v > max);
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }

    // ------------------------------------------------------------------ texture

    /**
     * USDA texture class from sand, silt and clay percentages (the NRCS texture-triangle rules).
     * Values are scaled to add up to exactly 100 first.
     */
    public static SoilTexture classify(double sand, double silt, double clay) {
        double sum = sand + silt + clay;
        if (!(sum > 0)) return null;
        sand = sand * 100 / sum;
        silt = silt * 100 / sum;
        clay = clay * 100 / sum;
        if (silt + 1.5 * clay < 15) return SoilTexture.SAND;
        if (silt + 2 * clay < 30) return SoilTexture.LOAMY_SAND;
        if ((clay >= 7 && clay < 20 && sand > 52) || (clay < 7 && silt < 50)) return SoilTexture.SANDY_LOAM;
        if (clay >= 7 && clay < 27 && silt >= 28 && silt < 50 && sand <= 52) return SoilTexture.LOAM;
        if ((silt >= 50 && clay >= 12 && clay < 27) || (silt >= 50 && silt < 80 && clay < 12)) return SoilTexture.SILT_LOAM;
        if (silt >= 80 && clay < 12) return SoilTexture.SILT;
        if (clay >= 20 && clay < 35 && silt < 28 && sand > 45) return SoilTexture.SANDY_CLAY_LOAM;
        if (clay >= 27 && clay < 40 && sand > 20 && sand <= 45) return SoilTexture.CLAY_LOAM;
        if (clay >= 27 && clay < 40 && sand <= 20) return SoilTexture.SILTY_CLAY_LOAM;
        if (clay >= 35 && sand > 45) return SoilTexture.SANDY_CLAY;
        if (clay >= 40 && silt >= 40) return SoilTexture.SILTY_CLAY;
        return SoilTexture.CLAY;
    }

    /** The texture to store: computed from percentages when given, otherwise the class the user chose. */
    public static SoilTexture effectiveTexture(SoilTest t) {
        return t.hasParticleSizes() ? classify(t.sandPct, t.siltPct, t.clayPct) : t.texture;
    }

    // ------------------------------------------------------------------ findings

    /** USDA soil reaction class for a pH value. */
    public static String phClass(double ph) {
        if (ph < 3.5) return "Ultra acid";
        if (ph < 4.5) return "Extremely acid";
        if (ph < 5.1) return "Very strongly acid";
        if (ph < 5.6) return "Strongly acid";
        if (ph < 6.1) return "Moderately acid";
        if (ph < 6.6) return "Slightly acid";
        if (ph < 7.4) return "Neutral";
        if (ph < 7.9) return "Slightly alkaline";
        if (ph < 8.5) return "Moderately alkaline";
        if (ph <= 9.0) return "Strongly alkaline";
        return "Very strongly alkaline";
    }

    /** USDA salinity class for soil EC measured on a saturated paste extract (dS/m). */
    public static String salinityClass(double ec) {
        if (ec < 2) return "Non-saline";
        if (ec < 4) return "Very slightly saline";
        if (ec < 8) return "Slightly saline";
        if (ec < 16) return "Moderately saline";
        return "Strongly saline";
    }

    public static List<Finding> assess(SoilTest t, List<SoilOverview.Crop> crops) {
        List<Finding> out = new ArrayList<>();
        GrowingMedium m = t.medium;

        if (!Double.isNaN(t.ph)) {
            String head = "pH " + trim1(t.ph) + (m.isSoil() ? " · " + phClass(t.ph) : "");
            List<String> low = new ArrayList<>(), high = new ArrayList<>(), ok = new ArrayList<>();
            for (SoilOverview.Crop c : crops) {
                String r = c.name + " (" + trim1(c.phMin) + "–" + trim1(c.phMax) + ")";
                if (t.ph < c.phMin) low.add(r);
                else if (t.ph > c.phMax) high.add(r);
                else ok.add(r);
            }
            if (!low.isEmpty()) {
                out.add(new Finding(Level.WARN, head + " · too acidic for " + join(low),
                        m.isSoil() ? "Raise pH with agricultural lime (calcium carbonate) or dolomite. The amount depends on the soil's buffer capacity, so follow a lab recommendation and re-test after 2–3 months."
                                : "Raise the pH of the solution or irrigation water gradually with a pH-up product and measure again."));
            }
            if (!high.isEmpty()) {
                out.add(new Finding(Level.WARN, head + " · too alkaline for " + join(high),
                        m.isSoil() ? "Lower pH with elemental sulfur or acid-forming fertilizers such as ammonium sulfate. Soil pH changes slowly; re-test after a few months."
                                : "Lower the pH gradually with a pH-down product and measure again. High pH reduces iron and manganese uptake."));
            }
            if (low.isEmpty() && high.isEmpty()) {
                if (!ok.isEmpty()) {
                    out.add(new Finding(Level.GOOD, head, "Within the range of " + join(ok) + "."));
                } else if (m.isSoil()) {
                    boolean typical = t.ph >= 6.0 && t.ph <= 7.0;
                    out.add(new Finding(typical ? Level.GOOD : Level.INFO, head, typical
                            ? "Suits most vegetables (about 6.0–7.0). No crop is growing here to compare with."
                            : "Most vegetables do best at about pH 6.0–7.0. No crop is growing here to compare with."));
                } else {
                    boolean typical = t.ph >= 5.5 && t.ph <= 6.5;
                    out.add(new Finding(typical ? Level.GOOD : Level.INFO, head, typical
                            ? "In the usual soilless range (about 5.5–6.5)."
                            : "Most crops in soilless culture take up nutrients best at about pH 5.5–6.5."));
                }
            }
        }

        if (!Double.isNaN(t.ec)) {
            String v = trim1(t.ec) + " dS/m";
            if (m.isSoil()) {
                String cls = salinityClass(t.ec);
                Level l = t.ec < 2 ? Level.GOOD : t.ec < 4 ? Level.INFO : t.ec < 8 ? Level.WARN : Level.BAD;
                out.add(new Finding(l, "EC " + v + " · " + cls, t.ec < 2
                        ? "Salinity is not a concern (classes assume a saturated-paste reading)."
                        : t.ec < 4 ? "Sensitive crops such as beans, carrots and onions may lose some yield. Water deeply to leach salts if drainage allows."
                        : "Salt will reduce yields of most vegetables. Leach with good-quality water where drainage allows, and avoid salty manures and fertilizers."));
            } else {
                Level l = t.ec < 0.5 || t.ec > 4 ? Level.WARN : Level.INFO;
                out.add(new Finding(l, "EC " + v, t.ec < 0.5
                        ? "Very low; plants may be short of nutrients."
                        : t.ec > 4 ? "High for most vegetables; risk of salt stress. Dilute or flush."
                        : "Compare with the target for your crop and growth stage; leafy crops usually need less than fruiting crops."));
            }
        }

        if (!Double.isNaN(t.organicMatterPct) && m.isSoil()) {
            double om = t.organicMatterPct;
            out.add(new Finding(om < 2 ? Level.WARN : om < 3 ? Level.INFO : Level.GOOD,
                    "Organic matter " + trim1(om) + " %",
                    om < 2 ? "Low. Work in compost or well-rotted manure and keep the soil covered to build it up."
                            : om < 3 ? "Moderate. Regular compost will improve water holding and structure."
                            : "Good for a mineral soil."));
        }

        SoilTexture tex = effectiveTexture(t);
        if (tex != null) {
            out.add(new Finding(Level.INFO, "Texture: " + tex.label(),
                    "Typical water retention " + tex.retention.toLowerCase(Locale.ROOT) + ", drainage "
                            + tex.drainage.toLowerCase(Locale.ROOT) + "."
                            + (tex == SoilTexture.SAND || tex == SoilTexture.LOAMY_SAND
                            ? " Water and feed little and often; nutrients wash out quickly." : "")
                            + (tex.drainage.contains("low") || tex.drainage.contains("Slow")
                            ? " Raised beds and organic matter help roots get air." : "")));
        } else if (m.retention != null) {
            out.add(new Finding(Level.INFO, m.label(), "Typical water retention " + m.retention.toLowerCase(Locale.ROOT)
                    + ", drainage " + m.drainage.toLowerCase(Locale.ROOT) + "."));
        }

        if ("POOR".equals(t.drainage)) {
            out.add(new Finding(Level.BAD, "Waterlogging", "Roots without air rot and take up little. Raise the bed, add coarse organic matter, check for compaction and water less."));
        } else if ("MODERATE".equals(t.drainage)) {
            out.add(new Finding(Level.INFO, "Slow drainage", "Let the surface dry between waterings and avoid working the soil when it is wet."));
        }

        if (t.hasNutrients()) {
            out.add(new Finding(Level.INFO, "Nutrient levels recorded",
                    "N, P and K readings depend on the lab or kit method, so VGI records them without judging them. Use the lab's interpretation."));
        }
        return out;
    }

    private static String join(List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) b.append(i == parts.size() - 1 ? " and " : ", ");
            b.append(parts.get(i));
        }
        return b.toString();
    }

    static String trim1(double v) {
        double r = Math.round(v * 10) / 10.0;
        return r == Math.rint(r) ? String.valueOf((long) r) : String.valueOf(r);
    }
}
