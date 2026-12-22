package com.vgi.feature.environment;

import android.os.Bundle;
import android.text.Editable;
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

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.LineChartView;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.EnvMetric;
import com.vgi.domain.models.EnvOverview;
import com.vgi.domain.models.EnvReading;
import com.vgi.domain.models.Location;
import com.vgi.domain.usecases.EnvRules;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** FR-024 environmental monitoring: readings typed in by hand, compared with what the crops here need. */
public class EnvironmentFragment extends Fragment {

    private static final String ARG_LOCATION = "location";
    private static final int MONTH = 30, SHOWN = 30;

    /** Form groups, in the order shown in the log dialog. */
    private static final EnvMetric[][] GROUPS = {
            {EnvMetric.AIR_TEMP, EnvMetric.HUMIDITY, EnvMetric.CO2, EnvMetric.AIR_SPEED},
            {EnvMetric.PPFD, null, EnvMetric.DLI},
            {EnvMetric.SOIL_MOISTURE, EnvMetric.PH, EnvMetric.EC, EnvMetric.WATER_TEMP, EnvMetric.WATER_LEVEL},
    };
    private static final String[] GROUP_TITLES = {"Air", "Light", "Root zone and water"};

    private View root;
    private VgiRepository repo;
    private EnvOverview data;
    private Long locationId;
    private EnvMetric chartMetric;

