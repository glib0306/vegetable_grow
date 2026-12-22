package com.vgi.feature.water;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.LineChartView;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.IrrigationMethod;
import com.vgi.domain.models.IrrigationRecord;
import com.vgi.domain.models.IrrigationSchedule;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.WaterOverview;
import com.vgi.domain.usecases.CropProgress;
import com.vgi.domain.usecases.IrrigationRules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** FR-021 irrigation: watering records, schedules, crop water use and water applied. */
public class WaterFragment extends Fragment {

    private static final String ARG_LOCATION = "location";
    private static final int WEEK = 7, MONTH = 30;

    private View root;
    private VgiRepository repo;
    private WaterOverview data;
    private IrrigationRules.Estimate estimate;
    private Long locationId;

    public static WaterFragment of(long locationId) {
        WaterFragment f = new WaterFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_LOCATION, locationId);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_water, container, false);
        repo = ServiceLocator.repository(requireContext());
        if (getArguments() != null && getArguments().containsKey(ARG_LOCATION)) locationId = getArguments().getLong(ARG_LOCATION);
        root.findViewById(R.id.wf_record).setOnClickListener(v -> showRecord());
        root.findViewById(R.id.wf_schedule).setOnClickListener(v -> showSchedule());
        root.findViewById(R.id.wf_et0).setOnClickListener(v -> showEt0());
        load();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadWater(locationId, new VgiRepository.Callback<WaterOverview>() {
            @Override public void onResult(WaterOverview value) {
                if (root == null) return;
                data = value;
                if (value.location != null) locationId = value.location.id;
                estimate = value.location == null ? new IrrigationRules.Estimate()
                        : IrrigationRules.estimate(value.crops, value.et0, value.location.areaM2, Formats.todayEpochDay());
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }

    private VgiRepository.Callback<Boolean> done(String message) {
        return new VgiRepository.Callback<Boolean>() {
            @Override public void onResult(Boolean value) { toast(message); load(); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        };
    }

    private static String litres(double l) {
        return Formats.compact(l, l < 10 ? 1 : 0) + " L";
    }

    private static String join(List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) if (p != null && !p.isEmpty()) b.append(b.length() > 0 ? " · " : "").append(p);
        return b.toString();
    }

    /** The method used most recently here, else the one that suits the environment. */
    private IrrigationMethod usualMethod() {
        if (!data.records.isEmpty()) return data.records.get(0).method;
        return IrrigationMethod.defaultFor(data.location == null ? null : data.location.environment);
    }

    // ---------------------------------------------------------------- binding

    private void bind() {
        bindLocation();
        bindDue();
        bindNeed();
        bindRecords();
        bindSchedules();
    }

    private void bindLocation() {
        AutoCompleteTextView loc = root.findViewById(R.id.wf_location);
        TextView crops = root.findViewById(R.id.wf_crops);
        List<String> labels = new ArrayList<>();
        for (Location l : data.locations) labels.add(l.name + " · " + l.environment.getDisplayName());
        loc.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        loc.setOnItemClickListener((p, v, pos, id) -> {
            locationId = data.locations.get(pos).id;
            load();
        });
        boolean has = data.location != null;
        root.findViewById(R.id.wf_record).setAlpha(has ? 1f : 0.4f);
        root.findViewById(R.id.wf_schedule).setAlpha(has ? 1f : 0.4f);
        if (!has) {
            loc.setText("", false);
            crops.setText("Add a location in Farm first. Watering records and schedules belong to a location.");
            return;
        }
        loc.setText(labels.get(data.locations.indexOf(data.location)), false);
        StringBuilder b = new StringBuilder(Formats.area(requireContext(), data.location.areaM2));
        if (data.crops.isEmpty()) b.append(" · no crop growing here");
        else {
            b.append(" · growing: ");
            for (int i = 0; i < data.crops.size(); i++) b.append(i > 0 ? ", " : "").append(data.crops.get(i).name);
        }
        crops.setText(b);
    }

    private void bindDue() {
        LinearLayout list = root.findViewById(R.id.wf_due);
        list.removeAllViews();
        if (data.location == null) {
            list.addView(Ui.caption(requireContext(), "No location yet."));
            return;
        }
        long today = Formats.todayEpochDay();
        List<IrrigationSchedule> active = new ArrayList<>();
        for (IrrigationSchedule s : data.schedules) if (s.active) active.add(s);
        if (active.isEmpty()) {
            list.addView(Ui.caption(requireContext(), "No schedules here. Add one to see what is due each day."));
            return;
        }
        Collections.sort(active, (a, b) -> Long.compare(a.dueDay(), b.dueDay()));
        boolean any = false;
        for (IrrigationSchedule s : active) {
            if (s.dueDay() > today) continue;
            any = true;
            long late = today - s.dueDay();
            View row = Ui.row(list, R.drawable.ic_drop, late > 0 ? R.drawable.bg_tile_red : R.drawable.bg_tile_blue,
                    litres(s.litres) + " · " + s.method.label(),
                    late == 0 ? "Due today" : "Overdue by " + late + (late == 1 ? " day" : " days"), "Done?");
            row.setOnClickListener(v -> confirmDone(s));
        }
        if (!any) {
            IrrigationSchedule next = active.get(0);
            list.addView(Ui.caption(requireContext(), "Nothing due today. Next: " + litres(next.litres) + " "
                    + (next.dueDay() == Formats.todayEpochDay() + 1 ? "tomorrow" : "on " + Formats.date(next.dueDay())) + "."));
        }
    }

    private void confirmDone(IrrigationSchedule s) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Watered?")
                .setMessage("Record " + litres(s.litres) + " by " + s.method.label().toLowerCase() + " today and move this schedule on by "
                        + s.intervalDays + (s.intervalDays == 1 ? " day" : " days") + ".")
                .setPositiveButton("Record", (d, w) -> repo.completeSchedule(s.id, done("Watering recorded.")))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void bindNeed() {
        LinearLayout box = root.findViewById(R.id.wf_need);
        box.removeAllViews();
        long today = Formats.todayEpochDay();
        bindChart(today);
        if (data.location == null) return;
        if (data.crops.isEmpty()) {
            box.addView(Ui.caption(requireContext(), "No crop growing here. The estimate needs an active planting."));
            return;
        }
        if (Double.isNaN(data.et0)) {
            box.addView(Ui.caption(requireContext(), "Set ET₀ (the button above) to estimate how much water the crops here use."));
            return;
        }
        box.addView(Ui.caption(requireContext(), "Estimated with ET₀ " + Formats.compact(data.et0, 1)
                + " mm/day (one value for all locations). Kc follows each crop's stage; area comes from its spacing."));
        for (IrrigationRules.Demand d : estimate.crops) {
            Ui.row(box, R.drawable.ic_leaf, R.drawable.bg_tile_green, d.crop.name,
                    CropProgress.label(d.stage) + " · Kc " + Formats.compact(d.kc, 2) + " · " + Formats.area(requireContext(), d.areaM2),
                    litres(d.litresPerDay) + "/day");
        }
        if (estimate.scaled) {
            box.addView(Ui.caption(requireContext(), "The plants' spacing needs more room than the location's area, "
                    + "so each crop's area was scaled down to fit."));
        }
        IrrigationMethod m = usualMethod();
        Ui.kv(box, R.drawable.ic_drop, "Crop use, at the roots", litres(estimate.litresPerDay) + " a day");
        Ui.kv(box, R.drawable.ic_drop, "To apply by " + m.label().toLowerCase() + " (" + Math.round(m.efficiency() * 100) + " % efficient)",
                litres(estimate.litresPerDay / m.efficiency()) + " a day");
        double effective = IrrigationRules.effectiveLitres(data.records, today, WEEK);
        double need = estimate.litresPerDay * WEEK;
        Ui.kv(box, R.drawable.ic_trend, "Last 7 days: reached the roots / crop use", litres(effective) + " / " + litres(need));
        String verdict = effective == 0 ? "No watering recorded here in the last 7 days."
                : IrrigationRules.adequacy(effective, need);
        if (verdict != null) box.addView(Ui.caption(requireContext(), verdict + " Rain is not counted."));
    }

    private void bindChart(long today) {
        double[] daily = IrrigationRules.daily(data.records, today, MONTH);
        boolean any = false;
        for (double v : daily) any |= v > 0;
        root.findViewById(R.id.wf_chart).setVisibility(any ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.wf_chart_title).setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) return;
        long[] days = new long[MONTH];
        float[] values = new float[MONTH];
        for (int i = 0; i < MONTH; i++) {
            days[i] = i;
            values[i] = (float) daily[i];
        }
        LineChartView chart = root.findViewById(R.id.wf_chart);
        chart.setData(days, values, "litres per day");
        chart.setXLabels(Formats.date(today - MONTH + 1), "today");
    }

    private void bindRecords() {
        LinearLayout list = root.findViewById(R.id.wf_records);
        list.removeAllViews();
        if (data.location == null) return;
        if (data.records.isEmpty()) {
            list.addView(Ui.caption(requireContext(), "No watering recorded here yet."));
            return;
        }
        int shown = 0;
        for (IrrigationRecord r : data.records) {
            if (shown++ == 30) {
                list.addView(Ui.caption(requireContext(), (data.records.size() - 30) + " older records are in the irrigation report."));
                break;
            }
            List<String> parts = new ArrayList<>();
            parts.add(Formats.date(r.day));
            if (r.unitName != null) parts.add(r.unitName);
            parts.add(r.method.label());
            if (!Double.isNaN(r.durationMin)) parts.add(Formats.compact(r.durationMin, 0) + " min");
            if (!Double.isNaN(r.moisturePct)) parts.add("moisture " + Formats.compact(r.moisturePct, 0) + " %");
            View row = Ui.row(list, R.drawable.ic_drop, R.drawable.bg_tile_blue, litres(r.litres), join(parts), "");
            row.setOnClickListener(v -> showRecordDetail(r));
            row.setOnLongClickListener(v -> { confirmDelete(r); return true; });
        }
    }

    private void bindSchedules() {
        LinearLayout list = root.findViewById(R.id.wf_schedules);
        list.removeAllViews();
        if (data.location == null) return;
        if (data.schedules.isEmpty()) {
            list.addView(Ui.caption(requireContext(), "No schedules yet."));
            return;
        }
        for (IrrigationSchedule s : data.schedules) {
            String sub = join(java.util.Arrays.asList(s.intervalLabel(), s.method.label(), s.notes));
            View row = Ui.row(list, R.drawable.ic_calendar, s.active ? R.drawable.bg_tile_teal : R.drawable.bg_tile_gold,
                    litres(s.litres) + " each time", sub, s.active ? due(s.dueDay()) : "Paused");
            row.setOnClickListener(v -> scheduleActions(s));
            row.setOnLongClickListener(v -> { confirmDelete(s); return true; });
        }
    }

    private static String due(long day) {
        long today = Formats.todayEpochDay();
        if (day < today) return "Overdue";
        if (day == today) return "Due today";
        if (day == today + 1) return "Tomorrow";
        return Formats.date(day);
    }

    // ---------------------------------------------------------------- details

    private void showRecordDetail(IrrigationRecord r) {
        List<String> lines = new ArrayList<>();
        lines.add(Formats.date(r.day) + " · " + r.locationName + (r.unitName != null ? " · " + r.unitName : ""));
        lines.add("Method: " + r.method.label() + " (about " + litres(r.litres * r.method.efficiency()) + " reached the roots)");
        if (!Double.isNaN(r.durationMin)) lines.add("Run time: " + Formats.compact(r.durationMin, 0) + " min");
        if (!Double.isNaN(r.moisturePct)) lines.add("Moisture before: " + Formats.compact(r.moisturePct, 0) + " %");
        if (r.notes != null) lines.add(r.notes);
        StringBuilder b = new StringBuilder();
        for (String l : lines) b.append(b.length() > 0 ? "\n" : "").append(l);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(litres(r.litres))
                .setMessage(b)
                .setPositiveButton(R.string.ok, null)
                .setNeutralButton(R.string.delete, (d, w) -> confirmDelete(r))
                .show();
    }

    private void confirmDelete(IrrigationRecord r) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete the watering of " + Formats.date(r.day) + " (" + litres(r.litres) + ")?")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteIrrigation(r.id, done("Record deleted.")))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void scheduleActions(IrrigationSchedule s) {
        String[] items = {"Record as done today", s.active ? "Pause" : "Resume", "Delete schedule"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(s.intervalLabel() + " · " + litres(s.litres))
                .setItems(items, (d, which) -> {
                    if (which == 0) confirmDone(s);
                    else if (which == 1) repo.setScheduleActive(s.id, !s.active, done(s.active ? "Schedule paused." : "Schedule resumed."));
                    else confirmDelete(s);
                })
                .show();
    }

    private void confirmDelete(IrrigationSchedule s) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete this schedule? Watering already recorded stays.")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteSchedule(s.id, done("Schedule deleted.")))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ---------------------------------------------------------------- dialogs

    private AlertDialog dialog(String title, View form) {
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        return d;
    }

    private static double field(View form, int id) {
        return Formats.parse(((EditText) form.findViewById(id)).getText());
    }

    private static String text(View form, int id) {
        CharSequence s = ((EditText) form.findViewById(id)).getText();
        String t = s == null ? "" : s.toString().trim();
        return t.isEmpty() ? null : t;
    }

    /** Method dropdown starting at the usual method; returns the holder of the chosen index. */
    private int[] methodDropdown(AutoCompleteTextView view, Runnable onChange) {
        IrrigationMethod[] all = IrrigationMethod.values();
        List<String> labels = new ArrayList<>();
        for (IrrigationMethod m : all) labels.add(m.label());
        view.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        int[] chosen = {usualMethod().ordinal()};
        view.setText(labels.get(chosen[0]), false);
        view.setOnItemClickListener((p, v, pos, id) -> { chosen[0] = pos; onChange.run(); });
        return chosen;
    }

    private void showRecord() {
        if (data == null || data.location == null) {
            toast("Add a location in Farm first.");
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_irrigation, null);
        TextView hint = form.findViewById(R.id.ir_hint);
        int[][] method = new int[1][];
        Runnable refresh = () -> {
            IrrigationMethod m = IrrigationMethod.values()[method[0][0]];
            if (estimate.litresPerDay > 0) {
                hint.setText("Estimated crop use here: about " + litres(estimate.litresPerDay) + " a day at the roots, "
                        + litres(estimate.litresPerDay / m.efficiency()) + " a day by " + m.label().toLowerCase() + ".");
            } else {
                hint.setText(m.label() + " delivers about " + Math.round(m.efficiency() * 100) + " % of the water to the roots.");
            }
        };
        method[0] = methodDropdown(form.findViewById(R.id.ir_method), refresh);
        refresh.run();
        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.ir_date_layout), form.findViewById(R.id.ir_date), day);
        long[] unit = Ui.unitPicker(requireContext(), repo, data.location.id, (ViewGroup) ((ViewGroup) form).getChildAt(0), 1);

        AlertDialog d = dialog("Record watering", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            IrrigationRecord r = new IrrigationRecord();
            r.locationId = data.location.id;
            r.day = day[0];
            r.method = IrrigationMethod.values()[method[0][0]];
            r.litres = field(form, R.id.ir_litres);
            r.durationMin = field(form, R.id.ir_duration);
            r.moisturePct = field(form, R.id.ir_moisture);
            r.notes = text(form, R.id.ir_notes);
            r.unitId = unit[0];
            Object[] map = {"date", R.id.ir_date_layout, "litres", R.id.ir_litres_layout, "amount", R.id.ir_litres_layout,
                    "run time", R.id.ir_row_err, "Moisture", R.id.ir_row_err};
            String err = IrrigationRules.validate(r, Formats.todayEpochDay());
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addIrrigation(r, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long value) { d.dismiss(); toast("Watering saved."); load(); }
                @Override public void onError(Exception e) { Ui.formError(form, e.getMessage(), map); }
            });
        });
    }

    private void showSchedule() {
        if (data == null || data.location == null) {
            toast("Add a location in Farm first.");
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_schedule, null);
        EditText interval = form.findViewById(R.id.is_interval), amount = form.findViewById(R.id.is_litres);
        TextView hint = form.findViewById(R.id.is_hint);
        int[][] method = new int[1][];
        Runnable refresh = () -> {
            IrrigationMethod m = IrrigationMethod.values()[method[0][0]];
            double days = Formats.parse(interval.getText());
            if (estimate.litresPerDay > 0 && days >= 1) {
                hint.setText("Matching the estimated crop use: about " + litres(estimate.litresPerDay * days / m.efficiency())
                        + (days == 1 ? " every day" : " every " + Formats.compact(days, 0) + " days") + " by " + m.label().toLowerCase()
                        + ". Water less often but deeply in soil; little and often in containers and coarse media.");
            } else if (estimate.litresPerDay > 0) {
                hint.setText("Enter how often to see the amount that matches the estimated crop use.");
            } else {
                hint.setText("Set ET₀ and plant a crop here to get a suggested amount.");
            }
        };
        method[0] = methodDropdown(form.findViewById(R.id.is_method), refresh);
        interval.setText(data.location.environment.isContainerBased() || data.location.environment.isSoilless() ? "1" : "3");
        Ui.onChange(refresh, interval);
        refresh.run();
        long[] start = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.is_date_layout), form.findViewById(R.id.is_date), start, true);

        AlertDialog d = dialog("Add watering schedule", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            IrrigationSchedule s = new IrrigationSchedule();
            s.locationId = data.location.id;
            s.method = IrrigationMethod.values()[method[0][0]];
            double days = Formats.parse(interval.getText());
            s.intervalDays = Double.isNaN(days) || days != Math.rint(days) ? 0 : (int) days;
            s.litres = Formats.parse(amount.getText());
            s.startDay = start[0];
            s.notes = text(form, R.id.is_notes);
            Object[] map = {"days", R.id.is_interval_layout, "litres", R.id.is_litres_layout, "amount", R.id.is_litres_layout};
            String err = IrrigationRules.validate(s);
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addSchedule(s, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long value) { d.dismiss(); toast("Schedule saved."); load(); }
                @Override public void onError(Exception e) { Ui.formError(form, e.getMessage(), map); }
            });
        });
    }

    private void showEt0() {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_et0, null);
        EditText value = form.findViewById(R.id.et_value);
        if (data != null && !Double.isNaN(data.et0)) Ui.setNumber(value, data.et0);
        AlertDialog d = dialog("Reference ET₀", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double et0 = Formats.parse(value.getText());
            Object[] map = {"ET₀", R.id.et_layout};
            String err = IrrigationRules.validateEt0(et0);
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.setEt0(et0, new VgiRepository.Callback<Boolean>() {
                @Override public void onResult(Boolean ok) { d.dismiss(); toast("ET₀ saved."); load(); }
                @Override public void onError(Exception e) { Ui.formError(form, e.getMessage(), map); }
            });
        });
    }
}
