package com.vgi.feature.planning;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.vgi.R;
import com.vgi.core.ui.DonutChartView;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.domain.usecases.EconomicsCalculator;

import static com.vgi.core.utilities.Formats.number;

/** FR-029 production economics with live charts. Values are a calculation and are not saved. */
public class YieldFragment extends Fragment {

    private static final String ARG_AREA = "area", ARG_PLANTS = "plants", ARG_YIELD = "yield", ARG_DAYS = "days";

    private View root;
    private EditText area, plantsIn, harvest, sold, price, days, seeds, nutrients, energy, labour, water, other;

    public static YieldFragment of(double areaM2, int plants, double yieldKg, int cycleDays) {
        YieldFragment f = new YieldFragment();
        Bundle b = new Bundle();
        b.putDouble(ARG_AREA, areaM2);
        b.putInt(ARG_PLANTS, plants);
        b.putDouble(ARG_YIELD, yieldKg);
        b.putInt(ARG_DAYS, cycleDays);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_yield, container, false);
        area = root.findViewById(R.id.y_area);
        plantsIn = root.findViewById(R.id.y_plants);
        harvest = root.findViewById(R.id.y_harvest);
        sold = root.findViewById(R.id.y_sold);
        price = root.findViewById(R.id.y_price);
        days = root.findViewById(R.id.y_days);
        seeds = root.findViewById(R.id.y_seeds);
        nutrients = root.findViewById(R.id.y_nutrients);
        energy = root.findViewById(R.id.y_energy);
        labour = root.findViewById(R.id.y_labour);
        water = root.findViewById(R.id.y_water);
        other = root.findViewById(R.id.y_other);

