package com.vgi.core.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.vgi.R;
import com.vgi.domain.usecases.FieldGeometry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** FR-006 field visualisation: the boundary drawn to scale with north up, its corners numbered, and a scale bar. */
public class BoundaryView extends View {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG),
            dot = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<double[]> xy = new ArrayList<>();

    public BoundaryView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        int accent = ContextCompat.getColor(c, R.color.text_primary);
        fill.setColor(0x334ADE80);
        line.setColor(0xFF4ADE80);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(c, 2));
        dot.setColor(0xFF4ADE80);
        text.setColor(accent);
        text.setTextSize(Ui.dp(c, 11));
    }

    public BoundaryView(Context c) { this(c, null); }

    public void setPoints(List<double[]> latLon) {
        xy = FieldGeometry.project(latLon);
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, (int) (width * 0.6));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (xy.isEmpty()) return;
        float pad = Ui.dp(getContext(), 18);
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (double[] p : xy) {
            minX = Math.min(minX, p[0]); maxX = Math.max(maxX, p[0]);
            minY = Math.min(minY, p[1]); maxY = Math.max(maxY, p[1]);
        }
        double spanX = Math.max(maxX - minX, 1), spanY = Math.max(maxY - minY, 1);
        double scale = Math.min((getWidth() - 2 * pad) / spanX, (getHeight() - 3 * pad) / spanY);
        float offX = (float) (pad + (getWidth() - 2 * pad - spanX * scale) / 2);
        float offY = (float) (pad + (getHeight() - 3 * pad - spanY * scale) / 2);
        Path path = new Path();
        for (int i = 0; i < xy.size(); i++) {
            float x = offX + (float) ((xy.get(i)[0] - minX) * scale);
            float y = offY + (float) ((maxY - xy.get(i)[1]) * scale);   // north up
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        if (xy.size() >= 3) {
            path.close();
            canvas.drawPath(path, fill);
        }
        canvas.drawPath(path, line);
        for (int i = 0; i < xy.size(); i++) {
            float x = offX + (float) ((xy.get(i)[0] - minX) * scale);
            float y = offY + (float) ((maxY - xy.get(i)[1]) * scale);
            canvas.drawCircle(x, y, Ui.dp(getContext(), 4), dot);
            canvas.drawText(String.valueOf(i + 1), x + Ui.dp(getContext(), 5), y - Ui.dp(getContext(), 5), text);
        }
        // Scale bar: a round length of about a quarter of the width.
        double metres = niceLength((getWidth() / 4.0) / scale);
        float barY = getHeight() - pad / 2, barX = pad;
        canvas.drawLine(barX, barY, barX + (float) (metres * scale), barY, line);
        canvas.drawText(metres >= 1000 ? String.format(Locale.US, "%.0f km", metres / 1000) : String.format(Locale.US, "%.0f m", metres),
                barX, barY - Ui.dp(getContext(), 4), text);
        canvas.drawText("N ↑", getWidth() - pad * 2, barY - Ui.dp(getContext(), 4), text);
    }

    private static double niceLength(double target) {
        double p = Math.pow(10, Math.floor(Math.log10(Math.max(target, 1))));
        for (double m : new double[]{1, 2, 5, 10}) if (m * p >= target) return m * p;
        return 10 * p;
    }
}
