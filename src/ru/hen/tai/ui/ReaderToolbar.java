package ru.hen.tai.ui;

import android.app.Activity;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

public class ReaderToolbar {
    public interface Callbacks {
        void onBack();
        void onToggleBright(boolean nextBright, boolean sticky);
        void onToggleCrop(boolean nextCrop);
        void onToggleReadMode(); // null если режим один (как в ExternalViewer)
        void onRotate90();
        void onDelete();
        void onToggleFav(); // null если избранное альбома не применимо
        void onExif();
    }

    public final LinearLayout root;
    public final TextView titleTv, counterTv;
    public final UiKit.TablerIconView backIc, sunIc, cropIc, modeIc, rotIc, trashIc, infoIc, heartIc;

    public ReaderToolbar(final Activity act, String title, boolean showModeBtn, boolean showFavBtn, final Callbacks cb) {
        int topIn = UiKit.getTopInset(act), hh = UiKit.dp(act, 46) + topIn;
        root = new LinearLayout(act);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setBackgroundColor(ThemeManager.get().panelBg);
        root.setPadding(UiKit.dp(act, 8), topIn, UiKit.dp(act, 8), 0);
        root.setLayoutParams(new FrameLayout.LayoutParams(-1, hh));

        int bsz = UiKit.dp(act, 36), padIc = UiKit.dp(act, 7);

        backIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.BACK);
        backIc.setState(Color.WHITE, false, false);
        backIc.setOnClickListener(v -> cb.onBack());
        backIc.setOnLongClickListener(v -> { UiKit.softVibrate(act); UiKit.toast(act, "Назад"); return true; });
        root.addView(backIc, new LinearLayout.LayoutParams(bsz, bsz));

        titleTv = new TextView(act);
        titleTv.setText(title != null ? title : "");
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(14f);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(titleTv, new LinearLayout.LayoutParams(0, -2, 1f));

        sunIc = makeBtn(act, UiKit.TablerIconView.SUN, padIc, "Яркость 100% (долго — закрепить)");
        root.addView(sunIc, new LinearLayout.LayoutParams(bsz, bsz));

        cropIc = makeBtn(act, UiKit.TablerIconView.CROP, padIc, "Автообрезка пустых полей");
        root.addView(cropIc, new LinearLayout.LayoutParams(bsz, bsz));

        if (showModeBtn) {
            modeIc = makeBtn(act, UiKit.TablerIconView.READ_MODE, padIc, "Режим: Вебтун / Постранично");
            root.addView(modeIc, new LinearLayout.LayoutParams(bsz, bsz));
        } else {
            modeIc = null;
        }

        rotIc = makeBtn(act, UiKit.TablerIconView.ROTATE, padIc, "Повернуть на 90°");
        rotIc.setOnClickListener(v -> { rotIc.playAnim(); cb.onRotate90(); });
        root.addView(rotIc, new LinearLayout.LayoutParams(bsz, bsz));

        trashIc = makeBtn(act, UiKit.TablerIconView.TRASH, padIc, "Удалить изображение");
        trashIc.setState(0xFFFF6B6B, false, false);
        trashIc.setOnClickListener(v -> { trashIc.playAnim(); cb.onDelete(); });
        root.addView(trashIc, new LinearLayout.LayoutParams(bsz, bsz));

        infoIc = makeBtn(act, UiKit.TablerIconView.INFO, padIc, "EXIF и метаданные");
        infoIc.setOnClickListener(v -> { infoIc.playAnim(); cb.onExif(); });
        root.addView(infoIc, new LinearLayout.LayoutParams(bsz, bsz));

        if (showFavBtn) {
            heartIc = makeBtn(act, UiKit.TablerIconView.HEART, padIc, "Альбом в избранное");
            heartIc.setOnClickListener(v -> cb.onToggleFav());
            root.addView(heartIc, new LinearLayout.LayoutParams(bsz, bsz));
        } else {
            heartIc = null;
        }

        counterTv = new TextView(act);
        counterTv.setTextColor(0xFFBBBBBB);
        counterTv.setTextSize(12f);
        counterTv.setPadding(UiKit.dp(act, 6), 0, UiKit.dp(act, 4), 0);
        root.addView(counterTv);
    }

    private static UiKit.TablerIconView makeBtn(final Activity act, int type, int pad, final String hint) {
        UiKit.TablerIconView ic = new UiKit.TablerIconView(act, type);
        ic.setPadding(pad, pad, pad, pad);
        ic.setState(0xFFDDDDDD, false, false);
        ic.setOnLongClickListener(v -> { UiKit.softVibrate(act); UiKit.toast(act, hint); return true; });
        return ic;
    }

    public void setPageActionsVisible(boolean vis) {
        int v = vis ? View.VISIBLE : View.GONE;
        rotIc.setVisibility(v);
        trashIc.setVisibility(v);
        infoIc.setVisibility(v);
    }
}
