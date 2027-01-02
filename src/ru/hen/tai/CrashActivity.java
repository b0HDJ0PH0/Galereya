package ru.hen.tai;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import ru.hen.tai.ui.*;

public class CrashActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ThemeManager.init(this);
        final String trace = getIntent().getStringExtra("trace");

        FrameLayout root = new FrameLayout(this);
        root.setBackground(ThemeManager.createPatternBg(this));

        LinearLayout card = UiKit.card(this);
        int m = UiKit.dp(this, 14);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-1, -1);
        clp.setMargins(m, m + UiKit.getTopInset(this), m, m + UiKit.getBottomInset(this));

        TextView title = UiKit.titleText(this, "Произошла ошибка");
        title.setTextColor(0xFFFF6B6B);
        title.setTextSize(17f);
        card.addView(title);

        TextView sub = UiKit.captionText(this, "Скопируйте лог и отправьте разработчику для исправления.");
        sub.setPadding(0, UiKit.dp(this, 4), 0, UiKit.dp(this, 10));
        card.addView(sub);

        LinearLayout btnRow = new LinearLayout(this);
        TextView copyBtn = UiKit.button(this, "Скопировать ошибку", 0);
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("crash", trace != null ? trace : ""));
            UiKit.toast(this, "Лог скопирован в буфер");
        });
        TextView restartBtn = UiKit.button(this, "Перезапустить", 1);
        restartBtn.setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });
        btnRow.addView(copyBtn, new LinearLayout.LayoutParams(0, -2, 1.3f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, -2, 1f);
        rlp.leftMargin = UiKit.dp(this, 8);
        btnRow.addView(restartBtn, rlp);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(-1, -2);
        brLp.bottomMargin = UiKit.dp(this, 10);
        card.addView(btnRow, brLp);

        ScrollView sv = new ScrollView(this);
        sv.setBackground(UiKit.boxBg(0xFF121216, ThemeManager.get().stroke, 1, UiKit.dp(this, 8)));
        int p10 = UiKit.dp(this, 10);
        sv.setPadding(p10, p10, p10, p10);
        TextView tv = new TextView(this);
        tv.setText(trace != null ? trace : "Нет данных");
        tv.setTextColor(0xFFDDDDDD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        sv.addView(tv);
        card.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        root.addView(card, clp);
        UiKit.applyGlobalPressAnim(root);
        setContentView(root);
    }
}
