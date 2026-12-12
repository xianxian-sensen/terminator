package com.xianxian.screentime;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.List;

/**
 * 「历史」一页：本周、近 30 天、91 天热力图、本地存档。
 * 原来是「趋势」和「回溯」两个 tab，数据都是同一份历史，合成一页反复往下看就行。
 */
public class PageHistory {

    public static float draw(Canvas c, float w, Painter.VM v, int stored, long firstTs) {
        List<Painter.Day> all = v.days;
        float x0 = Painter.dp(20), x1 = w - Painter.dp(20);

        if (all == null || all.isEmpty()) {
            Painter.sectionTitle(c, w, Painter.dp(26), "历史", "", Painter.FAINT);
            Painter.empty(c, w, Painter.dp(110), "还没有攒下历史");
            return Painter.dp(200);
        }

        // ================= 本周
        List<Painter.Day> week = Weeks.week(all);
        List<Painter.Day> lw = Weeks.lastWeek(all);
        long wkTotal = sum(week), lwTotal = sum(lw);
        int daysWith = 0;
        for (Painter.Day d : week) if (d.screenOnMs > 0 || d.today) daysWith++;
        if (daysWith < 1) daysWith = 1;

        float y = Painter.dp(22);
        Painter.text(c, "本周亮屏", x0, y, 11, Painter.MUTED, Painter.CJK);

        String[] dl = Painter.durLong(wkTotal);
        float px = x0;
        if (dl[0].length() > 0) {
            px += Painter.text(c, dl[0], px, y + Painter.dp(52), 36, Painter.FG, Painter.INTER);
            px += Painter.text(c, " 小时 ", px, y + Painter.dp(52), 14, Painter.MUTED, Painter.CJK);
        }
        px += Painter.text(c, dl[1], px, y + Painter.dp(52), 36, Painter.FG, Painter.INTER);
        px += Painter.text(c, " 分", px, y + Painter.dp(52), 14, Painter.MUTED, Painter.CJK);

        String cmp = "";
        if (lwTotal > 0) {
            long diff = wkTotal - lwTotal;
            int p = (int) Math.round(diff * 100.0 / lwTotal);
            cmp = p > 0 ? "+" + p + "%" : (p == 0 ? "持平" : p + "%");
        }
        String sub = "日均 " + Painter.durShort(wkTotal / daysWith);
        if (cmp.length() > 0) sub += " · 比上周 " + cmp;
        Painter.text(c, sub, x0, y + Painter.dp(74), 12,
                lwTotal > 0 && wkTotal > lwTotal ? Painter.AMBER : Painter.MUTED, Painter.CJK);

        // 七根柱
        float barsTop = y + Painter.dp(96), barsH = Painter.dp(104);
        long max = 1;
        // 只按本周自己的最大值缩放：拿 91 天的峰值当尺子会把本周压扁
        for (Painter.Day d : week) if (d.screenOnMs > max) max = d.screenOnMs;
        float gap = Painter.dp(7);
        float bw = (x1 - x0 - gap * 6) / 7f;
        for (int i = 0; i < 7; i++) {
            Painter.Day d = week.get(i);
            float bh = barsH * (float) d.screenOnMs / (float) max;
            if (bh < Painter.dp(2) && d.screenOnMs > 0) bh = Painter.dp(2);
            float bx = x0 + i * (bw + gap);
            int col = d.today ? Painter.ACC : 0xFF474C57;
            boolean over = v.limitMin > 0 && d.screenOnMs > v.limitMin * 60000L;
            // 没到的日子也画一条轨道，右边不会突然断成空白
            Painter.round(c, bx, barsTop, bx + bw, barsTop + barsH, 3f, Painter.TRACK);
            if (d.screenOnMs > 0) {
                Painter.round(c, bx, barsTop + barsH - bh, bx + bw, barsTop + barsH, 3f, col);
                // 超了上限只在柱顶压一条琥珀色，不整根变黄
                if (over) {
                    Painter.round(c, bx, barsTop + barsH - bh, bx + bw,
                            barsTop + barsH - bh + Painter.dp(3), 1.5f, Painter.AMBER);
                }
                String s = Painter.durShort(d.screenOnMs);
                Painter.textC(c, s, bx + bw / 2f, barsTop + barsH - bh - Painter.dp(6),
                        s.length() > 4 ? 9 : 10,
                        d.today ? Painter.FG : Painter.MUTED, Painter.INTER);
            }
            String wd = d.weekday.length() >= 2 ? d.weekday.substring(1) : "";
            Painter.textC(c, wd, bx + bw / 2f, barsTop + barsH + Painter.dp(17), 11,
                    d.today ? Painter.FG : Painter.FAINT, Painter.CJK);
        }
        y = barsTop + barsH + Painter.dp(34);
        Painter.hr(c, w, y);

        // ================= 近 30 天
        y += Painter.dp(26);
        int n30 = Math.min(30, all.size());
        List<Painter.Day> d30 = all.subList(all.size() - n30, all.size());
        long sum30 = 0, max30 = 0;
        int max30i = 0;
        for (int i = 0; i < d30.size(); i++) {
            long ms = d30.get(i).screenOnMs;
            sum30 += ms;
            if (ms > max30) { max30 = ms; max30i = i; }
        }
        Painter.sectionTitle(c, w, y, "近 30 天", "日均 " + Painter.durShort(sum30 / Math.max(1, n30)),
                Painter.FAINT);
        y += Painter.dp(16);
        float chTop = y + Painter.dp(6), chH = Painter.dp(88);
        long cmax = Math.max(1, max30);
        Painter.rect(c, x0, chTop + chH, x1, chTop + chH + Painter.dp(1), Painter.BORDER);
        Path path = new Path();
        float step = (x1 - x0) / Math.max(1, n30 - 1);
        for (int i = 0; i < n30; i++) {
            float dx = x0 + i * step;
            float dy = chTop + chH - chH * (float) d30.get(i).screenOnMs / (float) cmax;
            if (i == 0) path.moveTo(dx, dy);
            else path.lineTo(dx, dy);
        }
        Painter.P.reset();
        Painter.P.setStyle(Paint.Style.STROKE);
        Painter.P.setStrokeWidth(Painter.dp(1.8f));
        Painter.P.setAntiAlias(true);
        Painter.P.setColor(Painter.ACC);
        c.drawPath(path, Painter.P);
        if (max30 > 0) {
            float mx = x0 + max30i * step;
            float my = chTop + chH - chH * (float) max30 / (float) cmax;
            Painter.rect(c, mx - Painter.dp(2.5f), my - Painter.dp(2.5f),
                    mx + Painter.dp(2.5f), my + Painter.dp(2.5f), Painter.FG);
            Painter.textR(c, "最高 " + d30.get(max30i).date + " " + Painter.durShort(max30),
                    x1, chTop - Painter.dp(2), 10, Painter.FAINT, Painter.CJK);
        }
        y = chTop + chH + Painter.dp(26);

        // 三项统计
        int cnt = 0, unl = 0, unlDays = 0;
        long sumAll = 0;
        for (Painter.Day d : all) {
            sumAll += d.screenOnMs;
            if (d.hasData || d.screenOnMs > 0) cnt++;
            unl += d.unlocks;
            if (d.unlocks > 0) unlDays++;
        }
        float colW = (x1 - x0) / 3f;
        statCell(c, x0, y, colW, "累计", Painter.durShort(sumAll));
        statCell(c, x0 + colW, y, colW, "日均", Painter.durShort(sumAll / Math.max(1, cnt)));
        statCell(c, x0 + colW * 2, y, colW, "日均解锁（次）",
                "" + (unlDays > 0 ? (unl / unlDays) : 0));
        y += Painter.dp(52);
        Painter.hr(c, w, y);

        // ================= 91 天热力图
        y += Painter.dp(26);
        int n = Math.min(91, all.size());
        List<Painter.Day> ds = all.subList(all.size() - n, all.size());
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int dow = cal.get(java.util.Calendar.DAY_OF_WEEK);
        int todayRow = (dow + 5) % 7;
        int startRow = ((todayRow - (n - 1)) % 7 + 7) % 7;
        int cols = (startRow + n + 6) / 7;

        Painter.sectionTitle(c, w, y, "每天都在干嘛", "过去 " + n + " 天", Painter.FAINT);
        y += Painter.dp(16);

        long hmax = 1;
        for (Painter.Day d : ds) if (d.screenOnMs > hmax) hmax = d.screenOnMs;
        float hx1 = w - Painter.dp(34);
        float hgap = Painter.dp(3);
        float cell = (hx1 - x0 - hgap * (cols - 1)) / (float) cols;
        if (cell > Painter.dp(30)) cell = Painter.dp(30);
        if (cell < Painter.dp(14)) cell = Painter.dp(14);

        for (int i = 0; i < n; i++) {
            int slot = startRow + i;
            int col = slot / 7, row = slot % 7;
            Painter.Day d = ds.get(i);
            float cx = x0 + col * (cell + hgap);
            float cy = y + row * (cell + hgap);
            float t = (float) d.screenOnMs / (float) hmax;
            int color = d.screenOnMs <= 0 ? Painter.TRACK
                    : Painter.mix(0xFF0E1013, Painter.ACC,
                            0.08f + 0.92f * (float) Math.pow(t, 1.5));
            Painter.round(c, cx, cy, cx + cell, cy + cell,
                    Math.max(2f, cell / Painter.DEN * 0.22f), color);
            if (d.today) {
                Painter.P.reset();
                Painter.P.setStyle(Paint.Style.STROKE);
                Painter.P.setStrokeWidth(Painter.dp(1.3f));
                Painter.P.setColor(Painter.FG);
                c.drawRoundRect(new RectF(cx, cy, cx + cell, cy + cell),
                        Painter.dp(3), Painter.dp(3), Painter.P);
            }
        }
        String[] wds = {"一", "三", "五", "日"};
        int[] rows = {0, 2, 4, 6};
        for (int i = 0; i < rows.length; i++) {
            float ty = y + rows[i] * (cell + hgap) + cell / 2f;
            Painter.text(c, wds[i], hx1 + Painter.dp(4), ty + Painter.dp(3), 9, Painter.FAINT, Painter.CJK);
        }
        float hbot = y + 7 * (cell + hgap);
        y = hbot + Painter.dp(8);

        // 图例
        // 图例用固定尺寸，别跟着热力图格子数变大变小
        float sw = Painter.dp(8);
        float lx = x1 - Painter.dp(74);
        float ly = y + Painter.dp(6);
        Painter.text(c, "少", lx - Painter.dp(13), ly + Painter.dp(7), 9, Painter.FAINT, Painter.CJK);
        for (int i = 0; i < 4; i++) {
            int col = i == 0 ? Painter.TRACK
                    : Painter.mix(0xFF0E1013, Painter.ACC,
                            0.08f + 0.92f * (float) Math.pow(i / 3f, 1.5));
            float sx = lx + i * (sw + Painter.dp(3));
            Painter.round(c, sx, ly, sx + sw, ly + sw, 2f, col);
        }
        Painter.textR(c, "多", x1, ly + Painter.dp(7), 9, Painter.FAINT, Painter.CJK);
        y += Painter.dp(30);

        long hsum = 0;
        int hdays = 0;
        long peak = 0;
        String peakDate = "";
        for (Painter.Day d : ds) {
            if (d.hasData) { hsum += d.screenOnMs; hdays++; }
            if (d.screenOnMs > peak) { peak = d.screenOnMs; peakDate = d.date; }
        }
        Painter.text(c, "近 " + n + " 天累计", x0, y + Painter.dp(8), 11, Painter.MUTED, Painter.CJK);
        Painter.text(c, Painter.durShort(hsum), x0, y + Painter.dp(38), 22, Painter.FG, Painter.INTER);
        Painter.textR(c, "日均 " + Painter.durShort(hsum / Math.max(1, hdays)),
                x1, y + Painter.dp(38), 12, Painter.MUTED, Painter.INTER);
        if (peak > 0) {
            Painter.textR(c, "最高 " + Painter.durShort(peak) + "（" + peakDate + "）",
                    x1, y + Painter.dp(8), 11, Painter.FAINT, Painter.CJK);
        }
        y += Painter.dp(56);
        Painter.hr(c, w, y);

        // ================= 本地存档
        y += Painter.dp(26);
        Painter.text(c, "本地存档", x0, y, 15, Painter.FG, Painter.CJKB);
        y += Painter.dp(22);
        String s1 = stored + " 条事件";
        if (firstTs > 0) {
            java.text.SimpleDateFormat f =
                    new java.text.SimpleDateFormat("M月d日 HH:mm", java.util.Locale.CHINA);
            s1 += " · 最早 " + f.format(new java.util.Date(firstTs));
        }
        Painter.text(c, s1, x0, y, 11, Painter.MUTED, Painter.CJK);
        y += Painter.dp(18);
        Painter.text(c, "打开 App 时补一次，每天 23:50 再补一次",
                x0, y, 11, Painter.FAINT, Painter.CJK);
        y += Painter.dp(22);

        float bw2 = (w - Painter.dp(40) - Painter.dp(8)) / 2f;
        float bh2 = Painter.dp(36);
        String[] names = {"导出备份", "恢复备份"};
        String[] keys = {"export", "import"};
        for (int i = 0; i < 2; i++) {
            float bx = x0 + i * (bw2 + Painter.dp(8));
            Painter.round(c, bx, y, bx + bw2, y + bh2, 8f, Painter.S1);
            Painter.textC(c, names[i], bx + bw2 / 2f, y + bh2 / 2f + Painter.dp(4), 12,
                    Painter.FG, Painter.CJK);
            Painter.hit(bx, y, bx + bw2, y + bh2, keys[i]);
        }
        y += bh2 + Painter.dp(30);
        return y;
    }

    static void statCell(Canvas c, float x, float y, float w, String label, String value) {
        Painter.text(c, label, x + Painter.dp(20), y + Painter.dp(10), 11, Painter.FAINT, Painter.CJK);
        Painter.text(c, value, x + Painter.dp(20), y + Painter.dp(34), 17, Painter.FG, Painter.INTER);
    }

    static long sum(List<Painter.Day> ds) {
        long s = 0;
        for (Painter.Day d : ds) s += d.screenOnMs;
        return s;
    }
}
