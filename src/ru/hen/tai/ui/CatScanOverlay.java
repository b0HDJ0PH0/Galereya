package ru.hen.tai.ui;

import android.content.Context;
import android.graphics.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.Random;

public class CatScanOverlay extends FrameLayout {
    private final CatView catView;
    private final TextView pillTv;

    public CatScanOverlay(Context c) {
        super(c);
        setBackgroundColor(0x8A121216);
        setClickable(true);
        setFocusable(true);
        catView = new CatView(c);
        addView(catView, new LayoutParams(-1, -1));

        LinearLayout pill = new LinearLayout(c);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(UiKit.boxBg(0xEB18181E, 0xA6FFD54F, UiKit.dp(c, 1.2f), UiKit.dp(c, 22)));
        pill.setPadding(UiKit.dp(c, 18), UiKit.dp(c, 10), UiKit.dp(c, 18), UiKit.dp(c, 10));
        pillTv = new TextView(c);
        pillTv.setText("Сканирую папки: 0...");
        pillTv.setTextColor(Color.WHITE);
        pillTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pillTv.setTypeface(null, Typeface.BOLD);
        pill.addView(pillTv);
        LayoutParams lp = new LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        lp.topMargin = UiKit.dp(c, 84);
        addView(pill, lp);
    }

    public void setCount(int count) { pillTv.setText("Сканирую папки: " + count + "..."); }
    public void showEmpty() { pillTv.setText("Нет содержимого"); pillTv.setTextColor(0xFFFFB74D); }
    public void stop() { catView.running = false; }

    private static class CatView extends View {
        boolean running = true;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path p = new Path();
        private final Random rnd = new Random();
        private int edge = 0, stealthStage = 0; // 0=весь кот, 1=голова, 2=одни уши
        private float edgeRatio = 0.5f;
        private long cycleStart = System.currentTimeMillis(), spookedUntil = 0L;
        private final long cycleMs = 3400;
        private float hitX = -1f, hitY = -1f, hitR = 0f;

        // Физика удержания за ухо и свободного падения
        private boolean grabbed = false, falling = false;
        private float grabX = 0f, grabY = 0f, prevGrabX = 0f, earLocalX = 285f, earLocalY = -955f;
        private float angle = 0f, angVel = 0f, fallX = 0f, fallY = 0f, fallVy = 0f;

