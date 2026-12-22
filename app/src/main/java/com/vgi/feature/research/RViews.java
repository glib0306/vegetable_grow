package com.vgi.feature.research;

import android.content.Context;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.vgi.R;
import com.vgi.core.ui.Ui;

import java.util.List;

/** View builders for the research screens, which are laid out in code. */
final class RViews {

    private RViews() { }

    static LinearLayout card(LinearLayout parent) {
        LinearLayout c = (LinearLayout) LayoutInflater.from(parent.getContext()).inflate(R.layout.item_section_card, parent, false);
        parent.addView(c);
        return c;
    }

    static TextView title(LinearLayout parent, String text, int icon) {
        TextView t = new TextView(parent.getContext(), null, 0, R.style.VGI_SectionTitle);
        t.setText(text);
        if (icon != 0) {
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
            t.setCompoundDrawablePadding(Ui.dp(parent.getContext(), 10));
        }
        parent.addView(t);
        return t;
    }

    static TextView caption(LinearLayout parent, String text) {
        TextView t = Ui.caption(parent.getContext(), text);
        parent.addView(t);
        return t;
    }

    static MaterialButton button(LinearLayout parent, String text, boolean filled, View.OnClickListener click) {
        Context c = parent.getContext();
        MaterialButton b = filled ? new MaterialButton(c)
                : new MaterialButton(c, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 8);
        parent.addView(b, lp);
        return b;
    }

    // ---- Dialog forms ----

    static LinearLayout form(Context c) {
        LinearLayout f = new LinearLayout(c);
        f.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(c, 24);
        f.setPadding(p, Ui.dp(c, 8), p, 0);
        return f;
    }

    static EditText field(LinearLayout form, String hint, int extraInputFlags) {
        Context c = form.getContext();
        TextInputLayout layout = new TextInputLayout(c, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint);
        TextInputEditText e = new TextInputEditText(layout.getContext());
        e.setInputType(InputType.TYPE_CLASS_TEXT | extraInputFlags);
        layout.addView(e);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 6);
        form.addView(layout, lp);
        return e;
    }

    static AutoCompleteTextView dropdown(LinearLayout form, String hint, List<String> items) {
        Context c = form.getContext();
        TextInputLayout layout = (TextInputLayout) LayoutInflater.from(c).inflate(R.layout.item_dropdown, form, false);
        layout.setHint(hint);
        AutoCompleteTextView a = layout.findViewById(R.id.dd_text);
        a.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_list_item_1, items));
        form.addView(layout);
        return a;
    }

    static TextView error(LinearLayout form) {
        TextView t = Ui.caption(form.getContext(), "");
        t.setTextColor(com.google.android.material.color.MaterialColors.getColor(t, com.google.android.material.R.attr.colorError));
        t.setVisibility(View.GONE);
        form.addView(t, 0);
        return t;
    }

    static void showError(TextView error, String message) {
        error.setText(message == null ? "" : message);
        error.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    static String text(EditText e) {
        CharSequence s = e.getText();
        return s == null || s.toString().trim().isEmpty() ? null : s.toString().trim();
    }
}
