package com.mendhak.gpslogger.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;

import com.mendhak.gpslogger.R;

/**
 * A strip like a departure board: a dark card with one pointed end. It is a LinearLayout, so the texts inside
 * are ordinary views. pingPointRight="true" points to the right, otherwise to the left.
 */
public class PingBoardView extends LinearLayout {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private boolean pointRight = true;
    private float tip;

    public PingBoardView(Context context) {
        this(context, null);
    }

    public PingBoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float density = context.getResources().getDisplayMetrics().density;
        tip = 16f * density;

        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.PingBoardView);
            pointRight = a.getBoolean(R.styleable.PingBoardView_pingPointRight, true);
            a.recycle();
        }

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(ContextCompat.getColor(context, R.color.ping_card));
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(1f * density);
        border.setColor(ContextCompat.getColor(context, R.color.ping_card_border));
        setWillNotDraw(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float inset = border.getStrokeWidth() / 2f;
        path.reset();
        if (pointRight) {
            path.moveTo(inset, inset);
            path.lineTo(w - tip, inset);
            path.lineTo(w - inset, h / 2f);
            path.lineTo(w - tip, h - inset);
            path.lineTo(inset, h - inset);
        } else {
            path.moveTo(w - inset, inset);
            path.lineTo(tip, inset);
            path.lineTo(inset, h / 2f);
            path.lineTo(tip, h - inset);
            path.lineTo(w - inset, h - inset);
        }
        path.close();
        canvas.drawPath(path, fill);
        canvas.drawPath(path, border);
        super.onDraw(canvas);
    }
}