    public static EnvironmentFragment of(long locationId) {
        EnvironmentFragment f = new EnvironmentFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_LOCATION, locationId);
        f.setArguments(b);
        return f;
    }

    // FR-025 (part): readings from a data logger's CSV export.
    private androidx.activity.result.ActivityResultLauncher<String[]> pickCsv;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickCsv = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null || locationId == null) return;
            readCsv(uri, com.vgi.domain.usecases.LoggerCsv.DateOrder.AUTO);
        });
    }

    private void readCsv(android.net.Uri uri, com.vgi.domain.usecases.LoggerCsv.DateOrder order) {
        repo.parseLoggerCsv(locationId, uri, order, new VgiRepository.Callback<com.vgi.domain.usecases.LoggerCsv.Result>() {
            @Override public void onResult(com.vgi.domain.usecases.LoggerCsv.Result r) { previewCsv(uri, r); }
            @Override public void onError(Exception e) { toast("The file could not be read: " + e.getMessage()); }
        });
    }

    private void previewCsv(android.net.Uri uri, com.vgi.domain.usecases.LoggerCsv.Result r) {
        if (!isAdded()) return;
        if (r.needsOrder) {
            // Dates such as 03/04/2026 cannot be read safely without asking which number is the day.
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("How are the dates written?")
                    .setMessage(r.error)
                    .setPositiveButton("Day first", (d, w) ->
                            readCsv(uri, com.vgi.domain.usecases.LoggerCsv.DateOrder.DAY_FIRST))
                    .setNeutralButton("Month first", (d, w) ->
                            readCsv(uri, com.vgi.domain.usecases.LoggerCsv.DateOrder.MONTH_FIRST))
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            return;
        }
        StringBuilder b = new StringBuilder();
        if (r.error != null) b.append(r.error).append("\n\n");
        if (!r.columns.isEmpty()) {
            b.append("Columns used: ");
            int i = 0;
            for (java.util.Map.Entry<Integer, EnvMetric> c : r.columns.entrySet()) {
                b.append(i++ > 0 ? "; " : "").append(r.headers.get(c.getKey())).append(" → ").append(c.getValue().label())
                        .append(r.fahrenheit.contains(c.getKey()) ? " (°F converted to °C)" : "");
            }
            b.append(".\n");
        }
        if (r.order != com.vgi.domain.usecases.LoggerCsv.DateOrder.AUTO) {
            b.append(r.order == com.vgi.domain.usecases.LoggerCsv.DateOrder.DAY_FIRST
                    ? "Dates read as day/month/year.\n" : "Dates read as month/day/year.\n");
        }
        if (!r.readings.isEmpty()) {
            b.append(r.readings.size()).append(" values from ").append(r.rows).append(" rows, ")
                    .append(Formats.date(r.firstDay)).append(r.firstDay == r.lastDay ? "" : " to " + Formats.date(r.lastDay)).append(".\n");
        }
        if (r.skippedRows + r.skippedValues > 0) {
            b.append("Skipped: ").append(r.skippedRows).append(r.skippedRows == 1 ? " row and " : " rows and ").append(r.skippedValues)
                    .append(r.skippedValues == 1 ? " value" : " values").append(", for example:\n• ")
                    .append(android.text.TextUtils.join("\n• ", r.problems));
        }
        MaterialAlertDialogBuilder dlg = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(r.readings.isEmpty() || r.error != null ? "Nothing to import" : "Import these readings?")
                .setMessage(b.toString().trim());
        if (r.error == null && !r.readings.isEmpty()) {
            dlg.setPositiveButton("Import", (d, w) -> repo.importReadings(r.readings, new VgiRepository.Callback<int[]>() {
                @Override public void onResult(int[] n) {
                    toast(n[0] + " readings imported" + (n[1] > 0 ? ", " + n[1] + " already stored were skipped." : "."));
                    load();
                }
                @Override public void onError(Exception e) { toast(e.getMessage()); }
            })).setNegativeButton(R.string.cancel, null);
        } else {
            dlg.setPositiveButton(R.string.ok, null);
        }
        dlg.show();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_environment, container, false);
        repo = ServiceLocator.repository(requireContext());
        if (getArguments() != null && getArguments().containsKey(ARG_LOCATION)) locationId = getArguments().getLong(ARG_LOCATION);
        root.findViewById(R.id.ef_log).setOnClickListener(v -> showLog());
        root.findViewById(R.id.ef_targets).setOnClickListener(v -> showTargets());
        root.findViewById(R.id.ef_sensors).setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Import logger readings")
                .setMessage("Many data loggers and sensor apps can export their readings as a CSV file. Choose one to add "
                        + "its readings to " + (data != null && data.location != null ? data.location.name : "this location") + ".\n\n"
                        + "The first row must name the columns: one \"Time\" or \"Date\" column (such as 2026-12-20 14:30, read as "
                        + "local time) and measures such as Temperature, Humidity or RH, CO2, PPFD, pH, EC, Water temperature or "
                        + "Soil moisture. Values outside a measure's range are skipped, and readings already stored are not "
                        + "added twice.\n\nLive connection to sensors over Bluetooth LE, USB or RS485 (FR-025) is not built.")
                .setPositiveButton("Choose a CSV file", (d, w) -> {
                    if (locationId == null) toast("Add a location in Farm first.");
                    else pickCsv.launch(new String[]{"text/*", "application/csv", "application/vnd.ms-excel", "*/*"});
                })
                .setNegativeButton(R.string.cancel, null)
                .show());
        load();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadEnvironment(locationId, new VgiRepository.Callback<EnvOverview>() {
            @Override public void onResult(EnvOverview value) {
                if (root == null) return;
                data = value;
                if (value.location != null) locationId = value.location.id;
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }

    static String value(EnvMetric m, double v) {
        String n = Formats.compact(v, m.decimals);
        return m.unit().isEmpty() ? n : n + ("%".equals(m.unit()) ? " %" : " " + m.unit());
    }

    static String time(int minute) {
        return String.format(Locale.getDefault(), "%02d:%02d", minute / 60, minute % 60);
    }

    private static String when(EnvReading r) {
        long today = Formats.todayEpochDay();
        String d = r.day == today ? "today" : r.day == today - 1 ? "yesterday" : Formats.date(r.day);
        return d + " " + time(r.minute);
    }

    /** Short units stay next to the number; long ones (µmol/m²/s) move to the subtitle so the verdict has room. */
    private static boolean shortUnit(EnvMetric m) {
        return m.unit().length() <= 3;
    }

    private static int icon(EnvMetric m) {
        switch (m) {
            case HUMIDITY: case SOIL_MOISTURE: return R.drawable.ic_drop;
            case PPFD: case DLI: return R.drawable.ic_sun;
            case CO2: return R.drawable.ic_leaf;
            case PH: case EC: return R.drawable.ic_flask;
            case AIR_SPEED: return R.drawable.ic_trend;
            case WATER_LEVEL: return R.drawable.ic_ruler;
            default: return R.drawable.ic_thermo;
        }
    }

    /** A reading row whose subtitle may wrap over several lines. */
    private static View readingRow(LinearLayout list, int icon, int bg, String title, String subtitle, String value) {
        View row = Ui.row(list, icon, bg, title, subtitle, value);
        TextView sub = row.findViewById(R.id.row_subtitle);
        sub.setMaxLines(8);
        return row;
    }

    private static int tile(EnvRules.Level level) {
        switch (level) {
            case GOOD: return R.drawable.bg_tile_green;
            case CAUTION: return R.drawable.bg_tile_gold;
            case ALERT: return R.drawable.bg_tile_red;
            default: return R.drawable.bg_tile_blue;
        }
    }

    // ---------------------------------------------------------------- binding

    private void bind() {
        bindLocation();
        bindLatest();
        bindTrend();
        bindLogList();
    }

    private void bindLocation() {
        AutoCompleteTextView loc = root.findViewById(R.id.ef_location);
        TextView crops = root.findViewById(R.id.ef_crops);
        List<String> labels = new ArrayList<>();
        for (Location l : data.locations) labels.add(l.name + " · " + l.environment.getDisplayName());
        loc.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        loc.setOnItemClickListener((p, v, pos, id) -> {
            locationId = data.locations.get(pos).id;
            chartMetric = null;
            load();
        });
        boolean has = data.location != null;
        root.findViewById(R.id.ef_log).setAlpha(has ? 1f : 0.4f);
        if (!has) {
            loc.setText("", false);
            crops.setText("Add a location in Farm first. Readings belong to a location.");
            return;
        }
        loc.setText(labels.get(data.locations.indexOf(data.location)), false);
        StringBuilder b = new StringBuilder();
        if (data.crops.isEmpty()) b.append("No crop growing here: readings are recorded but only general guidance applies.");
        else {
            b.append("Compared with the needs of: ");
            for (int i = 0; i < data.crops.size(); i++) b.append(i > 0 ? ", " : "").append(data.crops.get(i).name);
        }
        crops.setText(b);
    }

    private void bindLatest() {
        LinearLayout list = root.findViewById(R.id.ef_latest);
        list.removeAllViews();
        if (data.location == null) return;
        if (data.readings.isEmpty()) {
            list.addView(Ui.caption(requireContext(), "No readings yet. Tap Log Readings to enter what you measured: "
                    + "temperature, humidity, light, CO₂, pH, EC and more."));
            return;
        }
        long today = Formats.todayEpochDay();
        Map<EnvMetric, EnvReading> latest = EnvRules.latest(data.readings);
        boolean stale = false;
        for (EnvReading r : latest.values()) {
            EnvRules.Assessment a = EnvRules.assess(r.metric, r.value, data.crops, data.location.environment);
            boolean old = today - r.day > EnvRules.STALE_DAYS;
            stale |= old;
            boolean inline = shortUnit(r.metric);
            View row = readingRow(list, icon(r.metric), old ? R.drawable.bg_tile_purple : tile(a.level), r.metric.label(),
                    (inline ? "" : r.metric.unit() + " · ") + when(r) + (old ? " · out of date" : "") + "\n" + a.message,
                    inline ? value(r.metric, r.value) : Formats.compact(r.value, r.metric.decimals));
            row.setOnClickListener(v -> selectChart(r.metric));
            if (r.metric == EnvMetric.HUMIDITY) addVpd(list, latest);
        }
        if (stale) {
            list.addView(Ui.caption(requireContext(), "Purple: the newest reading is more than " + EnvRules.STALE_DAYS
                    + " days old and may not show the conditions now."));
        }
        list.addView(Ui.caption(requireContext(), "Each line judges one spot reading. Temperature and light change through "
                + "the day, so readings at the same time each day compare best."));
    }

    private void addVpd(LinearLayout list, Map<EnvMetric, EnvReading> latest) {
        double vpd = EnvRules.latestVpd(latest);
        if (Double.isNaN(vpd)) return;
        EnvRules.Assessment a = EnvRules.assessVpd(vpd);
        readingRow(list, R.drawable.ic_drop, tile(a.level), "Vapour pressure deficit",
                "kPa · from the temperature and humidity above\n" + a.message, Formats.compact(vpd, 2));
    }

    private void selectChart(EnvMetric m) {
        chartMetric = m;
        bindTrend();
    }

    private void bindTrend() {
        ChipGroup chips = root.findViewById(R.id.ef_metrics);
        LinearLayout none = root.findViewById(R.id.ef_trend_none);
        LineChartView chart = root.findViewById(R.id.ef_chart);
        TextView stats = root.findViewById(R.id.ef_trend_stats);
        chips.removeAllViews();
        none.removeAllViews();
        long today = Formats.todayEpochDay();
        Map<EnvMetric, List<EnvReading>> series = new EnumMap<>(EnvMetric.class);
        if (data.location != null) {
            for (EnvMetric m : EnvMetric.values()) {
                List<EnvReading> s = EnvRules.series(data.readings, m, today, MONTH);
                if (!s.isEmpty()) series.put(m, s);
            }
        }
        boolean any = !series.isEmpty();
        chart.setVisibility(any ? View.VISIBLE : View.GONE);
        stats.setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) {
            if (data.location != null) none.addView(Ui.caption(requireContext(), "No readings in the last 30 days."));
            return;
        }
        if (chartMetric == null || !series.containsKey(chartMetric)) chartMetric = series.keySet().iterator().next();
        for (EnvMetric m : series.keySet()) {
            Chip c = Ui.chip(requireContext(), m.label());
            c.setChecked(m == chartMetric);
            c.setOnClickListener(v -> selectChart(m));
            chips.addView(c);
        }
        List<EnvReading> s = series.get(chartMetric);
        long[] x = new long[s.size()];
        float[] y = new float[s.size()];
        double sum = 0, lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 0; i < s.size(); i++) {
            x[i] = s.get(i).time();
            y[i] = (float) s.get(i).value;
            sum += s.get(i).value;
            lo = Math.min(lo, s.get(i).value);
            hi = Math.max(hi, s.get(i).value);
        }
        chart.setZeroBased(false);
        chart.setData(x, y, chartMetric.unit().isEmpty() ? chartMetric.label() : chartMetric.unit());
        chart.setXLabels(Formats.date(s.get(0).day), s.size() > 1 ? Formats.date(s.get(s.size() - 1).day) : null);
        stats.setText(s.size() + (s.size() == 1 ? " reading" : " readings") + " · lowest " + value(chartMetric, lo)
                + " · average " + value(chartMetric, sum / s.size()) + " · highest " + value(chartMetric, hi));
    }

    private void bindLogList() {
        LinearLayout list = root.findViewById(R.id.ef_log_list);
        list.removeAllViews();
        if (data.location == null) return;
        List<List<EnvReading>> entries = EnvRules.entries(data.readings);
        if (entries.isEmpty()) {
            list.addView(Ui.caption(requireContext(), "Nothing logged here yet."));
            return;
        }
        int shown = 0;
        for (List<EnvReading> e : entries) {
            if (shown++ == SHOWN) {
                list.addView(Ui.caption(requireContext(), (entries.size() - SHOWN) + " older entries are in the environment report."));
                break;
            }
            StringBuilder b = new StringBuilder();
            for (EnvReading r : e) b.append(b.length() > 0 ? " · " : "").append(r.metric == EnvMetric.PH ? "pH " + value(r.metric, r.value)
                    : value(r.metric, r.value));
            EnvReading first = e.get(0);
            if (first.unitName != null) b.insert(0, first.unitName + " · ");
            View row = Ui.row(list, R.drawable.ic_calendar, R.drawable.bg_tile_teal,
                    Formats.date(first.day) + " " + time(first.minute), b.toString(), e.size() == 1 ? "" : String.valueOf(e.size()));
            row.setOnClickListener(v -> showEntry(e));
            row.setOnLongClickListener(v -> { confirmDelete(e); return true; });
        }
    }

    // ---------------------------------------------------------------- dialogs

    private void showEntry(List<EnvReading> e) {
        StringBuilder b = new StringBuilder();
        for (EnvReading r : e) b.append(b.length() > 0 ? "\n" : "").append(r.metric.label()).append(": ").append(value(r.metric, r.value));
        String notes = e.get(0).notes;
        if (notes != null) b.append("\n\n").append(notes);
        if (e.get(0).unitName != null) b.append("\n\nUnit: ").append(e.get(0).unitName);
        b.append(com.vgi.domain.usecases.LoggerCsv.SOURCE.equals(e.get(0).source)
                ? "\n\nImported from a logger CSV file." : "\n\nEntered by hand.");
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(Formats.date(e.get(0).day) + " " + time(e.get(0).minute) + " · " + e.get(0).locationName)
                .setMessage(b)
                .setPositiveButton(R.string.ok, null)
                .setNeutralButton(R.string.delete, (d, w) -> confirmDelete(e))
                .show();
    }

    private void confirmDelete(List<EnvReading> e) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete the " + (e.size() == 1 ? "reading" : e.size() + " readings") + " of "
                        + Formats.date(e.get(0).day) + " " + time(e.get(0).minute) + "?")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteReadings(e, new VgiRepository.Callback<Boolean>() {
                    @Override public void onResult(Boolean value) { toast("Deleted."); load(); }
                    @Override public void onError(Exception ex) { toast(ex.getMessage()); }
                }))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showTargets() {
        if (data == null || data.location == null) {
            toast("Add a location in Farm first.");
            return;
        }
        StringBuilder b = new StringBuilder();
        if (data.crops.isEmpty()) {
            b.append("No crop is growing here, so air temperature, light (DLI) and soil pH are not judged.\n\n");
        } else {
            b.append("From the crop data:\n");
            for (EnvOverview.Crop c : data.crops) {
                b.append("• ").append(c.name).append(": optimum ").append(Formats.compact(c.tempOptLow, 1)).append("–")
                        .append(Formats.compact(c.tempOptHigh, 1)).append(" °C, growth stops below ")
                        .append(Formats.compact(c.tempMin, 1)).append(" °C, heat stress above ").append(Formats.compact(c.tempMax, 1))
                        .append(" °C; DLI at least ").append(Formats.compact(c.dliMin, 1)).append(" mol/m²/day; soil pH ")
                        .append(Formats.compact(c.phMin, 1)).append("–").append(Formats.compact(c.phMax, 1)).append("\n");
            }
            b.append("\n");
        }
        b.append("General guidance for vegetables, not crop-specific:\n");
        b.append("• Humidity ").append((int) EnvRules.RH_LOW).append("–").append((int) EnvRules.RH_HIGH).append(" %; VPD ")
                .append(EnvRules.VPD_LOW).append("–").append(EnvRules.VPD_HIGH).append(" kPa\n");
        b.append("• CO₂ ").append((int) EnvRules.CO2_LOW).append("–").append((int) EnvRules.CO2_HIGH).append(" ppm; above ")
                .append((int) EnvRules.CO2_PEOPLE_LIMIT).append(" ppm is unsafe for people\n");
        b.append("• Nutrient solution pH ").append(EnvRules.SOLUTION_PH_LOW).append("–").append(EnvRules.SOLUTION_PH_HIGH)
                .append(" and ").append((int) EnvRules.WATER_TEMP_LOW).append("–").append((int) EnvRules.WATER_TEMP_HIGH).append(" °C (hydroponics and aeroponics)\n");
        b.append("• Air movement ").append(EnvRules.AIR_LOW).append("–").append(EnvRules.AIR_HIGH).append(" m/s indoors and under cover\n");
        b.append("\nSoil moisture, water level and EC in soil are recorded without a verdict, because their meaning depends on the meter and the medium.");
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Targets used here")
                .setMessage(b)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void showLog() {
        if (data == null || data.location == null) {
            toast("Add a location in Farm first.");
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_readings, null);
        LinearLayout fields = form.findViewById(R.id.rd_fields);
        Map<EnvMetric, EditText> inputs = new EnumMap<>(EnvMetric.class);
        Map<EnvMetric, Integer> layouts = new EnumMap<>(EnvMetric.class);
        EditText[] hours = new EditText[1];
        TextView dliHint = Ui.caption(requireContext(), "");
        for (int g = 0; g < GROUPS.length; g++) {
            TextView title = new TextView(requireContext(), null, 0, R.style.VGI_Body);
            title.setText(GROUP_TITLES[g]);
            title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
            title.setPadding(0, Ui.dp(requireContext(), 8), 0, 0);
            fields.addView(title);
            LinearLayout row = null;
            for (int i = 0; i < GROUPS[g].length; i++) {
                if (i % 2 == 0) {
                    row = new LinearLayout(requireContext());
                    fields.addView(row);
                }
                EnvMetric m = GROUPS[g][i];
                TextInputLayout l = (TextInputLayout) LayoutInflater.from(requireContext()).inflate(R.layout.item_reading_field, row, false);
                l.setId(View.generateViewId());
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) l.getLayoutParams();
                if (i % 2 == 0) lp.setMarginEnd(Ui.dp(requireContext(), 6));
                EditText e = l.findViewById(R.id.rf_value);
                e.setId(View.generateViewId());
                if (m == null) {
                    l.setHint("Light hours");
                    hours[0] = e;
                } else {
                    l.setHint(m.shortLabel());
                    if (!m.unit().isEmpty()) l.setSuffixText(m.unit());
                    inputs.put(m, e);
                    layouts.put(m, l.getId());
                }
                row.addView(l);
            }
            if (GROUPS[g].length % 2 == 1) {
                View spacer = new View(requireContext());
                spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
                row.addView(spacer);
            }
            if (g == 1) fields.addView(dliHint);
        }
        Runnable dliRefresh = () -> {
            double ppfd = Formats.parse(inputs.get(EnvMetric.PPFD).getText());
            double h = Formats.parse(hours[0].getText());
            double typed = Formats.parse(inputs.get(EnvMetric.DLI).getText());
            if (!Double.isNaN(ppfd) && !Double.isNaN(h) && EnvRules.validateLightHours(h) == null) {
                double dli = EnvRules.dli(ppfd, h);
                dliHint.setText("DLI from PPFD × light hours: " + Formats.compact(dli, 1) + " mol/m²/day"
                        + (Double.isNaN(typed) ? ", saved as the DLI." : ". The DLI you typed is saved instead."));
            } else {
                dliHint.setText("Enter the average PPFD and the hours of light to work out the DLI. "
                        + "With a lux meter in sunlight, PPFD is about lux ÷ 54.");
            }
        };
        Ui.onChange(dliRefresh, inputs.get(EnvMetric.PPFD), hours[0], inputs.get(EnvMetric.DLI));
        dliRefresh.run();

        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.rd_date_layout), form.findViewById(R.id.rd_date), day);
        long[] unit = Ui.unitPicker(requireContext(), repo, data.location.id, fields, 0);
        Calendar now = Calendar.getInstance();
        int[] minute = {now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)};
        EditText timeField = form.findViewById(R.id.rd_time);
        timeField.setText(time(minute[0]));
        timeField.setOnClickListener(v -> {
            if (getChildFragmentManager().isStateSaved() || getChildFragmentManager().findFragmentByTag("vgi_time") != null) return;
            MaterialTimePicker picker = new MaterialTimePicker.Builder()
                    .setTimeFormat(TimeFormat.CLOCK_24H)
                    .setHour(minute[0] / 60)
                    .setMinute(minute[0] % 60)
                    .build();
            picker.addOnPositiveButtonClickListener(x -> {
                minute[0] = picker.getHour() * 60 + picker.getMinute();
                timeField.setText(time(minute[0]));
            });
            picker.show(getChildFragmentManager(), "vgi_time");
        });

        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Log readings · " + data.location.name)
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<Object> map = new ArrayList<>();
            for (EnvMetric m : EnvMetric.values()) { map.add(m.label()); map.add(layouts.get(m)); }
            map.add("date"); map.add(R.id.rd_date_layout);
            map.add("time"); map.add(R.id.rd_time_layout);
            Object[] keys = map.toArray();
            String notes = text(form.<EditText>findViewById(R.id.rd_notes).getText());
            double h = Formats.parse(hours[0].getText());
            String err = EnvRules.validateLightHours(h);
            List<EnvReading> log = new ArrayList<>();
            for (Map.Entry<EnvMetric, EditText> e : inputs.entrySet()) {
                double value = Formats.parse(e.getValue().getText());
                if (Double.isNaN(value) && text(e.getValue().getText()) == null) continue;
                if (Double.isNaN(value) && err == null) err = "Enter a number for " + e.getKey().label() + ".";
                EnvReading r = new EnvReading(data.location.id, day[0], minute[0], e.getKey(), value);
                r.notes = notes;
                r.unitId = unit[0];
                log.add(r);
            }
            double ppfd = Formats.parse(inputs.get(EnvMetric.PPFD).getText());
            boolean dliTyped = text(inputs.get(EnvMetric.DLI).getText()) != null;
            if (err == null && !dliTyped && !Double.isNaN(ppfd) && !Double.isNaN(h)) {
                EnvReading r = new EnvReading(data.location.id, day[0], minute[0], EnvMetric.DLI,
                        Math.round(EnvRules.dli(ppfd, h) * 10) / 10.0);
                r.notes = notes;
                r.unitId = unit[0];
                log.add(r);
            }
            if (err == null && !Double.isNaN(h) && Double.isNaN(ppfd) && !dliTyped) {
                err = "Light hours are only used with a PPFD reading to work out the DLI. Enter the PPFD too, or clear the hours.";
            }
            if (err == null) err = EnvRules.validate(log, Formats.todayEpochDay());
            TextInputLayout hoursLayout = (TextInputLayout) hours[0].getParent().getParent();
            hoursLayout.setError(null);
            if (err != null && err.startsWith("Light hours")) {
                Ui.formError(form, null, keys);
                hoursLayout.setError(err);
                return;
            }
            Ui.formError(form, err, keys);
            if (err != null) return;
            repo.addReadings(log, new VgiRepository.Callback<Integer>() {
                @Override public void onResult(Integer n) {
                    d.dismiss();
                    toast(n == 1 ? "Reading saved." : n + " readings saved.");
                    load();
                }
                @Override public void onError(Exception e) { Ui.formError(form, e.getMessage(), keys); }
            });
        });
    }

    private static String text(Editable e) {
        String t = e == null ? "" : e.toString().trim();
        return t.isEmpty() ? null : t;
    }
}
