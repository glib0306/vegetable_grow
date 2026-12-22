package com.vgi.core.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.vgi.R;

import java.util.Locale;

/** Measured values over days after planting: a line with dots, a shaded area and min/max labels. */
public class LineChartView extends View {

    private long[] days = new long[0];
    private float[] values = new float[0];
    private String unit = "";
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    public LineChartView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        int accent = ContextCompat.getColor(c, R.color.chart_green);
        line.setColor(accent);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(3 * d);
        line.setStrokeJoin(Paint.Join.ROUND);
        dot.setColor(ContextCompat.getColor(c, R.color.text_primary));
        grid.setColor(ContextCompat.getColor(c, R.color.divider));
        grid.setStrokeWidth(1 * d);
        label.setColor(ContextCompat.getColor(c, R.color.text_secondary));
        label.setTextSize(11 * d);
        fill.setStyle(Paint.Style.FILL);
    }

    private String startLabel, endLabel;
    private boolean zeroBased = true;

    /** False lets the axis start near the lowest value (temperature, pH) instead of at zero. */
    public void setZeroBased(boolean zeroBased) {
        this.zeroBased = zeroBased;
        invalidate();
    }

    /** @param days days after planting for each point, ascending; @param values same length. */
    public void setData(long[] days, float[] values, String unit) {
        this.days = days;
        this.values = values;
        this.unit = unit;
        invalidate();
    }

    /** Replaces the "day N" labels under the first and last point (null keeps them). */
    public void setXLabels(String start, String end) {
        startLabel = start;
        endLabel = end;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, resolveSize((int) (170 * d), h));
    }

    private static String fmt(float v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.getDefault(), "%.1f", v);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float left = 40 * d, right = getWidth() - 12 * d, top = 10 * d, bottom = getHeight() - 22 * d;
        int n = values.length;
        if (n == 0) return;
        float max = values[0], min = values[0];
        for (float v : values) { max = Math.max(max, v); min = Math.min(min, v); }
        // Start at zero for counts and sizes, so growth is shown in proportion.
        if (zeroBased) min = Math.min(0, min);
        else {
            float pad = Math.max((max - min) * 0.15f, Math.abs(max) * 0.02f + 0.1f);
            min -= pad;
            max += pad;
        }
        if (max <= min) max = min + 1;
        long d0 = days[0], d1 = days[n - 1];
        long span = Math.max(1, d1 - d0);

        for (int i = 0; i <= 2; i++) {
            float y = bottom - (bottom - top) * i / 2f;
            canvas.drawLine(left, y, right, y, grid);
            canvas.drawText(fmt(min + (max - min) * i / 2f), 2 * d, y + 4 * d, label);
        }
        Path p = new Path(), area = new Path();
        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = n == 1 ? (left + right) / 2 : left + (right - left) * (days[i] - d0) / span;
            ys[i] = bottom - (bottom - top) * (values[i] - min) / (max - min);
            if (i == 0) { p.moveTo(xs[i], ys[i]); area.moveTo(xs[i], bottom); }
            else p.lineTo(xs[i], ys[i]);
            area.lineTo(xs[i], ys[i]);
        }
        area.lineTo(xs[n - 1], bottom);
        area.close();
        fill.setShader(new LinearGradient(0, top, 0, bottom, (line.getColor() & 0x00FFFFFF) | 0x66000000,
                line.getColor() & 0x00FFFFFF, Shader.TileMode.CLAMP));
        if (n > 1) {
            canvas.drawPath(area, fill);
            canvas.drawPath(p, line);
        }
        // Dots only where they stay readable; a long daily series is clearer as a line.
        if (n <= 20) for (int i = 0; i < n; i++) canvas.drawCircle(xs[i], ys[i], 4 * d, dot);

        label.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(startLabel != null ? startLabel : "day " + d0, left, getHeight() - 6 * d, label);
        if (n > 1) {
            label.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(endLabel != null ? endLabel : "day " + d1, right, getHeight() - 6 * d, label);
        }
        label.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(unit, (left + right) / 2, getHeight() - 6 * d, label);
        label.setTextAlign(Paint.Align.LEFT);
    }
}
