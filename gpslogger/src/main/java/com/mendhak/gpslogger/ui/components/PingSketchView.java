package com.mendhak.gpslogger.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.mendhak.gpslogger.R;

import java.util.List;

/**
 * A plain sketch of the track: a line with a start dot, the current position, and a scale bar. No map tiles,
 * no network. North is up; the sketch is fitted to the view and never stretched (same scale both ways).
 */
public class PingSketchView extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scale = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;

    private List<double[]> points;

    public PingSketchView(Context context) {
        this(context, null);
    }

    public PingSketchView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;

        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(3f * density);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(ContextCompat.getColor(context, R.color.ping_muted));

        dot.setStyle(Paint.Style.FILL);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2f * density);

        scale.setStyle(Paint.Style.STROKE);
        scale.setStrokeWidth(2f * density);
        scale.setColor(ContextCompat.getColor(context, R.color.ping_text));

        text.setColor(ContextCompat.getColor(context, R.color.ping_text));
        text.setTextSize(12f * density);
    }

    /** Each entry is {time, latitude, longitude}, oldest first. */
    public void setPoints(List<double[]> points) {
        this.points = points;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (points == null || points.isEmpty()) {
            return;
        }
        float pad = 18f * density;
        float w = getWidth() - 2 * pad;
        float h = getHeight() - 2 * pad - 14f * density;   // room for the scale bar
        if (w <= 0 || h <= 0) {
            return;
        }

        double minLat = 90, maxLat = -90, minLon = 180, maxLon = -180;
        for (double[] p : points) {
            minLat = Math.min(minLat, p[1]);
            maxLat = Math.max(maxLat, p[1]);
            minLon = Math.min(minLon, p[2]);
            maxLon = Math.max(maxLon, p[2]);
        }

        // Metres per degree; longitude shrinks with latitude.
        double midLat = (minLat + maxLat) / 2.0;
        double mPerLat = 111320.0;
        double mPerLon = 111320.0 * Math.cos(Math.toRadians(midLat));
        double spanX = Math.max((maxLon - minLon) * mPerLon, 20.0);   // at least 20 m so one point still draws
        double spanY = Math.max((maxLat - minLat) * mPerLat, 20.0);
        double metresPerPx = Math.max(spanX / w, spanY / h);

        // When the track is shorter than the minimum span, centre it inside that span.
        float offX = (float) (((spanX - (maxLon - minLon) * mPerLon) / 2.0) / metresPerPx);
        float offY = (float) (((spanY - (maxLat - minLat) * mPerLat) / 2.0) / metresPerPx);
        float drawnW = (float) (spanX / metresPerPx);
        float drawnH = (float) (spanY / metresPerPx);
        float left = pad + (w - drawnW) / 2f;
        float top = pad + (h - drawnH) / 2f;

        path.reset();
        float firstX = 0, firstY = 0, lastX = 0, lastY = 0;
        for (int i = 0; i < points.size(); i++) {
            double[] p = points.get(i);
            float x = left + offX + (float) (((p[2] - minLon) * mPerLon) / metresPerPx);
            float y = top + drawnH - offY - (float) (((p[1] - minLat) * mPerLat) / metresPerPx);
            if (i == 0) {
                path.moveTo(x, y);
                firstX = x;
                firstY = y;
            } else {
                path.lineTo(x, y);
            }
            lastX = x;
            lastY = y;
        }
        canvas.drawPath(path, line);

        // Start: hollow ring. Now: solid green dot with a ring.
        ring.setColor(ContextCompat.getColor(getContext(), R.color.ping_text_strong));
        canvas.drawCircle(firstX, firstY, 5f * density, ring);
        dot.setColor(ContextCompat.getColor(getContext(), R.color.ping_green));
        canvas.drawCircle(lastX, lastY, 6f * density, dot);
        ring.setColor(ContextCompat.getColor(getContext(), R.color.ping_text_strong));
        canvas.drawCircle(lastX, lastY, 9f * density, ring);

        // Scale bar: the largest round length (1, 2, 5 × 10^n m) that fits in a third of the width.
        double maxMetres = (getWidth() / 3.0) * metresPerPx;
        double base = Math.pow(10, Math.floor(Math.log10(maxMetres)));
        double nice = base;
        if (maxMetres >= 5 * base) {
            nice = 5 * base;
        } else if (maxMetres >= 2 * base) {
            nice = 2 * base;
        }
        float barPx = (float) (nice / metresPerPx);
        float y = getHeight() - 12f * density;
        float x = pad;
        canvas.drawLine(x, y, x + barPx, y, scale);
        canvas.drawLine(x, y - 4f * density, x, y + 4f * density, scale);
        canvas.drawLine(x + barPx, y - 4f * density, x + barPx, y + 4f * density, scale);
        String label = nice >= 1000 ? trim(nice / 1000.0) + " km" : trim(nice) + " m";
        canvas.drawText(label, x + barPx + 8f * density, y + 4f * density, text);
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
