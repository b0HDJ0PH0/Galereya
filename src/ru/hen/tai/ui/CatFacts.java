package ru.hen.tai.ui;

import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class CatFacts {
    public static final String[] ALL = {
        "Синдром пустой миски: коты могут паниковать, когда видят дно в центре миски, даже если корм остался по краям — их вибриссы болезненно задевают бортики.",
        "Синдром молчаливого страдания: в природе слабый кот — лёгкая добыча, поэтому кошки скрывают боль до последнего и просто становятся тише.",
        "Скрытое обезвоживание: предки кошек жили в пустыне, поэтому у них слабый центр жажды — фонтанчик или миска вдали от еды продлевают жизнь почкам.",
        "Манул (палласов кот) — самый пушистый дикий кот в мире: до 9000 волосков на 1 см² и круглые зрачки вместо вертикальных щелей.",
        "Большой Шлёпа (каракал Гоша) умеет подпрыгивать на 3 метра в высоту с места, сбивая птиц на лету.",
        "Мурлыканье на частоте 25–150 Гц работает как природная физиотерапия: ускоряет срастание костей и заживление связок у самих кошек.",
        "Кошки не чувствуют сладкий вкус — у них генетически отключён рецептор Tas1r2, зато они тонко различают вкус воды и аминокислот.",
        "Медленное моргание кота — это «кошачий поцелуй» и высший знак доверия: если моргнуть ему так же медленно в ответ, он расслабится.",
        "Отпечаток носа каждого кота уникален, как отпечатки пальцев у человека — двух одинаковых не существует.",
        "Коты трутся щеками о людей и углы не просто так: там находятся железы, которыми они помечают «свою безопасную стаю».",
        "Усы (вибриссы) есть не только на морде, но и на задней стороне передних лап — они помогают коту чувствовать добычу в полной темноте.",
        "Кошки спят 12–16 часов в сутки, но 75% этого времени — чуткая дрёма, из которой они готовы прыгнуть за 0.1 секунды.",
        "Если кот ложится на клавиатуру или книгу, он зеркалит поведение хозяина — в кошачьем мире совместное лежание на одном предмете значит дружбу.",
        "Третье веко (мигательная перепонка) защищает глаза кота от пыли и пересыхания; если оно стало заметным в покое — это повод показать кота врачу.",
        "Коты всегда приземляются на лапы благодаря вестибулярному аппарату и отсутствию жёсткой ключицы, позволяющей телу скручиваться в воздухе.",
        "Хвост трубой с загнутым кончиком — официальное кошачье приветствие «Я очень рад тебя видеть!».",
        "Взрослые кошки почти никогда не мяукают друг на друга — этот голосовой диапазон они разработали специально для общения с людьми.",
        "Подушечки лап — единственное место, где у кошек есть потовые железы (поэтому от волнения на столе остаются влажные следы лапок).",
        "Ночное «тыгыдык» в 3 утра — выброс охотничьей энергии, накопившейся за день; 15 минут активной игры перед сном решают проблему.",
        "Кошки видят в темноте в 6 раз лучше человека благодаря отражающему слою tapetum lucidum за сетчаткой.",
        "Топ-топ лапками («молочный шаг») остаётся у взрослых котов из детства — так котята стимулируют молоко у мамы, когда чувствуют абсолютный покой.",
        "Если кот подставляет живот, это не всегда просьба погладить — чаще это демонстрация полного доверия и беззащитности.",
        "Усы кота по ширине точно равны ширине его тела: если голова и усы прошли в щель, пройдёт и весь кот.",
        "Сердце кота бьётся со скоростью 140–220 ударов в минуту — почти в три раза быстрее человеческого."
    };

    public static int getTapCount(Context c) {
        return c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getInt("cat_tap_count", 0);
    }

    public static void addTap(Context c) {
        SharedPreferences sp = c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        sp.edit().putInt("cat_tap_count", sp.getInt("cat_tap_count", 0) + 1).apply();
    }

    public static List<Integer> getUnlocked(Context c) {
        List<Integer> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getString("cat_unlocked_facts", "[]"));
            for (int i = 0; i < a.length(); i++) {
                int idx = a.getInt(i);
                if (idx >= 0 && idx < ALL.length && !list.contains(idx)) list.add(idx);
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static String unlockRandomFact(Context c) {
        SharedPreferences sp = c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        List<Integer> unlocked = getUnlocked(c);
        List<Integer> locked = new ArrayList<>();
        for (int i = 0; i < ALL.length; i++) if (!unlocked.contains(i)) locked.add(i);
        Random r = new Random();
        int chosen = !locked.isEmpty() ? locked.get(r.nextInt(locked.size())) : r.nextInt(ALL.length);
        if (!unlocked.contains(chosen)) {
            unlocked.add(chosen);
            JSONArray a = new JSONArray();
            for (int x : unlocked) a.put(x);
            sp.edit().putString("cat_unlocked_facts", a.toString()).apply();
        }
        return ALL[chosen];
    }

    public static void showFactsDialog(Context ctx) {
        Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiKit.boxBg(0xFF1E1E1E, ThemeManager.get().stroke, 1, UiKit.dp(ctx, 12)));
        int p = UiKit.dp(ctx, 16);
        box.setPadding(p, p, p, p);

        List<Integer> unlocked = getUnlocked(ctx);
        TextView title = UiKit.titleText(ctx, "Котопедия • Открыто " + unlocked.size() + " из " + ALL.length);
        title.setTextColor(ThemeManager.get().accent);
        title.setPadding(0, 0, 0, UiKit.dp(ctx, 4));
        box.addView(title);

        TextView sub = UiKit.captionText(ctx, "Всего тапов по коту: " + getTapCount(ctx) + " (нажмите мимо окна, чтобы закрыть)");
        sub.setPadding(0, 0, 0, UiKit.dp(ctx, 10));
        box.addView(sub);

        ScrollView sv = new ScrollView(ctx);
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        if (unlocked.isEmpty()) {
            list.addView(UiKit.bodyText(ctx, "Пока открытых фактов нет — поймай мордочку кота, когда он выглянет из-за края экрана!"));
        } else {
            for (int i = 0; i < unlocked.size(); i++) {
                LinearLayout card = UiKit.card(ctx);
                TextView ft = UiKit.bodyText(ctx, (i + 1) + ". " + ALL[unlocked.get(i)]);
                card.addView(ft);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
                clp.bottomMargin = UiKit.dp(ctx, 8);
                list.addView(card, clp);
            }
        }
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(-1, (int)(ctx.getResources().getDisplayMetrics().heightPixels * 0.58f)));

        dlg.setContentView(box);
        if (dlg.getWindow() != null) dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.90f), -2);
        dlg.show();
    }
}
