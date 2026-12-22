package com.vgi.domain.usecases;

import com.vgi.domain.models.VegetableSpecies;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * FR-005 a stage-by-stage cultivation guide for one crop. Days, temperatures, light, spacing and water
 * come from the crop's own data (water as ET₀ × Kc for the stage, FAO-56); the nutrient and management
 * notes are general guidance for the crop's type, not crop-specific research results.
 */
public final class CultivationGuide {

    public static final class Stage {
        public final String name;
        /** "Before sowing", or a day range from sowing at the crop's optimum temperature. */
        public final String when;
        public final List<String> lines = new ArrayList<>();

        Stage(String name, String when) {
            this.name = name;
            this.when = when;
        }

        Stage add(String label, String text) {
            if (text != null) lines.add(label + ": " + text);
            return this;
        }
    }

    enum Kind { FRUITING, LEGUME, LEAFY, HEAD, ROOT, BULB, TUBER }

    private CultivationGuide() { }

    static Kind kind(VegetableSpecies s) {
        String c = s.category == null ? "" : s.category;
        switch (c) {
            case "Legume": return Kind.LEGUME;
            case "Leafy": case "Herb": case "Stem": return Kind.LEAFY;
            case "Flower": return Kind.HEAD;
            case "Root": return Kind.ROOT;
            case "Bulb": return Kind.BULB;
            case "Tuber": return Kind.TUBER;
            default: return Kind.FRUITING;   // Fruit, Grain
        }
    }

    /** Crops usually sown where they grow rather than raised as transplants. */
    static boolean directSown(VegetableSpecies s, Kind k) {
        if (k == Kind.ROOT || k == Kind.TUBER || k == Kind.LEGUME) return true;
        String n = s.commonName == null ? "" : s.commonName.toLowerCase(Locale.ROOT);
        return n.contains("corn") || n.contains("spinach") || n.contains("garlic") || n.contains("pumpkin")
                || n.contains("watermelon") || n.contains("okra");
    }

