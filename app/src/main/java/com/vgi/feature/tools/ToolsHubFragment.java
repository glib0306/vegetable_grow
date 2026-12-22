package com.vgi.feature.tools;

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
import com.vgi.feature.planning.CultivationPlanFragment;
import com.vgi.feature.planning.GrowthSimulationFragment;
import com.vgi.feature.planning.YieldFragment;

/** Tools section: every working calculator and planner in one list. */
public class ToolsHubFragment extends Fragment {

    private LinearLayout list;
    private LayoutInflater inf;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_tools_hub, container, false);
        list = root.findViewById(R.id.tool_list);
        inf = inflater;
        row(R.string.tool_suitability, R.string.tool_suitability_sub, R.drawable.ic_search, R.drawable.bg_tile_green,
                () -> calc(CalculatorFragment.SUITABILITY, R.string.tool_suitability));
        row(R.string.title_plan, R.string.tool_plan_sub, R.drawable.ic_calendar, R.drawable.bg_tile_blue,
                () -> main().push(new CultivationPlanFragment(), getString(R.string.title_plan)));
        row(R.string.title_season, R.string.tool_season_sub, R.drawable.ic_calendar, R.drawable.bg_tile_gold,
                () -> main().push(new com.vgi.feature.planning.SeasonPlannerFragment(), getString(R.string.title_season)));
        row(R.string.title_nursery, R.string.tool_nursery_sub, R.drawable.ic_leaf, R.drawable.bg_tile_green,
                () -> main().push(new com.vgi.feature.nursery.NurseryFragment(), getString(R.string.title_nursery)));
        row(R.string.title_qr, R.string.tool_qr_sub, R.drawable.ic_qr, R.drawable.bg_tile_purple,
                () -> main().push(new com.vgi.feature.qr.QrFragment(), getString(R.string.title_qr)));
        row(R.string.title_research, R.string.tool_research_sub, R.drawable.ic_flask, R.drawable.bg_tile_teal,
                () -> main().push(new com.vgi.feature.research.ResearchFragment(), getString(R.string.title_research)));
        row(R.string.title_simulation, R.string.tool_sim_sub, R.drawable.ic_chart, R.drawable.bg_tile_purple,
                () -> main().push(new GrowthSimulationFragment(), getString(R.string.title_simulation)));
        row(R.string.title_yield, R.string.tool_yield_sub, R.drawable.ic_coins, R.drawable.bg_tile_gold,
                () -> main().push(new YieldFragment(), getString(R.string.title_yield)));
        row(R.string.tool_spacing, R.string.tool_spacing_sub, R.drawable.ic_spacing, R.drawable.bg_tile_teal,
                () -> calc(CalculatorFragment.SPACING, R.string.tool_spacing));
        row(R.string.tool_container, R.string.tool_container_sub, R.drawable.ic_box, R.drawable.bg_tile_red,
                () -> calc(CalculatorFragment.CONTAINER, R.string.tool_container));
        row(R.string.tool_irrigation, R.string.tool_irrigation_sub, R.drawable.ic_drop, R.drawable.bg_tile_blue,
                () -> calc(CalculatorFragment.IRRIGATION, R.string.tool_irrigation));
        return root;
    }

    private MainActivity main() { return (MainActivity) requireActivity(); }

    private void calc(String section, int title) {
        main().push(CalculatorFragment.of(section), getString(title));
    }

    private void row(int title, int subtitle, int icon, int bg, Runnable open) {
        View v = inf.inflate(R.layout.item_tool_row, list, false);
        ImageView i = v.findViewById(R.id.tool_icon);
        i.setImageResource(icon);
        i.setBackgroundResource(bg);
        ((TextView) v.findViewById(R.id.tool_title)).setText(title);
        ((TextView) v.findViewById(R.id.tool_subtitle)).setText(subtitle);
        v.setOnClickListener(x -> open.run());
        list.addView(v);
    }
}
