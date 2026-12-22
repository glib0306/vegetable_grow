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

/**
 * Relative biomass curve (0..1) over days after planting, drawn as a logistic (S-shaped) curve
 * with markers at the given stage days. This is an illustration of the model, not measured data.
 */
public class GrowthCurveView extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private int totalDays = 0;
    private int[] markers = new int[0];

    public GrowthCurveView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        int accent = ContextCompat.getColor(c, R.color.chart_green);
        line.setColor(accent);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(3 * d);
        axis.setColor(ContextCompat.getColor(c, R.color.text_secondary));
        axis.setStrokeWidth(1 * d);
        grid.setColor(ContextCompat.getColor(c, R.color.divider));
        grid.setStrokeWidth(1 * d);
        label.setColor(ContextCompat.getColor(c, R.color.text_secondary));
        label.setTextSize(10 * d);
        dot.setColor(0xFFFFFFFF);
    }

    public void setData(int totalDays, int[] stageDays) {
        this.totalDays = Math.max(0, totalDays);
        this.markers = stageDays == null ? new int[0] : stageDays;
        invalidate();
    }

    /** Logistic growth normalised so f(0)≈0 and f(T)≈1. */
    public static float relativeBiomass(float day, float total) {
        if (total <= 0) return 0;
        double k = 10.0 / total, mid = total * 0.55;
        double raw = 1 / (1 + Math.exp(-k * (day - mid)));
        double lo = 1 / (1 + Math.exp(k * mid)), hi = 1 / (1 + Math.exp(-k * (total - mid)));
        return (float) ((raw - lo) / (hi - lo));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float left = 30 * d, bottom = getHeight() - 20 * d, top = 8 * d, right = getWidth() - 10 * d;
        float w = right - left, h = bottom - top;
        for (int i = 0; i <= 4; i++) {
            float y = bottom - h * i / 4f;
            canvas.drawLine(left, y, right, y, grid);
            canvas.drawText(String.format(java.util.Locale.US, "%.2f", i / 4f), 2 * d, y + 4 * d, label);
        }
        canvas.drawLine(left, bottom, right, bottom, axis);
        canvas.drawLine(left, top, left, bottom, axis);
        if (totalDays <= 0) return;

        Path curve = new Path();
        Path area = new Path();
        area.moveTo(left, bottom);
        for (int px = 0; px <= (int) w; px += 2) {
            float day = px / w * totalDays;
            float y = bottom - relativeBiomass(day, totalDays) * h;
            if (px == 0) curve.moveTo(left + px, y); else curve.lineTo(left + px, y);
            area.lineTo(left + px, y);
        }
        area.lineTo(right, bottom);
        area.close();
        fill.setShader(new LinearGradient(0, top, 0, bottom,
                0x9946E05A, 0x1046E05A, Shader.TileMode.CLAMP));
        canvas.drawPath(area, fill);
        canvas.drawPath(curve, line);

        for (int m : markers) {
            float x = left + w * m / (float) totalDays;
            float y = bottom - relativeBiomass(m, totalDays) * h;
            canvas.drawCircle(x, y, 4 * d, dot);
            String t = String.valueOf(m);
            canvas.drawText(t, x - label.measureText(t) / 2, bottom + 14 * d, label);
        }
        String end = String.valueOf(totalDays);
        canvas.drawText(end, right - label.measureText(end), bottom + 14 * d, label);
    }
}
