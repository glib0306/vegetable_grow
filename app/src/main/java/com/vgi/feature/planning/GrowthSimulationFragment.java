package com.vgi.feature.planning;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.GrowthCurveView;
import com.vgi.core.ui.Ui;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.GrowthSimulator;

import java.util.Collections;
import java.util.List;

import static com.vgi.core.utilities.Formats.number;

/** FR-018 crop growth simulation with live −/+ inputs. */
public class GrowthSimulationFragment extends Fragment {

    private static final String ARG_SPECIES = "species_id";
    private static final String ARG_AREA = "area";

    private View root;
    private List<VegetableSpecies> species = Collections.emptyList();
    private VegetableSpecies crop;
    private Ui.Stepper temp, area, et0;
    private GrowthSimulator.Result last;

    public static GrowthSimulationFragment of(long speciesId, double areaM2) {
        GrowthSimulationFragment f = new GrowthSimulationFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_SPECIES, speciesId);
        b.putDouble(ARG_AREA, areaM2);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_simulation, container, false);
        Bundle args = getArguments();
        double startArea = args != null && args.getDouble(ARG_AREA, 0) > 0 ? args.getDouble(ARG_AREA) : 10;
        LinearLayout steppers = root.findViewById(R.id.sim_steppers);
        temp = Ui.stepper(steppers, R.drawable.ic_thermo, "Mean temperature", "%.0f °C", 20, 1, -5, 45, this::recalc);
        area = Ui.stepper(steppers, R.drawable.ic_grid, "Growing area", "%.0f m²", Math.round(startArea), 1, 1, 100000, this::recalc);
        et0 = Ui.stepper(steppers, R.drawable.ic_sun, "Reference ET₀", "%.1f mm/d", 4, 0.5, 0.5, 12, this::recalc);

        root.findViewById(R.id.sim_plan).setOnClickListener(v -> {
            if (crop != null) main().push(CultivationPlanFragment.of(crop.id), getString(R.string.title_plan));
        });
        root.findViewById(R.id.sim_yield).setOnClickListener(v -> {
            if (crop == null || last == null || last.daysToHarvest < 0) return;
            int plants = crop.inRowSpacingCm > 0 && crop.rowSpacingCm > 0
                    ? com.vgi.domain.usecases.SpacingCalculator.plantsForArea(area.value, 0.15, crop.inRowSpacingCm,
                            crop.rowSpacingCm, com.vgi.domain.usecases.SpacingCalculator.Layout.RECTANGULAR) : 0;
            main().push(YieldFragment.of(area.value, plants, (last.yieldKgMin + last.yieldKgMax) / 2, last.daysToHarvest),
                    getString(R.string.title_yield));
        });

        long wanted = args != null ? args.getLong(ARG_SPECIES, -1) : -1;
        ServiceLocator.repository(requireContext()).listVegetables(list -> {
            species = list;
            setCrop(PlanningData.find(list, wanted, "Lettuce"));
        });
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private MainActivity main() { return (MainActivity) requireActivity(); }

    private void setCrop(VegetableSpecies s) {
        if (s == null || root == null) return;
        crop = s;
        Ui.bindCropHeader(root.findViewById(R.id.crop_header), s,
                new String[]{s.category, s.hydroponicSuitable ? "Hydroponic OK" : null},
                v -> Ui.pickCrop(requireContext(), species, this::setCrop));
        temp.set(Math.round((s.tempOptLowC + s.tempOptHighC) / 2));
        recalc();
    }

    private void recalc() {
        if (crop == null || root == null) return;
        GrowthSimulator.Result r = GrowthSimulator.simulate(crop, temp.value, area.value, et0.value);
        last = r;
        LinearLayout results = root.findViewById(R.id.sim_results);
        LinearLayout preview = root.findViewById(R.id.sim_preview);
        TextView limits = root.findViewById(R.id.sim_limits);
        GrowthCurveView curve = root.findViewById(R.id.sim_curve);
        results.removeAllViews();
        preview.removeAllViews();

        if (r.daysToHarvest < 0) {
            Ui.kv(results, R.drawable.ic_calendar, "Growth cycle", "No development");
            curve.setData(0, null);
        } else {
            Ui.kv(results, R.drawable.ic_calendar, "Growth cycle", r.daysToHarvest + " days");
            Ui.kv(results, R.drawable.ic_leaf, "Expected yield", number(r.yieldKgMin, 1) + " – " + number(r.yieldKgMax, 1) + " kg");
            Ui.kv(results, R.drawable.ic_grid, "Yield per m²", number(r.yieldKgMin / area.value, 1) + " – " + number(r.yieldKgMax / area.value, 1) + " kg");
            Ui.kv(results, R.drawable.ic_drop, "Season water use", number(r.waterLitres, 0) + " L");
            Ui.kv(results, R.drawable.ic_thermo, "Degree-days needed", number(r.requiredGdd, 0) + " (" + number(r.gddPerDay, 1) + "/day)");

            int[] marks = new int[r.stages.size() - 1];
            for (int i = 1; i < r.stages.size(); i++) marks[i - 1] = r.stages.get(i).startDay;
            curve.setData(r.daysToHarvest, marks);

            // Growth preview: four snapshots, the leaf grows with relative biomass.
            int[] days = {r.daysToHarvest / 4, r.daysToHarvest / 2, r.daysToHarvest * 3 / 4, r.daysToHarvest};
            for (int d : days) preview.addView(snapshot(d, GrowthCurveView.relativeBiomass(d, r.daysToHarvest)));
        }
        if (r.limitations.isEmpty()) {
            limits.setVisibility(View.GONE);
        } else {
            limits.setVisibility(View.VISIBLE);
            limits.setText("⚠ " + android.text.TextUtils.join("\n⚠ ", r.limitations));
        }
    }

    private View snapshot(int day, float biomass) {
        LinearLayout col = new LinearLayout(requireContext());
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        ImageView leaf = new ImageView(requireContext());
        leaf.setImageResource(R.drawable.ic_leaf);
        leaf.setImageTintList(ContextCompat.getColorStateList(requireContext(), R.color.chart_green));
        int size = Ui.dp(requireContext(), 18 + 38 * biomass);
        col.addView(leaf, new LinearLayout.LayoutParams(size, size));
        TextView label = new TextView(requireContext());
        label.setText("D" + day);
        label.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
        col.addView(label);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return col;
    }
}
