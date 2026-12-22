package com.vgi.feature.pests;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.vgi.R;
import com.vgi.core.ui.Ui;
import com.vgi.domain.models.PlantProblem;
import com.vgi.domain.usecases.ProblemLibrary;

import java.util.List;

/** Rows and the detail sheet for library entries, shared by the pest screens. */
final class ProblemViews {
    private ProblemViews() { }

    static int icon(PlantProblem.Type t) {
        switch (t) {
            case PEST: return R.drawable.ic_bug;
            case DISEASE: return R.drawable.ic_leaf;
            case DEFICIENCY: return R.drawable.ic_flask;
            default: return R.drawable.ic_sun;
        }
    }

    static int bg(PlantProblem.Type t) {
        switch (t) {
            case PEST: return R.drawable.bg_tile_red;
            case DISEASE: return R.drawable.bg_tile_purple;
            case DEFICIENCY: return R.drawable.bg_tile_gold;
            default: return R.drawable.bg_tile_teal;
        }
    }

    static View row(LinearLayout parent, int icon, int bg, String title, String subtitle, String value) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_ledger_row, parent, false);
        ImageView i = v.findViewById(R.id.row_icon);
        i.setImageResource(icon);
        i.setBackgroundResource(bg);
        ((TextView) v.findViewById(R.id.row_title)).setText(title);
        ((TextView) v.findViewById(R.id.row_subtitle)).setText(subtitle);
        ((TextView) v.findViewById(R.id.row_value)).setText(value);
        parent.addView(v);
        return v;
    }

    static TextView caption(Context c, String text) {
        TextView t = new TextView(c, null, 0, R.style.VGI_Caption);
        t.setText(text);
        t.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        return t;
    }

    static String symptoms(ProblemLibrary lib, List<String> codes) {
        StringBuilder b = new StringBuilder();
        for (String s : codes) b.append(b.length() > 0 ? "\n• " : "• ").append(lib.symptoms.get(s).label);
        return b.toString();
    }

    private static void section(LinearLayout box, String title, String text) {
        if (text == null || text.trim().isEmpty()) return;
        Context c = box.getContext();
        TextView h = new TextView(c, null, 0, R.style.VGI_Body);
        h.setText(title);
        h.setTypeface(h.getTypeface(), Typeface.BOLD);
        h.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 2));
        box.addView(h);
        TextView t = new TextView(c, null, 0, R.style.VGI_Body);
        t.setText(text.trim());
        t.setTextIsSelectable(true);
        box.addView(t);
    }

    /**
     * The full entry in a dialog.
     * @param actionLabel a button such as "Record scouting", or null for none
     */
    static void showDetail(Context c, ProblemLibrary lib, PlantProblem p, @Nullable String actionLabel, @Nullable Runnable action) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(c, 24);
        box.setPadding(pad, Ui.dp(c, 4), pad, Ui.dp(c, 8));
        TextView meta = caption(c, p.type.label() + " · " + p.cause + "\nAffects: " + p.hostsLabel());
        box.addView(meta);
        section(box, "Main signs", symptoms(lib, p.primary));
        if (!p.secondary.isEmpty()) section(box, "Other signs", symptoms(lib, p.secondary));
        section(box, p.type == PlantProblem.Type.PEST ? "Life cycle" : "How it develops", p.lifeCycle);
        section(box, "Favoured by", p.favouredBy);
        section(box, "Damage", p.damage);
        section(box, "Monitoring", p.monitoring);
        section(box, "Prevention", p.prevention);
        section(box, "Control without chemicals", p.control);
        section(box, "Chemical control", p.chemical);
        ScrollView scroll = new ScrollView(c);
        scroll.addView(box);
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(c)
                .setTitle(p.name)
                .setView(scroll)
                .setPositiveButton(R.string.ok, null);
        if (actionLabel != null && action != null) b.setNeutralButton(actionLabel, (d, w) -> action.run());
        b.show();
    }
}
