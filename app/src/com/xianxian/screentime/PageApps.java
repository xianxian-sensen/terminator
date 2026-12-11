package com.xianxian.screentime;

import android.graphics.Canvas;

import java.util.List;

/**
 * 应用页：顶部一条分类堆叠条看「时间花在什么上」，
 * 下面按时长排序，点一行展开这个应用当天的小时分布。
 */
public class PageApps {

    static final float ROW_H = 68f;
    static final float ROW_OPEN_H = 104f;

    public static float draw(Canvas c, float w, Painter.VM v) {
        float y = Painter.hero(c, w, v, "今日亮屏");
        y -= Painter.dp(6);
        Painter.hr(c, w, y);
        y += Painter.dp(26);

        long total = 0;
        for (Painter.App a : v.apps) total += a.ms;

        if (v.apps.isEmpty()) {
            Painter.sectionTitle(c, w, y, "应用", "暂无", Painter.FAINT);
            Painter.empty(c, w, y + Painter.dp(70), "今天还没有应用使用时长");
            return y + Painter.dp(110);
        }

        // 分类堆叠条
        if (total > 0 && v.cats.size() > 0) {
            stack(c, w, y, v.cats, total);
            y += Painter.dp(22);
            y += legend(c, w, y, v.cats, total);
            y += Painter.dp(8);
        }

        String note = v.apps.size() + " 个 · 共 " + Painter.durShort(total);
        Painter.sectionTitle(c, w, y, "应用", note, Painter.FAINT);
        y += Painter.dp(12);

        for (Painter.App a : v.apps) {
            boolean open = a.pkg != null && a.pkg.equals(v.expandedPkg);
            if (open) {
                Painter.hit(y, y + Painter.dp(ROW_OPEN_H), a.pkg);
                openRow(c, w, y, a, total);
                y += Painter.dp(ROW_OPEN_H);
            } else {
                Painter.hit(y, y + Painter.dp(ROW_H), a.pkg);
                row(c, w, y, a, total);
                y += Painter.dp(ROW_H);
            }
        }
        Painter.textC(c, "点一行看这个应用今天的时间分布", w / 2f, y + Painter.dp(26), 11,
                Painter.FAINT, Painter.CJK);
        return y + Painter.dp(56);
    }

    // ------------------------------------------------------ 分类条
    static void stack(Canvas c, float w, float y, List<Painter.CatTotal> cats, long total) {
        float x0 = Painter.dp(20), x1 = w - Painter.dp(20), h = Painter.dp(10);
        float gap = Painter.dp(2.5f);
        float usable = (x1 - x0) - gap * Math.max(0, cats.size() - 1);
        Painter.round(c, x0, y, x1, y + h, 3f, Painter.TRACK);
        float cx = x0;
        for (Painter.CatTotal ct : cats) {
            float sw = Math.max(Painter.dp(4), usable * (float) ct.ms / (float) total);
            if (cx + sw > x1) sw = x1 - cx;
            if (sw > 0) {
                Painter.round(c, cx, y, cx + sw, y + h, 2.5f, ct.color);
                cx += sw + gap;
            }
        }
    }

    static float legend(Canvas c, float w, float y, List<Painter.CatTotal> cats, long total) {
        float x = Painter.dp(20), maxX = w - Painter.dp(20);
        float lineH = Painter.dp(22);
        float ly = y + Painter.dp(14);
        float start = y;
        for (Painter.CatTotal ct : cats) {
            String s = ct.name + " " + Painter.durShort(ct.ms);
            float need = Painter.dp(17) + Painter.width(s, 11, Painter.CJK);
            if (x + need > maxX) {
                x = Painter.dp(20);
                ly += lineH;
            }
            Painter.round(c, x, ly - Painter.dp(8), x + Painter.dp(7), ly - Painter.dp(1),
                    3.5f, ct.color);
            Painter.text(c, s, x + Painter.dp(11), ly, 11, Painter.MUTED, Painter.CJK);
            x += need + Painter.dp(13);
        }
        return ly - start + Painter.dp(10);
    }