        Bundle a = getArguments();
        double yieldKg = a != null && a.getDouble(ARG_YIELD, 0) > 0 ? Math.round(a.getDouble(ARG_YIELD)) : 356;
        Ui.setNumber(area, a != null && a.getDouble(ARG_AREA, 0) > 0 ? a.getDouble(ARG_AREA) : 4000);
        Ui.setNumber(plantsIn, a != null && a.getInt(ARG_PLANTS, 0) > 0 ? a.getInt(ARG_PLANTS) : Double.NaN);
        Ui.setNumber(harvest, yieldKg);
        Ui.setNumber(sold, yieldKg);
        Ui.setNumber(price, 2);
        Ui.setNumber(days, a != null && a.getInt(ARG_DAYS, 0) > 0 ? a.getInt(ARG_DAYS) : 32);
        Ui.setNumber(seeds, 24);
        Ui.setNumber(nutrients, 90);
        Ui.setNumber(energy, 50);
        Ui.setNumber(labour, 60);
        Ui.setNumber(water, 20);
        Ui.setNumber(other, 32);
        root.findViewById(R.id.y_fill).setOnClickListener(v -> fillFromRecords());
        Ui.onChange(this::recalc, area, plantsIn, harvest, sold, price, days, seeds, nutrients, energy, labour, water, other);
        recalc();
        return root;
    }

    /** Replaces the example numbers with the totals saved in Harvest & Sales. */
    private void fillFromRecords() {
        com.vgi.core.ServiceLocator.repository(requireContext()).loadLedger(
                new com.vgi.data.repository.VgiRepository.Callback<com.vgi.domain.models.FarmLedger>() {
                    @Override public void onResult(com.vgi.domain.models.FarmLedger l) {
                        if (root == null) return;
                        if (l.harvestedKg <= 0 && l.soldKg <= 0 && l.totalExpenses() <= 0) {
                            com.google.android.material.snackbar.Snackbar.make(root,
                                    "No harvest, sale or expense records yet. Add them in Harvest & Sales.",
                                    com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
                            return;
                        }
                        Ui.setNumber(harvest, round2(l.marketableKg()));
                        Ui.setNumber(sold, round2(l.soldKg));
                        if (l.soldKg > 0) Ui.setNumber(price, round2(l.revenue / l.soldKg));
                        Ui.setNumber(seeds, round2(l.expenses(com.vgi.domain.models.ExpenseCategory.SEEDS)));
                        Ui.setNumber(nutrients, round2(l.expenses(com.vgi.domain.models.ExpenseCategory.NUTRIENTS)));
                        Ui.setNumber(energy, round2(l.expenses(com.vgi.domain.models.ExpenseCategory.ENERGY)));
                        Ui.setNumber(labour, round2(l.expenses(com.vgi.domain.models.ExpenseCategory.LABOUR)));
                        Ui.setNumber(water, round2(l.expenses(com.vgi.domain.models.ExpenseCategory.WATER)));
                        Ui.setNumber(other, round2(l.expenses(com.vgi.domain.models.ExpenseCategory.EQUIPMENT,
                                com.vgi.domain.models.ExpenseCategory.OTHER)));
                        com.google.android.material.snackbar.Snackbar.make(root,
                                "Filled from all saved records. Area, plants and cycle length are unchanged.",
                                com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
                    }
                });
    }

    private static double round2(double v) { return Math.round(v * 100) / 100.0; }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private static double v(EditText e) {
        double d = Formats.parse(e.getText());
        return Double.isNaN(d) || d < 0 ? 0 : d;
    }

    private void recalc() {
        if (root == null) return;
        double cSeeds = v(seeds), cNutr = v(nutrients), cEnergy = v(energy), cLabour = v(labour), cWater = v(water), cOther = v(other);
        double produced = v(harvest), soldKg = v(sold), p = v(price), a = v(area), plants = v(plantsIn), cycle = v(days);
        EconomicsCalculator.Result r = EconomicsCalculator.calculate(
                cSeeds + cNutr + cWater + cOther, cEnergy + cLabour, soldKg, p, produced);

        GridLayout summary = root.findViewById(R.id.yield_summary);
        summary.removeAllViews();
        Ui.stat(summary, R.drawable.ic_leaf, R.drawable.bg_tile_green, "Total yield", number(produced, 0) + " kg");
        Ui.stat(summary, R.drawable.ic_box, R.drawable.bg_tile_purple, "Total cost", money(r.totalCost));
        Ui.stat(summary, R.drawable.ic_coins, R.drawable.bg_tile_gold, "Revenue", money(r.revenue));
        Ui.stat(summary, R.drawable.ic_trend, R.drawable.bg_tile_green, "Net profit", money(r.netProfit));

        int green = color(R.color.chart_green), purple = color(R.color.chart_purple), gold = color(R.color.chart_gold),
                blue = color(R.color.chart_blue), grey = color(R.color.chart_grey), red = color(R.color.chart_red);

        DonutChartView profit = root.findViewById(R.id.y_profit_donut);
        String margin = Double.isNaN(r.marginPercent) ? "–" : number(r.marginPercent, 1) + "%";
        LinearLayout pl = root.findViewById(R.id.y_profit_legend);
        pl.removeAllViews();
        int none = android.graphics.Color.TRANSPARENT;
        if (r.netProfit >= 0) {
            // Ring = revenue, split into cost and profit.
            profit.setData(new float[]{(float) r.netProfit, (float) r.totalCost}, new int[]{green, purple},
                    margin, getString(R.string.profit_margin));
            Ui.legend(pl, none, "Revenue", money(r.revenue));
            Ui.legend(pl, purple, "Cost", money(r.totalCost));
            Ui.legend(pl, green, "Profit", money(r.netProfit));
        } else {
            // Ring = cost, split into the part revenue covers and the loss.
            profit.setData(new float[]{(float) Math.max(0, r.revenue), (float) -r.netProfit}, new int[]{purple, red},
                    margin, getString(R.string.profit_margin));
            Ui.legend(pl, none, "Cost", money(r.totalCost));
            Ui.legend(pl, purple, "Revenue", money(r.revenue));
            Ui.legend(pl, red, "Loss", money(r.netProfit));
        }

        LinearLayout ind = root.findViewById(R.id.y_indicators);
        ind.removeAllViews();
        Ui.kv(ind, R.drawable.ic_grid, "Yield / area", a > 0 ? number(produced / a * 10000, 0) + " kg/ha" : "–");
        Ui.kv(ind, R.drawable.ic_leaf, "Yield / plant", plants > 0 ? number(produced / plants, 3) + " kg" : "–");
        Ui.kv(ind, R.drawable.ic_coins, "Cost per kg", money(r.costPerKg));
        Ui.kv(ind, R.drawable.ic_ruler, "Break-even yield", p > 0 ? number(r.totalCost / p, 0) + " kg" : "–");
        Ui.kv(ind, R.drawable.ic_trend, "ROI (cycle)", r.totalCost > 0 ? number(r.netProfit / r.totalCost * 100, 1) + " %" : "–");
        Ui.kv(ind, R.drawable.ic_calendar, "Profit / day", cycle > 0 ? money(r.netProfit / cycle) : "–");
        Ui.kv(ind, R.drawable.ic_barn, "Net profit / ha", a > 0 ? number(r.netProfit / a * 10000, 0) : "–");

        DonutChartView costs = root.findViewById(R.id.y_cost_donut);
        float[] parts = {(float) cNutr, (float) cEnergy, (float) cLabour, (float) cSeeds, (float) (cWater + cOther)};
        int[] cols = {green, blue, gold, purple, grey};
        String[] names = {"Nutrients", "Energy", "Labour", "Seeds", "Water & other"};
        costs.setData(parts, cols, number(r.totalCost, 0), getString(R.string.total_cost));
        LinearLayout cl = root.findViewById(R.id.y_cost_legend);
        cl.removeAllViews();
        for (int i = 0; i < parts.length; i++) {
            Ui.legend(cl, cols[i], names[i], r.totalCost > 0 ? number(parts[i] / r.totalCost * 100, 1) + " %" : "–");
        }
    }

    private int color(int res) { return ContextCompat.getColor(requireContext(), res); }

    private String money(double v) {
        return com.vgi.core.utilities.Formats.money(requireContext(), v);
    }
}
