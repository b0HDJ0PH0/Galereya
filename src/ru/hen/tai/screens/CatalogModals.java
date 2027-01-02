package ru.hen.tai.screens;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;


import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class CatalogModals {
    public interface Callbacks {
        void onDataChanged();
        void onBadgesChanged();
        void onSelectSingleTag(String rawTag);
        void onOpenItem(ComicItem item);
        void onThemeChanged();
    }

    public static void showSettings(final Context ctx, final ComicRepo repo, final List<TagItem> allTags, final Callbacks cb) {
        final Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        final FrameLayout dlgRoot = new FrameLayout(ctx);
        LinearLayout box = makeBox(ctx);
        dlgRoot.addView(box, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout titleRow = new LinearLayout(ctx);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleTv = makeTitle(ctx, "Настройки", Color.WHITE);
        titleTv.setPadding(0, 0, 0, 0);
        titleRow.addView(titleTv, new LinearLayout.LayoutParams(0, -2, 1f));
        final android.content.SharedPreferences spTop = ctx.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        boolean showPaw = CatFacts.getTapCount(ctx) > 0 || spTop.getBoolean("debug_force_paw", false);
        if (showPaw) {
            final UiKit.PawPrintView pawIv = new UiKit.PawPrintView(ctx);
            pawIv.setColor(ThemeManager.get().accent);
            final Runnable openCatpedia = () -> {
                UiKit.softVibrate(ctx);
                pawIv.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                CatFacts.showFactsDialog(ctx);
            };
            pawIv.setOnTouchListener((pv, ev) -> {
                int ac = ev.getActionMasked();
                if (ac == MotionEvent.ACTION_DOWN) {
                    pv.animate().scaleX(1.25f).scaleY(1.25f).setDuration(5000L).start();
                    pv.postDelayed(openCatpedia, 5000L);
                    return true;
                } else if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) {
                    pv.removeCallbacks(openCatpedia);
                    pv.animate().cancel();
                    pv.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
                    return true;
                }
                return false;
            });
            titleRow.addView(pawIv, new LinearLayout.LayoutParams(UiKit.dp(ctx, 28), UiKit.dp(ctx, 28)));
        }
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(-1, -2);
        trLp.bottomMargin = UiKit.dp(ctx, 10);
        box.addView(titleRow, trLp);

        final LinearLayout listBox = new LinearLayout(ctx);
        listBox.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(ctx);
        sv.addView(listBox);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(-1, UiKit.dp(ctx, 210));
        svLp.bottomMargin = UiKit.dp(ctx, 10);
        box.addView(sv, svLp);

        final List<JSONObject> items = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(repo.getPathsJson());
            for (int i = 0; i < a.length(); i++) items.add(a.getJSONObject(i));
        } catch (Exception ignored) {}

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            listBox.removeAllViews();
            for (int i = 0; i < items.size(); i++) {
                final int idx = i;
                final JSONObject it = items.get(i);
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
                row.setPadding(UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
                rlp.bottomMargin = UiKit.dp(ctx, 6);
            UiKit.SquareCheckView check = new UiKit.SquareCheckView(ctx); check.setChecked(it.optBoolean("enabled", true));
            check.setOnCheckChange(v -> { try { it.put("enabled", v); } catch (Exception ignored) {} rebuild[0].run(); });
            LinearLayout.LayoutParams cklp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 24), UiKit.dp(ctx, 24));
            cklp.rightMargin = UiKit.dp(ctx, 8);
            row.addView(check, cklp);

                TextView tv = new TextView(ctx);
                tv.setText(it.optString("path", ""));
                tv.setTextSize(12f);
                tv.setTextColor(check.isChecked() ? 0xFFDDDDDD : 0xFF666666);
                if (!check.isChecked()) tv.setPaintFlags(tv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));

                TextView bXml = miniBtn(ctx, "+XML", ThemeManager.get().secondary, ThemeManager.get().secondary);
                bXml.setOnClickListener(v -> XmlEditorScreen.openMassForDir(ctx, dlgRoot, repo, it.optString("path", ""), allTags, cb));
                row.addView(bXml);

                TextView bDelXml = miniBtn(ctx, "-XML", 0xFFFFB74D, 0xFFFFB74D);
                bDelXml.setOnClickListener(v -> showXmlDel(ctx, dlgRoot, repo, it.optString("path", ""), cb));
                row.addView(bDelXml);

                TextView bRm = miniBtn(ctx, "✕", 0xFFFF6B6B, 0xFF552222);
                bRm.setOnClickListener(v -> { items.remove(idx); rebuild[0].run(); });
                row.addView(bRm);

                listBox.addView(row, rlp);
            }
        };
        rebuild[0].run();

        LinearLayout addRow = new LinearLayout(ctx);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText inp = makeInput(ctx, "/storage/emulated/0/...");
        addRow.addView(inp, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView btnAdd = new TextView(ctx);
        btnAdd.setText("+"); btnAdd.setTextColor(Color.WHITE); btnAdd.setTextSize(18f); btnAdd.setTypeface(null, Typeface.BOLD);
        btnAdd.setGravity(Gravity.CENTER);
        btnAdd.setBackground(UiKit.boxBg(0xFF333333, 0xFF555555, 1, UiKit.dp(ctx, 6)));
        btnAdd.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 6), UiKit.dp(ctx, 14), UiKit.dp(ctx, 6));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -1);
        alp.leftMargin = UiKit.dp(ctx, 6);
        btnAdd.setOnClickListener(v -> {
            String p = inp.getText().toString().trim();
            if (!p.isEmpty()) {
                try { JSONObject o = new JSONObject(); o.put("path", p); o.put("enabled", true); items.add(o); inp.setText(""); rebuild[0].run(); } catch (Exception ignored) {}
            }
        });
        addRow.addView(btnAdd, alp);
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(-1, -2);
        arLp.bottomMargin = UiKit.dp(ctx, 10);
        box.addView(addRow, arLp);

        LinearLayout cacheRow = new LinearLayout(ctx);
        cacheRow.setOrientation(LinearLayout.HORIZONTAL);
        cacheRow.setGravity(Gravity.CENTER_VERTICAL);
        cacheRow.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
        cacheRow.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8));
        final TextView cTv = new TextView(ctx);
        cTv.setText("Кэш превью: " + repo.getCacheStats());
        cTv.setTextColor(0xFFBBBBBB); cTv.setTextSize(12f);
        cacheRow.addView(cTv, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView cBtn = miniBtn(ctx, "Очистить кэш", 0xFFFFB74D, 0xFFFFB74D);
        cBtn.setOnClickListener(v -> { repo.clearAppCache(); cTv.setText("Кэш превью: " + repo.getCacheStats()); Toast.makeText(ctx, "Кэш очищен", Toast.LENGTH_SHORT).show(); });
        cacheRow.addView(cBtn);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(-1, -2);
        crLp.bottomMargin = UiKit.dp(ctx, 12);
        box.addView(cacheRow, crLp);

        final android.content.SharedPreferences prefs = ctx.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        final boolean orig32 = prefs.getBoolean("nj_32bit", true);
        final boolean origWide = prefs.getBoolean("nj_wide_color", true);
        final boolean origBdg = prefs.getBoolean("show_fmt_badges", true);
        final boolean[] draft = {orig32, origWide, origBdg};
        final boolean[] saved = {false};

        LinearLayout swBox = new LinearLayout(ctx); swBox.setOrientation(LinearLayout.VERTICAL);
        swBox.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
        swBox.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8));

        LinearLayout r32 = new LinearLayout(ctx); r32.setGravity(Gravity.CENTER_VERTICAL);
        TextView t32 = new TextView(ctx); t32.setText("32-битный цвет (ARGB_8888)"); t32.setTextColor(0xFFDDDDDD); t32.setTextSize(12f);
        r32.addView(t32, new LinearLayout.LayoutParams(0, -2, 1f));
        MorphIconSwitch sw32 = new MorphIconSwitch(ctx);
        sw32.setChecked(orig32);
        sw32.setOnCheckedChangeListener((v, ch) -> {
            draft[0] = ch;
            CoverLoader.use32Bit = ch;
            CoverLoader.clearMem();
            cb.onDataChanged();
        });
        r32.addView(sw32, new LinearLayout.LayoutParams(UiKit.dp(ctx, 54), UiKit.dp(ctx, 28)));
        swBox.addView(r32);

        LinearLayout rWide = new LinearLayout(ctx); rWide.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rwLp = new LinearLayout.LayoutParams(-1, -2); rwLp.topMargin = UiKit.dp(ctx, 8);
        TextView tWide = new TextView(ctx); tWide.setText("Wide Color Gamut (широкий охват)"); tWide.setTextColor(0xFFDDDDDD); tWide.setTextSize(12f);
        rWide.addView(tWide, new LinearLayout.LayoutParams(0, -2, 1f));
        MorphIconSwitch swWide = new MorphIconSwitch(ctx);
        swWide.setChecked(origWide);
        swWide.setOnCheckedChangeListener((v, ch) -> {
            draft[1] = ch;
            if (ctx instanceof android.app.Activity) UiKit.applyColorMode((android.app.Activity) ctx, ch);
        });
        rWide.addView(swWide, new LinearLayout.LayoutParams(UiKit.dp(ctx, 54), UiKit.dp(ctx, 28)));
        swBox.addView(rWide, rwLp);

        View divSw = new View(ctx); divSw.setBackgroundColor(0xFF2B2B2B);
        LinearLayout.LayoutParams dSwLp = new LinearLayout.LayoutParams(-1, UiKit.dp(ctx, 1));
        dSwLp.topMargin = UiKit.dp(ctx, 8); dSwLp.bottomMargin = UiKit.dp(ctx, 8);
        swBox.addView(divSw, dSwLp);

        LinearLayout rBdg = new LinearLayout(ctx); rBdg.setGravity(Gravity.CENTER_VERTICAL);
        TextView tBdg = new TextView(ctx); tBdg.setText("Плашки форматов (CBZ, AVIF...)"); tBdg.setTextColor(0xFFDDDDDD); tBdg.setTextSize(12f);
        rBdg.addView(tBdg, new LinearLayout.LayoutParams(0, -2, 1f));
        MorphIconSwitch swBdg = new MorphIconSwitch(ctx);
        swBdg.setChecked(origBdg);
        swBdg.setOnCheckedChangeListener((v, ch) -> {
            draft[2] = ch;
            TileView.showBadges = ch;
            cb.onDataChanged();
        });
        rBdg.addView(swBdg, new LinearLayout.LayoutParams(UiKit.dp(ctx, 54), UiKit.dp(ctx, 28)));
        swBox.addView(rBdg);

        LinearLayout.LayoutParams swBoxLp = new LinearLayout.LayoutParams(-1, -2); swBoxLp.bottomMargin = UiKit.dp(ctx, 12);
        box.addView(swBox, swBoxLp);

        dlg.setOnDismissListener(d -> {
            if (!saved[0]) {
                boolean needRefresh = (CoverLoader.use32Bit != orig32) || (TileView.showBadges != origBdg);
                CoverLoader.use32Bit = orig32;
                TileView.showBadges = origBdg;
                if (ctx instanceof android.app.Activity) UiKit.applyColorMode((android.app.Activity) ctx, origWide);
                if (needRefresh) { CoverLoader.clearMem(); cb.onDataChanged(); }
            }
        });

        final boolean initLegacy = prefs.getBoolean("use_legacy_catalog", false);
        final boolean initHighlight = prefs.getBoolean("explorer_highlight_folders", false);
        final boolean[] pendingLegacy = {initLegacy};
        final boolean[] pendingHighlight = {initHighlight};

        LinearLayout rowMode = new LinearLayout(ctx);
        rowMode.setGravity(Gravity.CENTER_VERTICAL);
        rowMode.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
        int pm = UiKit.dp(ctx, 10);
        rowMode.setPadding(pm, pm, pm, pm);
        final TextView tvMode = UiKit.bodyText(ctx, initLegacy ? "Вид: Каталог (Старый)" : "Вид: Проводник (Новый)");
        rowMode.addView(tvMode, new LinearLayout.LayoutParams(0, -2, 1f));
        MorphIconSwitch swMode = new MorphIconSwitch(ctx);
        swMode.setChecked(!initLegacy);
        swMode.setOnCheckedChangeListener((v, ch) -> {
            pendingLegacy[0] = !ch;
            tvMode.setText(ch ? "Вид: Проводник (Новый)" : "Вид: Каталог (Старый)");
        });
        rowMode.addView(swMode, new LinearLayout.LayoutParams(UiKit.dp(ctx, 54), UiKit.dp(ctx, 28)));
        LinearLayout.LayoutParams rmLp = new LinearLayout.LayoutParams(-1, -2); rmLp.bottomMargin = UiKit.dp(ctx, 10);
        box.addView(rowMode, rmLp);

        LinearLayout rowFld = new LinearLayout(ctx);
        rowFld.setGravity(Gravity.CENTER_VERTICAL);
        rowFld.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
        rowFld.setPadding(pm, pm, pm, pm);
        rowFld.addView(UiKit.bodyText(ctx, "Выделять папки (рамка 2:3)"), new LinearLayout.LayoutParams(0, -2, 1f));
        MorphIconSwitch swFld = new MorphIconSwitch(ctx);
        swFld.setChecked(initHighlight);
        swFld.setOnCheckedChangeListener((v, ch) -> { pendingHighlight[0] = ch; });
        rowFld.addView(swFld, new LinearLayout.LayoutParams(UiKit.dp(ctx, 54), UiKit.dp(ctx, 28)));
        box.addView(rowFld, rmLp);

        LinearLayout rowCache = new LinearLayout(ctx);
        rowCache.setGravity(Gravity.CENTER_VERTICAL);
        rowCache.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
        int pc = UiKit.dp(ctx, 10);
        rowCache.setPadding(pc, pc, pc, pc);
        final TextView tvCache = UiKit.bodyText(ctx, prefs.getBoolean("nj_disk_cache", false) ? "Кэш обложек: В телефоне (Диск)" : "Кэш обложек: В памяти (LRU)");
        rowCache.addView(tvCache, new LinearLayout.LayoutParams(0, -2, 1f));
        MorphIconSwitch swCache = new MorphIconSwitch(ctx);
        swCache.setChecked(prefs.getBoolean("nj_disk_cache", false));
        swCache.setOnCheckedChangeListener((v, ch) -> {
            prefs.edit().putBoolean("nj_disk_cache", ch).apply();
            CoverLoader.useDiskCache = ch;
            tvCache.setText(ch ? "Кэш обложек: В телефоне (Диск)" : "Кэш обложек: В памяти (LRU)");
            if (!ch) ComicRepo.cleanDir(new java.io.File(ctx.getCacheDir(), "cov_disk"));
        });
        rowCache.addView(swCache, new LinearLayout.LayoutParams(UiKit.dp(ctx, 54), UiKit.dp(ctx, 28)));
        LinearLayout.LayoutParams rCacheLp = new LinearLayout.LayoutParams(-1, -2);
        rCacheLp.bottomMargin = UiKit.dp(ctx, 10);
        box.addView(rowCache, rCacheLp);

        if (prefs.getBoolean("debug_unlocked", false)) {
            TextView dbgBtn = UiKit.button(ctx, "Дебаг", 2);
            dbgBtn.setTextColor(0xFFFFB74D);
            dbgBtn.setOnClickListener(v -> { dlg.dismiss(); showDebugModal(ctx); });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
            dlp.bottomMargin = UiKit.dp(ctx, 10);
            box.addView(dbgBtn, dlp);
        }
        LinearLayout btns = new LinearLayout(ctx);
        TextView bCancel = actionBtn(ctx, "Отмена", 0xFF333333, 0xFFCCCCCC);
        bCancel.setOnClickListener(v -> dlg.dismiss());
        TextView bSave = actionBtn(ctx, "Сохранить", ThemeManager.get().accent, Color.BLACK);
        bSave.setOnClickListener(v -> {
            boolean needRestart = (pendingLegacy[0] != initLegacy) || (pendingHighlight[0] != initHighlight);
            prefs.edit().putBoolean("use_legacy_catalog", pendingLegacy[0]).putBoolean("explorer_highlight_folders", pendingHighlight[0]).commit();
            saved[0] = true;
            prefs.edit()
                .putBoolean("nj_32bit", draft[0])
                .putBoolean("nj_wide_color", draft[1])
                .putBoolean("show_fmt_badges", draft[2])
                .apply();
            String p = inp.getText().toString().trim();
            if (!p.isEmpty()) { try { JSONObject o = new JSONObject(); o.put("path", p); o.put("enabled", true); items.add(o); } catch (Exception ignored) {} }
            JSONArray out = new JSONArray(); for (JSONObject o : items) out.put(o);
            repo.savePathsJson(out.toString());
            dlg.dismiss(); if (needRestart && cb != null) { cb.onThemeChanged(); return; }
        });
        btns.addView(bCancel, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, -2, 1f);
        slp.leftMargin = UiKit.dp(ctx, 8);
        btns.addView(bSave, slp);
        box.addView(btns);

        UiKit.applyGlobalPressAnim(dlgRoot);
        dlg.setContentView(dlgRoot);
        dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.92f), -2);
        dlg.show();
    }
    private static void showXmlGen(final Context ctx, final ComicRepo repo, final String dirPath, final List<TagItem> allTags, final Callbacks cb) {
        new Thread(() -> {
            final int[] st = repo.inspectXmlStats(dirPath);
            new Handler(Looper.getMainLooper()).post(() -> {
                final Dialog dlg = new Dialog(ctx);
                dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
                dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                LinearLayout box = makeBox(ctx);
                box.addView(makeTitle(ctx, "Массово добавить теги в XML", Color.WHITE));
                TextView sub = UiKit.captionText(ctx, dirPath + "\nОригинальных XML (защищены): " + st[0] + " | custom.xml: " + st[1] + " | пустых: " + st[2]);
                sub.setPadding(0, 0, 0, UiKit.dp(ctx, 8));
                box.addView(sub);
                final List<String> chosenTags = new ArrayList<>();
                final LinearLayout body = new LinearLayout(ctx);
                body.setOrientation(LinearLayout.VERTICAL);
                ScrollView sv = new ScrollView(ctx);
                sv.addView(body);
                LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(-1, -2);
                svLp.bottomMargin = UiKit.dp(ctx, 10);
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
                        TextView stv = new TextView(ctx); stv.setText(sec[1]); stv.setTextColor(0xFF999999); stv.setTextSize(12f); stv.setTypeface(null, Typeface.BOLD);
                        hdr.addView(stv, new LinearLayout.LayoutParams(0, -2, 1f));
                        TextView addB = miniBtn(ctx, "+", ThemeManager.get().accent, ThemeManager.get().accent);
                        addB.setTextSize(15f);
                        addB.setOnClickListener(v -> { addType[0] = sec[0].equals(addType[0]) ? null : sec[0]; render[0].run(); });
                        hdr.addView(addB);
                        body.addView(hdr);
                        if (sec[0].equals(addType[0])) {
                            LinearLayout row = new LinearLayout(ctx);
                            final EditText inp = makeInput(ctx, "Введите или выберите " + sec[1].toLowerCase() + "...");
                            row.addView(inp, new LinearLayout.LayoutParams(0, -2, 1f));
                            TextView okB = actionBtn(ctx, "OK", ThemeManager.get().accent, Color.BLACK);
                            okB.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 8), UiKit.dp(ctx, 12), UiKit.dp(ctx, 8));
                            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2); olp.leftMargin = UiKit.dp(ctx, 6);
                            okB.setOnClickListener(v -> {
                                String val = inp.getText().toString().trim();
                                if (!val.isEmpty()) { String r = sec[0] + ":" + val; if (!chosenTags.contains(r)) chosenTags.add(r); }
                                addType[0] = null; render[0].run();
                            });
                            row.addView(okB, olp);
                            body.addView(row);
                            ScrollView acScroll = new ScrollView(ctx);
                            acScroll.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
                            final FlowLayout acBox = new FlowLayout(ctx);
                            acBox.setPadding(UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6));
                            acScroll.addView(acBox);
                            LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(-1, UiKit.dp(ctx, 88)); aclp.topMargin = UiKit.dp(ctx, 5);
                            body.addView(acScroll, aclp);
                            Runnable fillAc = () -> {
                                acBox.removeAllViews();
                                String q = inp.getText().toString().trim().toLowerCase();
                                int shown = 0;
                                for (TagItem t : allTags) {
                                    if (t.type.equals(sec[0]) && !chosenTags.contains(t.raw) && (q.isEmpty() || t.name.toLowerCase().contains(q))) {
                                        TextView chip = tagChip(ctx, t.name, sec[0], false, false);
                                        chip.setOnClickListener(v -> { chosenTags.add(t.raw); addType[0] = null; render[0].run(); });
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
                        FlowLayout flow = new FlowLayout(ctx);
                        for (final String raw : new ArrayList<>(chosenTags)) {
                            TagItem pt = TagItem.parse(raw);
                            if (!pt.type.equals(sec[0])) continue;
                            LinearLayout pill = new LinearLayout(ctx); pill.setGravity(Gravity.CENTER_VERTICAL);
                            int stroke = "w".equals(pt.type) ? 0xFF7986CB : ("p".equals(pt.type) ? 0xFF81C784 : 0xFF555555);
                            pill.setBackground(UiKit.boxBg(0xFF2C2C2C, stroke, 1, UiKit.dp(ctx, 14)));
                            pill.setPadding(UiKit.dp(ctx, 9), UiKit.dp(ctx, 4), UiKit.dp(ctx, 7), UiKit.dp(ctx, 4));
                            TextView tv = new TextView(ctx); tv.setText(pt.name); tv.setTextSize(12f); tv.setTextColor(Color.WHITE);
                            pill.addView(tv);
                            TextView delX = new TextView(ctx); delX.setText("✕"); delX.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 2), UiKit.dp(ctx, 4), UiKit.dp(ctx, 2));
                            delX.setTextColor(0xFFFF6B6B); delX.setTextSize(12f); delX.setTypeface(null, Typeface.BOLD);
                            delX.setOnClickListener(v -> { chosenTags.remove(raw); render[0].run(); });
                            pill.addView(delX);
                            flow.addView(pill);
                        }
                        body.addView(flow);
                    }
                };
                render[0].run();
                LinearLayout btns = new LinearLayout(ctx);
                TextView bc = actionBtn(ctx, "Отмена", 0xFF333333, 0xFFCCCCCC);
                bc.setOnClickListener(v -> dlg.dismiss());
                TextView bEmpty = actionBtn(ctx, "Пустые (" + st[2] + ")", ThemeManager.get().accent, Color.BLACK);
                bEmpty.setOnClickListener(v -> {
                    dlg.dismiss();
                    new Thread(() -> {
                        int cnt = repo.overwriteCustomXmlTags(dirPath, chosenTags, false);
                        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(ctx, "Создано XML: " + cnt, Toast.LENGTH_SHORT).show());
                    }).start();
                });
                btns.addView(bc, new LinearLayout.LayoutParams(0, -2, 1f));
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, -2, 1.3f); slp.leftMargin = UiKit.dp(ctx, 8);
                btns.addView(bEmpty, slp);
                box.addView(btns);
                if (st[1] > 0) {
                    TextView bAll = actionBtn(ctx, "Перезаписать custom.xml (" + (st[1] + st[2]) + ")", 0xFF4A2020, 0xFFFF8A80);
                    LinearLayout.LayoutParams owLp = new LinearLayout.LayoutParams(-1, -2); owLp.topMargin = UiKit.dp(ctx, 8);
                    bAll.setOnClickListener(v -> UiKit.showConfirmDialog(ctx, "Перезаписать custom.xml?", "Будут перезаписаны " + st[1] + " файлов custom.xml. Оригинальные ComicInfo.xml (" + st[0] + ") защищены.", "Перезаписать", true, () -> {
                        dlg.dismiss();
                        new Thread(() -> {
                            int cnt = repo.overwriteCustomXmlTags(dirPath, chosenTags, true);
                            new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(ctx, "Перезаписано XML: " + cnt, Toast.LENGTH_SHORT).show());
                        }).start();
                    }));
                    box.addView(bAll, owLp);
                }
                UiKit.applyGlobalPressAnim(box);
        dlg.setContentView(box);
                dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.92f), -2);
                dlg.show();
            });
        }).start();
    }


    private static void showXmlDel(final Context ctx, final ViewGroup hostOverlay, final ComicRepo repo, final String dirPath, final Callbacks cb) {
        final int[][] st = new int[1][3];
        UiKit.runWithSpinnerOn(ctx, hostOverlay, "xml_del_scan_" + dirPath, () -> st[0] = repo.inspectXmlStats(dirPath), () -> {
            if (st[0][1] == 0) { UiKit.toast(ctx, "custom.xml не найдено (оригинальных: " + st[0][0] + ")"); return; }
            UiKit.showConfirmDialog(ctx, "Удалить custom.xml (" + st[0][1] + " шт.)?", "Будет удалено custom.xml: " + st[0][1] + "\nОригинальных ComicInfo.xml (защищены): " + st[0][0], "Продолжить", true, () -> {
                UiKit.showConfirmDialog(ctx, "ВНИМАНИЕ! Это необратимо", "Подтвердите удаление " + st[0][1] + " файлов custom.xml.", "Удалить навсегда", true, () -> {
                    final int[] cnt = {0};
                    UiKit.runWithSpinner(ctx, "xml_del_run_" + dirPath, () -> cnt[0] = repo.deleteCustomXmlForDir(dirPath), () -> UiKit.toast(ctx, "Удалено XML: " + cnt[0]));
                });
            });
        });
    }
    public static void showItemTags(final Context ctx, final ComicRepo repo, final ComicItem item, final List<TagItem> allTags, final Set<String> selectedTags, final Callbacks cb) {
        final Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        LinearLayout box = makeBox(ctx);
        box.addView(makeTitle(ctx, "Теги: " + item.folder, Color.WHITE));
        final LinearLayout body = new LinearLayout(ctx); body.setOrientation(LinearLayout.VERTICAL);
        final ScrollView sv = new ScrollView(ctx); sv.addView(body);
        box.addView(sv, new LinearLayout.LayoutParams(-1, -2));

        final String[] addType = {null};
        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            body.removeAllViews();
            String[][] secs = {{"g", "Жанр"}, {"w", "Автор"}, {"p", "Художник"}};
            for (final String[] sec : secs) {
                LinearLayout hdr = new LinearLayout(ctx); hdr.setGravity(Gravity.CENTER_VERTICAL);
                hdr.setPadding(0, UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 4));
                TextView st = new TextView(ctx); st.setText(sec[1]); st.setTextColor(0xFF999999); st.setTextSize(12f); st.setTypeface(null, Typeface.BOLD);
                hdr.addView(st, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView addB = miniBtn(ctx, "+", ThemeManager.get().accent, ThemeManager.get().accent); addB.setTextSize(15f);
                addB.setOnClickListener(v -> { if (sv.getHeight() > 0) sv.setMinimumHeight(sv.getHeight()); addType[0] = sec[0].equals(addType[0]) ? null : sec[0]; render[0].run(); });
                hdr.addView(addB); body.addView(hdr);

                if (sec[0].equals(addType[0])) {
                    LinearLayout row = new LinearLayout(ctx);
                    final EditText inp = makeInput(ctx, "Введите " + sec[1].toLowerCase() + "...");
                    row.addView(inp, new LinearLayout.LayoutParams(0, -2, 1f));
                    TextView okB = actionBtn(ctx, "OK", ThemeManager.get().accent, Color.BLACK);
                    okB.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 8), UiKit.dp(ctx, 12), UiKit.dp(ctx, 8));
                    LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2); olp.leftMargin = UiKit.dp(ctx, 6);
                    okB.setOnClickListener(v -> {
                        String val = inp.getText().toString().trim();
                        if (!val.isEmpty()) {
                            String raw = sec[0] + ":" + val;
                            if (!item.tags.contains(raw)) { item.tags.add(raw); repo.updateItemTags(item, item.tags); cb.onDataChanged(); }
                            addType[0] = null; render[0].run();
                        }
                    });
                    row.addView(okB, olp); body.addView(row);

                    ScrollView acScroll = new ScrollView(ctx);
                    acScroll.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
                    final FlowLayout acBox = new FlowLayout(ctx);
                    acBox.setPadding(UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6));
                    acScroll.addView(acBox);
                    LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(-1, UiKit.dp(ctx, 88)); aclp.topMargin = UiKit.dp(ctx, 5);
                    body.addView(acScroll, aclp);

                    inp.addTextChangedListener(new TextWatcher() {
                        public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                        public void onTextChanged(CharSequence s, int a, int b, int c) {
                            acBox.removeAllViews(); String q = s.toString().trim().toLowerCase(); if (q.isEmpty()) return;
                            int shown = 0;
                            for (TagItem t : allTags) {
                                if (t.type.equals(sec[0]) && t.name.toLowerCase().startsWith(q) && !item.tags.contains(t.raw)) {
                                    TextView chip = tagChip(ctx, t.name, sec[0], false, false);
                                    chip.setOnClickListener(v -> { item.tags.add(t.raw); repo.updateItemTags(item, item.tags); cb.onDataChanged(); addType[0] = null; render[0].run(); });
                                    acBox.addView(chip); if (++shown >= 20) break;
                                }
                            }
                        }
                        public void afterTextChanged(Editable s) {}
                    });
                    inp.requestFocus();
                }

                FlowLayout flow = new FlowLayout(ctx);
                for (final String raw : new ArrayList<>(item.tags)) {
                    TagItem pt = TagItem.parse(raw); if (!pt.type.equals(sec[0])) continue;
                    LinearLayout pill = new LinearLayout(ctx); pill.setGravity(Gravity.CENTER_VERTICAL);
                    int stroke = "w".equals(pt.type) ? 0xFF7986CB : ("p".equals(pt.type) ? 0xFF81C784 : 0xFF555555);
                    boolean act = selectedTags.contains(raw);
                    pill.setBackground(UiKit.boxBg(act ? ThemeManager.get().accent : 0xFF2C2C2C, act ? ThemeManager.get().accent : stroke, 1, UiKit.dp(ctx, 14)));
                    pill.setPadding(UiKit.dp(ctx, 9), UiKit.dp(ctx, 4), UiKit.dp(ctx, 7), UiKit.dp(ctx, 4));
                    TextView tv = new TextView(ctx); tv.setText(pt.name); tv.setTextSize(12f); tv.setTextColor(act ? Color.BLACK : Color.WHITE);
                    tv.setOnClickListener(v -> { dlg.dismiss(); cb.onSelectSingleTag(raw); });
                    pill.addView(tv);
                    TextView delX = new TextView(ctx); delX.setText("✕"); delX.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 2), UiKit.dp(ctx, 4), UiKit.dp(ctx, 2)); delX.setTextColor(0xFFFF6B6B); delX.setTextSize(12f); delX.setTypeface(null, Typeface.BOLD);
                    delX.setOnClickListener(v -> { item.tags.remove(raw); repo.updateItemTags(item, item.tags); cb.onDataChanged(); render[0].run(); });
                    pill.addView(delX); flow.addView(pill);
                }
                body.addView(flow);
            }
        };
        render[0].run();
        UiKit.applyGlobalPressAnim(box);
        dlg.setContentView(box);
        dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.9f), -2);
        dlg.show();
    }
    public static void showTileCtxMenu(final Context ctx, View anchor, final ComicItem item, final ComicRepo repo, final Set<String> favSet, final Set<String> todoSet, final List<TagItem> allTags, final Set<String> selectedTags, final Callbacks cb) {
        if (anchor instanceof TileView) ((TileView) anchor).resetPress();
        final PopupWindow pw = new PopupWindow(ctx);
        LinearLayout menu = new LinearLayout(ctx); menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(ctx, 6)));
        menu.setPadding(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
        final DbStore dbStore_ctx = new DbStore(ctx);
        final int sepI = item.sepBefore ? item.path.indexOf("::") : -1;
        final String pFile = item.sepBefore ? (sepI != -1 ? item.path.substring(0, sepI) : item.parentPath) : null;
        final String pEnt = (item.sepBefore && sepI != -1) ? item.path.substring(sepI + 2) : null;
        final boolean isFav = item.sepBefore ? dbStore_ctx.isPicFav(pFile, pEnt) : favSet.contains(item.path);
        final boolean isTodo = !item.sepBefore && todoSet.contains(item.path);
        List<Object[]> entries = new ArrayList<>();
        if (!item.isGroup && !item.sepBefore) entries.add(new Object[]{"Теги", false, (Runnable)() -> XmlEditorScreen.openForItem(ctx, repo, item, allTags, selectedTags, cb)});
        entries.add(new Object[]{"Копировать адрес", false, (Runnable)() -> {
            ((android.content.ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("path", item.path));
            Toast.makeText(ctx, "Скопировано: " + item.path, Toast.LENGTH_SHORT).show();
        }});
        entries.add(new Object[]{isFav ? "Убрать из избранного" : "В избранное", false, (Runnable)() -> {
            if (item.sepBefore) { dbStore_ctx.setPicFav(pFile, pEnt, !isFav, item.mtime); cb.onDataChanged(); }
            else {
                if (isFav) favSet.remove(item.path); else favSet.add(item.path);
                repo.saveStringSetPref("favorites_json", favSet);
                dbStore_ctx.setItemFlags(item.path, favSet.contains(item.path), todoSet.contains(item.path));
                cb.onBadgesChanged();
            }
        }});
        entries.add(new Object[]{isTodo ? "Убрать из проверки" : "Проверить источник", false, (Runnable)() -> {
            if (isTodo) todoSet.remove(item.path); else todoSet.add(item.path);
            repo.saveStringSetPref("todo_json", todoSet); new DbStore(ctx).setItemFlags(item.path, favSet.contains(item.path), todoSet.contains(item.path)); cb.onBadgesChanged();
        }});
        entries.add(new Object[]{"Переименовать", false, (Runnable)() -> showRename(ctx, repo, item, favSet, todoSet, cb)});
        entries.add(new Object[]{"Удалить", true, (Runnable)() -> showDelete(ctx, repo, item, favSet, todoSet, cb)});
        Collections.sort(entries, (a, b) -> {
            boolean da = (Boolean) a[1], db = (Boolean) b[1];
            if (da != db) return da ? 1 : -1;
            return ((String) a[0]).length() - ((String) b[0]).length();
        });
        for (final Object[] e : entries) {
            TextView tv = new TextView(ctx); tv.setText((String) e[0]); tv.setTextColor((Boolean) e[1] ? 0xFFFF6B6B : Color.WHITE);
            tv.setTextSize(13f); tv.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 9), UiKit.dp(ctx, 18), UiKit.dp(ctx, 9));
            tv.setOnClickListener(v -> { pw.dismiss(); ((Runnable) e[2]).run(); });
            menu.addView(tv);
        }
        UiKit.applyGlobalPressAnim(menu);
        pw.setContentView(menu); pw.setWidth(-2); pw.setHeight(-2); pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        if (Build.VERSION.SDK_INT >= 21) pw.setElevation(UiKit.dp(ctx, 12));
        pw.setOutsideTouchable(true); pw.setFocusable(true);
        UiKit.showMenuAtTouch(pw, menu, anchor.getRootView(), SwipeDeckView.lastTouchX, SwipeDeckView.lastTouchY);
    }
    private static void showRename(final Context ctx, final ComicRepo repo, final ComicItem item, final Set<String> favSet, final Set<String> todoSet, final Callbacks cb) {
        UiKit.showInputDialog(ctx, "Переименовать", item.folder, "Новое имя...", "Сохранить", newName -> {
            String np = repo.renameItem(item.path, newName);
            if (!np.isEmpty()) {
                if (favSet.remove(item.path)) { favSet.add(np); repo.saveStringSetPref("favorites_json", favSet); }
                if (todoSet.remove(item.path)) { todoSet.add(np); repo.saveStringSetPref("todo_json", todoSet); }
                cb.onDataChanged();
            }
        });
    }
    private static void showDelete(final Context ctx, final ComicRepo repo, final ComicItem item, final Set<String> favSet, final Set<String> todoSet, final Callbacks cb) {
        boolean isPic = item.sepBefore || ComicRepo.isImg(item.path.toLowerCase());
        String title = isPic ? "Удалить изображение" : (item.isCbz ? "Удалить архив" : "Удалить папку");
        String msg = isPic ? item.folder : item.path;
        UiKit.showConfirmDialog(ctx, title, msg, "Удалить", true, () -> {
            if (item.sepBefore) {
                int sep = item.path.indexOf("::");
                String fPath = sep != -1 ? item.path.substring(0, sep) : item.parentPath;
                String entry = sep != -1 ? item.path.substring(sep + 2) : null;
                boolean ok = false;
                if (entry != null) ok = repo.deleteCbzEntry(new java.io.File(fPath), entry);
                else ok = new java.io.File(fPath).delete();
                if (ok) {
                    new DbStore(ctx).setPicFav(fPath, entry, false, 0);
                    UiKit.toast(ctx, "Изображение удалено");
                    cb.onDataChanged();
                }
            } else if (repo.deleteItem(item.path)) {
                favSet.remove(item.path); repo.saveStringSetPref("favorites_json", favSet);
                todoSet.remove(item.path); repo.saveStringSetPref("todo_json", todoSet);
                cb.onDataChanged();
            }
        });
    }
        private static void showDebugModal(final Context ctx) {
        final Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        LinearLayout box = makeBox(ctx);
        box.addView(makeTitle(ctx, "Дебаг-меню", 0xFFFFB74D));
        final android.content.SharedPreferences sp = ctx.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);

        LinearLayout rowCat = new LinearLayout(ctx);
        rowCat.setGravity(Gravity.CENTER_VERTICAL);
        rowCat.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
        int p10 = UiKit.dp(ctx, 10);
        rowCat.setPadding(p10, p10, p10, p10);
        TextView tCat = UiKit.bodyText(ctx, "Тест: Тапни кота (раз в 10 сек)");
        rowCat.addView(tCat, new LinearLayout.LayoutParams(0, -2, 1f));
        MorphIconSwitch swCat = new MorphIconSwitch(ctx);
        swCat.setChecked(sp.getBoolean("debug_cat_30s", false));
        swCat.setOnCheckedChangeListener((v, ch) -> {
            sp.edit().putBoolean("debug_cat_30s", ch).putLong("cat_usage_ms", ch ? 8500L : 0L).commit();
            UiKit.toast(ctx, ch ? "Тест включён: кот выглянет через ~2 сек и далее каждые 10 сек" : "Обычный режим (раз в 1 час)");
        });
        rowCat.addView(swCat, new LinearLayout.LayoutParams(UiKit.dp(ctx, 54), UiKit.dp(ctx, 28)));
        LinearLayout.LayoutParams rcLp = new LinearLayout.LayoutParams(-1, -2);
        rcLp.bottomMargin = UiKit.dp(ctx, 10);
        box.addView(rowCat, rcLp);

        LinearLayout rowPaw = new LinearLayout(ctx);
        rowPaw.setGravity(Gravity.CENTER_VERTICAL);
        rowPaw.setBackground(UiKit.boxBg(0xFF141414, 0xFF333333, 1, UiKit.dp(ctx, 6)));
        rowPaw.setPadding(p10, p10, p10, p10);
        rowPaw.addView(UiKit.bodyText(ctx, "Тест иконки Котопедии в Настройках"), new LinearLayout.LayoutParams(0, -2, 1f));
        MorphIconSwitch swPaw = new MorphIconSwitch(ctx);
        swPaw.setChecked(sp.getBoolean("debug_force_paw", false));
        swPaw.setOnCheckedChangeListener((v, ch) -> {
            sp.edit().putBoolean("debug_force_paw", ch).apply();
            UiKit.toast(ctx, ch ? "Иконка лапки включена в Настройках" : "Иконка лапки по факту тапов");
        });
        rowPaw.addView(swPaw, new LinearLayout.LayoutParams(UiKit.dp(ctx, 54), UiKit.dp(ctx, 28)));
        LinearLayout.LayoutParams rpLp = new LinearLayout.LayoutParams(-1, -2);
        rpLp.bottomMargin = UiKit.dp(ctx, 10);
        box.addView(rowPaw, rpLp);

        TextView bHide = UiKit.button(ctx, "Скрыть меню Дебаг", 3);
        bHide.setOnClickListener(v -> {
            sp.edit().putBoolean("debug_unlocked", false).putBoolean("debug_cat_30s", false).apply();
            dlg.dismiss();
            UiKit.toast(ctx, "Меню Дебаг скрыто");
        });
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-1, -2);
        hLp.bottomMargin = UiKit.dp(ctx, 8);
        box.addView(bHide, hLp);

        TextView bLog = UiKit.button(ctx, "Лог таймера кота (скопировать)", 1);
        bLog.setOnClickListener(v -> {
            String dump = CatPeekManager.getDumpLog(ctx);
            ((android.content.ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("cat_log", dump));
            UiKit.showConfirmDialog(ctx, "Лог таймера кота (скопирован)", dump, "ОК", false, null);
        });
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(-1, -2);
        lLp.bottomMargin = UiKit.dp(ctx, 8);
        box.addView(bLog, lLp);

        TextView bClose = UiKit.button(ctx, "Закрыть", 2);
        bClose.setOnClickListener(v -> dlg.dismiss());
        box.addView(bClose);

        UiKit.applyGlobalPressAnim(box);
        dlg.setContentView(box);
        if (dlg.getWindow() != null) dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.88f), -2);
        dlg.show();
    }

    public static TextView tagChip(Context ctx, String label, String type, boolean active, boolean bold) {
        TextView tv = new TextView(ctx); tv.setText(label); tv.setTextSize(12f);
        int stroke = "w".equals(type) ? 0xFF7986CB : ("p".equals(type) ? 0xFF81C784 : 0xFF555555);
        tv.setBackground(UiKit.boxBg(active ? ThemeManager.get().accent : 0xFF2C2C2C, active ? ThemeManager.get().accent : stroke, 1, UiKit.dp(ctx, 14)));
        tv.setTextColor(active ? Color.BLACK : Color.WHITE); if (active || bold) tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(UiKit.dp(ctx, 9), UiKit.dp(ctx, 4), UiKit.dp(ctx, 9), UiKit.dp(ctx, 4)); UiKit.attachPressAnim(tv);
        return tv;
    }
    private static LinearLayout makeBox(Context ctx) {
        LinearLayout b = new LinearLayout(ctx); b.setOrientation(LinearLayout.VERTICAL); b.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(ctx, 10)));
        int p = UiKit.dp(ctx, 14); b.setPadding(p, p, p, p); return b;
    }
    private static TextView makeTitle(Context ctx, String t, int col) {
        TextView tv = new TextView(ctx); tv.setText(t); tv.setTextColor(col); tv.setTextSize(15f); tv.setTypeface(null, Typeface.BOLD); tv.setPadding(0, 0, 0, UiKit.dp(ctx, 10)); return tv;
    }
    private static EditText makeInput(Context ctx, String hint) {
        EditText e = new EditText(ctx); e.setHint(hint); e.setHintTextColor(0xFF777777); e.setTextColor(Color.WHITE); e.setTextSize(13f); e.setSingleLine(true);
        e.setBackground(UiKit.boxBg(0xFF121212, 0xFF555555, 1, UiKit.dp(ctx, 6))); int p = UiKit.dp(ctx, 8); e.setPadding(p, p, p, p); return e;
    }
    private static TextView miniBtn(Context ctx, String t, int col, int stroke) {
        TextView b = new TextView(ctx); b.setText(t); b.setTextColor(col); b.setTextSize(11f); b.setTypeface(null, Typeface.BOLD);
        b.setBackground(UiKit.boxBg(0xFF252525, stroke, 1, UiKit.dp(ctx, 5))); b.setPadding(UiKit.dp(ctx, 7), UiKit.dp(ctx, 4), UiKit.dp(ctx, 7), UiKit.dp(ctx, 4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = UiKit.dp(ctx, 4); b.setLayoutParams(lp); return b;
    }
    private static TextView actionBtn(Context ctx, String t, int bg, int fg) {
        TextView b = new TextView(ctx); b.setText(t); b.setTextColor(fg); b.setTextSize(13f); b.setGravity(Gravity.CENTER);
        if (fg == Color.BLACK) b.setTypeface(null, Typeface.BOLD); b.setBackground(UiKit.boxBg(bg, 0, 0, UiKit.dp(ctx, 6)));
        b.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10), UiKit.dp(ctx, 10)); return b;
    }
    public static class FlowLayout extends ViewGroup {
        public FlowLayout(Context c) { super(c); }
        @Override protected void onMeasure(int wSpec, int hSpec) {
            if (getChildCount() == 0) { setMeasuredDimension(0, 0); return; }
            int w = MeasureSpec.getSize(wSpec), gap = UiKit.dp(getContext(), 5), x = getPaddingLeft(), y = getPaddingTop(), rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i); if (ch.getVisibility() == GONE) continue; measureChild(ch, wSpec, hSpec);
                int cw = ch.getMeasuredWidth(), chh = ch.getMeasuredHeight();
                if (x + cw > w - getPaddingRight() && x > getPaddingLeft()) { x = getPaddingLeft(); y += rowH + gap; rowH = 0; }
                x += cw + gap; rowH = Math.max(rowH, chh);
            }
            setMeasuredDimension(w, y + rowH + getPaddingBottom());
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = r - l, gap = UiKit.dp(getContext(), 5), padL = getPaddingLeft(), padR = getPaddingRight();
            int avail = Math.max(1, w - padL - padR), y = getPaddingTop(), n = getChildCount();
            int rowStart = 0, rowW = 0, rowH = 0;
            for (int i = 0; i <= n; i++) {
                View ch = (i < n) ? getChildAt(i) : null;
                if (ch != null && ch.getVisibility() == GONE) continue;
                int cw = (ch != null) ? ch.getMeasuredWidth() : 0;
                int chh = (ch != null) ? ch.getMeasuredHeight() : 0;
                int nextW = (rowW == 0) ? cw : (rowW + gap + cw);
                if (ch == null || (rowW > 0 && nextW > avail)) {
                    int x = padL;
                    for (int j = rowStart; j < i; j++) {
                        View rv = getChildAt(j);
                        if (rv.getVisibility() == GONE) continue;
                        rv.layout(x, y, x + rv.getMeasuredWidth(), y + rv.getMeasuredHeight());
                        x += rv.getMeasuredWidth() + gap;
                    }
                    y += rowH + gap; rowStart = i; rowW = 0; rowH = 0;
                }
                if (ch != null) { rowW = (rowW == 0) ? cw : (rowW + gap + cw); rowH = Math.max(rowH, chh); }
            }
        }
    }
}
