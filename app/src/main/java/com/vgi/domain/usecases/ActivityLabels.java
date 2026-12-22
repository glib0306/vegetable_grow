package com.vgi.domain.usecases;

import java.util.Locale;

/** FR-035 a readable description of a saved change, from the name of the repository method that made it. */
public final class ActivityLabels {

    private ActivityLabels() { }

    /** "addSoilTest" → "Added soil test", "deleteReservoirEvent" → "Deleted reservoir event". */
    public static String label(String method) {
        if (method == null || method.isEmpty()) return "Changed records";
        String words = method.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT);
        int space = words.indexOf(' ');
        String verb = space < 0 ? words : words.substring(0, space), rest = space < 0 ? "" : words.substring(space);
        String past;
        switch (verb) {
            case "add": past = "added"; break;
            case "delete": past = "deleted"; break;
            case "record": past = "recorded"; break;
            case "save": past = "saved"; break;
            case "set": past = "changed"; break;
            case "complete": past = "completed"; break;
            case "end": past = "ended"; break;
            case "close": past = "closed"; break;
            case "transplant": past = "transplanted from the nursery"; break;
            case "plant": past = "planted"; break;
            case "import": past = "imported"; break;
            case "create": past = "created"; break;
            case "update": past = "updated"; break;
            case "remove": past = "removed"; break;
            case "sign": past = "signed"; break;
            default: past = verb;
        }
        String s = past + rest;
        s = s.replace("from plan", "a batch from the plan").replace(" et0", " ET₀");
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
