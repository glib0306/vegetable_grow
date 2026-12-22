package com.vgi.feature.learning;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.learning.Lesson;
import com.vgi.domain.learning.Lessons;

import java.util.ArrayList;
import java.util.List;

/** FR-030 a lesson's quiz, one question at a time, with the reason shown after each answer. */
public class QuizFragment extends Fragment {

    private static final String ARG = "lesson";

    public static QuizFragment of(String code) {
        QuizFragment f = new QuizFragment();
        Bundle b = new Bundle();
        b.putString(ARG, code);
        f.setArguments(b);
        return f;
    }

    private NestedScrollView root;
    private Lesson lesson;
    private int index;
    private int score;
    private boolean saved;
    private final List<Integer> missed = new ArrayList<>();

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            index = savedInstanceState.getInt("index");
            score = savedInstanceState.getInt("score");
            saved = savedInstanceState.getBoolean("saved");
            for (int m : savedInstanceState.getIntArray("missed")) missed.add(m);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("index", index);
        out.putInt("score", score);
        out.putBoolean("saved", saved);
        int[] m = new int[missed.size()];
        for (int i = 0; i < m.length; i++) m[i] = missed.get(i);
        out.putIntArray("missed", m);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = LearnViews.screen(requireContext());
        lesson = Lessons.find(requireArguments().getString(ARG));
        if (lesson != null) show();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void show() {
        if (index >= lesson.quiz.length) {
            result();
            return;
        }
        LinearLayout col = LearnViews.column(root);
        col.removeAllViews();
        Lesson.Question q = lesson.quiz[index];
        LinearLayout card = LearnViews.card(col);
        LearnViews.caption(card, "Question " + (index + 1) + " of " + lesson.quiz.length + " · " + score + " correct so far");
        TextView text = LearnViews.body(card, q.text);
        text.setTextSize(18);
        text.setTypeface(text.getTypeface(), android.graphics.Typeface.BOLD);

        RadioGroup group = new RadioGroup(requireContext());
        List<MaterialRadioButton> options = new ArrayList<>();
        for (int i = 0; i < q.options.length; i++) {
            MaterialRadioButton b = new MaterialRadioButton(requireContext());
            b.setId(View.generateViewId());
            b.setText(q.options[i]);
            b.setTextSize(16);
            b.setPadding(0, 12, 0, 12);
            group.addView(b);
            options.add(b);
        }
        card.addView(group);
        TextView feedback = LearnViews.body(card, "");
        feedback.setVisibility(View.GONE);

        MaterialButton action = LearnViews.button(card, "Check", true, null);
        action.setOnClickListener(v -> {
            if (feedback.getVisibility() == View.VISIBLE) {
                index++;
                show();
                return;
            }
            int chosen = -1;
            for (int i = 0; i < options.size(); i++) if (options.get(i).isChecked()) chosen = i;
            if (chosen < 0) {
                Snackbar.make(root, "Choose an answer first.", Snackbar.LENGTH_SHORT).show();
                return;
            }
            boolean right = chosen == q.answer;
            if (right) score++;
            else missed.add(index);
            for (MaterialRadioButton b : options) b.setEnabled(false);
            feedback.setText((right ? "Correct. " : "Not quite. The answer is: " + q.options[q.answer] + ". ") + q.why);
            feedback.setTextColor(ContextCompat.getColor(requireContext(), right ? R.color.text_primary : R.color.text_secondary));
            feedback.setVisibility(View.VISIBLE);
            action.setText(index + 1 < lesson.quiz.length ? "Next question" : "See the result");
        });
    }

    private void result() {
        LinearLayout col = LearnViews.column(root);
        col.removeAllViews();
        int total = lesson.quiz.length;
        boolean pass = Lessons.passed(score, total);
        LinearLayout card = LearnViews.card(col);
        LearnViews.title(card, pass ? "Passed" : "Not passed yet", pass ? R.drawable.ic_check : R.drawable.ic_info);
        TextView big = LearnViews.body(card, score + " of " + total + " correct");
        big.setTextSize(22);
        TextView status = LearnViews.caption(card, "Saving…");
        if (!missed.isEmpty()) {
            LinearLayout review = LearnViews.card(col);
            LearnViews.title(review, "To Review", R.drawable.ic_school);
            for (int i : missed) {
                Lesson.Question q = lesson.quiz[i];
                LearnViews.body(review, q.text + "\nAnswer: " + q.options[q.answer] + ". " + q.why);
            }
        }
        LinearLayout actions = LearnViews.card(col);
        LearnViews.button(actions, "Back to the lesson", true, v -> getParentFragmentManager().popBackStack());
        LearnViews.button(actions, "Try again", false, v -> {
            index = 0;
            score = 0;
            saved = false;
            missed.clear();
            show();
        });

        if (saved) {
            status.setText("Result saved.");
            return;
        }
        saved = true;
        ServiceLocator.repository(requireContext()).saveQuizResult(lesson.code, score, total, new VgiRepository.Callback<Long>() {
            @Override public void onResult(Long id) { if (root != null) status.setText("Result saved for this user."); }
            @Override public void onError(Exception e) {
                saved = false;
                if (root != null) status.setText("The result could not be saved: " + e.getMessage());
            }
        });
    }
}
