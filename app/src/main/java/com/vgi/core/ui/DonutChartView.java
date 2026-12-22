package com.vgi.core.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.vgi.R;

/** Ring chart with a two-line centre label. Values are relative; they need not sum to 100. */
public class DonutChartView extends View {

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float[] values = new float[0];
    private int[] colors = new int[0];
    private String centerBig = "";
    private String centerSmall = "";

    public DonutChartView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        float d = getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(14 * d);
        ring.setStrokeCap(Paint.Cap.BUTT);
        track.set(ring);
        track.setColor(ContextCompat.getColor(c, R.color.divider));
        big.setColor(ContextCompat.getColor(c, R.color.text_primary));
        big.setTextAlign(Paint.Align.CENTER);
        big.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        big.setTextSize(20 * d);
        small.setColor(ContextCompat.getColor(c, R.color.text_secondary));
        small.setTextAlign(Paint.Align.CENTER);
        small.setTextSize(11 * d);
    }

    public void setData(float[] values, int[] colors, String centerBig, String centerSmall) {
        this.values = values;
        this.colors = colors;
        this.centerBig = centerBig == null ? "" : centerBig;
        this.centerSmall = centerSmall == null ? "" : centerSmall;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int size = Math.min(MeasureSpec.getSize(w), MeasureSpec.getSize(h));
        if (MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED) size = MeasureSpec.getSize(w);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float inset = ring.getStrokeWidth() / 2f + 2;
        box.set(inset, inset, getWidth() - inset, getHeight() - inset);
        canvas.drawArc(box, 0, 360, false, track);

        float total = 0;
        for (float v : values) total += Math.max(0, v);
        if (total > 0) {
            float start = -90;
            int nonZero = 0;
            for (float v : values) if (v > 0) nonZero++;
            float gap = nonZero > 1 ? 2f : 0f;
            for (int i = 0; i < values.length; i++) {
                float sweep = Math.max(0, values[i]) / total * 360f;
                if (sweep <= 0) continue;
                ring.setColor(i < colors.length ? colors[i] : Color.GRAY);
                canvas.drawArc(box, start + gap / 2, Math.max(0.5f, sweep - gap), false, ring);
                start += sweep;
            }
        }
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        big.setTextSize(Math.min(20 * getResources().getDisplayMetrics().density, getWidth() / 6f));
        canvas.drawText(centerBig, cx, cy + big.getTextSize() * 0.2f, big);
        canvas.drawText(centerSmall, cx, cy + big.getTextSize() * 0.2f + small.getTextSize() * 1.4f, small);
    }
}