    /** @param et0 reference evapotranspiration used for the water figures, mm per day */
    public static List<Stage> forCrop(VegetableSpecies s, double et0) {
        Kind k = kind(s);
        boolean direct = directSown(s, k);
        int days = Math.max(1, s.averageDaysToMaturity());
        double kcMid = s.cropCoefficientMid > 0 ? s.cropCoefficientMid : 1.0;
        String temp = n(s.tempOptLowC) + "–" + n(s.tempOptHighC) + " °C is best; growth stops below " + n(s.tempMinC)
                + " °C and heat stress starts above " + n(s.tempMaxC) + " °C";
        String light = "at least " + n(s.minLightHours) + " h of direct sun, or a daily light integral of "
                + n(s.dliMin) + " mol/m² indoors";
        List<Stage> out = new ArrayList<>();

        out.add(new Stage("Variety selection", "Before sowing")
                .add("Choose", "a variety whose days to harvest (" + s.daysToMaturityMin + "–" + s.daysToMaturityMax
                        + " for this crop) fit the frost-free or growing season, with resistance to the diseases common locally")
                .add("Place", (s.containerSuitable ? "suits containers of at least " + n(s.minContainerLitres) + " L" : "better in the ground or a large bed than in containers")
                        + (s.hydroponicSuitable ? "; also grown hydroponically" : "")));
        out.add(new Stage("Seed selection", "Before sowing")
                .add("Choose", k == Kind.TUBER ? "certified disease-free seed " + (name(s).contains("sweet") ? "roots or slips" : "tubers")
                        : k == Kind.BULB ? "firm, disease-free " + (name(s).contains("garlic") ? "cloves from large bulbs" : "sets or fresh seed")
                        : "fresh seed from a trusted supplier; note the packet's germination % and lot")
                .add("Record", "the lot in Nursery & Seeds so germination can be checked against the packet"));
        out.add(new Stage("Seed preparation", "Before sowing").add("Do", prep(s, k)));

        int germEnd = Math.max(1, (int) Math.round(0.08 * days)), vegStart = (int) Math.round(0.20 * days),
                flower = (int) Math.round(0.50 * days), fruit = (int) Math.round(0.65 * days), mature = (int) Math.round(0.90 * days);
        out.add(new Stage("Germination", "Day 0–" + germEnd)
                .add("Temperature", "keep the medium near " + n(s.tempOptLowC) + "–" + n(s.tempOptHighC) + " °C; below "
                        + n(s.tempMinC) + " °C seeds are slow and may rot")
                .add("Moisture", "evenly moist, never waterlogged: seeds need air as well as water")
                .add("Water", water(et0, 0.4))
                .add("Nutrients", "none needed; the seed carries its own reserves")
                .add("Manage", "sow about two to three times as deep as the seed is wide; mark rows and keep the surface from crusting"));
        if (!direct) {
            out.add(new Stage("Nursery", "Day " + germEnd + "–" + vegStart)
                    .add("Light", "bright light from emergence; " + light + ". Tall, pale seedlings mean too little light")
                    .add("Temperature", temp)
                    .add("Water", water(et0, 0.4) + "; water trays from below and let the surface dry between waterings")
                    .add("Nutrients", "a weak feed (about a quarter of the full rate) once the first true leaves open")
                    .add("Manage", "thin to one seedling per cell; track batches in Nursery & Seeds"));
            out.add(new Stage("Transplanting", "Day ~" + vegStart)
                    .add("When", "after a week of hardening off, with one or two true leaves and roots holding the plug")
                    .add("Spacing", n(s.inRowSpacingCm) + " cm in the row, " + n(s.rowSpacingCm) + " cm between rows")
                    .add("Manage", "plant on a cloudy day or in the evening, water in well, and shade for a day or two if hot"));
        } else {
            out.add(new Stage("Establishment", "Day " + germEnd + "–" + vegStart)
                    .add("Spacing", "thin to " + n(s.inRowSpacingCm) + " cm in the row, " + n(s.rowSpacingCm) + " cm between rows")
                    .add("Water", water(et0, 0.4))
                    .add("Manage", "keep weeds out while plants are small; they compete hardest now"));
        }

        Stage veg = new Stage(k == Kind.ROOT || k == Kind.BULB || k == Kind.TUBER ? "Leaf growth" : "Vegetative growth",
                "Day " + vegStart + "–" + (k == Kind.LEAFY ? mature : flower))
                .add("Temperature", temp)
                .add("Light", light)
                .add("Water", "about " + String.format(Locale.US, "%.1f", et0 * (0.4 + kcMid) / 2) + " rising to "
                        + String.format(Locale.US, "%.1f", et0 * kcMid) + " mm a day (L per m²) at ET₀ " + n(et0) + " mm")
                .add("Nutrients", k == Kind.LEGUME ? "little nitrogen: legumes fix their own once root nodules form; phosphorus and potassium as the soil test shows"
                        : k == Kind.LEAFY ? "steady nitrogen in split doses; leafy crops use most of it"
                        : k == Kind.ROOT || k == Kind.TUBER || k == Kind.BULB ? "moderate nitrogen only; too much gives leaves at the expense of roots"
                        : "nitrogen for leaf and stem growth, in split doses")
                .add("Manage", k == Kind.FRUITING && (name(s).contains("tomato") || name(s).contains("cucumber"))
                        ? "stake or trellis early; mulch; scout weekly for pests" : "mulch, weed and scout weekly for pests");
        out.add(veg);

        switch (k) {
            case LEAFY:
                out.add(new Stage("Harvest", "Day ~" + mature + "+")
                        .add("When", "pick outer leaves or whole heads before the plant bolts (sends up a flower stalk); heat and long days speed bolting")
                        .add("Water", water(et0, kcMid))
                        .add("Manage", "harvest in the cool morning; regular picking keeps cut-and-come-again crops producing"));
                break;
            case HEAD:
                out.add(new Stage("Head formation", "Day " + flower + "–" + mature)
                        .add("Water", water(et0, kcMid) + "; steady moisture gives firm heads")
                        .add("Nutrients", "keep nitrogen steady; boron shortage can cause hollow stems")
                        .add("Manage", name(s).contains("cauliflower") ? "fold leaves over the curd to keep it white" : "watch for caterpillars inside the head"));
                out.add(new Stage("Harvest", "Day ~" + mature + "–" + days)
                        .add("When", "while the head is tight, before the buds open or yellow"));
                break;
            case ROOT:
            case BULB:
            case TUBER:
                out.add(new Stage(k == Kind.BULB ? "Bulbing" : "Root or tuber bulking", "Day " + flower + "–" + mature)
                        .add("Water", water(et0, kcMid) + "; even watering prevents splitting and misshapen roots")
                        .add("Nutrients", "potassium supports bulking; avoid late nitrogen")
                        .add("Manage", k == Kind.TUBER ? "hill up soil so tubers are not exposed to light (they turn green)"
                                : "keep the shoulders covered and weed carefully around shallow roots"));
                out.add(new Stage("Maturity and harvest", "Day ~" + mature + "–" + days)
                        .add("When", k == Kind.BULB ? "when about half the tops have fallen over and yellowed"
                                : k == Kind.TUBER ? "after the tops die back; skins set in about two weeks"
                                : "when roots reach usable size; old roots turn woody")
                        .add("Water", water(et0, 0.8 * kcMid) + "; reduce before harvest"));
                break;
            default:
                out.add(new Stage("Flowering", "Day " + flower + "–" + fruit)
                        .add("Temperature", "flowers drop above about " + n(s.tempMaxC) + " °C and in cold nights")
                        .add("Water", water(et0, kcMid) + "; the most sensitive stage to drought")
                        .add("Nutrients", "less nitrogen, more potassium")
                        .add("Manage", k == Kind.LEGUME ? "no hand pollination needed" : name(s).contains("cucumber")
                                || name(s).contains("zucchini") || name(s).contains("pumpkin") || name(s).contains("watermelon")
                                ? "insects carry pollen between flowers; hand-pollinate under cover" : "gently shake or vibrate flowers under cover to help pollination"));
                out.add(new Stage(k == Kind.LEGUME ? "Pod fill" : "Fruiting", "Day " + fruit + "–" + mature)
                        .add("Water", water(et0, kcMid) + "; keep it even to avoid split fruit"
                                + (name(s).contains("tomato") || name(s).contains("pepper") ? " and blossom-end rot (a calcium supply problem)" : ""))
                        .add("Nutrients", "potassium for fruit size and quality")
                        .add("Manage", "pick regularly; remove damaged fruit; scout for pests"));
                out.add(new Stage("Maturity and harvest", "Day ~" + mature + "–" + days)
                        .add("When", ripeness(s, k))
                        .add("Water", water(et0, 0.8 * kcMid)));
        }

        out.add(new Stage("Post-harvest", "After harvest")
                .add("Store", storage(s, k))
                .add("Record", "weigh each harvest, including rejects, in Harvest & Sales"));
        return out;
    }

