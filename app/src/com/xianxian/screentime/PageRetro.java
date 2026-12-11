package com.xianxian.screentime;

import android.graphics.Canvas;

import java.util.List;

/** 回溯页：13 周热力图，颜色深浅就是那天亮屏多久。 */
public class PageRetro {

    public static float draw(Canvas c, float w, Painter.VM v, int stored, long firstTs) {
        List<Painter.Day> all = v.days;
        float y = Painter.dp(20);

        if (all == null || all.isEmpty()) {
            Painter.text(c, "回溯", Painter.dp(20), y, 17, Painter.FG, Painter.CJKB);
            Painter.empty(c, w, y + Painter.dp(80), "还没有攒下历史");
            return y + Painter.dp(140);
        }

        int n = Math.min(91, all.size());
        List<Painter.Day> ds = all.subList(all.size() - n, all.size());

        // 今天在星期里的位置（周一 = 0）
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int dow = cal.get(java.util.Calendar.DAY_OF_WEEK);   // 1=周日
        int todayRow = (dow + 5) % 7;                          // 周一0 … 周日6

        int startRow = ((todayRow - (n - 1)) % 7 + 7) % 7;
        int cols = (startRow + n + 6) / 7;

        long max = 1;
        for (Painter.Day d : ds) if (d.screenOnMs > max) max = d.screenOnMs;

        float x0 = Painter.dp(20), x1 = w - Painter.dp(34);
        float gap = Painter.dp(3);
        float cell = (x1 - x0 - gap * (cols - 1)) / (float) cols;
        if (cell > Painter.dp(30)) cell = Painter.dp(30);
        cell = Math.max(Painter.dp(14), cell);

        Painter.sectionTitle(c, w, y + Painter.dp(2), "回溯", "过去 " + n + " 天", Painter.FAINT);
        float gy = y + Painter.dp(20);

        for (int i = 0; i < n; i++) {
            int slot = startRow + i;
            int col = slot / 7;
            int row = slot % 7;
            Painter.Day d = ds.get(i);
            float cx = x0 + col * (cell + gap);
            float cy = gy + row * (cell + gap);
            float t = (float) d.screenOnMs / (float) max;
            int color;
            if (d.screenOnMs <= 0) {
                color = Painter.TRACK;
            } else {
                color = Painter.mix(0xFF0E1013, Painter.ACC, 0.12f + 0.88f * t);
            }
            Painter.round(c, cx, cy, cx + cell, cy + cell, Math.max(2f, cell / Painter.DEN * 0.22f), color);
            if (d.today) {
                // 今天描一圈
                Painter.P.reset();
                Painter.P.setStyle(android.graphics.Paint.Style.STROKE);
                Painter.P.setStrokeWidth(Painter.dp(1.3f));
                Painter.P.setColor(Painter.FG);
                c.drawRoundRect(new android.graphics.RectF(cx, cy, cx + cell, cy + cell),
                        Painter.dp(3), Painter.dp(3), Painter.P);
            }
        }
        // 星期标签
        String[] wd = {"一", "三", "五", "日"};
        int[] rows = {0, 2, 4, 6};
        for (int i = 0; i < rows.length; i++) {
            float cy = gy + rows[i] * (cell + gap) + cell / 2f;
            Painter.text(c, wd[i], x1 + Painter.dp(4), cy + Painter.dp(3), 9, Painter.FAINT, Painter.CJK);
        }

        float gyEnd = gy + 7 * (cell + gap);
        y = gyEnd + Painter.dp(6);

        // 图例
        float lx = x1 - Painter.dp(84);
        Painter.text(c, "少", lx - Painter.dp(14), y + cell - Painter.dp(2), 9, Painter.FAINT, Painter.CJK);
        for (int i = 0; i < 4; i++) {
            int col = i == 0 ? Painter.TRACK
                    : Painter.mix(0xFF0E1013, Painter.ACC, 0.12f + 0.88f * (i / 3f));
            Painter.round(c, lx + i * (cell * 0.55f + gap), y + cell * 0.15f,
                    lx + i * (cell * 0.55f + gap) + cell * 0.55f, y + cell * 0.7f, 2f, col);
        }
        Painter.textR(c, "多", x1, y + cell - Painter.dp(2), 9, Painter.FAINT, Painter.CJK);
        y += Painter.dp(30);

        // 本月统计
        long monTotal = 0;
        int monDays = 0;
        for (Painter.Day d : ds) {
            if (d.hasData) { monTotal += d.screenOnMs; monDays++; }
        }
        long peak = 0;
        String peakDate = "";
        for (Painter.Day d : ds) {
            if (d.screenOnMs > peak) { peak = d.screenOnMs; peakDate = d.date; }
        }

        Painter.text(c, "近 " + n + " 天累计", Painter.dp(20), y + Painter.dp(8), 11, Painter.MUTED, Painter.CJK);
        Painter.text(c, Painter.durShort(monTotal), Painter.dp(20), y + Painter.dp(38), 22, Painter.FG, Painter.INTER);
        Painter.textR(c, "日均 " + Painter.durShort(monTotal / Math.max(1, monDays)),
                w - Painter.dp(20), y + Painter.dp(38), 12, Painter.MUTED, Painter.INTER);
        if (peak > 0) {
            Painter.textR(c, "最高 " + Painter.durShort(peak) + "（" + peakDate + "）",
                    w - Painter.dp(20), y + Painter.dp(8), 11, Painter.FAINT, Painter.CJK);
        }
        y += Painter.dp(56);
        Painter.hr(c, w, y);
        y += Painter.dp(24);

        // 本地存档
        Painter.text(c, "本地存档", Painter.dp(20), y + Painter.dp(6), 15, Painter.FG, Painter.CJKB);
        String s1 = stored + " 条事件";
        if (firstTs > 0) {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("M月d日 HH:mm", java.util.Locale.CHINA);
            s1 += " · 最早 " + f.format(new java.util.Date(firstTs));
        }
        Painter.text(c, s1, Painter.dp(20), y + Painter.dp(30), 11, Painter.MUTED, Painter.CJK);
        Painter.text(c, "打开 App 时补一次，每天 23:50 再补一次", Painter.dp(20), y + Painter.dp(48), 11,
                Painter.FAINT, Painter.CJK);

        // 导出按钮
        float by = y + Painter.dp(62);
        float bw = Painter.dp(96), bh = Painter.dp(34);
        Painter.round(c, Painter.dp(20), by, Painter.dp(20) + bw, by + bh, 8f, Painter.S1);
        Painter.textC(c, "导出 CSV", Painter.dp(20) + bw / 2f, by + bh / 2f + Painter.dp(4), 12,
                Painter.FG, Painter.CJK);
        Painter.hit(by, by + bh, "export");
        y = by + bh;
        return y + Painter.dp(40);
    }
}
