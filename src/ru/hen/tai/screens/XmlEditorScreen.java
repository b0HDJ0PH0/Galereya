package ru.hen.tai.screens;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;

public class XmlEditorScreen {
    public static void openForItem(final Context ctx, final ComicRepo repo, final ComicItem item,
                                   final List<TagItem> allTags, final Set<String> selectedTags,
                                   final CatalogModals.Callbacks cb) {
        openInternal(ctx, repo, item, null, allTags, selectedTags, cb);
    }

    public static void openMassForDir(final Context ctx, final ViewGroup hostOverlay, final ComicRepo repo, final String dirPath,
                                      final List<TagItem> allTags, final CatalogModals.Callbacks cb) {
        final int[][] statsHolder = new int[1][3];
        UiKit.runWithSpinnerOn(ctx, hostOverlay, "xml_stats_" + dirPath, () -> {
            statsHolder[0] = repo.inspectXmlStats(dirPath);
        }, () -> openInternal(ctx, repo, null, new Object[]{dirPath, statsHolder[0]}, allTags, Collections.emptySet(), cb));
    }

    private static void openInternal(final Context ctx, final ComicRepo repo, final ComicItem item,
                                     final Object[] massData, final List<TagItem> allTags,
                                     final Set<String> selectedTags, final CatalogModals.Callbacks cb) {
        final boolean isMass = (item == null && massData != null);
        final String dirPath = isMass ? (String) massData[0] : null;
        final int[] st = isMass ? (int[]) massData[1] : null;

        final Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiKit.boxBg(0xFF1E1E1E, ThemeManager.get().stroke, 1, UiKit.dp(ctx, 10)));
        int p = UiKit.dp(ctx, 14);
        box.setPadding(p, p, p, p);

        TextView title = UiKit.titleText(ctx, isMass ? "Редактор XML (массовый)" : ("Теги: " + item.folder));
        title.setPadding(0, 0, 0, UiKit.dp(ctx, 8));
        box.addView(title);

        final EditText xmlNameInp = UiKit.input(ctx, "Имя файла XML...");
        if (isMass) {
            TextView sub = UiKit.captionText(ctx, dirPath + "\nОригинальных XML (защищены): " + st[0] + " | custom.xml: " + st[1] + " | пустых: " + st[2]);
            sub.setPadding(0, 0, 0, UiKit.dp(ctx, 8));
            box.addView(sub);

            TextView lblXml = UiKit.captionText(ctx, "Название XML-файла для записи:");
            lblXml.setPadding(0, 0, 0, UiKit.dp(ctx, 3));
            box.addView(lblXml);
            xmlNameInp.setText("comickinfo_custom.xml");
            LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(-1, -2);
            xlp.bottomMargin = UiKit.dp(ctx, 8);
            box.addView(xmlNameInp, xlp);
        }

        final List<String> workingTags = isMass ? new ArrayList<>() : item.tags;
        final LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        final ScrollView sv = new ScrollView(ctx);
        sv.addView(body);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(-1, -2);
        svLp.bottomMargin = UiKit.dp(ctx, 8);
        box.addView(sv, svLp);

