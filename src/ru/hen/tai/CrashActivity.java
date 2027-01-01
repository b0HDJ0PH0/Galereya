package ru.hen.tai;

import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.*;

public class CrashActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final String trace = getIntent().getStringExtra("trace");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF121216);
        int p = Math.round(14 * getResources().getDisplayMetrics().density);
        root.setPadding(p, p * 2, p, p);

        TextView title = new TextView(this);
        title.setText("Ой, произошла ошибка");
        title.setTextColor(0xFFFF6B6B);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        root.addView(title);

        Button copyBtn = new Button(this);
        copyBtn.setText("Скопировать ошибку");
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("crash", trace != null ? trace : ""));
            Toast.makeText(this, "Лог скопирован в буфер", Toast.LENGTH_SHORT).show();
        });
        root.addView(copyBtn);

        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setText(trace != null ? trace : "Нет данных");
        tv.setTextColor(0xFFDDDDDD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTextIsSelectable(true);
        sv.addView(tv);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }
}
