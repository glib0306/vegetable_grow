package com.vgi.feature.planning;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.SeasonPlan;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.Companions;
import com.vgi.domain.usecases.SeasonPlanner;

import java.text.DateFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * FR-015 season planning for one location: its monthly climate, a planting calendar for every crop,
 * succession sowings, companion and intercropping advice, and the annual plan of sowings.
 */
public class SeasonPlannerFragment extends Fragment {

    private static final String[] SECTIONS = {"Calendar", "Succession", "Companions", "Plan"};

    private NestedScrollView root;
    private LinearLayout col;
    private VgiRepository repo;
    private SeasonPlan data;
    private long locationId;
    private int section;
    private int crop = -1;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = new NestedScrollView(requireContext());
        col = new LinearLayout(requireContext());
        col.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(requireContext(), 12);
        col.setPadding(p, p, p, p);
        root.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        repo = ServiceLocator.repository(requireContext());
        if (savedInstanceState != null) {
            locationId = savedInstanceState.getLong("loc");
            section = savedInstanceState.getInt("section");
            crop = savedInstanceState.getInt("crop", -1);
        }
        load();
        return root;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("loc", locationId);
        out.putInt("section", section);
        out.putInt("crop", crop);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadSeasonPlan(locationId, new VgiRepository.Callback<SeasonPlan>() {
            @Override public void onResult(SeasonPlan o) {
                if (root == null) return;
                data = o;
                if (o.location != null) locationId = o.location.id;
                Collections.sort(o.species, (a, b) -> a.commonName.compareToIgnoreCase(b.commonName));
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    // ---------------------------------------------------------------- screen

    private void bind() {
        col.removeAllViews();
        if (data.location == null) {
            col.addView(Ui.caption(requireContext(), "Add a location in Farm first: a season plan belongs to a location."));
            return;
        }
        LinearLayout head = card();
        title(head, "Season Planner", R.drawable.ic_calendar);
        List<String> names = new ArrayList<>();
        int sel = 0;
        for (int i = 0; i < data.locations.size(); i++) {
            Location l = data.locations.get(i);
            names.add(l.name + " · " + l.environment.getDisplayName());
            if (l.id == locationId) sel = i;
        }
        AutoCompleteTextView pick = dropdown(head, "Location", names);
        pick.setText(names.get(sel), false);
        pick.setOnItemClickListener((p, v, pos, id) -> {
            locationId = data.locations.get(pos).id;
            load();
        });
        if (data.monthly == null) {
            head.addView(Ui.caption(requireContext(), "Enter this location's mean temperature for each month to plan by season. "
                    + "Use local climate normals (a weather service publishes them), or your own records. VGI has no climate data "
                    + "of its own and needs no internet."));
        } else {
            StringBuilder b = new StringBuilder("Monthly means: ");
            String[] m = months();
            for (int i = 0; i < 12; i++) b.append(i > 0 ? " · " : "").append(m[i]).append(" ").append(Formats.compact(data.monthly[i], 1));
            head.addView(Ui.caption(requireContext(), b + " °C."));
        }
        com.vgi.core.ui.EditGuard.mark(button(head, data.monthly == null ? "Enter monthly temperatures" : "Change monthly temperatures", false, v -> editClimate()));

        ChipGroup chips = new ChipGroup(requireContext());
        chips.setSingleSelection(true);
        chips.setSelectionRequired(true);
        for (int i = 0; i < SECTIONS.length; i++) {
            Chip c = Ui.chip(requireContext(), SECTIONS[i]);
            int index = i;
            chips.addView(c);
            if (i == section) c.setChecked(true);
            c.setOnCheckedChangeListener((b, checked) -> {
                if (checked && section != index) {
                    section = index;
                    bind();
                }
            });
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(requireContext(), 8);
        col.addView(chips, lp);

        switch (section) {
            case 0: calendar(); break;
            case 1: succession(); break;
            case 2: companions(); break;
            default: plan();
        }
    }

    // ---------------------------------------------------------------- calendar

    private void calendar() {
        LinearLayout card = card();
        title(card, "Planting Calendar", R.drawable.ic_calendar);
        if (data.monthly == null) {
            card.addView(Ui.caption(requireContext(), "Enter the monthly temperatures above to see when each crop can be sown here."));
            return;
        }
        card.addView(Ui.caption(requireContext(), "Each square is a sowing on the 15th of a month, starting this month. Green: it "
                + "matures. Gold: it matures but with many days above the crop's maximum. Red: cold losses or too cool to mature. "
                + "Tap a crop for dates. It assumes sowing where the crop grows; transplants raised under cover can start "
                + "earlier, and the day-to-maturity figures assume warm conditions, so it errs on the cautious side."));
        long today = Formats.todayEpochDay();
        int startMonth = SeasonPlanner.civil(today)[1];
        String[] m = months();
        LinearLayout header = new LinearLayout(requireContext());
        header.addView(cell("", 0, true), new LinearLayout.LayoutParams(Ui.dp(requireContext(), 96), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int i = 0; i < 12; i++) header.addView(cell(m[(startMonth - 1 + i) % 12].substring(0, 1), 0, true), weight());
        card.addView(header);
        for (int c = 0; c < data.species.size(); c++) {
            VegetableSpecies s = data.species.get(c);
            List<SeasonPlanner.Run> runs = SeasonPlanner.calendar(s, data.monthly, today);
            LinearLayout row = new LinearLayout(requireContext());
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(requireContext(), 3), 0, Ui.dp(requireContext(), 3));
            TextView name = new TextView(requireContext(), null, 0, R.style.VGI_Body);
            name.setText(s.commonName);
            name.setTextSize(13);
            name.setMaxLines(1);
            row.addView(name, new LinearLayout.LayoutParams(Ui.dp(requireContext(), 96), ViewGroup.LayoutParams.WRAP_CONTENT));
            int good = 0;
            for (SeasonPlanner.Run r : runs) {
                row.addView(cell("", color(r.outcome), false), weight());
                if (r.outcome == SeasonPlanner.Outcome.GOOD) good++;
            }
            int index = c;
            row.setContentDescription(s.commonName + ": " + good + " good sowing months");
            row.setOnClickListener(v -> calendarDetail(data.species.get(index), runs));
            card.addView(row);
        }
    }

    private void calendarDetail(VegetableSpecies s, List<SeasonPlanner.Run> runs) {
        StringBuilder b = new StringBuilder();
        for (SeasonPlanner.Run r : runs) {
            b.append("Sow ").append(Formats.date(r.sowDay)).append(": ");
            if (r.outcome == SeasonPlanner.Outcome.GOOD || r.outcome == SeasonPlanner.Outcome.HEAT) {
                b.append("harvest about ").append(Formats.date(r.harvestDay)).append(" (").append(r.days).append(" days)");
                if (r.reason != null) b.append("; ").append(r.reason);
            } else {
                b.append("no — ").append(r.reason);
            }
            b.append("\n");
        }
        b.append("\nFrom degree days on the monthly means; a frost or a heat wave can still change this.");
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(s.commonName + " at " + data.location.name)
                .setMessage(b.toString())
                .setPositiveButton("Plan a sowing", (d, w) -> planDialog(s, runs))
                .setNegativeButton(R.string.ok, null)
                .show();
    }

    private void planDialog(VegetableSpecies s, List<SeasonPlanner.Run> runs) {
        LinearLayout form = form();
        List<String> options = new ArrayList<>();
        List<SeasonPlanner.Run> good = new ArrayList<>();
        for (SeasonPlanner.Run r : runs) {
            if (r.outcome == SeasonPlanner.Outcome.COLD || r.outcome == SeasonPlanner.Outcome.TOO_LONG) continue;
            good.add(r);
            options.add(Formats.date(r.sowDay) + " → " + Formats.date(r.harvestDay));
        }
        if (good.isEmpty()) {
            toast(s.commonName + " has no workable sowing month here in the next year.");
            return;
        }
        int[] which = {0};
        AutoCompleteTextView when = dropdown(form, "Sowing", options);
        when.setText(options.get(0), false);
        when.setOnItemClickListener((p, v, pos, id) -> which[0] = pos);
        EditText plants = field(form, "Plants", InputType.TYPE_CLASS_NUMBER);
        plants.setText(String.valueOf(suggested(s)));
        AlertDialog d = dialog("Plan " + s.commonName, form, "Add to plan");
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double n = Formats.parse(plants.getText());
            if (Double.isNaN(n) || n < 1) {
                plants.setError("Enter how many plants.");
                return;
            }
            SeasonPlan.Planned p = planned(s, good.get(which[0]).sowDay, (int) n, null);
            List<SeasonPlan.Planned> one = new ArrayList<>();
            one.add(p);
            repo.addPlans(one, done("Added to the plan.", d));
        });
    }

    // ---------------------------------------------------------------- succession

    private long[] firstDay = {0};

    private void succession() {
        LinearLayout card = card();
        title(card, "Succession Sowing", R.drawable.ic_trend);
        if (data.monthly == null) {
            card.addView(Ui.caption(requireContext(), "Enter the monthly temperatures above first."));
            return;
        }
        card.addView(Ui.caption(requireContext(), "Sow a little every few weeks for a steady harvest instead of one glut. "
                + "Each sowing is simulated with the monthly temperatures."));
        AutoCompleteTextView pick = cropPicker(card);
        if (firstDay[0] == 0) firstDay[0] = Formats.todayEpochDay();
        TextInputLayout dl = new TextInputLayout(requireContext(), null, com.google.android.material.R.attr.textInputOutlinedStyle);
        dl.setHint("First sowing");
        TextInputEditText date = new TextInputEditText(dl.getContext());
        date.setFocusable(false);
        dl.addView(date);
        card.addView(dl);
        Ui.dateField(getChildFragmentManager(), dl, date, firstDay, true);
        EditText interval = field(card, "Days between sowings", InputType.TYPE_CLASS_NUMBER);
        interval.setText("14");
        EditText count = field(card, "Number of sowings", InputType.TYPE_CLASS_NUMBER);
        count.setText("6");
        EditText plants = field(card, "Plants per sowing", InputType.TYPE_CLASS_NUMBER);
        LinearLayout out = new LinearLayout(requireContext());
        out.setOrientation(LinearLayout.VERTICAL);
        button(card, "Show the sowings", true, v -> {
            if (crop < 0) { toast("Choose a crop."); return; }
            int iv = (int) whole(interval), n = (int) whole(count);
            String err = SeasonPlanner.validateSuccession(iv, n);
            if (err != null) { toast(err); return; }
            VegetableSpecies s = data.species.get(crop);
            if (whole(plants) < 1) plants.setText(String.valueOf(Math.max(1, suggested(s) / n)));
            showSuccession(out, s, SeasonPlanner.succession(s, data.monthly, firstDay[0], iv, n), (int) whole(plants));
        });
        card.addView(out);
        pick.setOnItemClickListener((p, v, pos, id) -> { crop = pos; out.removeAllViews(); plants.setText(""); });
    }

    private void showSuccession(LinearLayout out, VegetableSpecies s, List<SeasonPlanner.Run> runs, int plants) {
        out.removeAllViews();
        List<SeasonPlan.Planned> ok = new ArrayList<>();
        int i = 0;
        for (SeasonPlanner.Run r : runs) {
            boolean matures = r.outcome == SeasonPlanner.Outcome.GOOD || r.outcome == SeasonPlanner.Outcome.HEAT;
            Ui.row(out, R.drawable.ic_leaf, matures ? (r.outcome == SeasonPlanner.Outcome.GOOD ? R.drawable.bg_tile_green : R.drawable.bg_tile_gold)
                            : R.drawable.bg_tile_red, "Sowing " + (++i) + " · " + Formats.date(r.sowDay),
                    matures ? "Harvest about " + Formats.date(r.harvestDay) + " after " + r.days + " days" + (r.reason == null ? "" : "; " + r.reason)
                            : "Will not mature: " + r.reason, "");
            if (matures) ok.add(planned(s, r.sowDay, plants, "Succession " + i + " of " + runs.size()));
        }
        if (ok.isEmpty()) {
            out.addView(Ui.caption(requireContext(), "None of these sowings matures here. Try other dates or another crop."));
            return;
        }
        if (ok.size() >= 2) {
            long gap = ok.get(ok.size() - 1).sowDay - ok.get(0).sowDay;
            out.addView(Ui.caption(requireContext(), ok.size() + " of " + runs.size() + " sowings mature. Harvests spread over about "
                    + (gap + 7) + " days."));
        }
        com.vgi.core.ui.EditGuard.mark(button(out, "Add the " + ok.size() + " that mature to the plan (" + plants + " plants each)", false,
                v -> repo.addPlans(ok, done(ok.size() + " sowings added to the plan.", null))));
    }

    // ---------------------------------------------------------------- companions

    private void companions() {
        LinearLayout card = card();
        title(card, "Companions & Intercropping", R.drawable.ic_leaf);
        card.addView(Ui.caption(requireContext(), "Pairs marked \"shared pests or diseases\" have a known reason to keep "
                + "apart. Most good companions are tradition, with little trial evidence: use them as ideas, not rules. "
                + "Intercrops share a bed well because they differ in height, rooting depth or speed."));
        AutoCompleteTextView pick = cropPicker(card);
        LinearLayout out = new LinearLayout(requireContext());
        out.setOrientation(LinearLayout.VERTICAL);
        card.addView(out);
        Runnable show = () -> {
            out.removeAllViews();
            if (crop < 0) return;
            String name = data.species.get(crop).commonName;
            List<Companions.Pair> pairs = Companions.forCrop(name);
            if (pairs.isEmpty()) out.addView(Ui.caption(requireContext(), "Nothing recorded for " + name + "."));
            for (Companions.Pair p : pairs) {
                String tag = p.good ? (p.intercrop ? "Companion (tradition) · intercrop" : "Companion (tradition)")
                        : p.strength == Companions.Strength.EVIDENCE ? "Keep apart · shared pests or diseases" : "Keep apart · tradition";
                View row = Ui.row(out, p.good ? R.drawable.ic_check : R.drawable.ic_warning,
                        p.good ? R.drawable.bg_tile_green : p.strength == Companions.Strength.EVIDENCE ? R.drawable.bg_tile_red : R.drawable.bg_tile_gold,
                        p.other(name), tag + ": " + p.why, "");
                ((TextView) row.findViewById(R.id.row_subtitle)).setMaxLines(4);
            }
        };
        pick.setOnItemClickListener((p, v, pos, id) -> { crop = pos; show.run(); });
        show.run();
    }

    // ---------------------------------------------------------------- annual plan

    private void plan() {
        LinearLayout warn = null;
        List<String> conflicts = conflicts();
        if (!conflicts.isEmpty()) {
            warn = card();
            title(warn, "Check These", R.drawable.ic_warning);
            for (String c : conflicts) warn.addView(Ui.caption(requireContext(), c));
        }
        LinearLayout card = card();
        title(card, "Season Plan · " + data.location.name, R.drawable.ic_grid);
        if (data.plans.isEmpty()) {
            card.addView(Ui.caption(requireContext(), "Nothing planned yet. Add sowings from the Calendar or Succession."));
            return;
        }
        String[] m = months();
        int lastMonth = -1, lastYear = -1;
        long today = Formats.todayEpochDay();
        for (SeasonPlan.Planned p : data.plans) {
            int[] c = SeasonPlanner.civil(p.sowDay);
            if (c[1] != lastMonth || c[0] != lastYear) {
                TextView h = new TextView(requireContext(), null, 0, R.style.VGI_Body);
                h.setTypeface(h.getTypeface(), Typeface.BOLD);
                h.setText(m[c[1] - 1] + " " + c[0]);
                h.setPadding(0, Ui.dp(requireContext(), 8), 0, 0);
                card.addView(h);
                lastMonth = c[1];
                lastYear = c[0];
            }
            String state = p.batchId > 0 ? "Planted" : p.sowDay < today ? "Overdue" : "Planned";
            View row = Ui.row(card, R.drawable.ic_leaf, p.batchId > 0 ? R.drawable.bg_tile_green : p.sowDay < today
                            ? R.drawable.bg_tile_gold : R.drawable.bg_tile_blue, p.crop + " · " + p.plants + " plants",
                    "Sow " + Formats.date(p.sowDay) + (p.note == null ? "" : " · " + p.note), state);
            row.setOnClickListener(v -> planActions(p));
        }
        card.addView(Ui.caption(requireContext(), "Tap a sowing to plant it as a batch, open its batch, or remove it."));
    }

    /** Bad companion pairs whose planned growing times overlap at this location. */
    private List<String> conflicts() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < data.plans.size(); i++) {
            for (int j = i + 1; j < data.plans.size(); j++) {
                SeasonPlan.Planned a = data.plans.get(i), b = data.plans.get(j);
                Companions.Pair pair = Companions.between(a.crop, b.crop);
                if (pair == null || pair.good) continue;
                if (overlap(a, b)) {
                    out.add(a.crop + " and " + b.crop + " grow here at the same time: " + pair.why
                            + (pair.strength == Companions.Strength.TRADITION ? " (tradition)" : "") + ".");
                }
            }
        }
        return out;
    }

