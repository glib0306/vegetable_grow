package com.vgi.feature.planning;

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
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.PlantingBatch;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.GrowthSimulator;
import com.vgi.domain.usecases.SpacingCalculator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static com.vgi.core.utilities.Formats.number;

/** FR-015 crop planning: spacing, plant count, schedule, inputs and expected output for one crop. */
public class CultivationPlanFragment extends Fragment {

    private static final String ARG_SPECIES = "species_id";

    private View root;
    private VgiRepository repo;
    private List<VegetableSpecies> species = Collections.emptyList();
    private VegetableSpecies crop;
    private EnvironmentType env = EnvironmentType.GREENHOUSE;
    private EditText area, access, inRow, row;
    private int plants;
    private GrowthSimulator.Result sim;

    public static CultivationPlanFragment of(long speciesId) {
        CultivationPlanFragment f = new CultivationPlanFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_SPECIES, speciesId);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_plan, container, false);
        repo = ServiceLocator.repository(requireContext());
        area = root.findViewById(R.id.plan_area);
        access = root.findViewById(R.id.plan_access);
        inRow = root.findViewById(R.id.plan_in_row);
        row = root.findViewById(R.id.plan_row);

        List<String> envNames = new ArrayList<>();
        for (EnvironmentType t : EnvironmentType.values()) envNames.add(t.getDisplayName());
        AutoCompleteTextView envView = root.findViewById(R.id.plan_environment);
        envView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, envNames));
        envView.setText(env.getDisplayName(), false);
        envView.setOnItemClickListener((p, v, pos, id) -> {
            env = EnvironmentType.values()[pos];
            Ui.setNumber(access, env.defaultAccessFraction() * 100);
            recalc();
        });
        Ui.setNumber(area, 100);
        Ui.setNumber(access, env.defaultAccessFraction() * 100);
        Ui.onChange(this::recalc, area, access, inRow, row);

        root.findViewById(R.id.plan_simulate).setOnClickListener(v -> {
            if (crop != null) main().push(GrowthSimulationFragment.of(crop.id, val(area, 10)), getString(R.string.title_simulation));
        });
        root.findViewById(R.id.plan_yield).setOnClickListener(v -> {
            if (crop == null || sim == null) return;
            double mid = (sim.yieldKgMin + sim.yieldKgMax) / 2;
            main().push(YieldFragment.of(val(area, 0), plants, mid, Math.max(0, sim.daysToHarvest)), getString(R.string.title_yield));
        });
        root.findViewById(R.id.plan_plant).setOnClickListener(v -> plantAtLocation());

        long wanted = getArguments() != null ? getArguments().getLong(ARG_SPECIES, -1) : -1;
        repo.listVegetables(list -> {
            species = list;
            setCrop(PlanningData.find(list, wanted, "Tomato"));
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
        Ui.bindCropHeader(root.findViewById(R.id.crop_header), s, new String[]{s.category, s.family},
                v -> Ui.pickCrop(requireContext(), species, this::setCrop));
        Ui.setNumber(inRow, s.inRowSpacingCm);
        Ui.setNumber(row, s.rowSpacingCm);
        recalc();
    }

    private static double val(EditText e, double fallback) {
        double v = Formats.parse(e.getText());
        return Double.isNaN(v) ? fallback : v;
    }

    private void recalc() {
        if (crop == null || root == null) return;
        double a = val(area, 0), acc = val(access, 0) / 100.0, ir = val(inRow, 0), rw = val(row, 0);
        TextView density = root.findViewById(R.id.plan_density);
        try {
            plants = SpacingCalculator.plantsForArea(a, Math.max(0, Math.min(0.9, acc)), ir, rw, SpacingCalculator.Layout.RECTANGULAR);
            double perM2 = SpacingCalculator.plantsPerSquareMetre(ir, rw, SpacingCalculator.Layout.RECTANGULAR);
            density.setText(String.format(Locale.getDefault(), "≈ %,d plants\n%s plants/m² at %s × %s cm",
                    plants, number(perM2, 1), number(ir, 0), number(rw, 0)));
        } catch (IllegalArgumentException e) {
            plants = 0;
            density.setText(R.string.plan_enter_values);
        }

        double optimum = (crop.tempOptLowC + crop.tempOptHighC) / 2;
        sim = GrowthSimulator.simulate(crop, optimum, Math.max(0, a), env.referenceEt0());
        if (sim.stages.size() < 6) return;
        int total = Math.max(1, sim.daysToHarvest);
        ((TextView) root.findViewById(R.id.plan_schedule_title))
                .setText(getString(R.string.plan_schedule_title, total));

        LinearLayout stages = root.findViewById(R.id.plan_stages);
        stages.removeAllViews();
        int veg = sim.stages.get(2).startDay, flower = sim.stages.get(3).startDay,
                fruit = sim.stages.get(4).startDay, mature = sim.stages.get(5).startDay;
        Ui.stageBox(stages, R.drawable.bg_tile_green, R.drawable.ic_leaf, "Nursery", "0–" + (veg - 1) + " d");
        if (PlanningData.fruiting(crop)) {
            Ui.stageBox(stages, R.drawable.bg_tile_teal, R.drawable.ic_leaf, "Vegetative", veg + "–" + (flower - 1) + " d");
            Ui.stageBox(stages, R.drawable.bg_tile_gold, R.drawable.ic_sun, "Flowering", flower + "–" + (fruit - 1) + " d");
            Ui.stageBox(stages, R.drawable.bg_tile_red, R.drawable.ic_check, "Fruiting", fruit + "–" + total + " d");
        } else {
            Ui.stageBox(stages, R.drawable.bg_tile_teal, R.drawable.ic_leaf, "Growth", veg + "–" + (fruit - 1) + " d");
            Ui.stageBox(stages, R.drawable.bg_tile_gold, R.drawable.ic_sun, "Bulking", fruit + "–" + (mature - 1) + " d");
            Ui.stageBox(stages, R.drawable.bg_tile_red, R.drawable.ic_check, "Harvest", mature + "–" + total + " d");
        }

        long today = Formats.todayEpochDay();
        LinearLayout in = root.findViewById(R.id.plan_inputs);
        in.removeAllViews();
        Ui.kv(in, R.drawable.ic_drop, "Water", number(sim.waterLitres, 0) + " L");
        Ui.kv(in, R.drawable.ic_leaf, "Seeds", plants > 0 ? String.valueOf(SpacingCalculator.seedsRequired(plants, 0.85, 0.10)) : "–");
        Ui.kv(in, R.drawable.ic_sun, "ET₀", number(env.referenceEt0(), 1) + " mm/d");
        Ui.kv(in, R.drawable.ic_thermo, "Temp.", number(crop.tempOptLowC, 0) + "–" + number(crop.tempOptHighC, 0) + " °C");

        LinearLayout out = root.findViewById(R.id.plan_outputs);
        out.removeAllViews();
        Ui.kv(out, R.drawable.ic_chart, "Yield", number(sim.yieldKgMin, 0) + "–" + number(sim.yieldKgMax, 0) + " kg");
        Ui.kv(out, R.drawable.ic_leaf, "Per plant", plants > 0
                ? number(sim.yieldKgMin / plants, 2) + "–" + number(sim.yieldKgMax / plants, 2) + " kg" : "–");
        Ui.kv(out, R.drawable.ic_calendar, "Harvest", Formats.date(today + total));
        Ui.kv(out, R.drawable.ic_trend, "Cycle", total + " days");
    }

    private void plantAtLocation() {
        if (crop == null) return;
        if (plants <= 0) {
            Snackbar.make(root, R.string.plan_enter_values, Snackbar.LENGTH_LONG).show();
            return;
        }
        repo.listLocations(locs -> {
            if (root == null) return;
            if (locs.isEmpty()) {
                Snackbar.make(root, R.string.plan_no_locations, Snackbar.LENGTH_LONG)
                        .setAction(R.string.nav_farm, v -> main().selectTab(R.id.nav_locations)).show();
                return;
            }
            String[] names = new String[locs.size()];
            for (int i = 0; i < names.length; i++) names[i] = locs.get(i).name + " · " + locs.get(i).environment.getDisplayName();
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(getString(R.string.plan_plant_where, plants, crop.commonName))
                    .setItems(names, (d, w) -> saveBatch(locs.get(w)))
                    .show();
        });
    }

    private void saveBatch(Location l) {
        PlantingBatch b = new PlantingBatch();
        b.locationId = l.id;
        b.speciesId = crop.id;
        b.plantCount = plants;
        b.plantingEpochDay = Formats.todayEpochDay();
        b.expectedHarvestEpochDay = b.plantingEpochDay + Math.max(1, sim.daysToHarvest);
        repo.addBatch(b, new VgiRepository.Callback<Long>() {
            @Override public void onResult(Long id) {
                if (root != null) Snackbar.make(root, getString(R.string.plan_saved, crop.commonName, l.name), Snackbar.LENGTH_LONG).show();
            }
            @Override public void onError(Exception e) {
                if (root != null) Snackbar.make(root, String.valueOf(e.getMessage()), Snackbar.LENGTH_LONG).show();
            }
        });
    }
}