        CatView(Context c) { super(c); paint.setStyle(Paint.Style.FILL); }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            int ac = ev.getActionMasked();
            if (grabbed) {
                if (ac == MotionEvent.ACTION_MOVE) {
                    grabX = ev.getX();
                    grabY = ev.getY();
                    return true;
                } else if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) {
                    grabbed = false;
                    falling = true;
                    fallX = grabX;
                    fallY = grabY;
                    fallVy = 4f;
                    return true;
                }
                return true;
            }
            if (ac == MotionEvent.ACTION_DOWN && !falling && hitR > 0f) {
                float dx = ev.getX() - hitX, dy = ev.getY() - hitY;
                if (dx * dx + dy * dy <= hitR * hitR * 1.55f) {
                    UiKit.softVibrate(getContext());
                    CatFacts.addTap(getContext());
                    spookedUntil = System.currentTimeMillis() + 700L;
                    if (stealthStage < 2) {
                        stealthStage++;
                        edge = (edge + 1 + rnd.nextInt(2)) % 3;
                        edgeRatio = 0.25f + rnd.nextFloat() * 0.50f;
                        cycleStart = System.currentTimeMillis();
                    } else {
                        // Пойман за уши!
                        grabbed = true;
                        grabX = prevGrabX = ev.getX();
                        grabY = ev.getY();
                        earLocalX = (ev.getX() < hitX) ? -135f : 285f;
                        earLocalY = -955f;
                        angle = 0f;
                        angVel = 0f;
                        String fact = CatFacts.unlockRandomFact(getContext());
                        UiKit.toast(getContext(), "Поймал за уши! " + fact);
                    }
                    invalidate();
                    return true;
                }
            }
            return super.onTouchEvent(ev);
        }

        @Override protected void onDraw(Canvas c) {
            if (!running) return;
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) { postInvalidateOnAnimation(); return; }
            long now = System.currentTimeMillis();
            float s = (w * 0.24f) / 671.2f;

            if (grabbed) {
                float vx = grabX - prevGrabX;
                prevGrabX = grabX;
                angVel -= (vx / Math.max(1f, w)) * 18f;
                angVel += (float) (-Math.sin(angle) * 0.085 - angVel * 0.11);
                angle = Math.max(-1.25f, Math.min(1.25f, angle + angVel));

                c.save();
                c.translate(grabX, grabY);
                c.rotate((float) Math.toDegrees(angle));
                c.translate(-earLocalX * s, -earLocalY * s);
                drawCatFull(c, s, 0f, 0f, true);
                c.restore();
                postInvalidateOnAnimation();
                return;
            }

            if (falling) {
                fallVy += UiKit.dp(getContext(), 1.6f);
                fallY += fallVy;
                angVel *= 0.96f;
                angle += angVel;
                c.save();
                c.translate(fallX, fallY);
                c.rotate((float) Math.toDegrees(angle));
                c.translate(-earLocalX * s, -earLocalY * s);
                drawCatFull(c, s, 0f, 0f, true);
                c.restore();
                if (fallY - 1050f * s > h) {
                    falling = false;
                    stealthStage = 0;
                    edge = (edge + 1 + rnd.nextInt(2)) % 3;
                    edgeRatio = 0.28f + rnd.nextFloat() * 0.44f;
                    cycleStart = now;
                }
                postInvalidateOnAnimation();
                return;
            }

            long el = now - cycleStart;
            if (el >= cycleMs) {
                cycleStart = now; el = 0;
                edge = (edge + 1 + rnd.nextInt(2)) % 3;
                edgeRatio = 0.28f + rnd.nextFloat() * 0.44f;
            }
            float t = el / (float) cycleMs;
            float basePeek = (t < 0.22f) ? easeOut(t / 0.22f) : ((t > 0.78f) ? easeOut((1f - t) / 0.22f) : 1f);
            float maxScale = (stealthStage == 0) ? 1f : (stealthStage == 1 ? 0.50f : 0.24f);
            float peek = basePeek * maxScale;

            float eyeDx = 0f, eyeDy = 0f;
            if (t >= 0.25f && t < 0.42f) { float k = easeOut((t - 0.25f) / 0.17f); eyeDx = -14f * k; eyeDy = -10f * k; }
            else if (t >= 0.42f && t < 0.62f) { float k = easeOut((t - 0.42f) / 0.20f); eyeDx = -14f + 28f * k; eyeDy = -10f; }
            else if (t >= 0.62f && t < 0.76f) { float k = easeOut((t - 0.62f) / 0.14f); eyeDx = 14f * (1f - k); eyeDy = -10f * (1f - k); }

            float headH = 993.1f * s;
            float offset = (1f - peek) * (headH + 12f * s);
            c.save();
            if (edge == 0) c.translate(w * edgeRatio, h + offset);
            else if (edge == 1) { c.translate(-offset, h * edgeRatio); c.rotate(90f); }
            else { c.translate(w + offset, h * edgeRatio); c.rotate(-90f); }
            drawCatFull(c, s, eyeDx, eyeDy, now < spookedUntil);
            c.restore();

            float visDepth = peek * headH;
            hitR = Math.max(UiKit.dp(getContext(), 48), visDepth * 0.65f);
            if (edge == 0) { hitX = w * edgeRatio; hitY = h - visDepth * 0.5f; }
            else if (edge == 1) { hitX = visDepth * 0.5f; hitY = h * edgeRatio; }
            else { hitX = w - visDepth * 0.5f; hitY = h * edgeRatio; }
            postInvalidateOnAnimation();
        }

        private float easeOut(float x) {
            x = Math.max(0f, Math.min(1f, x));
            return x < 0.5f ? 4f * x * x * x : 1f - (float) Math.pow(-2f * x + 2f, 3) / 2f;
        }

        private void drawCatFull(Canvas c, float s, float eyeDx, float eyeDy, boolean wideEyes) {
            p.reset();
            p.moveTo(335.61f*s,-962.58f*s);p.cubicTo(335.66f*s,-997.37f*s,294.48f*s,-1015.79f*s,268.57f*s,-992.55f*s);p.cubicTo(268.57f*s,-992.55f*s,156.9f*s,-892.38f*s,156.9f*s,-892.38f*s);p.cubicTo(156.9f*s,-892.38f*s,-1.8f*s,-892.6f*s,-1.8f*s,-892.6f*s);p.cubicTo(-1.8f*s,-892.6f*s,-113.19f*s,-993.1f*s,-113.19f*s,-993.1f*s);p.cubicTo(-139.03f*s,-1016.4f*s,-180.26f*s,-998.1f*s,-180.31f*s,-963.31f*s);p.cubicTo(-180.31f*s,-963.31f*s,-181.3f*s,-146.66f*s,-181.3f*s,-146.66f*s);p.cubicTo(-201.26f*s,-168.53f*s,-219.39f*s,-205.5f*s,-219.79f*s,-267.72f*s);p.cubicTo(-219.99f*s,-299.55f*s,-245.83f*s,-325.22f*s,-277.61f*s,-325.27f*s);p.cubicTo(-277.76f*s,-325.27f*s,-277.91f*s,-325.27f*s,-278.06f*s,-325.27f*s);p.cubicTo(-310.05f*s,-325.07f*s,-335.81f*s,-298.97f*s,-335.61f*s,-266.99f*s);p.cubicTo(-334.41f*s,-76.22f*s,-209.83f*s,-9.44f*s,-144.13f*s,-0.79f*s);p.cubicTo(-141.59f*s,-0.45f*s,-139.07f*s,-0.29f*s,-136.57f*s,-0.28f*s);p.cubicTo(-135.34f*s,-0.28f*s,-134.13f*s,-0.37f*s,-132.91f*s,-0.44f*s);p.cubicTo(-132.91f*s,-0.44f*s,181.13f*s,0.0f*s,181.13f*s,0.0f*s);p.cubicTo(240.06f*s,0.08f*s,290.81f*s,-35.06f*s,313.47f*s,-85.56f*s);p.cubicTo(326.92f*s,-109.18f*s,334.56f*s,-140.93f*s,334.56f*s,-182.8f*s);p.cubicTo(334.56f*s,-182.8f*s,334.92f*s,-481.63f*s,334.92f*s,-481.63f*s);p.cubicTo(334.92f*s,-481.63f*s,335.61f*s,-962.58f*s,335.61f*s,-962.58f*s);p.close();
            paint.setColor(0xFF1A1A1E); c.drawPath(p, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(7f * s); paint.setColor(0x66FFD54F); c.drawPath(p, paint);
            paint.setStyle(Paint.Style.FILL);
            p.reset(); p.moveTo(-103.81f*s,-687.42f*s);p.cubicTo(-103.81f*s,-650.41f*s,-73.81f*s,-620.41f*s,-36.8f*s,-620.41f*s);p.cubicTo(0.21f*s,-620.41f*s,30.21f*s,-650.42f*s,30.21f*s,-687.42f*s);p.cubicTo(30.21f*s,-724.43f*s,0.21f*s,-754.43f*s,-36.8f*s,-754.43f*s);p.cubicTo(-73.81f*s,-754.43f*s,-103.81f*s,-724.43f*s,-103.81f*s,-687.42f*s);p.close();
            paint.setColor(0xFFFFD214); c.drawPath(p, paint);
            p.reset(); p.moveTo(113.1f*s,-687.42f*s);p.cubicTo(113.1f*s,-650.42f*s,143.1f*s,-620.41f*s,180.11f*s,-620.42f*s);p.cubicTo(217.12f*s,-620.42f*s,247.12f*s,-650.42f*s,247.12f*s,-687.42f*s);p.cubicTo(247.12f*s,-724.43f*s,217.12f*s,-754.43f*s,180.11f*s,-754.43f*s);p.cubicTo(143.1f*s,-754.43f*s,113.1f*s,-724.43f*s,113.1f*s,-687.42f*s);p.close();
            paint.setColor(0xFFFFD214); c.drawPath(p, paint);
            p.reset(); p.moveTo(12.83f*s,-609.21f*s);p.cubicTo(18.92f*s,-609.21f*s,23.86f*s,-604.27f*s,23.86f*s,-598.18f*s);p.cubicTo(23.86f*s,-588.04f*s,32.1f*s,-579.8f*s,42.24f*s,-579.8f*s);p.cubicTo(52.38f*s,-579.8f*s,60.63f*s,-588.05f*s,60.63f*s,-598.18f*s);p.cubicTo(60.63f*s,-598.28f*s,60.65f*s,-598.38f*s,60.66f*s,-598.48f*s);p.cubicTo(60.65f*s,-598.58f*s,60.63f*s,-598.67f*s,60.63f*s,-598.77f*s);p.cubicTo(60.63f*s,-598.77f*s,60.63f*s,-619.1f*s,60.63f*s,-619.1f*s);p.cubicTo(51.07f*s,-623.53f*s,44.39f*s,-632.8f*s,44.39f*s,-638.93f*s);p.cubicTo(44.39f*s,-647.22f*s,56.6f*s,-653.94f*s,71.65f*s,-653.94f*s);p.cubicTo(86.71f*s,-653.94f*s,98.92f*s,-647.22f*s,98.92f*s,-638.93f*s);p.cubicTo(98.92f*s,-632.8f*s,92.24f*s,-623.53f*s,82.68f*s,-619.1f*s);p.cubicTo(82.68f*s,-619.1f*s,82.68f*s,-598.77f*s,82.68f*s,-598.77f*s);p.cubicTo(82.68f*s,-598.67f*s,82.66f*s,-598.58f*s,82.65f*s,-598.48f*s);p.cubicTo(82.66f*s,-598.38f*s,82.68f*s,-598.28f*s,82.68f*s,-598.18f*s);p.cubicTo(82.68f*s,-588.05f*s,90.93f*s,-579.8f*s,101.07f*s,-579.8f*s);p.cubicTo(111.21f*s,-579.8f*s,119.45f*s,-588.05f*s,119.45f*s,-598.18f*s);p.cubicTo(119.45f*s,-604.27f*s,124.39f*s,-609.21f*s,130.48f*s,-609.21f*s);p.cubicTo(136.57f*s,-609.21f*s,141.51f*s,-604.27f*s,141.51f*s,-598.18f*s);p.cubicTo(141.51f*s,-575.88f*s,123.36f*s,-557.74f*s,101.07f*s,-557.74f*s);p.cubicTo(89.48f*s,-557.74f*s,79.04f*s,-562.67f*s,71.65f*s,-570.51f*s);p.cubicTo(64.27f*s,-562.67f*s,53.83f*s,-557.74f*s,42.24f*s,-557.74f*s);p.cubicTo(19.95f*s,-557.74f*s,1.8f*s,-575.88f*s,1.8f*s,-598.18f*s);p.cubicTo(1.8f*s,-604.27f*s,6.74f*s,-609.21f*s,12.83f*s,-609.21f*s);p.close();
            paint.setColor(0xFF6C6C6C); c.drawPath(p, paint);
            paint.setColor(0xFF1A1A1E);
            float pr = wideEyes ? 62f * s : 44f * s;
            c.drawCircle((-36.8f + eyeDx) * s, (-687.42f + eyeDy) * s, pr, paint);
            c.drawCircle((180.11f + eyeDx) * s, (-687.42f + eyeDy) * s, pr, paint);
        }
    }
}
