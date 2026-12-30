package ru.hen.tai.ui;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.FrameLayout;
import java.util.*;

public class SwipeDeckView extends FrameLayout {
    public interface CanSwipeCheck { boolean canSwipeBack(); }
    private final List<View> stack = new ArrayList<>();
    private CanSwipeCheck swipeCheck;
    public static float lastTouchX = 0f, lastTouchY = 0f;
    private float startX, startY, curDx;
    private boolean dragging = false, locked = false;
    private final Paint shadowPaint = new Paint();
    private Runnable onPopListener;

    public SwipeDeckView(Context ctx) { super(ctx); setWillNotDraw(false); }
    public void setSwipeCheck(CanSwipeCheck c) { swipeCheck = c; }
    public void setOnPopListener(Runnable r) { onPopListener = r; }
    public int getDepth() { return stack.size(); }

    public void push(View v, boolean anim) {
        if (!stack.isEmpty()) stack.get(stack.size() - 1).setTranslationX(0f);
        if (v.getBackground() == null) v.setBackground(ThemeManager.createPatternBg(getContext()));
        v.setVisibility(VISIBLE);
        addView(v, new LayoutParams(-1, -1));
        stack.add(v);
        if (anim && getWidth() > 0) {
            v.setLayerType(LAYER_TYPE_HARDWARE, null);
            v.setTranslationX(getWidth());
            v.animate().translationX(0f).setDuration(165)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f))
                .withEndAction(() -> {
                    v.setLayerType(LAYER_TYPE_NONE, null);
                    if (stack.size() > 1) stack.get(stack.size() - 2).setVisibility(GONE);
                }).start();
        } else {
            v.setTranslationX(0f);
            if (stack.size() > 1) stack.get(stack.size() - 2).setVisibility(GONE);
        }
    }

    public boolean pop(boolean anim) {
        if (stack.size() <= 1) return false;
        final View top = stack.remove(stack.size() - 1);
        final View under = stack.get(stack.size() - 1);
        under.setVisibility(VISIBLE);
        under.setTranslationX(0f);
        if (anim && getWidth() > 0) {
            top.setLayerType(LAYER_TYPE_HARDWARE, null);
            top.animate().translationX(getWidth()).setDuration(155)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
                .withEndAction(() -> {
                    top.setLayerType(LAYER_TYPE_NONE, null);
                    removeView(top); curDx = 0; invalidate();
                    if (onPopListener != null) onPopListener.run();
                }).start();
        } else {
            removeView(top); curDx = 0; invalidate();
            if (onPopListener != null) onPopListener.run();
        }
        return true;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        if (stack.size() > 1 && ev.getPointerCount() == 1 && (swipeCheck == null || swipeCheck.canSwipeBack())) {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) { startX = ev.getX(); startY = ev.getY(); lastTouchX = ev.getRawX(); lastTouchY = ev.getRawY(); dragging = false; locked = false; }
            else if (act == MotionEvent.ACTION_MOVE && !locked) {
                float dx = ev.getX() - startX, dy = ev.getY() - startY;
                float slop = 16 * getResources().getDisplayMetrics().density;
                if (!dragging) {
                    if (Math.abs(dy) > slop * 1.3f && Math.abs(dy) > dx) locked = true;
                    else if (dx > slop && dx > Math.abs(dy) * 1.2f) {
                        dragging = true;
                        stack.get(stack.size() - 2).setVisibility(VISIBLE);
                        MotionEvent c = MotionEvent.obtain(ev); c.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(c); c.recycle();
                    }
                }
                if (dragging) {
                    curDx = Math.max(0f, dx);
                    stack.get(stack.size() - 1).setTranslationX(curDx);
                    stack.get(stack.size() - 2).setTranslationX(-getWidth() * 0.22f * (1f - curDx / Math.max(1f, getWidth())));
                    invalidate(); return true;
                }
            } else if ((act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) && dragging) {
                dragging = false;
                final View top = stack.get(stack.size() - 1), under = stack.get(stack.size() - 2);
                if (act == MotionEvent.ACTION_UP && curDx > getWidth() * 0.24f) {
                    under.animate().translationX(0f).setDuration(170).start();
                    pop(true);
                } else {
                    under.animate().translationX(-getWidth() * 0.22f).setDuration(170).start();
                    top.animate().translationX(0f).setDuration(170).withEndAction(() -> {
                        under.setVisibility(GONE); under.setTranslationX(0f); curDx = 0; invalidate();
                    }).start();
                }
                return true;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (dragging && curDx > 0 && stack.size() > 1) {
            float a = Math.max(0f, 1f - curDx / Math.max(1f, getWidth()));
            shadowPaint.setShader(new LinearGradient(curDx - 28, 0, curDx, 0, Color.TRANSPARENT, Color.argb((int)(140 * a), 0, 0, 0), Shader.TileMode.CLAMP));
            canvas.drawRect(curDx - 28, 0, curDx, getHeight(), shadowPaint);
        }
    }
}