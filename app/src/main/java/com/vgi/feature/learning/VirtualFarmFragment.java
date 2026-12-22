package com.vgi.feature.learning;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.learning.FarmGame;
import com.vgi.domain.learning.Lesson;
import com.vgi.domain.learning.Lessons;
import com.vgi.domain.learning.VirtualFarm;
import com.vgi.domain.learning.VirtualFarm.Action;

/** FR-031 playing one virtual farm. Every action is saved at once, so a game can be left and resumed. */
public class VirtualFarmFragment extends Fragment {

    private static final String ARG = "game";

    public static VirtualFarmFragment of(long id) {
        VirtualFarmFragment f = new VirtualFarmFragment();
        Bundle b = new Bundle();
        b.putLong(ARG, id);
        f.setArguments(b);
        return f;
    }

    private NestedScrollView root;
    private VgiRepository repo;
    private FarmGame game;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = LearnViews.screen(requireContext());
        repo = ServiceLocator.repository(requireContext());
        repo.loadFarmGame(requireArguments().getLong(ARG), new VgiRepository.Callback<FarmGame>() {
            @Override public void onResult(FarmGame g) {
                if (root == null) return;
                if (g == null) {
                    LearnViews.caption(LearnViews.column(root), "This farm no longer exists.");
                    return;
                }
                game = g;
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void play(Action a, int times) {
        VirtualFarm f = game.farm;
        int logBefore = f.log.size();
        String refused = null;
        StringBuilder done = new StringBuilder(game.actions);
        for (int i = 0; i < times; i++) {
            boolean wasMature = f.maturityDay >= 0;
            refused = f.apply(a);
            if (refused != null) break;
            done.append(done.length() > 0 ? " " : "").append(a.code);
            // A multi-day skip stops when something needs attention.
            if (a == Action.NEXT_DAY && times > 1 && (f.water < 25 || (!wasMature && f.maturityDay >= 0)
                    || f.status != VirtualFarm.Status.GROWING)) break;
        }
        game.actions = done.toString();
        if (refused != null && f.log.size() == logBefore) {
            toast(refused);
            return;
        }
        repo.saveFarmGame(game, new VgiRepository.Callback<Boolean>() {
            @Override public void onResult(Boolean value) { }
            @Override public void onError(Exception e) { toast("Not saved: " + e.getMessage()); }
        });
        bind();
        if (refused != null) toast(refused);
    }

    private void bind() {
        VirtualFarm f = game.farm;
        LinearLayout col = LearnViews.column(root);
        col.removeAllViews();

        LinearLayout status = LearnViews.card(col);
        LearnViews.title(status, "Day " + f.day + " · " + (f.status == VirtualFarm.Status.GROWING ? f.stage()
                : f.status == VirtualFarm.Status.HARVESTED ? "Harvested" : "Crop lost"), R.drawable.ic_leaf);
        LearnViews.caption(status, game.cropName + " · " + game.environment.getDisplayName() + " · "
                + Formats.compact(game.areaM2, 1) + " m² · average " + Formats.compact(game.meanTempC, 1) + " °C");
        LinearProgressIndicator bar = new LinearProgressIndicator(requireContext());
        bar.setMax(100);
        bar.setProgressCompat((int) Math.min(100, Math.round(f.fraction() * 100)), false);
        status.addView(bar);
        LearnViews.caption(status, "Development " + Math.min(100, Math.round(f.fraction() * 100)) + " % to harvest · today "
                + Formats.compact(f.todayTempC, 1) + " °C" + (f.rainMm > 0 ? ", rain " + Formats.compact(f.rainMm, 0) + " mm" : "")
                + (f.preHarvestWait() > 0 ? " · no harvest for " + f.preHarvestWait() + " more day(s) after spraying" : ""));

        LinearLayout gauges = LearnViews.card(col);
        LearnViews.title(gauges, "Your Plot", R.drawable.ic_grid);
        Ui.kv(gauges, R.drawable.ic_drop, "Soil water", Math.round(f.water) + " %" + (f.water < 40 ? " · dry" : f.water > 95 ? " · wet" : ""));
        Ui.kv(gauges, R.drawable.ic_flask, "Nitrogen", Math.round(f.nitrogen) + " %" + (f.nitrogen < 40 ? " · low" : ""));
        Ui.kv(gauges, R.drawable.ic_leaf, "Crop health", Math.round(f.health) + " %");
        Ui.kv(gauges, R.drawable.ic_bug, "Pests", f.lastScoutDay < 0 ? "not scouted yet"
                : VirtualFarm.pestWord(f.scoutedPests) + " (day " + f.lastScoutDay + ")");
        Ui.kv(gauges, R.drawable.ic_coins, "Credits spent", Formats.compact(f.spent, 1));
        LearnViews.caption(gauges, "Pest pressure is only known when you scout. Health is the share of the full yield "
                + "the crop can still give.");

        if (f.status == VirtualFarm.Status.GROWING) {
            LinearLayout actions = LearnViews.card(col);
            LearnViews.title(actions, "Today's Work", R.drawable.ic_tools);
            buttons(actions, new String[]{"Water", "Feed", "Scout"}, new Action[]{Action.WATER, Action.FERTILIZE, Action.SCOUT});
            buttons(actions, new String[]{"Natural enemies", "Spray", "Harvest"},
                    new Action[]{Action.BIOCONTROL, Action.SPRAY, Action.HARVEST});
            LearnViews.button(actions, "Next day", true, v -> play(Action.NEXT_DAY, 1));
            LearnViews.button(actions, "Skip up to 7 days", false, v -> play(Action.NEXT_DAY, 7));
            LearnViews.caption(actions, "Costs in credits: water by the litre, a feed " + "0.3, natural enemies 0.4 and a "
                    + "spray 0.2 per m². Skipping stops early if the soil gets very dry or the crop becomes ready.");
        } else {
            result(col, f);
        }

        LinearLayout log = LearnViews.card(col);
        LearnViews.title(log, "Diary", R.drawable.ic_calendar);
        int from = Math.max(0, f.log.size() - 12);
        for (int i = f.log.size() - 1; i >= from; i--) LearnViews.caption(log, f.log.get(i));
    }

    private void buttons(LinearLayout parent, String[] labels, Action[] actions) {
        LinearLayout row = new LinearLayout(requireContext());
        for (int i = 0; i < labels.length; i++) {
            Action a = actions[i];
            MaterialButton b = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            b.setText(labels[i]);
            b.setAllCaps(false);
            b.setMaxLines(2);
            b.setPadding(4, b.getPaddingTop(), 4, b.getPaddingBottom());
            b.setOnClickListener(v -> play(a, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) lp.setMarginStart(Ui.dp(requireContext(), 6));
            row.addView(b, lp);
        }
        parent.addView(row);
    }

    private void result(LinearLayout col, VirtualFarm f) {
        VirtualFarm.Score s = f.score();
        LinearLayout card = LearnViews.card(col);
        LearnViews.title(card, "Score " + s.total + " of 100", R.drawable.ic_check);
        Ui.kv(card, R.drawable.ic_leaf, "Yield (health at harvest)", s.yield + " / 50");
        Ui.kv(card, R.drawable.ic_drop, "Water kept in the good range", s.water + " / 20");
        Ui.kv(card, R.drawable.ic_bug, "Pest management (IPM)", s.ipm + " / 15");
        Ui.kv(card, R.drawable.ic_coins, "Profit margin", s.economics + " / 15");
        LearnViews.caption(card, "Harvest " + Formats.compact(f.harvestKg, 1) + " kg · sales " + Formats.compact(f.revenue, 1)
                + " · costs " + Formats.compact(f.spent, 1) + " · profit " + Formats.compact(s.profit, 1) + " credits · "
                + Formats.compact(f.waterLitres, 0) + " L of water · " + f.sprays + " spray(s), " + f.biocontrols
                + " natural-enemy release(s), " + f.blindTreatments + " treatment(s) without scouting first.");

        LinearLayout learn = LearnViews.card(col);
        LearnViews.title(learn, "Lessons to Revisit", R.drawable.ic_school);
        boolean any = false;
        if (s.water < 14) any |= lessonLink(learn, "IRRIGATION", "Water was often too low or too high.");
        if (f.feeds == 0 || f.nitrogen < 20 || s.yield < 35) any |= lessonLink(learn, "FERTILIZER", "Nitrogen ran short or a feed burned roots.");
        if (s.ipm < 10) any |= lessonLink(learn, "PESTS", "Sprays or treatments without scouting cost IPM points.");
        if (f.status == VirtualFarm.Status.FAILED || (f.maturityDay >= 0 && f.day - f.maturityDay > VirtualFarm.HARVEST_WINDOW_DAYS)) {
            any |= lessonLink(learn, "HARVEST", "The crop was lost or picked late.");
        }
        if (!any) LearnViews.caption(learn, "Well managed. Try a harder setting: another crop, a hotter or colder season, or a container.");
    }

    private boolean lessonLink(LinearLayout parent, String code, String why) {
        Lesson l = Lessons.find(code);
        View row = Ui.row(parent, LearnViews.icon(l), LearnViews.tile(l), l.title, why, "");
        row.setOnClickListener(v -> ((MainActivity) requireActivity()).push(LessonFragment.of(code), l.title));
        return true;
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
