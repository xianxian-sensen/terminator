package com.xianxian.screentime;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** 设置页：上限、提醒、数据。 */
public class PageSettings {

    public static float draw(Canvas c, float w, int limitMin, boolean remind, boolean seconds,
                             java.util.List<String> customCats, java.util.List<Integer> customCounts,
                             String builtinSummary, int stored, long firstTs,
                             int bakFiles, long bakBytes, String version) {
        float y = Painter.dp(24);

        Painter.text(c, "每日上限", Painter.dp(20), y + Painter.dp(4), 15, Painter.FG, Painter.CJKB);
        Painter.text(c, "超过之后只提醒，不会拦你", Painter.dp(20), y + Painter.dp(24), 11,
                Painter.FAINT, Painter.CJK);

        // 药丸按钮组
        int[] opts = {180, 240, 300, 360, 480, 0};
        String[] names = {"3h", "4h", "5h", "6h", "8h", "不限"};
        float gap = Painter.dp(6);
        float bw = (w - Painter.dp(40) - gap * (opts.length - 1)) / opts.length;
        float by = y + Painter.dp(38);
        float bh = Painter.dp(34);
        for (int i = 0; i < opts.length; i++) {
            boolean on = limitMin == opts[i];
            float bx = Painter.dp(20) + i * (bw + gap);
            Painter.round(c, bx, by, bx + bw, by + bh, 8f, on ? Painter.ACC : Painter.S1);
            Painter.textC(c, names[i], bx + bw / 2f, by + bh / 2f + Painter.dp(4), 12,
                    on ? 0xFFFFFFFF : Painter.MUTED, on ? Painter.CJKB : Painter.CJK);
            Painter.hit(bx, by, bx + bw, by + bh, "limit:" + opts[i]);
        }
        y = by + bh + Painter.dp(22);

        // 提醒开关
        Painter.hr(c, w, y);
        y += Painter.dp(20);
        Painter.text(c, "超过上限时提醒", Painter.dp(20), y, 14, Painter.FG, Painter.CJK);
        Painter.text(c, "每天只提一次，用系统通知", Painter.dp(20), y + Painter.dp(18), 11,
                Painter.FAINT, Painter.CJK);
        toggle(c, w - Painter.dp(20) - Painter.dp(42), y - Painter.dp(14), remind);
        Painter.hit(y - Painter.dp(20), y + Painter.dp(26), "remind");
        y += Painter.dp(44);

        // 秒级时间
        Painter.text(c, "时间显示到秒", Painter.dp(20), y, 14, Painter.FG, Painter.CJK);
        Painter.text(c, "关掉的话只显示到分钟", Painter.dp(20), y + Painter.dp(18), 11,
                Painter.FAINT, Painter.CJK);
        toggle(c, w - Painter.dp(20) - Painter.dp(42), y - Painter.dp(14), seconds);
        Painter.hit(y - Painter.dp(20), y + Painter.dp(26), "seconds");
        y += Painter.dp(46);

        Painter.hr(c, w, y);
        y += Painter.dp(26);

        // 分类
        Painter.text(c, "分类", Painter.dp(20), y, 15, Painter.FG, Painter.CJKB);
        String add = "+ 新建分类";
        float aw = Painter.width(add, 11, Painter.CJK);
        Painter.textR(c, add, w - Painter.dp(20), y, 11, Painter.ACC, Painter.CJK);
        Painter.hit(w - Painter.dp(20) - aw - Painter.dp(10), y - Painter.dp(16),
                w - Painter.dp(10), y + Painter.dp(8), "newcat");
        y += Painter.dp(22);

        if (customCats != null) {
            for (int i = 0; i < customCats.size(); i++) {
                float cy = y + Painter.dp(14);
                Painter.text(c, customCats.get(i), Painter.dp(20), cy, 13, Painter.FG, Painter.CJK);
                int cnt = customCounts != null && i < customCounts.size() ? customCounts.get(i) : 0;
                Painter.textR(c, "×", w - Painter.dp(20), cy, 15, Painter.MUTED, Painter.CJK);
                Painter.hit(w - Painter.dp(42), y, w - Painter.dp(10), y + Painter.dp(28),
                        "delcat:" + customCats.get(i));
                Painter.textR(c, cnt + " 个应用", w - Painter.dp(48), cy, 11, Painter.FAINT, Painter.CJK);
                y += Painter.dp(30);
            }
        }
        if (builtinSummary != null && builtinSummary.length() > 0) {
            Painter.text(c, "系统猜的分类", Painter.dp(20), y + Painter.dp(14), 10, Painter.FAINT, Painter.CJK);
            y += Painter.dp(22);
            Painter.text(c, builtinSummary, Painter.dp(20), y + Painter.dp(10), 11, Painter.MUTED, Painter.CJK);
            y += Painter.dp(20);
        }
        Painter.text(c, "自己建分类，再去应用详情页把应用放进去", Painter.dp(20), y + Painter.dp(8),
                10, Painter.FAINT, Painter.CJK);
        y += Painter.dp(24);

        Painter.hr(c, w, y);
        y += Painter.dp(26);

        // 数据
        Painter.text(c, "数据", Painter.dp(20), y, 15, Painter.FG, Painter.CJKB);
        String s1 = stored + " 条事件";
        if (firstTs > 0) {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy年M月d日", java.util.Locale.CHINA);
            s1 += " · 最早 " + f.format(new java.util.Date(firstTs));
        }
        Painter.text(c, s1, Painter.dp(20), y + Painter.dp(22), 11, Painter.MUTED, Painter.CJK);
        Painter.text(c, "一行事件一条记录，导出时自己选存哪儿", Painter.dp(20), y + Painter.dp(40), 11,
                Painter.FAINT, Painter.CJK);

        float objY = y + Painter.dp(58);
        float obh = Painter.dp(36);
        String[] names2 = {"导出备份", "恢复备份"};
        String[] keys = {"export", "import"};
        float bw2 = (w - Painter.dp(40) - Painter.dp(8)) / 2f;
        for (int i = 0; i < 2; i++) {
            float bx = Painter.dp(20) + i * (bw2 + Painter.dp(8));
            Painter.round(c, bx, objY, bx + bw2, objY + obh, 8f, Painter.S1);
            Painter.textC(c, names2[i], bx + bw2 / 2f, objY + obh / 2f + Painter.dp(4), 12,
                    Painter.FG, Painter.CJK);
            Painter.hit(bx, objY, bx + bw2, objY + obh, keys[i]);
        }
        Painter.text(c, "导出给一个 CSV，换手机把它导回来就行", Painter.dp(20), objY + obh + Painter.dp(20),
                11, Painter.FAINT, Painter.CJK);

        // 自有目录里的自动备份
        float by2 = objY + obh + Painter.dp(40);
        String bk = bakFiles > 0
                ? "自动备份 " + bakFiles + " 天 · " + sizeText(bakBytes)
                : "还没有自动备份";
        Painter.text(c, bk, Painter.dp(20), by2, 11, Painter.FAINT, Painter.CJK);
        if (bakFiles > 0) {
            float rw = Painter.textR(c, "从备份恢复", w - Painter.dp(20), by2, 11,
                    Painter.ACC, Painter.CJK);
            Painter.hit(w - Painter.dp(20) - rw - Painter.dp(12), by2 - Painter.dp(14),
                    w - Painter.dp(20), by2 + Painter.dp(6), "restorebak");
        }
        y = by2 + Painter.dp(30);

        Painter.hr(c, w, y);
        y += Painter.dp(26);

        // 关于
        Painter.text(c, "关于", Painter.dp(20), y, 15, Painter.FG, Painter.CJKB);
        Painter.text(c, "Terminator " + version, Painter.dp(20), y + Painter.dp(22), 11, Painter.MUTED, Painter.CJK);
        String[] lines = {
                "数据全部存在这台手机上，不联网、不上传。",
                "读取的是系统使用记录，系统清掉的话只能靠本地存档。",
                "抄进来的事件会在私有目录再写一份纯文本备份。",
                "包名故意没改，升级不会丢数据。",
        };
        float ly = y + Painter.dp(44);
        for (String s : lines) {
            Painter.text(c, s, Painter.dp(20), ly, 11, Painter.FAINT, Painter.CJK);
            ly += Painter.dp(19);
        }
        return ly + Painter.dp(30);
    }

    static String sizeText(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return (b / 1024) + " KB";
        return String.format(java.util.Locale.CHINA, "%.1f MB", b / 1048576.0);
    }

    static void toggle(Canvas c, float x, float y, boolean on) {
        float tw = Painter.dp(42), th = Painter.dp(24);
        Painter.round(c, x, y, x + tw, y + th, th / 2f / Painter.DEN, on ? Painter.ACC : Painter.S2);
        Painter.P.reset();
        Painter.P.setColor(0xFFFFFFFF);
        c.drawCircle(x + (on ? tw - th / 2f : th / 2f), y + th / 2f, th * 0.36f, Painter.P);
    }
}
