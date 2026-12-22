package com.vgi.feature.vegetables;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ui.Ui;
import com.vgi.domain.models.VegetableSpecies;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** FR-003 vegetable database: category filter, full-text search and a photo grid. */
public class VegetablesFragment extends Fragment {

    /** Filter label → categories in the dataset. "All" matches everything. */
    private static final String[][] FILTERS = {
            {"All"}, {"Leafy", "Leafy"}, {"Fruit", "Fruit"}, {"Root", "Root", "Tuber"},
            {"Bulb", "Bulb"}, {"Legume", "Legume"}, {"Herb & other", "Herb", "Flower", "Stem", "Grain"}};

    private VegetablesViewModel vm;
    private final Adapter adapter = new Adapter();
    private List<VegetableSpecies> lastResults = new ArrayList<>();
    private int filter = 0;
    private TextView empty;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_vegetables, container, false);
        vm = new ViewModelProvider(this).get(VegetablesViewModel.class);
        RecyclerView list = root.findViewById(R.id.vegetable_list);
        empty = root.findViewById(R.id.empty_vegetables);
        EditText search = root.findViewById(R.id.search);
        list.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        list.setAdapter(adapter);

        ChipGroup chips = root.findViewById(R.id.category_chips);
        for (int i = 0; i < FILTERS.length; i++) {
            Chip c = new Chip(requireContext());
            c.setText(FILTERS[i][0]);
            c.setCheckable(true);
            c.setCheckedIconVisible(false);
            c.setChipBackgroundColor(ContextCompat.getColorStateList(requireContext(), R.color.chip_bg));
            c.setTextColor(ContextCompat.getColorStateList(requireContext(), R.color.chip_text));
            c.setChipStrokeColor(ContextCompat.getColorStateList(requireContext(), R.color.chip_stroke));
            c.setChipStrokeWidth(Ui.dp(requireContext(), 1));
            c.setTypeface(c.getTypeface(), android.graphics.Typeface.BOLD);
            c.setId(View.generateViewId());
            final int index = i;
            c.setOnCheckedChangeListener((b, checked) -> {
                if (checked) { filter = index; apply(); }
            });
            chips.addView(c);
            if (i == 0) c.setChecked(true);
        }

        vm.results().observe(getViewLifecycleOwner(), r -> {
            lastResults = r;
            apply();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) { vm.search(e.toString()); }
        });
        vm.search(search.getText() == null ? "" : search.getText().toString());
        return root;
    }

    private void apply() {
        List<VegetableSpecies> shown = new ArrayList<>();
        List<String> cats = filter == 0 ? null : Arrays.asList(FILTERS[filter]).subList(1, FILTERS[filter].length);
        for (VegetableSpecies s : lastResults) if (cats == null || cats.contains(s.category)) shown.add(s);
        // Crops with a photo first (the most common ones), then the rest; both alphabetical.
        java.util.Collections.sort(shown, (x, y) -> {
            boolean px = com.vgi.core.ui.CropImages.forName(x.commonName) != 0;
            boolean py = com.vgi.core.ui.CropImages.forName(y.commonName) != 0;
            if (px != py) return px ? -1 : 1;
            return x.commonName.compareToIgnoreCase(y.commonName);
        });
        adapter.submit(shown);
        if (empty != null) empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void open(VegetableSpecies s) {
        ((MainActivity) requireActivity()).push(CropDetailFragment.of(s.id), s.commonName);
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.Holder> {
        private final List<VegetableSpecies> items = new ArrayList<>();

        void submit(List<VegetableSpecies> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_vegetable, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            VegetableSpecies s = items.get(position);
            Ui.cropImage(h.image, s);
            h.name.setText(s.commonName);
            h.meta.setText(String.format(Locale.getDefault(), "%s · %d–%d d", s.category, s.daysToMaturityMin, s.daysToMaturityMax));
            h.itemView.setOnClickListener(v -> open(s));
        }

        @Override public int getItemCount() { return items.size(); }

        class Holder extends RecyclerView.ViewHolder {
            final ImageView image;
            final TextView name, meta;

            Holder(View v) {
                super(v);
                image = v.findViewById(R.id.veg_image);
                name = v.findViewById(R.id.veg_name);
                meta = v.findViewById(R.id.veg_meta);
            }
        }
    }
}
