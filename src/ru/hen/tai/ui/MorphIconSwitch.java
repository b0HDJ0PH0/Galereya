package ru.hen.tai.ui;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.OvershootInterpolator;

public class MorphIconSwitch extends View {
    public interface OnCheckedChangeListener { void onCheckedChanged(MorphIconSwitch view, boolean isChecked); }
    private boolean isChecked = false;
    private float progress = 0f;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final ArgbEvaluator evaluator = new ArgbEvaluator();
    private OnCheckedChangeListener listener;

    public MorphIconSwitch(Context c) { super(c); init(); }
    public MorphIconSwitch(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        thumbPaint.setColor(Color.WHITE);
        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        setOnClickListener(v -> toggle());
    }

    public boolean isChecked() { return isChecked; }

    public void setChecked(boolean checked) {
        this.isChecked = checked;
        this.progress = checked ? 1f : 0f;
        invalidate();
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) { this.listener = l; }

    public void toggle() {
        isChecked = !isChecked;
        if (listener != null) listener.onCheckedChanged(this, isChecked);
        ValueAnimator anim = ValueAnimator.ofFloat(progress, isChecked ? 1f : 0f);
        anim.setDuration(280);
        anim.setInterpolator(new OvershootInterpolator(1.1f));
        anim.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        rect.set(0, 0, w, h);
        float r = h / 2f;
        float pClamped = Math.max(0f, Math.min(1f, progress));

        trackPaint.setColor((int) evaluator.evaluate(pClamped, Color.parseColor("#3A2830"), Color.parseColor("#1B5E20")));
        canvas.drawRoundRect(rect, r, r, trackPaint);

        float pad = h * 0.12f;
        float thumbR = r - pad;
        float cx = r + (w - 2 * r) * progress;
        float cy = r;
        canvas.drawCircle(cx, cy, thumbR, thumbPaint);

        iconPaint.setStrokeWidth(h * 0.085f);
        iconPaint.setColor((int) evaluator.evaluate(pClamped, Color.parseColor("#FF5252"), Color.parseColor("#00C853")));

        float s = thumbR * 0.45f;
        canvas.drawLine(cx - s * (1f - 0.1f * pClamped), cy - s * (1f - 1.1f * pClamped),
                        cx + s * (1f - 1.2f * pClamped), cy + s * (1f - 0.1f * pClamped), iconPaint);
        canvas.drawLine(cx - s * (1f - 0.8f * pClamped), cy + s * (1f - 0.1f * pClamped),
                        cx + s, cy - s, iconPaint);
    }
}
