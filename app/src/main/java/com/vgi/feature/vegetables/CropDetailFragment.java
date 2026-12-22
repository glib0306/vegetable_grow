package com.vgi.feature.vegetables;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.feature.planning.CultivationPlanFragment;
import com.vgi.feature.planning.GrowthSimulationFragment;

import static com.vgi.core.utilities.Formats.number;

/** One species: photo, identity, growing requirements and shortcuts into planning (FR-003, FR-005). */
public class CropDetailFragment extends Fragment {

    private static final String ARG_ID = "species_id";
    private View root;

    public static CropDetailFragment of(long id) {
        CropDetailFragment f = new CropDetailFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_ID, id);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_crop_detail, container, false);
        long id = getArguments() != null ? getArguments().getLong(ARG_ID) : -1;
        ServiceLocator.repository(requireContext()).listVegetables(list -> {
            for (VegetableSpecies s : list) if (s.id == id) { bind(s); return; }
        });
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void bind(VegetableSpecies s) {
        if (root == null) return;
        ImageView banner = root.findViewById(R.id.detail_banner);
        int photo = com.vgi.core.ui.CropImages.forName(s.commonName);
        if (photo != 0) banner.setImageResource(photo);
        else ((View) banner.getParent()).setVisibility(View.GONE);

        Ui.bindCropHeader(root.findViewById(R.id.crop_header), s, new String[]{s.category, s.family}, null);

        LinearLayout rows = root.findViewById(R.id.detail_rows);
        Ui.kv(rows, R.drawable.ic_calendar, "Days to harvest", s.daysToMaturityMin + "–" + s.daysToMaturityMax + " days");
        Ui.kv(rows, R.drawable.ic_thermo, "Optimal temperature", number(s.tempOptLowC, 0) + "–" + number(s.tempOptHighC, 0) + " °C");
        Ui.kv(rows, R.drawable.ic_thermo, "Growth stops / heat stress", "< " + number(s.tempMinC, 0) + " °C / > " + number(s.tempMaxC, 0) + " °C");
        Ui.kv(rows, R.drawable.ic_sun, "Light", "≥ " + number(s.minLightHours, 0) + " h · DLI ≥ " + number(s.dliMin, 0));
        Ui.kv(rows, R.drawable.ic_flask, "Soil pH", number(s.phMin, 1) + "–" + number(s.phMax, 1));
        Ui.kv(rows, R.drawable.ic_spacing, "Spacing", number(s.inRowSpacingCm, 0) + " × " + number(s.rowSpacingCm, 0) + " cm");
        Ui.kv(rows, R.drawable.ic_drop, "Water", "≈ " + number(s.waterMmPerWeek, 0) + " mm/week · Kc " + number(s.cropCoefficientMid, 2));
        Ui.kv(rows, R.drawable.ic_box, "Minimum container", number(s.minContainerLitres, 0) + " L");
        Ui.kv(rows, R.drawable.ic_chart, "Typical yield", number(s.yieldKgPerM2Min, 1) + "–" + number(s.yieldKgPerM2Max, 1) + " kg/m²");
        Ui.kv(rows, s.containerSuitable ? R.drawable.ic_check : R.drawable.ic_remove, "Containers", s.containerSuitable ? "Suitable" : "Not recommended");
        Ui.kv(rows, s.hydroponicSuitable ? R.drawable.ic_check : R.drawable.ic_remove, "Hydroponics", s.hydroponicSuitable ? "Suitable" : "Not recommended");

        ((TextView) root.findViewById(R.id.detail_notes)).setText(
                (s.notes == null ? "" : s.notes + "\n\n") + getString(R.string.data_disclaimer));

        // FR-005 stage-by-stage cultivation guide.
        LinearLayout guide = root.findViewById(R.id.detail_guide);
        guide.removeAllViews();
        for (com.vgi.domain.usecases.CultivationGuide.Stage st : com.vgi.domain.usecases.CultivationGuide.forCrop(s, 4.0)) {
            View row = Ui.row(guide, R.drawable.ic_leaf, R.drawable.bg_tile_green, st.name,
                    android.text.TextUtils.join("\n", st.lines), st.when);
            ((TextView) row.findViewById(R.id.row_subtitle)).setMaxLines(20);
        }

        MainActivity main = (MainActivity) requireActivity();
        root.findViewById(R.id.detail_plan).setOnClickListener(v ->
                main.push(CultivationPlanFragment.of(s.id), getString(R.string.title_plan)));
        root.findViewById(R.id.detail_simulate).setOnClickListener(v ->
                main.push(GrowthSimulationFragment.of(s.id, 10), getString(R.string.title_simulation)));
    }
}
