package com.vgi.feature.harvest;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.DonutChartView;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.ExpenseCategory;
import com.vgi.domain.models.FarmLedger;
import com.vgi.domain.models.LedgerEntry;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.PlantingBatch;
import com.vgi.domain.usecases.LedgerRules;

import java.util.ArrayList;
import java.util.List;

import static com.vgi.core.utilities.Formats.number;


/** FR-027 to FR-029: record harvests, sales and expenses, and see stock and totals. */
public class HarvestFragment extends Fragment {

    private static final String ARG_BATCH = "batch";
    private static final String[] GRADE_LABELS = {"Not graded", "Grade A", "Grade B", "Grade C"};
    private static final String[] GRADE_CODES = {null, "A", "B", "C"};

    private View root;
    private VgiRepository repo;
    private FarmLedger ledger;
    /** Batch to open the harvest dialog for once data has loaded (from a Home harvest row). */
    private long pendingBatch = -1;

    /** Opens the screen; with a batch id it also opens the harvest dialog for that batch. */
    public static HarvestFragment of(long batchId) {
        HarvestFragment f = new HarvestFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_BATCH, batchId);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_harvest, container, false);
        repo = ServiceLocator.repository(requireContext());
        if (savedInstanceState == null && getArguments() != null) pendingBatch = getArguments().getLong(ARG_BATCH, -1);
        root.findViewById(R.id.h_add_harvest).setOnClickListener(v -> showHarvest(null));
        root.findViewById(R.id.h_add_sale).setOnClickListener(v -> showSale(null));
        root.findViewById(R.id.h_add_expense).setOnClickListener(v -> showExpense());
        load();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadLedger(new VgiRepository.Callback<FarmLedger>() {
            @Override public void onResult(FarmLedger value) {
                ledger = value;
                if (root == null) return;
                bind();
                if (pendingBatch >= 0) {
                    PlantingBatch b = find(pendingBatch);
                    pendingBatch = -1;
                    if (b != null && b.isActive()) showHarvest(b);
                }
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private PlantingBatch find(long id) {
        for (PlantingBatch b : ledger.batches) if (b.id == id) return b;
        return null;
    }

    // ---------------------------------------------------------------- display

    private int color(int res) { return ContextCompat.getColor(requireContext(), res); }

    private static String kg(double v) {
        return number(v, v == Math.rint(v) ? 0 : (Math.abs(v) < 10 ? 2 : 1)) + " kg";
    }

    private void bind() {
        GridLayout summary = root.findViewById(R.id.h_summary);
        summary.removeAllViews();
        double net = ledger.net();
        Ui.stat(summary, R.drawable.ic_leaf, R.drawable.bg_tile_green, "Harvested", kg(ledger.marketableKg()));
        Ui.stat(summary, R.drawable.ic_box, R.drawable.bg_tile_blue, "Sold", kg(ledger.soldKg));
        Ui.stat(summary, R.drawable.ic_coins, R.drawable.bg_tile_gold, "Revenue", money(ledger.revenue));
        Ui.stat(summary, R.drawable.ic_trend, net < 0 ? R.drawable.bg_tile_red : R.drawable.bg_tile_green,
                net < 0 ? "Net loss" : "Net result", money(net));
        bindBatches();
        bindExpenses();
        bindRecords();
    }

    private void bindBatches() {
        LinearLayout list = root.findViewById(R.id.h_batches);
        list.removeAllViews();
        if (ledger.batches.isEmpty()) {
            list.addView(caption("No batches yet. Plant a crop from Farm or Cultivation Plan, then record its harvest here."));
            return;
        }
        long today = Formats.todayEpochDay();
        for (PlantingBatch b : ledger.batches) {
            String state;
            if (b.isActive()) {
                long d = b.expectedHarvestEpochDay - today;
                state = d > 0 ? "Growing · harvest in " + d + " d" : d == 0 ? "Growing · harvest due today"
                        : "Growing · harvest " + (-d) + " d overdue";
            } else {
                state = "HARVESTED".equals(b.status) ? "Harvest closed" : "Closed";
            }
            String sub = state + " · harvested " + kg(b.harvestedKg) + ", sold " + kg(b.soldKg);
            String value = b.availableKg() > 0 ? kg(b.availableKg()) + "\nunsold" : "";
            View row = row(list, R.drawable.ic_leaf, b.isActive() ? R.drawable.bg_tile_green : R.drawable.bg_tile_gold,
                    b.speciesName + " · " + b.locationName, sub, value, R.color.text_primary);
            row.setOnClickListener(v -> ((com.vgi.MainActivity) requireActivity()).push(
                    com.vgi.feature.batch.BatchFragment.of(b.id), getString(R.string.title_batch)));
        }
    }

    private static final int[] CATEGORY_COLORS = {
            R.color.chart_purple, R.color.chart_green, R.color.chart_blue, R.color.chart_gold,
            R.color.chart_red, R.color.tile_teal_top, R.color.chart_grey};

    private void bindExpenses() {
        double total = ledger.totalExpenses();
        root.findViewById(R.id.h_expense_chart).setVisibility(total > 0 ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.h_expense_empty).setVisibility(total > 0 ? View.GONE : View.VISIBLE);
        if (total <= 0) return;
        ExpenseCategory[] cats = ExpenseCategory.values();
        float[] values = new float[cats.length];
        int[] colors = new int[cats.length];
        LinearLayout legend = root.findViewById(R.id.h_expense_legend);
        legend.removeAllViews();
        for (int i = 0; i < cats.length; i++) {
            values[i] = (float) ledger.expensesByCategory[i];
            colors[i] = color(CATEGORY_COLORS[i]);
            if (values[i] > 0) {
                Ui.legend(legend, colors[i], cats[i].label(), number(values[i] / total * 100, 0) + " %");
            }
        }
        ((DonutChartView) root.findViewById(R.id.h_expense_donut)).setData(values, colors, number(total, 0), "Total spent");
    }

    private void bindRecords() {
        LinearLayout list = root.findViewById(R.id.h_records);
        list.removeAllViews();
        if (ledger.recent.isEmpty()) {
            list.addView(caption(com.vgi.core.Session.canEdit()
                    ? "Nothing recorded yet. Use the buttons above to record a harvest, a sale or an expense."
                    : "Nothing recorded yet."));
            return;
        }
        for (LedgerEntry e : ledger.recent) {
            String date = Formats.date(e.epochDay);
            View row;
            switch (e.kind) {
                case HARVEST: {
                    String sub = date + " · " + e.place;
                    if (e.rejectedKg > 0) sub += " · " + kg(e.rejectedKg) + " rejected";
                    if (e.grade != null) sub += " · Grade " + e.grade;
                    row = row(list, R.drawable.ic_leaf, R.drawable.bg_tile_green, "Harvest · " + e.title, sub,
                            "+" + kg(e.quantityKg - e.rejectedKg), R.color.status_good);
                    break;
                }
                case SALE: {
                    String what = e.title != null ? e.title : "Produce (no batch)";
                    String sub = date + " · " + kg(e.quantityKg) + (e.quantityKg > 0
                            ? " at " + money(e.amount / e.quantityKg) + "/kg" : "");
                    row = row(list, R.drawable.ic_coins, R.drawable.bg_tile_gold, "Sale · " + what, sub,
                            "+" + money(e.amount), R.color.status_good);
                    break;
                }
                default: {
                    String sub = date + " · " + (e.place != null ? e.place : "Whole farm");
                    if (e.note != null) sub += " · " + e.note;
                    row = row(list, R.drawable.ic_box, R.drawable.bg_tile_purple,
                            ExpenseCategory.fromCode(e.title).label(), sub, "−" + money(e.amount), R.color.status_bad);
                }
            }
            row.setOnLongClickListener(v -> {
                confirmDelete(e);
                return true;
            });
        }
    }

    private View row(LinearLayout parent, int icon, int bg, String title, String subtitle, String value, int valueColor) {
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.item_ledger_row, parent, false);
        ImageView i = v.findViewById(R.id.row_icon);
        i.setImageResource(icon);
        i.setBackgroundResource(bg);
        ((TextView) v.findViewById(R.id.row_title)).setText(title);
        ((TextView) v.findViewById(R.id.row_subtitle)).setText(subtitle);
        TextView val = v.findViewById(R.id.row_value);
        val.setText(value);
        val.setTextColor(color(valueColor));
        parent.addView(v);
        return v;
    }

    private TextView caption(String text) {
        TextView t = new TextView(requireContext(), null, 0, R.style.VGI_Caption);
        t.setText(text);
        t.setPadding(0, Ui.dp(requireContext(), 4), 0, Ui.dp(requireContext(), 4));
        return t;
    }

    private void toast(String message) {
        if (getView() != null && message != null) Snackbar.make(getView(), message, Snackbar.LENGTH_LONG).show();
    }

    private void confirmDelete(LedgerEntry e) {
        String what = e.kind == LedgerEntry.Kind.HARVEST ? "this harvest record"
                : e.kind == LedgerEntry.Kind.SALE ? "this sale" : "this expense";
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete " + what + "? This cannot be undone.")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteLedgerEntry(e.kind, e.id,
                        new VgiRepository.Callback<Boolean>() {
                            @Override public void onResult(Boolean value) { toast("Deleted."); load(); }
                            @Override public void onError(Exception ex) { toast(ex.getMessage()); }
                        }))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ---------------------------------------------------------------- dialogs

    private static String batchLabel(PlantingBatch b) {
        return b.speciesName + " · " + b.locationName;
    }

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

    /** Shows the error under the field the message is about. */
    private static void showError(String msg, TextInputLayout date, TextInputLayout other, TextInputLayout main) {
        date.setError(null);
        main.setError(null);
        if (other != null) other.setError(null);
        if (msg == null) return;
        String m = msg.toLowerCase(java.util.Locale.ROOT);
        if (m.contains("date")) date.setError(msg);
        else if (other != null && (m.contains("rejected") || m.contains("price"))) other.setError(msg);
        else main.setError(msg);
    }

    private void showHarvest(@Nullable PlantingBatch preset) {
        if (ledger == null) return;
        List<PlantingBatch> active = new ArrayList<>();
        for (PlantingBatch b : ledger.batches) if (b.isActive()) active.add(b);
        if (active.isEmpty()) {
            toast("No growing batches. Plant a crop first from Farm or Cultivation Plan.");
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_harvest, null);
        AutoCompleteTextView batchView = form.findViewById(R.id.h_batch);
        TextView info = form.findViewById(R.id.h_batch_info);
        TextInputLayout dateL = form.findViewById(R.id.h_date_layout), qtyL = form.findViewById(R.id.h_qty_layout),
                rejL = form.findViewById(R.id.h_rejected_layout);
        TextInputEditText date = form.findViewById(R.id.h_date), qty = form.findViewById(R.id.h_qty),
                rejected = form.findViewById(R.id.h_rejected);
        AutoCompleteTextView grade = form.findViewById(R.id.h_grade);
        MaterialCheckBox fin = form.findViewById(R.id.h_final);

        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), dateL, date, day);
        grade.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, GRADE_LABELS));
        grade.setText(GRADE_LABELS[0], false);

        List<String> labels = new ArrayList<>();
        for (PlantingBatch b : active) labels.add(batchLabel(b));
        batchView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        PlantingBatch[] chosen = {preset != null && preset.isActive() ? preset : active.size() == 1 ? active.get(0) : null};
        Runnable showInfo = () -> {
            PlantingBatch b = chosen[0];
            if (b == null) { info.setVisibility(View.GONE); return; }
            info.setVisibility(View.VISIBLE);
            info.setText("Planted " + Formats.date(b.plantingEpochDay) + " · " + b.plantCount + " plants · expected harvest "
                    + Formats.date(b.expectedHarvestEpochDay)
                    + " · harvested so far " + kg(b.harvestedKg));
        };
        if (chosen[0] != null) batchView.setText(batchLabel(chosen[0]), false);
        showInfo.run();
        batchView.setOnItemClickListener((p, v, pos, id) -> {
            chosen[0] = active.get(pos);
            showInfo.run();
        });

        AlertDialog d = dialog("Record harvest", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            TextInputLayout batchL = form.findViewById(R.id.h_batch_layout);
            batchL.setError(chosen[0] == null ? "Choose a batch." : null);
            if (chosen[0] == null) return;
            double q = Formats.parse(qty.getText());
            double r = Formats.parse(rejected.getText());
            if (Double.isNaN(r)) r = 0;
            String err = LedgerRules.harvest(q, r, day[0], chosen[0].plantingEpochDay, Formats.todayEpochDay());
            showError(err, dateL, rejL, qtyL);
            if (err != null) return;
            int g = java.util.Arrays.asList(GRADE_LABELS).indexOf(grade.getText().toString());
            boolean close = fin.isChecked();
            repo.recordHarvest(chosen[0].id, day[0], q, r, g > 0 ? GRADE_CODES[g] : null, close,
                    new VgiRepository.Callback<Long>() {
                        @Override public void onResult(Long value) {
                            d.dismiss();
                            toast(close ? "Harvest saved. The batch is now closed." : "Harvest saved.");
                            load();
                        }
                        @Override public void onError(Exception e) { showError(e.getMessage(), dateL, rejL, qtyL); }
                    });
        });
    }

    private void showSale(@Nullable PlantingBatch preset) {
        if (ledger == null) return;
        List<PlantingBatch> stock = new ArrayList<>();
        for (PlantingBatch b : ledger.batches) if (b.availableKg() > 0) stock.add(b);
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_sale, null);
        Ui.moneyFields(form, R.id.s_price_layout);
        AutoCompleteTextView from = form.findViewById(R.id.s_batch);
        TextView info = form.findViewById(R.id.s_info), total = form.findViewById(R.id.s_total);
        TextInputLayout dateL = form.findViewById(R.id.s_date_layout), qtyL = form.findViewById(R.id.s_qty_layout),
                priceL = form.findViewById(R.id.s_price_layout);
        TextInputEditText date = form.findViewById(R.id.s_date), qty = form.findViewById(R.id.s_qty),
                price = form.findViewById(R.id.s_price);
        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), dateL, date, day);

        String unlinked = "Not linked to a batch";
        List<String> labels = new ArrayList<>();
        for (PlantingBatch b : stock) labels.add(b.speciesName + " · " + b.locationName + " — " + kg(b.availableKg()) + " unsold");
        labels.add(unlinked);
        from.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        PlantingBatch[] chosen = {null};
        if (preset != null && preset.availableKg() > 0) chosen[0] = preset;
        else if (!stock.isEmpty()) chosen[0] = stock.get(0);
        Runnable refresh = () -> {
            PlantingBatch b = chosen[0];
            info.setVisibility(View.VISIBLE);
            info.setText(b != null ? kg(b.availableKg()) + " harvested and not yet sold."
                    : stock.isEmpty() ? "No harvested stock is recorded, so this sale is not linked to a batch."
                    : "Use this for produce that was not recorded as a harvest in VGI.");
            double q = Formats.parse(qty.getText()), p = Formats.parse(price.getText());
            boolean ok = !Double.isNaN(q) && !Double.isNaN(p);
            total.setVisibility(ok ? View.VISIBLE : View.GONE);
            if (ok) total.setText("Sale value: " + money(q * p));
        };
        from.setText(chosen[0] != null ? labels.get(stock.indexOf(chosen[0])) : unlinked, false);
        from.setOnItemClickListener((p, v, pos, id) -> {
            chosen[0] = pos < stock.size() ? stock.get(pos) : null;
            refresh.run();
        });
        Ui.onChange(refresh, qty, price);
        refresh.run();

        AlertDialog d = dialog("Record sale", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double q = Formats.parse(qty.getText()), p = Formats.parse(price.getText());
            PlantingBatch b = chosen[0];
            String err = LedgerRules.sale(q, p, day[0], Formats.todayEpochDay(), b != null ? b.availableKg() : Double.NaN);
            showError(err, dateL, priceL, qtyL);
            if (err != null) return;
            repo.recordSale(b != null ? b.id : null, day[0], q, p, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long value) {
                    d.dismiss();
                    toast("Sale saved.");
                    load();
                }
                @Override public void onError(Exception e) { showError(e.getMessage(), dateL, priceL, qtyL); }
            });
        });
    }

    private void showExpense() {
        repo.listLocations(new VgiRepository.Callback<List<Location>>() {
            @Override public void onResult(List<Location> locations) {
                if (root != null) showExpense(locations);
            }
        });
    }

    private void showExpense(List<Location> locations) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_expense, null);
        Ui.moneyFields(form, R.id.e_amount_layout);
        AutoCompleteTextView cat = form.findViewById(R.id.e_category), loc = form.findViewById(R.id.e_location);
        TextInputLayout amountL = form.findViewById(R.id.e_amount_layout), dateL = form.findViewById(R.id.e_date_layout);
        TextInputEditText amount = form.findViewById(R.id.e_amount), date = form.findViewById(R.id.e_date),
                note = form.findViewById(R.id.e_note);
        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), dateL, date, day);

        ExpenseCategory[] cats = ExpenseCategory.values();
        List<String> catLabels = new ArrayList<>();
        for (ExpenseCategory c : cats) catLabels.add(c.label());
        cat.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, catLabels));
        int[] catIndex = {0};
        cat.setText(catLabels.get(0), false);
        cat.setOnItemClickListener((p, v, pos, id) -> catIndex[0] = pos);

        List<String> locLabels = new ArrayList<>();
        locLabels.add("Whole farm");
        for (Location l : locations) locLabels.add(l.name);
        loc.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, locLabels));
        int[] locIndex = {0};
        loc.setText(locLabels.get(0), false);
        loc.setOnItemClickListener((p, v, pos, id) -> locIndex[0] = pos);

        AlertDialog d = dialog("Add expense", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double a = Formats.parse(amount.getText());
            String err = LedgerRules.expense(a, day[0], Formats.todayEpochDay());
            showError(err, dateL, null, amountL);
            if (err != null) return;
            Long locationId = locIndex[0] > 0 ? locations.get(locIndex[0] - 1).id : null;
            String n = note.getText() != null ? note.getText().toString() : null;
            repo.addExpense(locationId, cats[catIndex[0]], day[0], a, n, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long value) {
                    d.dismiss();
                    toast("Expense saved.");
                    load();
                }
                @Override public void onError(Exception e) { showError(e.getMessage(), dateL, null, amountL); }
            });
        });
    }

    private String money(double v) {
        return Formats.money(requireContext(), v);
    }
}