        final String[] addType = {null};
        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            body.removeAllViews();
            String[][] secs = {{"g", "Жанр"}, {"w", "Автор"}, {"p", "Художник"}};
            for (final String[] sec : secs) {
                LinearLayout hdr = new LinearLayout(ctx);
                hdr.setGravity(Gravity.CENTER_VERTICAL);
                hdr.setPadding(0, UiKit.dp(ctx, 5), 0, UiKit.dp(ctx, 3));
                TextView stv = new TextView(ctx);
                stv.setText(sec[1]); stv.setTextColor(0xFF999999); stv.setTextSize(12f); stv.setTypeface(null, Typeface.BOLD);
                hdr.addView(stv, new LinearLayout.LayoutParams(0, -2, 1f));

                TextView addB = new TextView(ctx);
                addB.setText("+"); addB.setTextColor(ThemeManager.get().accent); addB.setTextSize(15f); addB.setTypeface(null, Typeface.BOLD);
                addB.setBackground(UiKit.boxBg(0xFF252525, ThemeManager.get().accent, 1, UiKit.dp(ctx, 5)));
                addB.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 3), UiKit.dp(ctx, 8), UiKit.dp(ctx, 3));
                addB.setOnClickListener(v -> {
                    if (sv.getHeight() > 0) sv.setMinimumHeight(sv.getHeight());
                    addType[0] = sec[0].equals(addType[0]) ? null : sec[0];
                    render[0].run();
                });
                hdr.addView(addB);
                body.addView(hdr);
                if (sec[0].equals(addType[0])) {
                    LinearLayout row = new LinearLayout(ctx);
                    final EditText inp = UiKit.input(ctx, "Введите или выберите " + sec[1].toLowerCase() + "...");
                    row.addView(inp, new LinearLayout.LayoutParams(0, -2, 1f));
                    TextView okB = UiKit.button(ctx, "OK", 0);
                    okB.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 8), UiKit.dp(ctx, 12), UiKit.dp(ctx, 8));
                    LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
                    olp.leftMargin = UiKit.dp(ctx, 6);
                    okB.setOnClickListener(v -> {
                        String val = inp.getText().toString().trim();
                        if (!val.isEmpty()) {
                            String raw = sec[0] + ":" + val;
                            if (!workingTags.contains(raw)) {
                                workingTags.add(raw);
                                if (!isMass) { repo.updateItemTags(item, workingTags); cb.onDataChanged(); }
                            }
                        }
                        addType[0] = null;
                        render[0].run();
                    });
                    row.addView(okB, olp);
                    body.addView(row);

                    ScrollView acScroll = new ScrollView(ctx);
                    acScroll.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
                    final CatalogModals.FlowLayout acBox = new CatalogModals.FlowLayout(ctx);
                    acBox.setPadding(UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6));
                    acScroll.addView(acBox);
                    LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(-1, UiKit.dp(ctx, 88));
                    aclp.topMargin = UiKit.dp(ctx, 5);
                    body.addView(acScroll, aclp);

                    Runnable fillAc = () -> {
                        acBox.removeAllViews();
                        String q = inp.getText().toString().trim().toLowerCase();
                        int shown = 0;
                        for (TagItem t : allTags) {
                            if (t.type.equals(sec[0]) && !workingTags.contains(t.raw) && (q.isEmpty() || t.name.toLowerCase().contains(q))) {
                                TextView chip = CatalogModals.tagChip(ctx, t.name, sec[0], false, false);
                                chip.setOnClickListener(v -> {
                                    workingTags.add(t.raw);
                                    if (!isMass) { repo.updateItemTags(item, workingTags); cb.onDataChanged(); }
                                    addType[0] = null;
                                    render[0].run();
                                });
                                acBox.addView(chip);
                                if (++shown >= 25) break;
                            }
                        }
                    };
                    fillAc.run();
                    inp.addTextChangedListener(new TextWatcher() {
                        public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                        public void onTextChanged(CharSequence s, int a, int b, int c) { fillAc.run(); }
                        public void afterTextChanged(Editable s) {}
                    });
                    inp.requestFocus();
                }

                CatalogModals.FlowLayout flow = new CatalogModals.FlowLayout(ctx);
                for (final String raw : new ArrayList<>(workingTags)) {
                    TagItem pt = TagItem.parse(raw);
                    if (!pt.type.equals(sec[0])) continue;
                    LinearLayout pill = new LinearLayout(ctx);
                    pill.setGravity(Gravity.CENTER_VERTICAL);
                    int stroke = "w".equals(pt.type) ? 0xFF7986CB : ("p".equals(pt.type) ? 0xFF81C784 : 0xFF555555);
                    boolean act = !isMass && selectedTags.contains(raw);
                    pill.setBackground(UiKit.boxBg(act ? ThemeManager.get().accent : 0xFF2C2C2C, act ? ThemeManager.get().accent : stroke, 1, UiKit.dp(ctx, 14)));
                    pill.setPadding(UiKit.dp(ctx, 9), UiKit.dp(ctx, 4), UiKit.dp(ctx, 7), UiKit.dp(ctx, 4));
                    TextView tv = new TextView(ctx);
                    tv.setText(pt.name); tv.setTextSize(12f); tv.setTextColor(act ? Color.BLACK : Color.WHITE);
                    if (!isMass) tv.setOnClickListener(v -> { dlg.dismiss(); cb.onSelectSingleTag(raw); });
                    pill.addView(tv);
                    TextView delX = new TextView(ctx);
                    delX.setText("✕"); delX.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 2), UiKit.dp(ctx, 4), UiKit.dp(ctx, 2));
                    delX.setTextColor(0xFFFF6B6B); delX.setTextSize(12f); delX.setTypeface(null, Typeface.BOLD);
                    delX.setOnClickListener(v -> {
                        workingTags.remove(raw);
                        if (!isMass) { repo.updateItemTags(item, workingTags); cb.onDataChanged(); }
                        render[0].run();
                    });
                    pill.addView(delX);
                    flow.addView(pill);
                }
                body.addView(flow);
            }
            UiKit.applyGlobalPressAnim(box);
        };
        render[0].run();
        LinearLayout futureRow = new LinearLayout(ctx);
        LinearLayout.LayoutParams frLp = new LinearLayout.LayoutParams(-1, -2);
        frLp.bottomMargin = UiKit.dp(ctx, 10);
        TextView bAddRow = UiKit.button(ctx, "+ Добавить строку", 1);
        bAddRow.setTextColor(0xFF666666);
        bAddRow.setOnClickListener(v -> UiKit.toast(ctx, "Добавление кастомных полей XML — в планах"));
        TextView bCustomTpl = UiKit.button(ctx, "Свой шаблон XML", 1);
        bCustomTpl.setTextColor(0xFF666666);
        bCustomTpl.setOnClickListener(v -> UiKit.toast(ctx, "Создание собственных шаблонов XML — в планах"));
        futureRow.addView(bAddRow, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams ctlp = new LinearLayout.LayoutParams(0, -2, 1f);
        ctlp.leftMargin = UiKit.dp(ctx, 8);
        futureRow.addView(bCustomTpl, ctlp);
        box.addView(futureRow, frLp);

        if (isMass) {
            LinearLayout btns = new LinearLayout(ctx);
            TextView bc = UiKit.button(ctx, "Отмена", 2);
            bc.setOnClickListener(v -> dlg.dismiss());
            TextView bWrite = UiKit.button(ctx, "Записать", 0);
            bWrite.setOnClickListener(v -> {
                final String customFileName = xmlNameInp.getText().toString().trim();
                Runnable doWriteEmpty = () -> {
                    dlg.dismiss();
                    final int[] resCnt = {0};
                    UiKit.runWithSpinner(ctx, "xml_write_" + dirPath, () -> {
                        resCnt[0] = repo.overwriteCustomXmlTags(dirPath, workingTags, false, customFileName);
                    }, () -> UiKit.toast(ctx, "Записано XML: " + resCnt[0]));
                };
                if (st[1] > 0) {
                    UiKit.showConfirmDialog(ctx, "Найдены custom.xml (" + st[1] + " шт.)",
                        "Записать только в пустые папки (" + st[2] + ") или перезаписать существующие custom.xml (" + (st[1] + st[2]) + ")?\nОригинальные ComicInfo.xml (" + st[0] + ") защищены.",
                        "Перезаписать все", true, () -> {
                            dlg.dismiss();
                            final int[] resCnt = {0};
                            UiKit.runWithSpinner(ctx, "xml_write_all_" + dirPath, () -> {
                                resCnt[0] = repo.overwriteCustomXmlTags(dirPath, workingTags, true, customFileName);
                            }, () -> UiKit.toast(ctx, "Перезаписано XML: " + resCnt[0]));
                        });
                } else {
                    doWriteEmpty.run();
                }
            });
            btns.addView(bc, new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0, -2, 1f);
            wlp.leftMargin = UiKit.dp(ctx, 8);
            btns.addView(bWrite, wlp);
            box.addView(btns);
        }

        UiKit.applyGlobalPressAnim(box);
        dlg.setContentView(box);
        if (dlg.getWindow() != null) dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.92f), -2);
        dlg.show();
    }
}
