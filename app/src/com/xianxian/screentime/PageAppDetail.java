package com.xianxian.screentime;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 应用详情：点应用列表里的一行就到这里。 */
public class PageAppDetail {

    public static float draw(Canvas c, float w, Painter.VM v, Painter.App app, int rank, int total,
                             long[] daily, long installTs, String version,
                             String catOverride, boolean picking, java.util.List<String> catNames) {
        float y = Painter.dp(28);

        // ---- 头部
        float is = Painter.dp(88);
        Painter.icon(c, app.icon, w / 2f - is / 2f, y, is, app.label, Cats.color(app.cat));
        y += is + Painter.dp(18);
        Painter.textC(c, app.label, w / 2f, y + Painter.dp(18), 21, Painter.FG, Painter.CJKB);
        y += Painter.dp(36);
        Painter.textC(c, app.pkg == null ? "" : app.pkg, w / 2f, y, 10, Painter.FAINT, Painter.INTER);
        y += Painter.dp(18);

        String tag = app.cat == null ? Cats.OTHER : app.cat;
        float tw = Painter.width(tag, 11, Painter.CJK) + Painter.dp(28);
        Painter.round(c, w / 2f - tw / 2f, y, w / 2f + tw / 2f, y + Painter.dp(24), 12f,
                picking ? Painter.S2 : Painter.S1);
        Painter.textC(c, tag, w / 2f, y + Painter.dp(16), 11, Painter.FG, Painter.CJK);
        Painter.hit(w / 2f - tw / 2f, y, w / 2f + tw / 2f, y + Painter.dp(24), "pickcat");
        y += Painter.dp(picking ? 34 : 22);

        if (picking) {
            // 分类选择网格
            int cols = 3;
            float gap = Painter.dp(8);
            float bw = (w - Painter.dp(40) - gap * (cols - 1)) / cols;
            float bh = Painter.dp(34);
            int total2 = catNames == null ? 0 : catNames.size();
            for (int i = 0; i < total2; i++) {
                int row = i / cols, col = i % cols;
                float bx = Painter.dp(20) + col * (bw + gap);
                float by = y + row * (bh + gap);
                boolean on;
                if (i == 0) on = (catOverride == null || catOverride.length() == 0);
                else on = catOverride != null && catOverride.equals(catNames.get(i));
                Painter.round(c, bx, by, bx + bw, by + bh, 8f, on ? Painter.ACC : Painter.S1);
                Painter.textC(c, catNames.get(i), bx + bw / 2f, by + bh / 2f + Painter.dp(4), 12,
                        on ? 0xFFFFFFFF : Painter.MUTED, on ? Painter.CJKB : Painter.CJK);
                Painter.hit(bx, by, bx + bw, by + bh,
                        "setcat:" + (i == 0 ? "auto" : catNames.get(i)));
            }
            int rows = (total2 + cols - 1) / cols;
            y += rows * (bh + gap) + Painter.dp(4);
            Painter.textC(c, "选「自动」恢复按包名猜的分类", w / 2f, y + Painter.dp(12), 10,
                    Painter.FAINT, Painter.CJK);
            y += Painter.dp(26);
        } else {
            Painter.textC(c, "点标签可以改分类", w / 2f, y, 10, Painter.FAINT, Painter.CJK);
            y += Painter.dp(16);
        }

        Painter.hr(c, w, y);
        y += Painter.dp(10);

        // ---- 今日
        y += Painter.dp(28);
        Painter.text(c, "今日", Painter.dp(20), y, 12, Painter.MUTED, Painter.CJK);
        if (rank > 0) {
            Painter.textR(c, "今天第 " + rank + " 名 · 共 " + total + " 个", w - Painter.dp(20), y, 11,
                    Painter.FAINT, Painter.CJK);
        }
        y += Painter.dp(42);
        Painter.text(c, Painter.durShort(app.ms), Painter.dp(20), y, 34, Painter.FG, Painter.INTER);
        // 占比
        if (v.fgMs > 0) {
            Painter.textR(c, "占今天应用时长 " + Painter.pct(app.ms, v.fgMs),
                    w - Painter.dp(20), y - Painter.dp(4), 11, Painter.MUTED, Painter.CJK);
        }
        y += Painter.dp(18);

        // ---- 今天的每一段
        int segs = 0;
        for (Painter.Session s : v.sessions) {
            if (app.pkg != null && app.pkg.equals(s.pkg)) segs++;
        }
        if (segs > 0) {
            y += Painter.dp(14);
            Painter.text(c, "今天打开了 " + segs + " 段", Painter.dp(20), y, 11, Painter.FAINT, Painter.CJK);
            y += Painter.dp(14);
            for (int i = v.sessions.size() - 1; i >= 0; i--) {
                Painter.Session s = v.sessions.get(i);
                if (app.pkg == null || !app.pkg.equals(s.pkg)) continue;
                float cy = y + Painter.dp(18);
                String times = Painter.hm(s.start) + " – " + (s.ongoing ? "" : Painter.hm(s.end));
                float rx = Painter.dp(20);
                rx += Painter.text(c, times, rx, cy, 11, Painter.MUTED, Painter.INTER);
                if (s.ongoing) rx += Painter.text(c, "现在", rx, cy, 11, Painter.ACC, Painter.CJK);
                Painter.textR(c, Painter.durShort(s.durMs()), w - Painter.dp(20), cy, 11,
                        Painter.FAINT, Painter.INTER);
                y += Painter.dp(30);
            }
        }
        y += Painter.dp(18);
        Painter.hr(c, w, y);

        if (daily == null || daily.length == 0) return y + Painter.dp(40);

        // ---- 本周
        y += Painter.dp(28);
        int back = Weeks.back();
        int n = daily.length;
        long[] week = new long[7];
        long wkSum = 0;
        int wkDays = 0;
        for (int i = 0; i < 7; i++) {
            int idx = n - 1 - back + i;
            if (idx >= 0 && idx < n) {
                week[i] = daily[idx];
                wkSum += week[i];
                if (week[i] > 0) wkDays++;
            }
        }
        Painter.sectionTitle(c, w, y, "本周",
                wkDays > 0 ? "日均 " + Painter.durShort(wkSum / Math.max(1, wkDays)) : "这周还没用", Painter.FAINT);
        y += Painter.dp(16);

        float x0 = Painter.dp(20), x1 = w - Painter.dp(20);
        float barsTop = y + Painter.dp(4), barsH = Painter.dp(84);
        long max = 1;
        for (long m : week) if (m > max) max = m;
        float gap = Painter.dp(7);
        float bw = (x1 - x0 - gap * 6) / 7f;
        int todayIdx = back;   // 本周里今天的位置
        for (int i = 0; i < 7; i++) {
            float bh = barsH * (float) week[i] / (float) max;
            if (bh < Painter.dp(2) && week[i] > 0) bh = Painter.dp(2);
            float bx = x0 + i * (bw + gap);
            if (week[i] > 0) {
                Painter.round(c, bx, barsTop + barsH - bh, bx + bw, barsTop + barsH, 3f,
                        i == todayIdx ? Painter.ACC : 0xFF474C57);
            }
            String[] wds = {"一", "二", "三", "四", "五", "六", "日"};
            Painter.textC(c, wds[i], bx + bw / 2f, barsTop + barsH + Painter.dp(16), 10,
                    i == todayIdx ? Painter.FG : Painter.FAINT, Painter.CJK);
        }
        y = barsTop + barsH + Painter.dp(30);
        Painter.hr(c, w, y);

        // ---- 近 30 天
        y += Painter.dp(26);
        int n30 = Math.min(30, n);
        long sum30 = 0, max30 = 0;
        int max30i = 0;
        for (int i = 0; i < n30; i++) {
            long m = daily[n - n30 + i];
            sum30 += m;
            if (m > max30) { max30 = m; max30i = i; }
        }
        Painter.sectionTitle(c, w, y, "近 30 天", "日均 " + Painter.durShort(sum30 / Math.max(1, n30)),
                Painter.FAINT);
        y += Painter.dp(14);
        float chTop = y + Painter.dp(8), chH = Painter.dp(70);
        long cmax = Math.max(1, max30);
        Painter.rect(c, x0, chTop + chH, x1, chTop + chH + Painter.dp(1), Painter.BORDER);
        Path path = new Path();
        float step = (x1 - x0) / Math.max(1, n30 - 1);
        for (int i = 0; i < n30; i++) {
            float px = x0 + i * step;
            float py = chTop + chH - chH * (float) daily[n - n30 + i] / (float) cmax;
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        Painter.P.reset();
        Painter.P.setStyle(Paint.Style.STROKE);
        Painter.P.setStrokeWidth(Painter.dp(1.8f));
        Painter.P.setAntiAlias(true);
        Painter.P.setColor(Cats.color(tag));
        c.drawPath(path, Painter.P);

        if (max30 > 0) {
            float px = x0 + max30i * step;
            float py = chTop + chH - chH * (float) max30 / (float) cmax;
            Painter.rect(c, px - Painter.dp(2.5f), py - Painter.dp(2.5f),
                    px + Painter.dp(2.5f), py + Painter.dp(2.5f), Painter.FG);
            SimpleDateFormat f = new SimpleDateFormat("M月d日", Locale.CHINA);
            long day = Weeks.todayStart() - (n30 - 1 - max30i) * 86400000L;
            Painter.textR(c, "最高 " + Painter.durShort(max30) + " · " + f.format(new Date(day)),
                    x1, chTop - Painter.dp(2), 10, Painter.FAINT, Painter.CJK);
        }
        y = chTop + chH + Painter.dp(30);
        Painter.hr(c, w, y);

        // ---- 安装信息
        y += Painter.dp(26);
        Painter.text(c, "安装信息", Painter.dp(20), y, 15, Painter.FG, Painter.CJKB);
        y += Painter.dp(24);

        SimpleDateFormat df = new SimpleDateFormat("yyyy年M月d日", Locale.CHINA);
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int activeDays = 0;
        for (int i = 0; i < n; i++) if (daily[i] > 0) activeDays++;
        rows(c, w, y, "安装时间", installTs > 0 ? df.format(new Date(installTs)) : "未知");
        y += Painter.dp(28);
        rows(c, w, y, "版本", version == null || version.length() == 0 ? "未知" : version);
        y += Painter.dp(28);
        rows(c, w, y, "近 " + n + " 天用过", activeDays + " 天");
        y += Painter.dp(28);
        rows(c, w, y, "打开次数（今天）", app.opens + " 次");
        y += Painter.dp(40);

        return y;
    }

    static void rows(Canvas c, float w, float y, String k, String val) {
        Painter.text(c, k, Painter.dp(20), y, 11, Painter.MUTED, Painter.CJK);
        // 统一用省略号截断，别把「2023年11月8日」切成「2023年11」
        float kw = Painter.width(k, 11, Painter.CJK) + Painter.dp(16);
        String v = Painter.ellipsize(val, w - Painter.dp(40) - kw, 11, Painter.CJK);
        Painter.textR(c, v, w - Painter.dp(20), y, 11, Painter.FG, Painter.CJK);
    }
}