    private boolean overlap(SeasonPlan.Planned a, SeasonPlan.Planned b) {
        return a.sowDay < b.sowDay + length(b.speciesId) && b.sowDay < a.sowDay + length(a.speciesId);
    }

    private int length(long speciesId) {
        for (VegetableSpecies s : data.species) if (s.id == speciesId) return s.averageDaysToMaturity();
        return 90;
    }

    private void planActions(SeasonPlan.Planned p) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (p.batchId > 0) {
            labels.add("Open the batch");
            actions.add(() -> ((MainActivity) requireActivity()).push(com.vgi.feature.batch.BatchFragment.of(p.batchId), getString(R.string.title_batch)));
        } else {
            labels.add("Plant it now (a batch dated today)");
            actions.add(() -> repo.plantFromPlan(p.id, done("Batch planted from the plan.", null)));
        }
        labels.add("Remove from the plan");
        actions.add(() -> repo.deletePlan(p.id, done("Removed from the plan.", null)));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(p.crop + " · sow " + Formats.date(p.sowDay))
                .setItems(labels.toArray(new String[0]), (d, w) -> actions.get(w).run())
                .show();
    }

    // ---------------------------------------------------------------- climate

    private void editClimate() {
        LinearLayout form = form();
        form.addView(Ui.caption(requireContext(), "Mean daily temperature of each month, °C. For a heated greenhouse or an "
                + "indoor room, enter the temperature you keep it at."));
        EditText all = field(form, "Same for every month (optional)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        GridLayout grid = new GridLayout(requireContext());
        grid.setColumnCount(3);
        String[] m = months();
        EditText[] f = new EditText[12];
        for (int i = 0; i < 12; i++) {
            TextInputLayout l = new TextInputLayout(requireContext(), null, com.google.android.material.R.attr.textInputOutlinedStyle);
            l.setHint(m[i]);
            TextInputEditText e = new TextInputEditText(l.getContext());
            e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
            if (data.monthly != null) e.setText(Formats.compact(data.monthly[i], 1));
            l.addView(e);
            f[i] = e;
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / 3), GridLayout.spec(i % 3, 1f));
            lp.width = 0;
            lp.setMargins(0, 0, Ui.dp(requireContext(), 4), 0);
            grid.addView(l, lp);
        }
        form.addView(grid);
        Ui.onChange(() -> {
            double v = Formats.parse(all.getText());
            if (!Double.isNaN(v)) for (EditText e : f) Ui.setNumber(e, v);
        }, all);
        AlertDialog d = dialog("Monthly temperatures · " + data.location.name, form, getString(R.string.save));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double[] t = new double[12];
            for (int i = 0; i < 12; i++) t[i] = Formats.parse(f[i].getText());
            String err = SeasonPlanner.validateMonthly(t);
            if (err != null) { toast(err); return; }
            repo.saveClimate(locationId, t, done("Monthly temperatures saved.", d));
        });
    }

    // ---------------------------------------------------------------- helpers

    private SeasonPlan.Planned planned(VegetableSpecies s, long day, int plants, String note) {
        SeasonPlan.Planned p = new SeasonPlan.Planned();
        p.locationId = locationId;
        p.speciesId = s.id;
        p.crop = s.commonName;
        p.sowDay = day;
        p.plants = plants;
        p.note = note;
        return p;
    }

    private int suggested(VegetableSpecies s) {
        if (data.location.areaM2 <= 0 || s.inRowSpacingCm <= 0 || s.rowSpacingCm <= 0) return 10;
        return Math.max(1, (int) (data.location.areaM2 / (s.inRowSpacingCm / 100.0 * s.rowSpacingCm / 100.0)));
    }

    private AutoCompleteTextView cropPicker(LinearLayout parent) {
        List<String> names = new ArrayList<>();
        for (VegetableSpecies s : data.species) names.add(s.commonName);
        AutoCompleteTextView pick = dropdown(parent, "Crop", names);
        if (crop >= 0 && crop < names.size()) pick.setText(names.get(crop), false);
        return pick;
    }

    private static int color(SeasonPlanner.Outcome o) {
        switch (o) {
            case GOOD: return 0xFF22C55E;
            case HEAT: return 0xFFEAB308;
            default: return 0xFFB91C1C;
        }
    }

    private TextView cell(String text, int color, boolean header) {
        TextView t = new TextView(requireContext(), null, 0, R.style.VGI_Caption);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        if (!header) {
            t.setBackgroundColor(color);
            t.setHeight(Ui.dp(requireContext(), 16));
        }
        return t;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(1, 0, 1, 0);
        return lp;
    }

    private static String[] months() {
        String[] s = new DateFormatSymbols(Locale.getDefault()).getShortMonths();
        String[] out = new String[12];
        System.arraycopy(s, 0, out, 0, 12);
        return out;
    }

    private static double whole(EditText e) {
        double v = Formats.parse(e.getText());
        return Double.isNaN(v) ? 0 : Math.round(v);
    }

    private LinearLayout card() {
        LinearLayout c = (LinearLayout) LayoutInflater.from(requireContext()).inflate(R.layout.item_section_card, col, false);
        col.addView(c);
        return c;
    }

    private void title(LinearLayout parent, String text, int icon) {
        TextView t = new TextView(requireContext(), null, 0, R.style.VGI_SectionTitle);
        t.setText(text);
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        t.setCompoundDrawablePadding(Ui.dp(requireContext(), 10));
        parent.addView(t);
    }

    private MaterialButton button(LinearLayout parent, String text, boolean filled, View.OnClickListener click) {
        MaterialButton b = filled ? new MaterialButton(requireContext())
                : new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(requireContext(), 8);
        parent.addView(b, lp);
        return b;
    }

    private LinearLayout form() {
        LinearLayout f = new LinearLayout(requireContext());
        f.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(requireContext(), 24);
        f.setPadding(p, Ui.dp(requireContext(), 8), p, 0);
        return f;
    }

    private EditText field(LinearLayout parent, String hint, int inputType) {
        TextInputLayout l = new TextInputLayout(requireContext(), null, com.google.android.material.R.attr.textInputOutlinedStyle);
        l.setHint(hint);
        TextInputEditText e = new TextInputEditText(l.getContext());
        e.setInputType(inputType);
        l.addView(e);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(requireContext(), 4);
        parent.addView(l, lp);
        return e;
    }

    private AutoCompleteTextView dropdown(LinearLayout parent, String hint, List<String> items) {
        TextInputLayout layout = (TextInputLayout) LayoutInflater.from(requireContext()).inflate(R.layout.item_dropdown, parent, false);
        layout.setHint(hint);
        AutoCompleteTextView a = layout.findViewById(R.id.dd_text);
        a.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, items));
        parent.addView(layout);
        return a;
    }

    private AlertDialog dialog(String title, View form, String positive) {
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setView(new NestedScrollView(requireContext()) {{ addView(form); }})
                .setPositiveButton(positive, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        return d;
    }

    private <T> VgiRepository.Callback<T> done(String message, @Nullable AlertDialog d) {
        return new VgiRepository.Callback<T>() {
            @Override public void onResult(T value) {
                if (d != null) d.dismiss();
                toast(message);
                load();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        };
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
