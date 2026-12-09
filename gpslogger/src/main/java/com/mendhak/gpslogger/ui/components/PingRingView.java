package com.mendhak.gpslogger.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.mendhak.gpslogger.R;

/**
 * The big round button of the Share screen. Idle: a plain disc. Sharing: a ring that is full when there is no
 * timer, and shows the share of time that is left when there is one. Only draws; the texts inside are normal views.
 */
public class PingRingView extends View {

    private final Paint discFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    private boolean sharing = false;
    private float fraction = 1f;

    public PingRingView(Context context) {
        super(context);
        init(context);
    }

    public PingRingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;

        discFill.setStyle(Paint.Style.FILL);
        discFill.setColor(ContextCompat.getColor(context, R.color.ping_card));

        discBorder.setStyle(Paint.Style.STROKE);
        discBorder.setStrokeWidth(2f * density);
        discBorder.setColor(ContextCompat.getColor(context, R.color.ping_button_border));

        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(11f * density);
        track.setColor(ContextCompat.getColor(context, R.color.ping_card_border));

        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(11f * density);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc.setColor(ContextCompat.getColor(context, R.color.ping_green));
    }

    /**
     * @param sharing  true while logging
     * @param fraction 1 = full ring (no timer, or the whole time left), 0 = nothing left
     */
    public void setState(boolean sharing, float fraction) {
        float f = Math.max(0f, Math.min(1f, fraction));
        if (this.sharing == sharing && this.fraction == f) {
            return;
        }
        this.sharing = sharing;
        this.fraction = f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float size = Math.min(getWidth(), getHeight());
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = size / 2f - track.getStrokeWidth() / 2f - 2f;

        if (!sharing) {
            canvas.drawCircle(cx, cy, radius, discFill);
            canvas.drawCircle(cx, cy, radius, discBorder);
            return;
        }

        canvas.drawCircle(cx, cy, radius, track);
        if (fraction >= 0.999f) {
            canvas.drawCircle(cx, cy, radius, arc);
        } else if (fraction > 0f) {
            box.set(cx - radius, cy - radius, cx + radius, cy + radius);
            canvas.drawArc(box, -90f, 360f * fraction, false, arc);
        }
    }
}
