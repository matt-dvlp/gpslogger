package com.mendhak.gpslogger.ui.components;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.mendhak.gpslogger.R;
import com.mendhak.gpslogger.ping.PingMap;
import com.mendhak.gpslogger.ping.PingTiles;

import java.util.List;

/**
 * A sketch of the track: a line with a start ring, the current position and a scale bar. North is up and the
 * scale is the same both ways. When the user turns on a map (Map setting), map tiles are drawn underneath,
 * dimmed for the dark theme, with the credit line the map provider asks for. The track is drawn in the same
 * (Web Mercator) projection as the tiles, so the line sits on the roads.
 */
public class PingSketchView extends View {

    private static final double EARTH_CIRCUMFERENCE = 40075016.686;
    private static final int TILE = 256;
    private static final int MAX_ZOOM = 19;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scale = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint creditText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint creditBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float density;

    private List<double[]> points;
    private String tileTemplate;
    private String credit = "";

    private final Runnable redraw = new Runnable() {
        @Override
        public void run() {
            invalidate();
        }
    };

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

        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeWidth(6f * density);
        halo.setStrokeJoin(Paint.Join.ROUND);
        halo.setStrokeCap(Paint.Cap.ROUND);
        halo.setColor(0x99000000);

        dot.setStyle(Paint.Style.FILL);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2f * density);

        scale.setStyle(Paint.Style.STROKE);
        scale.setStrokeWidth(2f * density);
        scale.setColor(ContextCompat.getColor(context, R.color.ping_text));

        text.setColor(ContextCompat.getColor(context, R.color.ping_text));
        text.setTextSize(12f * density);

        creditText.setColor(ContextCompat.getColor(context, R.color.ping_text));
        creditText.setTextSize(10f * density);
        creditBg.setStyle(Paint.Style.FILL);
        creditBg.setColor(0xB0000000);

        // Dark theme: the tiles are darkened so the track and the green dot stay the brightest things.
        ColorMatrix dim = new ColorMatrix(new float[]{
                0.5f, 0, 0, 0, 0,
                0, 0.5f, 0, 0, 0,
                0, 0, 0.5f, 0, 0,
                0, 0, 0, 1, 0});
        tilePaint.setColorFilter(new ColorMatrixColorFilter(dim));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        PingTiles.setListener(redraw);
    }

    @Override
    protected void onDetachedFromWindow() {
        PingTiles.setListener(null);
        super.onDetachedFromWindow();
    }

    /** Each entry is {time, latitude, longitude}, oldest first. */
    public void setPoints(List<double[]> points) {
        this.points = points;
        // Read the map choice here, not on every draw.
        tileTemplate = PingMap.activeTemplate(getContext());
        credit = tileTemplate == null ? "" : PingMap.credit(getContext());
        invalidate();
    }

    private static double worldX(double lon) {
        return (lon + 180.0) / 360.0;
    }

    private static double worldY(double lat) {
        double s = Math.sin(Math.toRadians(Math.max(-85.0, Math.min(85.0, lat))));
        return 0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI);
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

        double minX = 2, maxX = -1, minY = 2, maxY = -1, midLat = 0;
        for (double[] p : points) {
            double x = worldX(p[2]);
            double y = worldY(p[1]);
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            midLat += p[1];
        }
        midLat /= points.size();
        double cosLat = Math.max(0.05, Math.cos(Math.toRadians(midLat)));

        // At least 20 m across, so one point still draws.
        double minSpan = 20.0 / (EARTH_CIRCUMFERENCE * cosLat);
        double spanX = Math.max(maxX - minX, minSpan);
        double spanY = Math.max(maxY - minY, minSpan);
        double centreX = (minX + maxX) / 2.0;
        double centreY = (minY + maxY) / 2.0;

        // Pixels per world unit, as a zoom level (zf: 256 px per world at zoom 0, doubling each level).
        double pxPerWorld = Math.min(w / spanX, h / spanY);
        double zf = Math.log(pxPerWorld / TILE) / Math.log(2);
        if (tileTemplate != null) {
            zf = Math.min(zf, MAX_ZOOM);
        }
        zf = Math.max(zf, 0);
        double pxPerUnit = TILE * Math.pow(2, zf);
        float cx = pad + w / 2f;
        float cy = pad + h / 2f;

        boolean tiled = false;
        if (tileTemplate != null) {
            tiled = drawTiles(canvas, centreX, centreY, zf, pxPerUnit);
        }

        path.reset();
        float firstX = 0, firstY = 0, lastX = 0, lastY = 0;
        for (int i = 0; i < points.size(); i++) {
            double[] p = points.get(i);
            float x = cx + (float) ((worldX(p[2]) - centreX) * pxPerUnit);
            float y = cy + (float) ((worldY(p[1]) - centreY) * pxPerUnit);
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
        // On a map the line is bright with a dark edge; on the plain sketch it stays soft.
        line.setColor(ContextCompat.getColor(getContext(), tiled ? R.color.ping_text_strong : R.color.ping_muted));
        if (tiled) {
            canvas.drawPath(path, halo);
        }
        canvas.drawPath(path, line);

        // Start: hollow ring. Now: solid green dot with a ring.
        ring.setColor(ContextCompat.getColor(getContext(), R.color.ping_text_strong));
        canvas.drawCircle(firstX, firstY, 5f * density, ring);
        dot.setColor(ContextCompat.getColor(getContext(), R.color.ping_green));
        canvas.drawCircle(lastX, lastY, 6f * density, dot);
        ring.setColor(ContextCompat.getColor(getContext(), R.color.ping_text_strong));
        canvas.drawCircle(lastX, lastY, 9f * density, ring);

        // Real metres per pixel at this latitude (Mercator stretches by 1 / cos(latitude)).
        double metresPerPx = EARTH_CIRCUMFERENCE * cosLat / pxPerUnit;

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

        // The credit the map provider asks for: always visible while a map is on.
        if (tileTemplate != null && !credit.isEmpty()) {
            float tw = creditText.measureText(credit);
            float right = getWidth() - 4f * density;
            float bottom = getHeight() - 3f * density;
            rect.set(right - tw - 8f * density, bottom - 15f * density, right, bottom);
            canvas.drawRect(rect, creditBg);
            canvas.drawText(credit, rect.left + 4f * density, bottom - 4f * density, creditText);
        }
    }

    /** Draws the tiles that are on screen. Returns true when at least one is in place. */
    private boolean drawTiles(Canvas canvas, double centreX, double centreY, double zf, double pxPerUnit) {
        int zt = (int) Math.max(0, Math.min(MAX_ZOOM, Math.round(zf)));
        int n = 1 << zt;
        double tilePx = pxPerUnit / n;   // size of one tile on screen
        // The track is centred in the card area; use the same centre as the line.
        float pad = 18f * density;
        float cx = pad + (getWidth() - 2 * pad) / 2f;
        float cy = pad + (getHeight() - 2 * pad - 14f * density) / 2f;

        double leftWorld = centreX - cx / pxPerUnit;
        double topWorld = centreY - cy / pxPerUnit;
        double rightWorld = centreX + (getWidth() - cx) / pxPerUnit;
        double bottomWorld = centreY + (getHeight() - cy) / pxPerUnit;
        int x0 = (int) Math.floor(leftWorld * n);
        int x1 = (int) Math.floor(rightWorld * n);
        int y0 = (int) Math.floor(topWorld * n);
        int y1 = (int) Math.floor(bottomWorld * n);
        if ((x1 - x0 + 1) * (y1 - y0 + 1) > 40) {
            return false;   // never ask for a flood of tiles
        }

        boolean any = false;
        for (int tx = x0; tx <= x1; tx++) {
            for (int ty = y0; ty <= y1; ty++) {
                if (tx < 0 || ty < 0 || tx >= n || ty >= n) {
                    continue;
                }
                Bitmap bmp = PingTiles.get(getContext(), tileTemplate, zt, tx, ty);
                if (bmp == null) {
                    continue;
                }
                float left = cx + (float) ((tx / (double) n - centreX) * pxPerUnit);
                float top = cy + (float) ((ty / (double) n - centreY) * pxPerUnit);
                rect.set(left, top, left + (float) tilePx, top + (float) tilePx);
                canvas.drawBitmap(bmp, null, rect, tilePaint);
                any = true;
            }
        }
        return any;
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
