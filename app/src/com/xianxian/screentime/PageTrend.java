package com.xianxian.screentime;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.List;

/** 趋势页：本周七天柱状图 + 近 30 天折线。 */
public class PageTrend {

    public static float draw(Canvas c, float w, Painter.VM v) {
        List<Painter.Day> all = v.days;
        if (all == null || all.isEmpty()) {
            Painter.empty(c, w, Painter.dp(120), "还没有历史数据");
            return Painter.dp(200);
        }
        List<Painter.Day> week = Weeks.week(all);
        List<Painter.Day> lw = Weeks.lastWeek(all);

        long wkTotal = sum(week);
        long lwTotal = sum(lw);
        int daysWith = 0;
        for (Painter.Day d : week) if (d.screenOnMs > 0 || d.today) daysWith++;
        if (daysWith < 1) daysWith = 1;

        float y = Painter.dp(20);
        Painter.text(c, "本周亮屏", Painter.dp(20), y, 11, Painter.MUTED, Painter.CJK);

        String[] dl = Painter.durLong(wkTotal);
        float x = Painter.dp(20);
        x += Painter.text(c, dl[0], x, y + Painter.dp(50), 36, Painter.FG, Painter.INTER);
        x += Painter.text(c, " 小时 ", x, y + Painter.dp(50), 14, Painter.MUTED, Painter.CJK);
        x += Painter.text(c, dl[1], x, y + Painter.dp(50), 36, Painter.FG, Painter.INTER);
        x += Painter.text(c, " 分", x, y + Painter.dp(50), 14, Painter.MUTED, Painter.CJK);

        String cmp = "";
        if (lwTotal > 0) {
            long diff = wkTotal - lwTotal;
            int p = (int) Math.round(diff * 100.0 / lwTotal);
            cmp = p > 0 ? "+" + p + "%" : (p == 0 ? "持平" : p + "%");
        }
        String sub = "日均 " + Painter.durShort(wkTotal / daysWith);
        if (cmp.length() > 0) sub += " · 比上周 " + cmp;
        Painter.text(c, sub, Painter.dp(20), y + Painter.dp(72), 12,
                lwTotal > 0 && wkTotal > lwTotal ? Painter.AMBER : Painter.MUTED, Painter.CJK);

        // 柱状图
        float barsTop = y + Painter.dp(96);
        float barsH = Painter.dp(112);
        long max = 1;
        for (Painter.Day d : week) if (d.screenOnMs > max) max = d.screenOnMs;
        for (Painter.Day d : all) if (d.screenOnMs > max) max = d.screenOnMs;

        float x0 = Painter.dp(20), x1 = w - Painter.dp(20);
        float gap = Painter.dp(7);
        float bw = (x1 - x0 - gap * 6) / 7f;
        for (int i = 0; i < 7; i++) {
            Painter.Day d = week.get(i);
            float bh = barsH * (float) d.screenOnMs / (float) max;
            if (bh < Painter.dp(2) && d.screenOnMs > 0) bh = Painter.dp(2);
            float bx = x0 + i * (bw + gap);
            Painter.round(c, bx, barsTop, bx + bw, barsTop + barsH, 3f, Painter.TRACK);
            int col = d.today ? Painter.ACC : 0xFF3B3F48;
            if (v.limitMin > 0 && d.screenOnMs > v.limitMin * 60000L) col = Painter.AMBER;
            if (d.today && v.limitMin > 0 && d.screenOnMs > v.limitMin * 60000L) col = Painter.AMBER;
            if (d.screenOnMs > 0) {
                Painter.round(c, bx, barsTop + barsH - bh, bx + bw, barsTop + barsH, 3f, col);
            }
            // 时长小字
            if (d.screenOnMs > 0) {
                String s = Painter.durShort(d.screenOnMs);
                if (s.length() > 4) s = Painter.durShort(d.screenOnMs).replace("m", "");
                Painter.textC(c, s, bx + bw / 2f, barsTop + barsH - bh - Painter.dp(6), 9,
                        d.today ? Painter.FG : Painter.FAINT, Painter.INTER);
            }
            String wd = d.weekday.length() >= 2 ? d.weekday.substring(1) : "";
            Painter.textC(c, wd, bx + bw / 2f, barsTop + barsH + Painter.dp(17), 11,
                    d.today ? Painter.FG : Painter.FAINT, Painter.CJK);
        }
        float y2 = barsTop + barsH + Painter.dp(34);
        Painter.hr(c, w, y2);

        // ---- 近 30 天
        y2 += Painter.dp(26);
        int n30 = Math.min(30, all.size());
        List<Painter.Day> d30 = all.subList(all.size() - n30, all.size());
        long sum30 = 0, max30 = 0;
        int max30i = 0;
        for (int i = 0; i < d30.size(); i++) {
            long ms = d30.get(i).screenOnMs;
            sum30 += ms;
            if (ms > max30) { max30 = ms; max30i = i; }
        }
        Painter.sectionTitle(c, w, y2, "近 30 天", "日均 " + Painter.durShort(sum30 / Math.max(1, n30)),
                Painter.FAINT);
        y2 += Painter.dp(14);

        float chH = Painter.dp(96);
        float chTop = y2 + Painter.dp(6);
        long cmax = Math.max(1, max30);
        // 基线
        Painter.rect(c, x0, chTop + chH, x1, chTop + chH + Painter.dp(1), Painter.BORDER);

        Path path = new Path();
        float step = (x1 - x0) / Math.max(1, n30 - 1);
        for (int i = 0; i < n30; i++) {
            float px = x0 + i * step;
            float py = chTop + chH - chH * (float) d30.get(i).screenOnMs / (float) cmax;
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        Painter.P.reset();
        Painter.P.setStyle(Paint.Style.STROKE);
        Painter.P.setStrokeWidth(Painter.dp(1.8f));
        Painter.P.setAntiAlias(true);
        Painter.P.setColor(Painter.ACC);
        c.drawPath(path, Painter.P);

        // 峰值点
        float px = x0 + max30i * step;
        float py = chTop + chH - chH * (float) max30 / (float) cmax;
        Painter.rect(c, px - Painter.dp(2.5f), py - Painter.dp(2.5f),
                px + Painter.dp(2.5f), py + Painter.dp(2.5f), Painter.FG);
        String peak = d30.get(max30i).date + " " + Painter.durShort(max30);
        Painter.textR(c, "最高 " + peak, x1, chTop - Painter.dp(2), 10, Painter.FAINT, Painter.CJK);

        y2 = chTop + chH + Painter.dp(28);

        // ---- 统计三列
        int nAll = all.size();
        long sumAll = 0;
        int cnt = 0;
        int unl = 0, unlDays = 0;
        for (Painter.Day d : all) {
            sumAll += d.screenOnMs;
            if (d.hasData || d.screenOnMs > 0) cnt++;
            unl += d.unlocks;
            if (d.unlocks > 0) unlDays++;
        }
        float colW = (x1 - x0) / 3f;
        statCell(c, x0, y2, colW, "累计", Painter.durShort(sumAll));
        statCell(c, x0 + colW, y2, colW, "日均", Painter.durShort(sumAll / Math.max(1, cnt)));
        statCell(c, x0 + colW * 2, y2, colW, "日均解锁（次）",
                "" + (unlDays > 0 ? (unl / unlDays) : 0));
        y2 += Painter.dp(56);
        Painter.hr(c, w, y2 - Painter.dp(8));

        String tip = "数据来自本地存档，最多 " + nAll + " 天";
        Painter.textC(c, tip, w / 2f, y2 + Painter.dp(24), 11, Painter.FAINT, Painter.CJK);
        return y2 + Painter.dp(50);
    }

    static void statCell(Canvas c, float x, float y, float w, String label, String value) {
        Painter.text(c, label, x + Painter.dp(20), y + Painter.dp(10), 11, Painter.FAINT, Painter.CJK);
        Painter.text(c, value, x + Painter.dp(20), y + Painter.dp(36), 17, Painter.FG, Painter.INTER);
    }

    static long sum(List<Painter.Day> ds) {
        long s = 0;
        for (Painter.Day d : ds) s += d.screenOnMs;
        return s;
    }
}
