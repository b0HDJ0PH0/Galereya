package ru.hen.tai.screens;

import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.media.ExifInterface;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import ru.hen.tai.ui.*;

public class ExifEditorScreen {
    public static void show(final Context ctx, final File file, final String cbzEntry, final String displayName) {
        final Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiKit.boxBg(0xFF1E1E1E, ThemeManager.get().stroke, 1, UiKit.dp(ctx, 10)));
        int p = UiKit.dp(ctx, 14);
        box.setPadding(p, p, p, p);

        TextView title = UiKit.titleText(ctx, "EXIF и метаданные");
        title.setPadding(0, 0, 0, UiKit.dp(ctx, 4));
        box.addView(title);

        TextView sub = UiKit.captionText(ctx, displayName != null ? displayName : (file != null ? file.getName() : ""));
        sub.setPadding(0, 0, 0, UiKit.dp(ctx, 8));
        box.addView(sub);

        final boolean canWriteFile = (file != null && cbzEntry == null && file.exists() && file.canWrite()
                && (file.getName().toLowerCase().endsWith(".jpg") || file.getName().toLowerCase().endsWith(".jpeg") || file.getName().toLowerCase().endsWith(".webp")));

        final SharedPreferences sp = ctx.getSharedPreferences("ExifNotesPrefs", Context.MODE_PRIVATE);
        final String noteKey = (file != null ? file.getName() : "") + (cbzEntry != null ? ("::" + cbzEntry) : "");

        String initDesc = sp.getString(noteKey + "_desc", "");
        String initArtist = sp.getString(noteKey + "_artist", "");
        String initComment = sp.getString(noteKey + "_comment", "");

