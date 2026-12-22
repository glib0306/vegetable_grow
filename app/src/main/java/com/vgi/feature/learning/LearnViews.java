package com.vgi.feature.learning;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.button.MaterialButton;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ui.Ui;
import com.vgi.domain.learning.Lesson;

/** Small view builders shared by the learning screens, which are laid out in code. */
final class LearnViews {

    private LearnViews() { }

    /** A scrolling screen; returns the column to add cards to (tag of the returned root). */
    static NestedScrollView screen(Context c) {
        NestedScrollView scroll = new NestedScrollView(c);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(c, 12);
        col.setPadding(p, p, p, p);
        scroll.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    static LinearLayout column(NestedScrollView scroll) {
        return (LinearLayout) scroll.getChildAt(0);
    }

    static LinearLayout card(LinearLayout parent) {
        LinearLayout card = (LinearLayout) LayoutInflater.from(parent.getContext()).inflate(R.layout.item_section_card, parent, false);
        parent.addView(card);
        return card;
    }

    static TextView title(LinearLayout parent, String text, int icon) {
        TextView t = new TextView(parent.getContext(), null, 0, R.style.VGI_SectionTitle);
        t.setText(text);
        if (icon != 0) {
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
            t.setCompoundDrawablePadding(Ui.dp(parent.getContext(), 10));
        }
        parent.addView(t);
        return t;
    }

    static TextView body(LinearLayout parent, String text) {
        TextView t = new TextView(parent.getContext(), null, 0, R.style.VGI_Body);
        t.setText(text);
        t.setPadding(0, Ui.dp(parent.getContext(), 6), 0, 0);
        t.setLineSpacing(0, 1.15f);
        parent.addView(t);
        return t;
    }

    static TextView caption(LinearLayout parent, String text) {
        TextView t = Ui.caption(parent.getContext(), text);
        parent.addView(t);
        return t;
    }

    static MaterialButton button(LinearLayout parent, String text, boolean filled, View.OnClickListener click) {
        Context c = parent.getContext();
        MaterialButton b = filled ? new MaterialButton(c)
                : new MaterialButton(c, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 8);
        parent.addView(b, lp);
        return b;
    }

    static int icon(Lesson l) {
        switch (l.exercise) {
            case SOIL_TEST: case FERTILIZER_APPLIED: return R.drawable.ic_flask;
            case WATERING: return R.drawable.ic_drop;
            case RESERVOIR_EVENT: return R.drawable.ic_flask;
            case SCOUTING: return R.drawable.ic_bug;
            case HARVEST: return R.drawable.ic_box;
            case OBSERVATION: return R.drawable.ic_trend;
            default: return R.drawable.ic_leaf;
        }
    }

    static int tile(Lesson l) {
        switch (l.exercise) {
            case SOIL_TEST: return R.drawable.bg_tile_gold;
            case FERTILIZER_APPLIED: return R.drawable.bg_tile_green;
            case WATERING: case RESERVOIR_EVENT: return R.drawable.bg_tile_blue;
            case SCOUTING: return R.drawable.bg_tile_red;
            case HARVEST: return R.drawable.bg_tile_gold;
            case OBSERVATION: return R.drawable.bg_tile_purple;
            default: return R.drawable.bg_tile_teal;
        }
    }

    /** Opens the screen where the exercise is done. */
    static void openExercise(MainActivity main, Lesson.Exercise e) {
        switch (e) {
            case SOIL_TEST: case FERTILIZER_APPLIED:
                main.push(new com.vgi.feature.soil.SoilFragment(), main.getString(R.string.title_soil));
                break;
            case WATERING:
                main.push(new com.vgi.feature.water.WaterFragment(), main.getString(R.string.title_water));
                break;
            case RESERVOIR_EVENT:
                main.push(new com.vgi.feature.hydro.HydroFragment(), main.getString(R.string.title_hydro));
                break;
            case SCOUTING:
                main.push(new com.vgi.feature.pests.PestsFragment(), main.getString(R.string.title_pests));
                break;
            case HARVEST:
                main.push(new com.vgi.feature.harvest.HarvestFragment(), main.getString(R.string.title_harvest));
                break;
            default:
                // Batches are planted from a location, and observations are added from a batch: both start in Farm.
                main.selectTab(R.id.nav_locations);
        }
    }
}
