package com.vgi.feature.learning;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.learning.LearningOverview;
import com.vgi.domain.learning.Lesson;
import com.vgi.domain.learning.Lessons;

/** FR-030 one lesson: its sections, the practical exercise and the quiz. */
public class LessonFragment extends Fragment {

    private static final String ARG = "lesson";

    public static LessonFragment of(String code) {
        LessonFragment f = new LessonFragment();
        Bundle b = new Bundle();
        b.putString(ARG, code);
        f.setArguments(b);
        return f;
    }

    private NestedScrollView root;
    private Lesson lesson;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = LearnViews.screen(requireContext());
        lesson = Lessons.find(requireArguments().getString(ARG));
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (lesson == null) return;
        ServiceLocator.repository(requireContext()).loadLearning(new VgiRepository.Callback<LearningOverview>() {
            @Override public void onResult(LearningOverview o) { if (root != null) bind(o); }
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
        MainActivity main = (MainActivity) requireActivity();

        LinearLayout head = LearnViews.card(col);
        LearnViews.title(head, lesson.title, LearnViews.icon(lesson));
        LearnViews.caption(head, lesson.topic + " · about " + lesson.minutes + " minutes to read · "
                + lesson.sections.length + " sections · general guidance");

        for (String[] s : lesson.sections) {
            LinearLayout card = LearnViews.card(col);
            LearnViews.title(card, s[0], 0);
            LearnViews.body(card, s[1]);
        }

        LinearLayout ex = LearnViews.card(col);
        Integer n = o.exerciseCounts.get(lesson.exercise);
        LearnViews.title(ex, "Practical Exercise", n != null && n > 0 ? R.drawable.ic_check : R.drawable.ic_tools);
        LearnViews.body(ex, lesson.exerciseText);
        LearnViews.caption(ex, n != null && n > 0
                ? "Done: your records contain " + n + (n == 1 ? " entry" : " entries") + " of this kind."
                : "Not done yet: no entry of this kind in your records.");
        LearnViews.button(ex, "Go there", false, v -> LearnViews.openExercise(main, lesson.exercise));

        LinearLayout quiz = LearnViews.card(col);
        LearnViews.title(quiz, "Learning Check", R.drawable.ic_school);
        int need = (int) Math.ceil(Lessons.PASS * lesson.quiz.length - 1e-9);
        LearningOverview.Result r = o.results.get(lesson.code);
        LearnViews.caption(quiz, lesson.quiz.length + " questions; " + need + " correct answers pass. "
                + (r == null ? "Not taken yet." : "Best: " + r.best + " of " + r.total
                + (Lessons.passed(r.best, r.total) ? " (passed)" : " (not passed)") + " · " + r.attempts
                + (r.attempts == 1 ? " attempt" : " attempts") + " · last " + Formats.date(Formats.dayOf(r.lastTakenAt)) + "."));
        LearnViews.button(quiz, r == null ? "Start the quiz" : "Take the quiz again", true,
                v -> main.push(QuizFragment.of(lesson.code), "Quiz: " + lesson.title));
    }
}
