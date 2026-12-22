package com.vgi.domain.usecases;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * FR-015 companion planting and intercropping among the app's 30 crops. Each pair says why: a shared
 * pest or disease is a real reason to keep crops apart; most "good companion" pairs are tradition, with
 * little trial evidence, and are labelled that way.
 */
public final class Companions {

    public enum Strength { EVIDENCE, TRADITION }

    public static final class Pair {
        public final String a, b;
        public final boolean good;
        public final Strength strength;
        public final String why;
        /** True when the two also suit intercropping: different heights, depths or speeds share space well. */
        public final boolean intercrop;

        Pair(String a, String b, boolean good, Strength strength, boolean intercrop, String why) {
            this.a = a;
            this.b = b;
            this.good = good;
            this.strength = strength;
            this.intercrop = intercrop;
            this.why = why;
        }

        public String other(String crop) {
            return a.equalsIgnoreCase(crop) ? b : a;
        }
    }

    public static final List<Pair> PAIRS = Arrays.asList(
            // Kept apart for a reason: shared pests and diseases.
            bad("Tomato", "Potato", Strength.EVIDENCE, "same family: they share late blight and potato or tomato pests"),
            bad("Cherry tomato", "Potato", Strength.EVIDENCE, "same family: they share late blight"),
            bad("Eggplant", "Potato", Strength.EVIDENCE, "same family: they share Colorado potato beetle and wilts"),
            bad("Sweet corn", "Tomato", Strength.EVIDENCE, "the corn earworm also attacks tomato fruit (tomato fruitworm)"),
            bad("Cucumber", "Potato", Strength.TRADITION, "said to increase blight on potato; both are heavy feeders"),
            bad("Garden pea", "Onion", Strength.TRADITION, "onions are said to stunt peas"),
            bad("Garden pea", "Garlic", Strength.TRADITION, "garlic is said to stunt peas"),
            bad("Bush bean", "Onion", Strength.TRADITION, "onions are said to stunt beans"),
            bad("Bush bean", "Garlic", Strength.TRADITION, "garlic is said to stunt beans"),
            bad("Cabbage", "Tomato", Strength.TRADITION, "said to stunt each other; both are heavy feeders"),
            // Good companions and intercrops.
            good("Tomato", "Basil", false, "a classic pairing; basil is said to deter some pests and fills the space below"),
            good("Sweet pepper", "Basil", false, "basil fills the space below and suits the same warm conditions"),
            good("Sweet corn", "Bush bean", true, "\"three sisters\": the beans fix nitrogen beside the corn"),
            good("Sweet corn", "Pumpkin", true, "\"three sisters\": the vines shade the soil and keep weeds down under the corn"),
            good("Bush bean", "Pumpkin", true, "\"three sisters\": nitrogen from the beans, ground cover from the pumpkin"),
            good("Sweet corn", "Cucumber", true, "the corn gives light shade and the cucumbers cover the ground"),
            good("Carrot", "Onion", true, "onion scent is said to confuse carrot fly; their roots sit at different depths"),
            good("Carrot", "Radish", true, "radishes come up fast and mark the slow carrot rows, and are pulled before carrots need the space"),
            good("Lettuce", "Radish", true, "both quick and shallow; radishes are harvested before the lettuce spreads"),
            good("Lettuce", "Carrot", true, "shallow lettuce and deep carrots use different soil layers"),
            good("Lettuce", "Sweet corn", true, "lettuce grows in the corn's light shade, which slows bolting"),
            good("Spinach", "Radish", true, "quick crops that share a row and are cleared before the other needs room"),
            good("Beetroot", "Onion", true, "different shapes and depths; a traditional row pairing"),
            good("Beetroot", "Lettuce", true, "quick lettuce between slower beetroot"),
            good("Cabbage", "Onion", false, "onion scent is said to deter some cabbage pests"),
            good("Kale", "Garlic", false, "garlic scent is said to deter aphids"),
            good("Garden pea", "Carrot", true, "peas climb, carrots grow below; peas add nitrogen"),
            good("Garden pea", "Radish", true, "quick radishes between pea rows"),
            good("Bush bean", "Carrot", true, "beans add nitrogen; different root depths"),
            good("Eggplant", "Bush bean", false, "beans add nitrogen; a traditional pairing"),
            good("Cucumber", "Radish", true, "radishes between young cucumbers are pulled before the vines spread"),
            good("Swiss chard", "Onion", true, "different shapes; a traditional pairing"),
            good("Celery", "Bush bean", false, "a traditional pairing; celery likes the moist, shaded soil under beans"),
            good("Potato", "Bush bean", false, "beans add nitrogen; said to deter Colorado potato beetle (weak evidence)")
    );

    private static Pair bad(String a, String b, Strength s, String why) {
        return new Pair(a, b, false, s, false, why);
    }

    private static Pair good(String a, String b, boolean intercrop, String why) {
        return new Pair(a, b, true, Strength.TRADITION, intercrop, why);
    }

    /** Pairs involving {@code crop}: avoids first, then companions. */
    public static List<Pair> forCrop(String crop) {
        List<Pair> bad = new ArrayList<>(), good = new ArrayList<>();
        String c = crop == null ? "" : crop.toLowerCase(Locale.ROOT);
        for (Pair p : PAIRS) {
            if (p.a.toLowerCase(Locale.ROOT).equals(c) || p.b.toLowerCase(Locale.ROOT).equals(c)) (p.good ? good : bad).add(p);
        }
        bad.addAll(good);
        return bad;
    }

    /** The pair for two crops, or null when nothing is recorded. */
    public static Pair between(String a, String b) {
        for (Pair p : PAIRS) {
            if ((p.a.equalsIgnoreCase(a) && p.b.equalsIgnoreCase(b)) || (p.a.equalsIgnoreCase(b) && p.b.equalsIgnoreCase(a))) return p;
        }
        return null;
    }
}
