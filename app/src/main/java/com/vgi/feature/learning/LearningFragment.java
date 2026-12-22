package com.vgi.feature.learning;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.learning.LearningOverview;
import com.vgi.domain.learning.Lesson;
import com.vgi.domain.learning.Lessons;

/** FR-030 the lesson list with each user's quiz results and the exercises the farm records show as done. */
public class LearningFragment extends Fragment {

    private NestedScrollView root;
    private VgiRepository repo;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = LearnViews.screen(requireContext());
        repo = ServiceLocator.repository(requireContext());
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        repo.loadLearning(new VgiRepository.Callback<LearningOverview>() {
            @Override public void onResult(LearningOverview o) { if (root != null) bind(o); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void bind(LearningOverview o) {
        LinearLayout col = LearnViews.column(root);
        col.removeAllViews();

        LinearLayout summary = LearnViews.card(col);
        LearnViews.title(summary, "Your Progress", R.drawable.ic_school);
        Ui.kv(summary, R.drawable.ic_person, "Learning as", o.user.name);
        Ui.kv(summary, R.drawable.ic_check, "Quizzes passed", o.passedCount() + " of " + Lessons.ALL.size());
        Ui.kv(summary, R.drawable.ic_leaf, "Practical exercises done", o.exercisesDone() + " of " + Lessons.ALL.size());
        LearnViews.caption(summary, "Quiz results are kept for each user on this phone. An exercise counts as done when "
                + "your farm records contain one, whoever entered it.");

        LinearLayout lessons = LearnViews.card(col);
        LearnViews.title(lessons, "Lessons", R.drawable.ic_school);
        for (Lesson l : Lessons.ALL) {
            LearningOverview.Result r = o.results.get(l.code);
            String quiz = r == null ? "quiz not taken" : "best quiz " + r.best + "/" + r.total
                    + (Lessons.passed(r.best, r.total) ? ", passed" : ", not passed yet");
            String sub = l.topic + " · " + l.minutes + " min · " + quiz
                    + " · exercise " + (o.exerciseDone(l) ? "done" : "not done");
            String value = o.passed(l) && o.exerciseDone(l) ? "✓ Done" : o.passed(l) ? "Passed" : "";
            View row = Ui.row(lessons, LearnViews.icon(l), LearnViews.tile(l), l.title, sub, value);
            ((TextView) row.findViewById(R.id.row_subtitle)).setMaxLines(3);
            row.setOnClickListener(v -> ((MainActivity) requireActivity()).push(LessonFragment.of(l.code), l.title));
        }

        View farm = Ui.row(lessons, R.drawable.ic_chart, R.drawable.bg_tile_purple, "Virtual Farming",
                "Grow a crop day by day in a teaching game and get a score (FR-031)", "Play");
        farm.setOnClickListener(v -> ((MainActivity) requireActivity()).push(new VirtualFarmsFragment(), "Virtual Farming"));

        LinearLayout about = LearnViews.card(col);
        LearnViews.title(about, "About These Lessons", R.drawable.ic_info);
        LearnViews.caption(about, "General guidance for home gardens and small farms, written for this app. Local "
                + "conditions, advice from your extension service and product labels take precedence. Lessons are text "
                + "only: illustrated guides and video are not available yet.");
        LearnViews.button(about, "Clear my quiz results", false, v -> new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete all quiz results of " + o.user.name + "? Farm records are not touched.")
                .setPositiveButton(R.string.delete, (d, w) -> repo.clearLearning(new VgiRepository.Callback<Boolean>() {
                    @Override public void onResult(Boolean value) { toast("Quiz results cleared."); onResume(); }
                    @Override public void onError(Exception e) { toast(e.getMessage()); }
                }))
                .setNegativeButton(R.string.cancel, null)
                .show());
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
