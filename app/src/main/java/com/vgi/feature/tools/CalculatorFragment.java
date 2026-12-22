package com.vgi.feature.tools;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.GrowingConditions;
import com.vgi.domain.models.SuitabilityResult;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.ContainerCalculator;
import com.vgi.domain.usecases.IrrigationCalculator;
import com.vgi.domain.usecases.SpacingCalculator;
import com.vgi.domain.usecases.SuitabilityEngine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static com.vgi.core.utilities.Formats.number;
import static com.vgi.core.utilities.Formats.parse;

/** One calculator per screen: suitability, spacing, containers or irrigation. */
public class CalculatorFragment extends Fragment {

    public static final String SUITABILITY = "su";
    public static final String SPACING = "sp";
    public static final String CONTAINER = "ct";
    public static final String IRRIGATION = "ir";
    private static final String ARG_SECTION = "section";

    public static CalculatorFragment of(String section) {
        CalculatorFragment f = new CalculatorFragment();
        Bundle b = new Bundle();
        b.putString(ARG_SECTION, section);
        f.setArguments(b);
        return f;
    }


    private View root;
    private List<VegetableSpecies> species = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_tools, container, false);

        List<String> envNames = new ArrayList<>();
        for (EnvironmentType t : EnvironmentType.values()) envNames.add(t.getDisplayName());
        dropdown(R.id.su_environment, envNames, 0);
        dropdown(R.id.ct_shape, list(R.array.container_shapes), 0);
        dropdown(R.id.ir_method, list(R.array.irrigation_methods), 0);

        ServiceLocator.repository(requireContext()).listVegetables(l -> species = l);

        click(R.id.su_calc, R.id.su_result, this::suitability);
        click(R.id.sp_calc, R.id.sp_result, this::spacing);
        click(R.id.ct_calc, R.id.ct_result, this::container);
        click(R.id.ir_calc, R.id.ir_result, this::irrigation);
        String section = getArguments() != null ? getArguments().getString(ARG_SECTION, SUITABILITY) : SUITABILITY;
        int[] cards = {R.id.card_su, R.id.card_sp, R.id.card_ct, R.id.card_ir};
        String[] keys = {SUITABILITY, SPACING, CONTAINER, IRRIGATION};
        for (int i = 0; i < cards.length; i++) {
            root.findViewById(cards[i]).setVisibility(keys[i].equals(section) ? View.VISIBLE : View.GONE);
        }
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private interface Calc { String run(); }

    private void click(int buttonId, int resultId, Calc calc) {
        root.findViewById(buttonId).setOnClickListener(v -> {
            String text;
            try {
                text = calc.run();
            } catch (IllegalArgumentException e) {
                text = "Check the inputs: " + e.getMessage();
            }
            ((TextView) root.findViewById(resultId)).setText(text);
        });
    }

    // --- Suitability (SRS 6.1 / 6.3) ---
    private String suitability() {
        if (species.isEmpty()) return "Vegetable data is still loading.";
        GrowingConditions c = new GrowingConditions();
        c.environment = EnvironmentType.values()[selected(R.id.su_environment)];
        c.avgTempC = val(R.id.su_avg);
        c.minTempC = val(R.id.su_min);
        c.maxTempC = val(R.id.su_max);
        c.lightHours = val(R.id.su_light);
        c.ph = val(R.id.su_ph);
        c.containerLitres = val(R.id.su_container);
        double season = val(R.id.su_season);
        c.seasonDaysRemaining = Double.isNaN(season) ? -1 : (int) season;

        List<SuitabilityResult> ranked = SuitabilityEngine.rank(species, c);
        StringBuilder good = new StringBuilder();
        StringBuilder marginal = new StringBuilder();
        int unsuitable = 0;
        for (SuitabilityResult r : ranked) {
            switch (r.getRating()) {
                case SUITABLE:
                    good.append("✓ ").append(r.species.commonName).append(" (").append(r.score).append(")\n");
                    break;
                case MARGINAL:
                    marginal.append("~ ").append(r.species.commonName).append(" (").append(r.score).append("): ")
                            .append(r.warnings.isEmpty() ? "" : r.warnings.get(0));
                    if (!r.recommendations.isEmpty()) marginal.append(" → ").append(r.recommendations.get(0));
                    marginal.append('\n');
                    break;
                default:
                    unsuitable++;
            }
        }
        StringBuilder out = new StringBuilder();
        out.append("Suitable:\n").append(good.length() > 0 ? good : "none\n");
        if (marginal.length() > 0) out.append("\nPossible with changes:\n").append(marginal);
        out.append("\nNot suitable here: ").append(unsuitable).append(" species.");
        return out.toString();
    }

    // --- Spacing (SRS 6.2) ---
    private String spacing() {
        double inRow = val(R.id.sp_in_row), row = val(R.id.sp_row);
        double length = val(R.id.sp_length), width = val(R.id.sp_width);
        double access = val(R.id.sp_access);
        boolean tri = ((CompoundButton) root.findViewById(R.id.sp_triangular)).isChecked();
        SpacingCalculator.Layout layout = tri ? SpacingCalculator.Layout.TRIANGULAR : SpacingCalculator.Layout.RECTANGULAR;
        double density = SpacingCalculator.plantsPerSquareMetre(inRow, row, layout);
        double area = length * width;
        int plants = SpacingCalculator.plantsForArea(area, Double.isNaN(access) ? 0 : access / 100.0, inRow, row, layout);
        int grid = SpacingCalculator.maxPlantsInBed(length, width, inRow, row);
        return String.format(Locale.getDefault(),
                "Density: %s plants/m²\nArea: %s m²\nPlants for the area (after paths): %d\nWhole-plant grid in the bed: %d\nSeeds at 85%% germination +10%%: %d",
                number(density, 2), number(area, 2), plants, grid,
                SpacingCalculator.seedsRequired(Math.max(plants, 1), 0.85, 0.10));
    }

    // --- Container volume (FR-014) ---
    private String container() {
        double litres;
        double depth = val(R.id.ct_depth);
        switch (selected(R.id.ct_shape)) {
            case 1: litres = ContainerCalculator.cylindricalLitres(val(R.id.ct_diameter), depth); break;
            case 2: litres = ContainerCalculator.taperedLitres(val(R.id.ct_diameter), val(R.id.ct_bottom), depth); break;
            default: litres = ContainerCalculator.rectangularLitres(val(R.id.ct_length), val(R.id.ct_width), depth);
        }
        StringBuilder sb = new StringBuilder(String.format(Locale.getDefault(),
                "Volume: %s L\nWet potting mix: about %s kg (check balcony/rooftop load limits with a professional)\n\nFits by root volume:\n",
                number(litres, 1), number(ContainerCalculator.wetMediaMassKg(litres, 1.0), 0)));
        int shown = 0;
        for (VegetableSpecies s : species) {
            if (!s.containerSuitable || s.minContainerLitres <= 0) continue;
            int n = ContainerCalculator.plantsByVolume(litres, s.minContainerLitres);
            if (n > 0) {
                sb.append(s.commonName).append(": ").append(n).append('\n');
                shown++;
            }
        }
        if (shown == 0) sb.append("No species fit; use a larger container.");
        return sb.toString().trim();
    }

    // --- Irrigation (FR-021) ---
    private String irrigation() {
        String[] methods = {"DRIP", "SPRINKLER", "MANUAL", "HYDROPONIC"};
        String method = methods[selected(R.id.ir_method)];
        double etc = IrrigationCalculator.cropEvapotranspirationMm(val(R.id.ir_et0), val(R.id.ir_kc));
        double rain = val(R.id.ir_rain);
        double net = IrrigationCalculator.netIrrigationMm(etc, Double.isNaN(rain) ? 0 : rain);
        double eff = IrrigationCalculator.efficiencyFor(method);
        double litres = IrrigationCalculator.grossLitres(net, val(R.id.ir_area), eff);
        return String.format(Locale.getDefault(),
                "Crop water use (ETc): %s mm/day\nNet irrigation: %s mm/day\nWater to apply at %.0f%% efficiency: %s L/day (%s L/week)",
                number(etc, 2), number(net, 2), eff * 100, number(litres, 1), number(litres * 7, 0));
    }

    // --- helpers ---
    private double val(int id) {
        return parse(((EditText) root.findViewById(id)).getText());
    }

    private double zero(int id) {
        double v = val(id);
        return Double.isNaN(v) ? 0 : v;
    }

    private List<String> list(int arrayRes) {
        List<String> l = new ArrayList<>();
        Collections.addAll(l, getResources().getStringArray(arrayRes));
        return l;
    }

    private void dropdown(int id, List<String> items, int selected) {
        AutoCompleteTextView v = root.findViewById(id);
        v.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, items));
        v.setText(items.get(selected), false);
        v.setTag(items);
    }

    @SuppressWarnings("unchecked")
    private int selected(int id) {
        AutoCompleteTextView v = root.findViewById(id);
        Object tag = v.getTag();
        if (!(tag instanceof List)) return 0;
        return Math.max(0, ((List<String>) tag).indexOf(v.getText().toString()));
    }
}
