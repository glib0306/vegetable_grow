package com.vgi.feature.tools;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.feature.planning.CultivationPlanFragment;

/**
 * Placeholder for modules in the SRS that are not built yet. It states plainly that the module is
 * planned, what it will do and what it needs, and links to the closest working tool. It never shows
 * invented readings or AI results.
 */
public class PlannedModuleFragment extends Fragment {

    public static final String IDENTIFY = "identify";
    public static final String AUTOMATION = "automation";
    private static final String ARG = "module";

    public static PlannedModuleFragment of(String module) {
        PlannedModuleFragment f = new PlannedModuleFragment();
        Bundle b = new Bundle();
        b.putString(ARG, module);
        f.setArguments(b);
        return f;
    }

    public static String titleOf(String module) {
        switch (module) {
            case IDENTIFY: return "Identify Plant (AI)";
            default: return "Greenhouse Automation";
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_planned, container, false);
        String m = getArguments() != null ? getArguments().getString(ARG, AUTOMATION) : AUTOMATION;
        int icon, bg;
        String features, needs, related;
        Runnable open;
        MainActivity main = (MainActivity) requireActivity();
        switch (m) {
            case IDENTIFY:
                icon = R.drawable.ic_camera; bg = R.drawable.bg_tile_purple;
                features = "• Identify a vegetable from a leaf, flower, fruit or whole-plant photo (FR-004)\n• Show the likely species, cultivar, confidence and similar species\n• Screen photos of leaf, fruit and stem symptoms for pests and diseases (FR-022). The symptom checker in Pests & Diseases already works without photos\n• Run entirely on the phone's CPU, no internet";
                needs = "• A trained image model (LiteRT or ONNX) and a labelled photo dataset for each species and each pest or disease\n• CameraX capture and on-device image preprocessing\n• Accuracy testing per SRS 12.4 before release";
                related = "Browse the crop database";
                open = () -> main.selectTab(R.id.nav_vegetables);
                break;
            default:
                icon = R.drawable.ic_greenhouse; bg = R.drawable.bg_tile_teal;
                features = "• Manual and rule-based control of fans, heaters, pumps, vents and LEDs (FR-026)\n• Schedules, thresholds, equipment status and event logs\n• Manual override and failure alerts";
                needs = "• Controllable equipment with a supported interface\n• Safety interlocks in the equipment itself: the SRS requires critical safety to work without the phone\n• Hardware and safety testing";
                related = "Open the cultivation planner";
                open = () -> main.push(new CultivationPlanFragment(), getString(R.string.title_plan));
                break;
        }
        root.findViewById(R.id.planned_hero).setBackgroundResource(bg);
        ((ImageView) root.findViewById(R.id.planned_icon)).setImageResource(icon);
        ((TextView) root.findViewById(R.id.planned_title)).setText(titleOf(m));
        ((TextView) root.findViewById(R.id.planned_features)).setText(features);
        ((TextView) root.findViewById(R.id.planned_needs)).setText(needs);
        TextView rel = root.findViewById(R.id.planned_related);
        rel.setText(related);
        rel.setOnClickListener(v -> open.run());
        return root;
    }
}