        StringBuilder infoSb = new StringBuilder();
        if (file != null && file.exists()) {
            long kb = Math.max(1L, file.length() / 1024L);
            String dt = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(new Date(file.lastModified()));
            infoSb.append("• Размер файла: ").append(kb >= 1024 ? String.format(Locale.US, "%.2f МБ", kb / 1024f) : (kb + " КБ")).append("\n");
            infoSb.append("• Изменён: ").append(dt).append("\n");
            if (cbzEntry == null) {
                BitmapFactory.Options bo = new BitmapFactory.Options();
                bo.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(file.getAbsolutePath(), bo);
                if (bo.outWidth > 0) infoSb.append("• Разрешение: ").append(bo.outWidth).append(" × ").append(bo.outHeight).append(" px\n");
                try {
                    ExifInterface ex = new ExifInterface(file.getAbsolutePath());
                    String[][] tags = {
                        {ExifInterface.TAG_MAKE, "Производитель"},
                        {ExifInterface.TAG_MODEL, "Камера"},
                        {ExifInterface.TAG_DATETIME, "Дата съёмки"},
                        {ExifInterface.TAG_EXPOSURE_TIME, "Выдержка"},
                        {ExifInterface.TAG_F_NUMBER, "Диафрагма"},
                        {ExifInterface.TAG_ISO_SPEED_RATINGS, "ISO"},
                        {ExifInterface.TAG_FOCAL_LENGTH, "Фокусное"},
                        {ExifInterface.TAG_SOFTWARE, "Программа"},
                        {ExifInterface.TAG_ORIENTATION, "Ориентация"}
                    };
                    for (String[] t : tags) {
                        String val = ex.getAttribute(t[0]);
                        if (val != null && !val.trim().isEmpty() && !"0".equals(val.trim())) {
                            infoSb.append("• ").append(t[1]).append(": ").append(val.trim()).append("\n");
                        }
                    }
                    String d = ex.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION);
                    if (initDesc.isEmpty() && d != null && !d.trim().isEmpty() && !d.contains("??")) initDesc = d.trim();
                    String a = ex.getAttribute(ExifInterface.TAG_ARTIST);
                    if (initArtist.isEmpty() && a != null && !a.trim().isEmpty() && !a.contains("??")) initArtist = a.trim();
                    String c = ex.getAttribute(ExifInterface.TAG_USER_COMMENT);
                    if (initComment.isEmpty() && c != null && !c.trim().isEmpty() && !c.contains("??")) initComment = c.trim();
                } catch (Exception ignored) {}
            } else {
                infoSb.append("• Источник: внутри архива CBZ (").append(cbzEntry).append(")\n");
            }
        }

        ScrollView sv = new ScrollView(ctx);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);

        if (infoSb.length() > 0) {
            LinearLayout card = UiKit.card(ctx);
            TextView tvInfo = UiKit.captionText(ctx, infoSb.toString().trim());
            tvInfo.setTextColor(0xFFCCCCCC);
            card.addView(tvInfo);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
            clp.bottomMargin = UiKit.dp(ctx, 10);
            body.addView(card, clp);
        }

        body.addView(UiKit.captionText(ctx, "Описание (ImageDescription):"));
        final EditText eDesc = UiKit.input(ctx, "Описание изображения...");
        eDesc.setText(initDesc);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
        ilp.topMargin = UiKit.dp(ctx, 3); ilp.bottomMargin = UiKit.dp(ctx, 8);
        body.addView(eDesc, ilp);

        body.addView(UiKit.captionText(ctx, "Автор / Художник (Artist):"));
        final EditText eArtist = UiKit.input(ctx, "Имя автора...");
        eArtist.setText(initArtist);
        body.addView(eArtist, ilp);

        body.addView(UiKit.captionText(ctx, "Комментарий / Заметка (UserComment):"));
        final EditText eComment = UiKit.input(ctx, "Заметка или теги...");
        eComment.setText(initComment);
        body.addView(eComment, ilp);

        if (!canWriteFile) {
            TextView warn = UiKit.captionText(ctx, "Примечание: для AVIF/PNG/CBZ метаданные сохраняются в локальную базу приложения.");
            warn.setTextColor(0xFFFFB74D);
            body.addView(warn);
        }

        sv.addView(body);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(-1, -2);
        svLp.bottomMargin = UiKit.dp(ctx, 10);
        box.addView(sv, svLp);

        LinearLayout btns = new LinearLayout(ctx);
        TextView bCancel = UiKit.button(ctx, "Отмена", 2);
        bCancel.setOnClickListener(v -> dlg.dismiss());
        TextView bSave = UiKit.button(ctx, "Сохранить", 0);
        bSave.setOnClickListener(v -> {
            String d = eDesc.getText().toString().trim();
            String a = eArtist.getText().toString().trim();
            String cm = eComment.getText().toString().trim();
            sp.edit().putString(noteKey + "_desc", d).putString(noteKey + "_artist", a).putString(noteKey + "_comment", cm).commit();
            boolean isAscii = (d + a + cm).matches("\\A\\p{ASCII}*\\z");
            if (canWriteFile && isAscii) {
                try {
                    ExifInterface ex = new ExifInterface(file.getAbsolutePath());
                    ex.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, d);
                    ex.setAttribute(ExifInterface.TAG_ARTIST, a);
                    ex.setAttribute(ExifInterface.TAG_USER_COMMENT, cm);
                    ex.saveAttributes();
                    UiKit.toast(ctx, "EXIF сохранён в файл");
                } catch (Exception e) {
                    UiKit.toast(ctx, "Метаданные сохранены");
                }
            } else {
                if (canWriteFile) {
                    try {
                        ExifInterface ex = new ExifInterface(file.getAbsolutePath());
                        String od = ex.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION);
                        String oa = ex.getAttribute(ExifInterface.TAG_ARTIST);
                        String oc = ex.getAttribute(ExifInterface.TAG_USER_COMMENT);
                        if ((od != null && od.contains("??")) || (oa != null && oa.contains("??")) || (oc != null && oc.contains("??"))) {
                            if (od != null && od.contains("??")) ex.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, "");
                            if (oa != null && oa.contains("??")) ex.setAttribute(ExifInterface.TAG_ARTIST, "");
                            if (oc != null && oc.contains("??")) ex.setAttribute(ExifInterface.TAG_USER_COMMENT, "");
                            ex.saveAttributes();
                        }
                    } catch (Exception ignored) {}
                }
                UiKit.toast(ctx, "Метаданные сохранены (UTF-8)");
            }
            dlg.dismiss();
        });
        btns.addView(bCancel, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, -2, 1f);
        slp.leftMargin = UiKit.dp(ctx, 8);
        btns.addView(bSave, slp);
        box.addView(btns);

        UiKit.applyGlobalPressAnim(box);
        dlg.setContentView(box);
        if (dlg.getWindow() != null) dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.90f), -2);
        dlg.show();
    }
}