    private static String prep(VegetableSpecies s, Kind k) {
        String n = name(s);
        if (k == Kind.TUBER) return n.contains("sweet") ? "raise slips from roots in a warm place, or buy rooted slips"
                : "pre-sprout seed tubers in light, cool conditions for two to four weeks; cut large ones with two eyes per piece and let them dry";
        if (n.contains("garlic")) return "split bulbs into cloves just before planting; plant the largest";
        if (k == Kind.LEGUME) return "no soaking needed; a rhizobium inoculant helps where the crop is new to the soil";
        if (n.contains("okra") || n.contains("beet") || n.contains("chard")) return "soak seed a few hours to soften the hard coat";
        if (n.contains("carrot") || n.contains("parsnip")) return "mix fine seed with sand for even sowing";
        return "none usually needed; sow fresh seed";
    }

    private static String ripeness(VegetableSpecies s, Kind k) {
        String n = name(s);
        if (n.contains("tomato")) return "at first color for ripening indoors, or fully colored on the plant";
        if (n.contains("pepper")) return "green when full size, or left to color for sweeter fruit";
        if (n.contains("cucumber") || n.contains("zucchini")) return "young and firm; old fruit turns seedy and slows the plant";
        if (n.contains("watermelon")) return "when the tendril nearest the fruit dries and the ground spot turns yellow";
        if (n.contains("pumpkin")) return "when the rind is hard and the stem dry and corky";
        if (n.contains("corn")) return "when the silks are brown and a pressed kernel gives milky juice";
        if (k == Kind.LEGUME) return "pods well filled but still tender for fresh use";
        return "at full color and size for the variety";
    }

    private static String storage(VegetableSpecies s, Kind k) {
        String n = name(s);
        if (n.contains("sweet potato")) return "cure about a week warm (around 30 °C) and humid, then keep at 13–16 °C; never refrigerate";
        if (k == Kind.TUBER) return "cure about two weeks in the dark, then keep cool (about 4–7 °C), dark and humid; light turns them green";
        if (k == Kind.BULB) return "cure in a dry, airy place until necks are dry, then store dry and cool";
        if (n.contains("pumpkin")) return "cure the skin about 10 days warm, then keep dry at about 10–15 °C";
        if (k == Kind.FRUITING && !n.contains("corn")) return "cold below about 10 °C damages it (chilling injury): keep at about 10–13 °C and use soon";
        if (n.contains("corn") || k == Kind.LEGUME) return "cool at once to near 0 °C; sugars turn to starch within hours when warm";
        return "cool quickly and keep near 0–4 °C with high humidity";
    }

    private static String water(double et0, double kc) {
        double mm = et0 * kc;
        return "about " + String.format(Locale.US, "%.1f", mm) + " mm a day (" + String.format(Locale.US, "%.1f", mm)
                + " L per m²) at ET₀ " + n(et0) + " mm";
    }

    private static String name(VegetableSpecies s) {
        return s.commonName == null ? "" : s.commonName.toLowerCase(Locale.ROOT);
    }

    static String n(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }
}
