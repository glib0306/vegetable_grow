package com.vgi.feature.pests;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.PlantProblem;
import com.vgi.domain.usecases.ProblemLibrary;

import java.util.List;

/** FR-023 offline pest and disease library: search, filter by kind, read an entry. */
public class PestLibraryFragment extends Fragment {

    private static final String[] TYPE_LABELS = {"All", "Pests", "Diseases", "Deficiencies", "Disorders"};

    private View root;
    private ProblemLibrary lib;
    private int type;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_pest_library, container, false);
        ChipGroup types = root.findViewById(R.id.pl_types);
        for (int i = 0; i < TYPE_LABELS.length; i++) {
            Chip c = Ui.chip(requireContext(), TYPE_LABELS[i]);
            int index = i;
            c.setOnCheckedChangeListener((b, checked) -> {
                if (checked) { type = index; bind(); }
            });
            types.addView(c);
            if (i == 0) c.setChecked(true);
        }
        Ui.onChange(this::bind, root.findViewById(R.id.pl_search));
        ServiceLocator.repository(requireContext()).loadLibrary(new VgiRepository.Callback<ProblemLibrary>() {
            @Override public void onResult(ProblemLibrary value) {
                if (root == null) return;
                lib = value;
                bind();
            }
            @Override public void onError(Exception e) {
                if (getView() != null) Snackbar.make(getView(), "The library could not be read: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void bind() {
        if (root == null || lib == null) return;
        String q = ((EditText) root.findViewById(R.id.pl_search)).getText().toString();
        List<PlantProblem> found = lib.search(q, type == 0 ? null : PlantProblem.Type.values()[type - 1]);
        ((TextView) root.findViewById(R.id.pl_count)).setText(found.isEmpty() ? "Nothing matches."
                : found.size() + (found.size() == 1 ? " entry" : " entries"));
        LinearLayout list = root.findViewById(R.id.pl_list);
        list.removeAllViews();
        for (PlantProblem p : found) {
            View row = ProblemViews.row(list, ProblemViews.icon(p.type), ProblemViews.bg(p.type), p.name,
                    p.cause + " · " + p.hostsLabel(), "");
            row.setOnClickListener(v -> ProblemViews.showDetail(requireContext(), lib, p, null, null));
        }
    }
}
