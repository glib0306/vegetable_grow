package com.vgi.feature.dashboard;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ui.Ui;
import com.vgi.core.ui.CropImages;
import com.vgi.core.ui.DonutChartView;
import com.vgi.core.utilities.Formats;
import com.vgi.domain.models.DashboardSummary;
import com.vgi.domain.models.PlantingBatch;
import com.vgi.domain.usecases.CropProgress;
import com.vgi.feature.planning.CultivationPlanFragment;
import com.vgi.feature.planning.GrowthSimulationFragment;
import com.vgi.feature.planning.YieldFragment;
import com.vgi.feature.tools.PlannedModuleFragment;
import com.vgi.feature.harvest.HarvestFragment;
import com.vgi.feature.reports.ReportsFragment;
import com.vgi.feature.soil.SoilFragment;
import com.vgi.feature.batch.BatchFragment;

/** Home: hero, module tiles and a live overview of the user's own data (FR-001). */
public class HomeFragment extends Fragment {

    private DashboardViewModel vm;
    private View root;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_home, container, false);
        vm = new ViewModelProvider(this).get(DashboardViewModel.class);
        buildTiles(inflater);
        vm.summary().observe(getViewLifecycleOwner(), this::render);
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        vm.refresh();
    }

    private MainActivity main() { return (MainActivity) requireActivity(); }

    // ---------------------------------------------------------------- tiles

    private void buildTiles(LayoutInflater inf) {
        GridLayout grid = root.findViewById(R.id.tile_grid);
        tile(inf, grid, "Crops &\nVarieties", R.drawable.ic_leaf, R.drawable.bg_tile_green, false,
                v -> main().selectTab(R.id.nav_vegetables));
        tile(inf, grid, "Identify\nPlant (AI)", R.drawable.ic_camera, R.drawable.bg_tile_purple, true,
                v -> planned(PlannedModuleFragment.IDENTIFY));
        tile(inf, grid, "Pests &\nDiseases", R.drawable.ic_bug, R.drawable.bg_tile_red, false,
                v -> main().push(new com.vgi.feature.pests.PestsFragment(), getString(R.string.title_pests)));
        tile(inf, grid, "Cultivation\nPlan", R.drawable.ic_calendar, R.drawable.bg_tile_blue, false,
                v -> main().push(new CultivationPlanFragment(), getString(R.string.title_plan)));
        tile(inf, grid, "Farm\nManagement", R.drawable.ic_barn, R.drawable.bg_tile_green, false,
                v -> main().selectTab(R.id.nav_locations));
        tile(inf, grid, "Environment\n& Sensors", R.drawable.ic_thermo, R.drawable.bg_tile_teal, false,
                v -> main().push(new com.vgi.feature.environment.EnvironmentFragment(), getString(R.string.title_environment)));
        tile(inf, grid, "Harvest\n& Sales", R.drawable.ic_box, R.drawable.bg_tile_red, false,
                v -> main().push(new HarvestFragment(), getString(R.string.title_harvest)));
        tile(inf, grid, "Greenhouse\nAutomation", R.drawable.ic_greenhouse, R.drawable.bg_tile_teal, true,
                v -> planned(PlannedModuleFragment.AUTOMATION));
        tile(inf, grid, "Hydroponics\n& Aeroponics", R.drawable.ic_flask, R.drawable.bg_tile_blue, false,
                v -> main().push(new com.vgi.feature.hydro.HydroFragment(), getString(R.string.title_hydro)));
        tile(inf, grid, "Growth\nSimulation", R.drawable.ic_chart, R.drawable.bg_tile_purple, false,
                v -> main().push(new GrowthSimulationFragment(), getString(R.string.title_simulation)));
        tile(inf, grid, "Yield &\nProfitability", R.drawable.ic_coins, R.drawable.bg_tile_gold, false,
                v -> main().push(new YieldFragment(), getString(R.string.title_yield)));
        tile(inf, grid, "Learning\n& Guide", R.drawable.ic_school, R.drawable.bg_tile_blue, false,
                v -> main().push(new com.vgi.feature.learning.LearningFragment(), getString(R.string.title_learning)));
        tile(inf, grid, "Reports &\nExport", R.drawable.ic_dashboard, R.drawable.bg_tile_purple, false,
                v -> main().push(new ReportsFragment(), getString(R.string.title_reports)));
        tile(inf, grid, "Water &\nIrrigation", R.drawable.ic_drop, R.drawable.bg_tile_blue, false,
                v -> main().push(new com.vgi.feature.water.WaterFragment(), getString(R.string.title_water)));
        tile(inf, grid, "Soil &\nFertilizer", R.drawable.ic_flask, R.drawable.bg_tile_green, false,
                v -> main().push(new SoilFragment(), getString(R.string.title_soil)));
        tile(inf, grid, "Backup &\nSettings", R.drawable.ic_settings, R.drawable.bg_tile_gold, false,
                v -> main().selectTab(R.id.nav_settings));
    }

    private void planned(String module) {
        PlannedModuleFragment f = PlannedModuleFragment.of(module);
        main().push(f, PlannedModuleFragment.titleOf(module));
    }

    private void tile(LayoutInflater inf, GridLayout grid, String label, @DrawableRes int icon,
                      @DrawableRes int bg, boolean soon, View.OnClickListener click) {
        View t = inf.inflate(R.layout.item_home_tile, grid, false);
        t.setBackgroundResource(bg);
        ((ImageView) t.findViewById(R.id.tile_icon)).setImageResource(icon);
        ((TextView) t.findViewById(R.id.tile_label)).setText(label);
        t.findViewById(R.id.tile_badge).setVisibility(soon ? View.VISIBLE : View.GONE);
        t.setContentDescription(label.replace('\n', ' '));
        t.setOnClickListener(click);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = dp(108);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        grid.addView(t, lp);
    }

    // ---------------------------------------------------------------- data

    private void render(DashboardSummary s) {
        GridLayout stats = root.findViewById(R.id.stat_grid);
        stats.removeAllViews();
        stat(stats, R.drawable.ic_barn, R.drawable.bg_tile_green, getString(R.string.short_locations), String.valueOf(s.locationCount));
        stat(stats, R.drawable.ic_grid, R.drawable.bg_tile_teal, getString(R.string.short_area), Formats.area(requireContext(), s.totalAreaM2));
        stat(stats, R.drawable.ic_leaf, R.drawable.bg_tile_green, getString(R.string.short_batches), String.valueOf(s.activeBatchCount));
        stat(stats, R.drawable.ic_greenhouse, R.drawable.bg_tile_blue, getString(R.string.short_environments), s.environmentCount + " / 10");
        stat(stats, R.drawable.ic_search, R.drawable.bg_tile_purple, getString(R.string.short_species), String.valueOf(s.speciesCount));
        stat(stats, R.drawable.ic_coins, R.drawable.bg_tile_gold, getString(R.string.short_profit), Formats.number(s.totalRevenue - s.totalExpenses, 0));

        long today = Formats.todayEpochDay();
        int growing = 0, flowering = 0, fruiting = 0, ready = 0;
        for (PlantingBatch b : s.upcomingHarvests) {
            CropProgress.Stage st = CropProgress.stage(CropProgress.fraction(b.plantingEpochDay, b.expectedHarvestEpochDay, today));
            switch (st) {
                case READY: ready++; break;
                case FLOWERING: flowering++; break;
                case FRUITING: case MATURITY: fruiting++; break;
                default: growing++;
            }
        }
        int cGreen = color(R.color.chart_green), cBlue = color(R.color.chart_blue),
                cGold = color(R.color.chart_gold), cGrey = color(R.color.chart_grey);
        DonutChartView donut = root.findViewById(R.id.status_donut);
        donut.setData(new float[]{growing, flowering, fruiting, ready}, new int[]{cGreen, cBlue, cGold, cGrey},
                String.valueOf(s.upcomingHarvests.size()), getString(R.string.crops_label));
        LinearLayout legend = root.findViewById(R.id.status_legend);
        legend.removeAllViews();
        legend(legend, cGreen, getString(R.string.stage_growing), growing);
        legend(legend, cBlue, getString(R.string.stage_flowering), flowering);
        legend(legend, cGold, getString(R.string.stage_fruiting), fruiting);
        legend(legend, cGrey, getString(R.string.stage_ready), ready);

        LinearLayout progress = root.findViewById(R.id.progress_list);
        progress.removeAllViews();
        LinearLayout harvests = root.findViewById(R.id.harvest_list);
        harvests.removeAllViews();
        if (s.upcomingHarvests.isEmpty()) {
            progress.addView(caption(getString(R.string.no_batches_short)));
            harvests.addView(caption(getString(R.string.no_harvests)));
            return;
        }
        LayoutInflater inf = LayoutInflater.from(requireContext());
        int shown = 0;
        for (PlantingBatch b : s.upcomingHarvests) {
            if (shown++ >= 6) break;
            double f = CropProgress.fraction(b.plantingEpochDay, b.expectedHarvestEpochDay, today);
            View row = inf.inflate(R.layout.item_progress_row, progress, false);
            bindCropImage(row.findViewById(R.id.row_image), b.speciesName);
            ((TextView) row.findViewById(R.id.row_title)).setText(b.speciesName + " × " + b.plantCount);
            ((TextView) row.findViewById(R.id.row_percent)).setText(Math.round(f * 100) + "%");
            ((TextView) row.findViewById(R.id.row_subtitle)).setText(
                    b.locationName + " · " + CropProgress.label(CropProgress.stage(f)));
            ((LinearProgressIndicator) row.findViewById(R.id.row_progress)).setProgressCompat((int) Math.round(f * 100), false);
            row.setBackgroundResource(outValue(android.R.attr.selectableItemBackground));
            row.setOnClickListener(v -> main().push(BatchFragment.of(b.id), getString(R.string.title_batch)));
            progress.addView(row);
        }
        shown = 0;
        for (PlantingBatch b : s.upcomingHarvests) {
            if (shown++ >= 5) break;
            long days = b.expectedHarvestEpochDay - today;
            String when;
            int c;
            if (days > 0) { when = getString(R.string.harvest_in_days, (int) days); c = days <= 7 ? R.color.status_warn : R.color.text_primary; }
            else if (days == 0) { when = getString(R.string.harvest_today); c = R.color.status_good; }
            else { when = getString(R.string.harvest_overdue, (int) -days); c = R.color.status_bad; }
            TextView t = caption(getString(R.string.harvest_line, b.speciesName, b.plantCount, b.locationName, when));
            t.setTextColor(color(c));
            t.setTextSize(14);
            // Tapping a harvest line opens the harvest dialog for that batch.
            t.setPadding(0, Ui.dp(requireContext(), 6), 0, Ui.dp(requireContext(), 6));
            t.setBackgroundResource(outValue(android.R.attr.selectableItemBackground));
            t.setOnClickListener(v -> main().push(HarvestFragment.of(b.id), getString(R.string.title_harvest)));
            harvests.addView(t);
        }
    }

    private int outValue(int attr) {
        android.util.TypedValue tv = new android.util.TypedValue();
        requireContext().getTheme().resolveAttribute(attr, tv, true);
        return tv.resourceId;
    }

    static void bindCropImage(ImageView v, String name) {
        int res = CropImages.forName(name);
        if (res != 0) {
            v.setImageResource(res);
            v.setBackground(null);
            v.setPadding(0, 0, 0, 0);
            v.setImageTintList(null);
        } else {
            int p = (int) (10 * v.getResources().getDisplayMetrics().density);
            v.setBackgroundResource(R.drawable.bg_tile_green);
            v.setImageResource(R.drawable.ic_leaf);
            v.setPadding(p, p, p, p);
        }
    }

    private void stat(GridLayout grid, int icon, int bg, String label, String value) {
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.item_mini_stat, grid, false);
        ImageView i = v.findViewById(R.id.stat_icon);
        i.setImageResource(icon);
        i.setBackgroundResource(bg);
        ((TextView) v.findViewById(R.id.stat_label)).setText(label);
        ((TextView) v.findViewById(R.id.stat_value)).setText(value);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        grid.addView(v, lp);
    }

    private void legend(LinearLayout parent, int color, String label, int value) {
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.item_legend, parent, false);
        v.findViewById(R.id.legend_dot).setBackgroundColor(color);
        ((TextView) v.findViewById(R.id.legend_label)).setText(label);
        ((TextView) v.findViewById(R.id.legend_value)).setText(String.valueOf(value));
        parent.addView(v);
    }

    private TextView caption(String text) {
        TextView t = new TextView(requireContext());
        t.setText(text);
        t.setTextColor(color(R.color.text_secondary));
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private int color(int res) { return ContextCompat.getColor(requireContext(), res); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