    // ------------------------------------------------------ 行
    static void row(Canvas c, float w, float y, Painter.App a, long total) {
        float h = Painter.dp(ROW_H);
        Painter.icon(c, a.icon, Painter.dp(20), y + Painter.dp(14), Painter.dp(40),
                a.label, Cats.color(a.cat));

        float nx = Painter.dp(74);
        nx += Painter.text(c, a.label, nx, y + Painter.dp(32), 15, Painter.FG, Painter.CJK);

        Painter.textR(c, Painter.durShort(a.ms), w - Painter.dp(20), y + Painter.dp(32), 13,
                Painter.MUTED, Painter.INTER);

        String sub = a.cat;
        if (total > 0) sub += " · " + Math.round(a.ms * 100.0 / total) + "%";
        if (a.opens > 1) sub += " · 打开 " + a.opens + " 次";
        Painter.text(c, sub, Painter.dp(74), y + Painter.dp(52), 11, Painter.FAINT, Painter.CJK);

        // 细条
        float bx = Painter.dp(74), bw = w - Painter.dp(20) - bx;
        Painter.round(c, bx, y + Painter.dp(58), bx + bw, y + Painter.dp(61), 1.5f, Painter.TRACK);
        float f = total > 0 ? (float) a.ms / total : 0;
        if (f < 0.02f) f = 0.02f;
        Painter.round(c, bx, y + Painter.dp(58), bx + bw * f, y + Painter.dp(61), 1.5f,
                Cats.color(a.cat));

        Painter.hr(c, w, y + h);
    }

    static void openRow(Canvas c, float w, float y, Painter.App a, long total) {
        float h = Painter.dp(ROW_OPEN_H);
        Painter.rect(c, 0f, y, w, y + h, Painter.S1);

        Painter.icon(c, a.icon, Painter.dp(20), y + Painter.dp(14), Painter.dp(40),
                a.label, Cats.color(a.cat));
        float nx = Painter.dp(74);
        nx += Painter.text(c, a.label, nx, y + Painter.dp(32), 15, Painter.FG, Painter.CJK);
        Painter.textR(c, Painter.durShort(a.ms), w - Painter.dp(20), y + Painter.dp(32), 13,
                Painter.FG, Painter.INTER);

        String sub = a.cat;
        if (total > 0) sub += " · 占应用时长 " + Math.round(a.ms * 100.0 / total) + "%";
        if (a.opens > 1) sub += " · 打开 " + a.opens + " 次";
        Painter.text(c, sub, Painter.dp(74), y + Painter.dp(52), 11, Painter.MUTED, Painter.CJK);

        // 24 小时分布微柱
        float x0 = Painter.dp(74), x1 = w - Painter.dp(20);
        float base = y + Painter.dp(94), maxH = Painter.dp(30);
        float gap = Painter.dp(1.5f);
        float bw = (x1 - x0 - gap * 23) / 24f;
        for (int hr = 0; hr < 24; hr++) {
            int cnt = 0;
            if (a.minutes != null) {
                for (int k = 0; k < 60; k++) {
                    int mi = hr * 60 + k;
                    if (mi < 1440 && a.minutes[mi]) cnt++;
                }
            }
            float bh = maxH * (cnt / 60f);
            if (bh < Painter.dp(1.5f) && cnt > 0) bh = Painter.dp(1.5f);
            float bx = x0 + hr * (bw + gap);
            if (bh > 0) {
                Painter.round(c, bx, base - bh, bx + bw, base, 1.2f, Cats.color(a.cat));
            } else {
                Painter.rect(c, bx, base - Painter.dp(1), bx + bw, base, Painter.BORDER);
            }
        }
        Painter.text(c, "00", x0, base + Painter.dp(12), 9, Painter.FAINT, Painter.INTER);
        Painter.textR(c, "24", x1, base + Painter.dp(12), 9, Painter.FAINT, Painter.INTER);

        Painter.hr(c, w, y + h);
    }
}
