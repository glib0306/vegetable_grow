package com.vgi.core.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputLayout;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.vgi.R;
import com.vgi.domain.models.VegetableSpecies;

import java.util.List;
import java.util.Locale;

/** Small view helpers shared by the styled feature screens. */
public final class Ui {
    private Ui() { }

    public interface OnPick { void picked(VegetableSpecies s); }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Photo if one is bundled, otherwise a coloured tile with a leaf icon. */
    public static void cropImage(ImageView v, VegetableSpecies s) {
        int res = CropImages.forName(s == null ? null : s.commonName);
        if (res != 0) {
            v.setImageResource(res);
            v.setBackground(null);
            v.setImageTintList(null);
            v.setPadding(0, 0, 0, 0);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            int p = dp(v.getContext(), 18);
            v.setBackgroundResource(CropImages.tileFor(s == null ? null : s.category));
            v.setImageResource(R.drawable.ic_leaf);
            v.setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
            v.setPadding(p, p, p, p);
            v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        }
    }

    /** Fills include_crop_header. Shows "Change crop" when a listener is given. */
    public static void bindCropHeader(View header, VegetableSpecies s, String[] pills, View.OnClickListener change) {
        cropImage(header.findViewById(R.id.crop_image), s);
        ((TextView) header.findViewById(R.id.crop_name)).setText(s.commonName);
        ((TextView) header.findViewById(R.id.crop_scientific)).setText(s.scientificName);
        LinearLayout pillRow = header.findViewById(R.id.crop_pills);
        pillRow.removeAllViews();
        for (String p : pills) {
            if (p == null) continue;
            TextView t = new TextView(header.getContext());
            t.setText(p);
            t.setTextSize(12);
            t.setTextColor(ContextCompat.getColor(header.getContext(), R.color.text_primary));
            t.setBackgroundResource(R.drawable.bg_pill_accent);
            int h = dp(header.getContext(), 10), v = dp(header.getContext(), 3);
            t.setPadding(h, v, h, v);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(header.getContext(), 6));
            pillRow.addView(t, lp);
        }
        View btn = header.findViewById(R.id.crop_change);
        btn.setVisibility(change == null ? View.GONE : View.VISIBLE);
        btn.setOnClickListener(change);
    }

    public static void pickCrop(Context c, List<VegetableSpecies> all, OnPick pick) {
        if (all == null || all.isEmpty()) return;
        String[] names = new String[all.size()];
        for (int i = 0; i < names.length; i++) names[i] = all.get(i).commonName;
        new MaterialAlertDialogBuilder(c)
                .setTitle(R.string.change_crop)
                .setItems(names, (d, w) -> pick.picked(all.get(w)))
                .show();
    }

    public static void kv(LinearLayout parent, int icon, String label, String value) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_kv_row, parent, false);
        ((ImageView) v.findViewById(R.id.kv_icon)).setImageResource(icon);
        ((TextView) v.findViewById(R.id.kv_label)).setText(label);
        ((TextView) v.findViewById(R.id.kv_value)).setText(value);
        parent.addView(v);
    }

    public static void legend(LinearLayout parent, int color, String label, String value) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_legend, parent, false);
        v.findViewById(R.id.legend_dot).setBackgroundColor(color);
        ((TextView) v.findViewById(R.id.legend_label)).setText(label);
        ((TextView) v.findViewById(R.id.legend_value)).setText(value);
        parent.addView(v);
    }

    public static void stat(android.widget.GridLayout grid, int icon, int bg, String label, String value) {
        View v = LayoutInflater.from(grid.getContext()).inflate(R.layout.item_mini_stat, grid, false);
        ImageView i = v.findViewById(R.id.stat_icon);
        i.setImageResource(icon);
        i.setBackgroundResource(bg);
        ((TextView) v.findViewById(R.id.stat_label)).setText(label);
        ((TextView) v.findViewById(R.id.stat_value)).setText(value);
        android.widget.GridLayout.LayoutParams lp = new android.widget.GridLayout.LayoutParams(
                android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED),
                android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        int m = dp(grid.getContext(), 3);
        lp.setMargins(m, m, m, m);
        grid.addView(v, lp);
    }

    public static void stageBox(LinearLayout parent, int bg, int icon, String name, String days) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stage_box, parent, false);
        v.setBackgroundResource(bg);
        ((ImageView) v.findViewById(R.id.stage_icon)).setImageResource(icon);
        ((TextView) v.findViewById(R.id.stage_name)).setText(name);
        ((TextView) v.findViewById(R.id.stage_days)).setText(days);
        parent.addView(v);
    }

    /** A −/+ stepper row; returns a handle that reports the current value. */
    public static final class Stepper {
        public double value;
        private final TextView valueView;
        private final String format;

        Stepper(TextView valueView, String format, double initial) {
            this.valueView = valueView;
            this.format = format;
            set(initial);
        }

        public void set(double v) {
            value = v;
            valueView.setText(String.format(Locale.getDefault(), format, v));
        }
    }

    public static Stepper stepper(LinearLayout parent, int icon, String label, String format,
                                  double initial, double step, double min, double max, Runnable changed) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stepper, parent, false);
        ((ImageView) v.findViewById(R.id.step_icon)).setImageResource(icon);
        ((TextView) v.findViewById(R.id.step_label)).setText(label);
        Stepper s = new Stepper(v.findViewById(R.id.step_value), format, initial);
        v.findViewById(R.id.step_minus).setOnClickListener(b -> {
            s.set(Math.max(min, Math.round((s.value - step) * 100) / 100.0));
            changed.run();
        });
        v.findViewById(R.id.step_plus).setOnClickListener(b -> {
            s.set(Math.min(max, Math.round((s.value + step) * 100) / 100.0));
            changed.run();
        });
        parent.addView(v);
        return s;
    }

    /** Re-runs {@code r} whenever any of the fields changes. */
    public static void onChange(Runnable r, EditText... fields) {
        TextWatcher w = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) { r.run(); }
        };
        for (EditText f : fields) f.addTextChangedListener(w);
    }

    public static void setNumber(EditText e, double v) {
        if (Double.isNaN(v)) { e.setText(""); return; }
        e.setText(v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.2f", v));
    }

    /**
     * Turns a read-only text field into a date picker. {@code day[0]} holds the chosen epoch day
     * and starts as the shown value. Dates after today cannot be picked.
     */
    public static void dateField(androidx.fragment.app.FragmentManager fm,
                                 com.google.android.material.textfield.TextInputLayout layout,
                                 EditText field, long[] day) {
        dateField(fm, layout, field, day, false);
    }

    /** As above; with {@code future} only today and later dates can be picked (for plans). */
    public static void dateField(androidx.fragment.app.FragmentManager fm,
                                 com.google.android.material.textfield.TextInputLayout layout,
                                 EditText field, long[] day, boolean future) {
        field.setText(com.vgi.core.utilities.Formats.date(day[0]));
        View.OnClickListener open = v -> {
            if (fm.isStateSaved() || fm.findFragmentByTag("vgi_date") != null) return;
            com.google.android.material.datepicker.MaterialDatePicker<Long> picker =
                    com.google.android.material.datepicker.MaterialDatePicker.Builder.datePicker()
                            .setSelection(day[0] * 86_400_000L)
                            .setCalendarConstraints(future
                                    ? new com.google.android.material.datepicker.CalendarConstraints.Builder()
                                    .setStart(com.vgi.core.utilities.Formats.todayEpochDay() * 86_400_000L)
                                    .setValidator(com.google.android.material.datepicker.DateValidatorPointForward.from(
                                            com.vgi.core.utilities.Formats.todayEpochDay() * 86_400_000L))
                                    .build()
                                    : new com.google.android.material.datepicker.CalendarConstraints.Builder()
                                    .setEnd(com.vgi.core.utilities.Formats.todayEpochDay() * 86_400_000L)
                                    .setValidator(com.google.android.material.datepicker.DateValidatorPointBackward.before(
                                            com.vgi.core.utilities.Formats.todayEpochDay() * 86_400_000L))
                                    .build())
                            .build();
            picker.addOnPositiveButtonClickListener(sel -> {
                // The picker reports UTC midnight of the chosen day.
                day[0] = Math.floorDiv(sel, 86_400_000L);
                field.setText(com.vgi.core.utilities.Formats.date(day[0]));
            });
            picker.show(fm, "vgi_date");
        };
        field.setOnClickListener(open);
        layout.setEndIconMode(com.google.android.material.textfield.TextInputLayout.END_ICON_CUSTOM);
        layout.setEndIconDrawable(R.drawable.ic_calendar);
        layout.setEndIconTintList(ColorStateList.valueOf(ContextCompat.getColor(field.getContext(), R.color.accent)));
        layout.setEndIconContentDescription("Pick date");
        layout.setEndIconOnClickListener(open);
    }

    /** A checkable filter chip in the app's style. */
    public static com.google.android.material.chip.Chip chip(Context c, String text) {
        com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(c);
        chip.setText(text);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setChipBackgroundColor(ContextCompat.getColorStateList(c, R.color.chip_bg));
        chip.setTextColor(ContextCompat.getColorStateList(c, R.color.chip_text));
        chip.setChipStrokeColor(ContextCompat.getColorStateList(c, R.color.chip_stroke));
        chip.setChipStrokeWidth(dp(c, 1));
        chip.setTypeface(chip.getTypeface(), android.graphics.Typeface.BOLD);
        chip.setId(View.generateViewId());
        return chip;
    }

    /**
     * Puts an error where it belongs, chosen by a keyword of the message: under a full-width field
     * (a TextInputLayout), or on the error line under a row of narrow fields (a TextView). Anything
     * else goes to the line at the top of the dialog.
     */
    public static void formError(View form, String msg, Object... keywordThenViewId) {
        TextView top = form.findViewById(R.id.d_error);
        top.setVisibility(View.GONE);
        for (int i = 1; i < keywordThenViewId.length; i += 2) {
            View v = form.findViewById((Integer) keywordThenViewId[i]);
            if (v instanceof TextInputLayout) ((TextInputLayout) v).setError(null);
            else v.setVisibility(View.GONE);
        }
        if (msg == null) return;
        for (int i = 0; i < keywordThenViewId.length; i += 2) {
            if (msg.contains((String) keywordThenViewId[i])) {
                View v = form.findViewById((Integer) keywordThenViewId[i + 1]);
                if (v instanceof TextInputLayout) {
                    ((TextInputLayout) v).setError(msg);
                } else {
                    ((TextView) v).setText(msg);
                    v.setVisibility(View.VISIBLE);
                }
                v.requestRectangleOnScreen(new android.graphics.Rect(0, 0, v.getWidth(), v.getHeight() + 200));
                return;
            }
        }
        top.setText(msg);
        top.setVisibility(View.VISIBLE);
        form.scrollTo(0, 0);
    }

    /** A list row (icon on a colored tile, title, subtitle, value at the end) added to {@code parent}. */
    public static View row(LinearLayout parent, int icon, int bg, String title, String subtitle, String value) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_ledger_row, parent, false);
        ImageView i = v.findViewById(R.id.row_icon);
        i.setImageResource(icon);
        i.setBackgroundResource(bg);
        ((TextView) v.findViewById(R.id.row_title)).setText(title);
        ((TextView) v.findViewById(R.id.row_subtitle)).setText(subtitle);
        ((TextView) v.findViewById(R.id.row_value)).setText(value);
        parent.addView(v);
        return v;
    }

    /** A caption line for empty states and notes inside cards. */
    public static TextView caption(Context c, String text) {
        TextView t = new TextView(c, null, 0, R.style.VGI_Caption);
        t.setText(text);
        t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return t;
    }

    /**
     * FR-011: adds a "Unit" choice (whole location, or one of its beds, containers or racks) at
     * {@code index} in {@code parent} once the units are loaded; nothing is added when the location
     * has none. Returns the chosen unit's id, 0 for the whole location.
     */
    public static long[] unitPicker(Context c, com.vgi.data.repository.VgiRepository repo, long locationId,
                                    ViewGroup parent, int index) {
        long[] chosen = {0};
        repo.loadUnits(locationId, new com.vgi.data.repository.VgiRepository.Callback<List<com.vgi.domain.models.GrowingUnit>>() {
            @Override public void onResult(List<com.vgi.domain.models.GrowingUnit> units) {
                if (units.isEmpty()) return;   // adding to a form already closed is harmless
                java.util.List<String> names = new java.util.ArrayList<>();
                names.add("Whole location");
                for (com.vgi.domain.models.GrowingUnit u : units) names.add(u.name + " · " + u.kind.label);
                TextInputLayout l = (TextInputLayout) LayoutInflater.from(c).inflate(R.layout.item_dropdown, parent, false);
                l.setHint("Unit");
                android.widget.AutoCompleteTextView pick = l.findViewById(R.id.dd_text);
                pick.setAdapter(new android.widget.ArrayAdapter<>(c, android.R.layout.simple_list_item_1, names));
                pick.setText(names.get(0), false);
                pick.setOnItemClickListener((p, v, pos, id) -> chosen[0] = pos == 0 ? 0 : units.get(pos - 1).id);
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) l.getLayoutParams();
                lp.topMargin = dp(c, 8);   // room for the floating "Unit" label
                parent.addView(l, Math.min(index, parent.getChildCount()), lp);
            }
        });
        return chosen;
    }

    /** FR-036: shows the chosen currency code at the end of money fields (nothing when none is chosen). */
    public static void moneyFields(View form, int... layoutIds) {
        String code = com.vgi.core.utilities.Formats.currency(form.getContext());
        if (code.isEmpty()) return;
        for (int id : layoutIds) {
            View v = form.findViewById(id);
            if (v instanceof TextInputLayout) ((TextInputLayout) v).setSuffixText(code);
        }
    }
}
