package com.xianxian.screentime;

import android.graphics.Canvas;

import java.util.List;

/**
 * 「今天」一页：总览 + 时间线 + 应用，用分段控件在两种视角之间切。
 * 原来是两个 tab，顶部那块总览和 24 小时条重复画了两遍。
 */
public class PageToday {

    static final float ROW_H = 68f;
    static final float GAP_H = 30f;
    static final float RAW_H = 46f;

    public static float draw(Canvas c, float w, Painter.VM v) {
        float y = Painter.hero(c, w, v, "今日亮屏");
        y -= Painter.dp(6);
        Painter.hr(c, w, y);
        y += Painter.dp(16);

        // 视角切换：时间线 / 应用
        float sw = Painter.segment(c, Painter.dp(20), y, new String[]{"时间线", "应用"}, v.pm);
        float mid = Painter.dp(20) + sw / 2f;
        float top = y, bot = y + Painter.segmentHeight();
        Painter.hit(Painter.dp(20), top, mid, bot, "pm:0");
        Painter.hit(mid, top, Painter.dp(20) + sw, bot, "pm:1");
        y = bot + Painter.dp(24);

        return v.pm == 1 ? apps(c, w, y, v) : timeline(c, w, y, v);
    }

    // ------------------------------------------------------ 时间线
    static float timeline(Canvas c, float w, float y, Painter.VM v) {
        int n = v.sessions.size();
        String note = n == 0 ? "暂无记录" : n + " 段 · " + Painter.durShort(v.fgMs);

        Painter.text(c, "今天", Painter.dp(20), y, 17, Painter.FG, Painter.CJKB);
        float nx = Painter.dp(20) + Painter.width("今天", 17, Painter.CJKB) + Painter.dp(8);
        Painter.text(c, note, nx, y, 11, Painter.FAINT, Painter.CJK);

        // 连续使用 / 原始事件：轻量文字切换，放标题行右边
        float mw = Painter.miniSeg(c, w - Painter.dp(20), y,
                new String[]{"连续使用", "原始事件"}, v.mode);
        float mleft = w - Painter.dp(20) - mw;
        Painter.hit(mleft, y - Painter.dp(14), mleft + mw / 2f, y + Painter.dp(9), "seg:0");
        Painter.hit(mleft + mw / 2f, y - Painter.dp(14), w - Painter.dp(20), y + Painter.dp(9), "seg:1");
        y += Painter.dp(20);

        if (v.mode == 1) {
            if (v.raw.isEmpty()) {
                Painter.empty(c, w, y + Painter.dp(56), "今天还没有任何事件");
                return y + Painter.dp(90);
            }
            for (int i = 0; i < v.raw.size(); i++) {
                rawRow(c, w, y, v.raw.get(i), i == 0);
                y += Painter.dp(RAW_H);
            }
        } else if (n == 0) {
            Painter.empty(c, w, y + Painter.dp(56), "今天还没有可以展示的使用段");
            y += Painter.dp(90);
        } else {
            List<Painter.Session> ss = v.sessions;
            for (int i = ss.size() - 1; i >= 0; i--) {
                Painter.Session s = ss.get(i);
                sessionRow(c, w, y, s);
                y += Painter.dp(ROW_H);
                if (i > 0) {
                    long gap = s.start - ss.get(i - 1).end;
                    if (gap > 120000L) {
                        gapRow(c, w, y, gap);
                        y += Painter.dp(GAP_H);
                    }
                }
            }
        }

        String hint = v.mode == 1 ? "系统记录的原样事件，倒序排列" : "打开一次应用算一段，间隔超过 2 分钟会标出来";
        Painter.textC(c, hint, w / 2f, y + Painter.dp(26), 11, Painter.FAINT, Painter.CJK);
        return y + Painter.dp(56);
    }

    static void sessionRow(Canvas c, float w, float y, Painter.Session s) {
        float h = Painter.dp(ROW_H);
        if (s.ongoing) {
            Painter.rect(c, 0f, y, w, y + h, 0x1A5E6AD2);
            Painter.rect(c, 0f, y, Painter.dp(1.8f), y + h, Painter.ACC);
        }
        int tint = s.cat == null ? Painter.ACC : Cats.color(s.cat);
        Painter.icon(c, s.icon, Painter.dp(20), y + Painter.dp(16), Painter.dp(40), s.label, tint);

        String ds = Painter.durShort(s.durMs());
        if (s.ongoing) ds = "进行中";
        android.graphics.Typeface dtf = s.ongoing ? Painter.CJK : Painter.INTER;
        float durW = Painter.width(ds, 13, dtf);
        float labelMax = (w - Painter.dp(20) - durW - Painter.dp(10)) - Painter.dp(74);
        Painter.text(c, Painter.ellipsize(s.label, labelMax, 15, Painter.CJK),
                Painter.dp(74), y + Painter.dp(30), 15, Painter.FG, Painter.CJK);
        Painter.textR(c, ds, w - Painter.dp(20), y + Painter.dp(30), 13,
                s.ongoing ? Painter.ACC : Painter.MUTED, dtf);

        int rc = s.ongoing ? 0xFFB9BEF0 : Painter.FAINT;
        String times = Painter.hm(s.start) + " – " + (s.ongoing ? "" : Painter.hm(s.end));
        float rx = Painter.dp(74);
        rx += Painter.text(c, times, rx, y + Painter.dp(52), 11, rc, Painter.INTER);
        if (s.ongoing) rx += Painter.text(c, "现在", rx, y + Painter.dp(52), 11, rc, Painter.CJK);
        if (s.opens > 1) {
            Painter.text(c, " · 打开 " + s.opens + " 次", rx, y + Painter.dp(52), 11, rc, Painter.CJK);
        }
        Painter.hr(c, w, y + h);
    }

    static void gapRow(Canvas c, float w, float y, long gap) {
        float cy = y + Painter.dp(GAP_H) / 2f;
        Painter.rect(c, Painter.dp(38), y + Painter.dp(6), Painter.dp(39), y + Painter.dp(GAP_H - 6),
                Painter.BORDER);
        Painter.text(c, "空 " + Painter.durShort(gap), Painter.dp(74), cy + Painter.dp(4), 11,
                Painter.FAINT, Painter.CJK);
    }

    static void rawRow(Canvas c, float w, float y, Painter.Raw e, boolean live) {
        float h = Painter.dp(RAW_H);
        if (live) Painter.rect(c, 0f, y, w, y + h, 0x145E6AD2);
        float cx = Painter.dp(28), cy = y + h / 2f;
        String name, action = "";
        switch (e.type) {
            case Painter.T_SCREEN_ON:  Painter.glyphScreen(c, cx, cy, true);  name = "亮屏"; break;
            case Painter.T_SCREEN_OFF: Painter.glyphScreen(c, cx, cy, false); name = "息屏"; break;
            case Painter.T_UNLOCK:     Painter.glyphLock(c, cx, cy, true);    name = "解锁"; break;
            case Painter.T_LOCK:       Painter.glyphLock(c, cx, cy, false);   name = "锁屏"; break;
            case Painter.T_APP_OPEN:   Painter.glyphDot(c, cx, cy, Painter.ACC); name = e.label; action = "打开"; break;
            case Painter.T_APP_CLOSE:  Painter.glyphDot(c, cx, cy, 0xFF3A3D45); name = e.label; action = "关闭"; break;
            case Painter.T_BOOT:       Painter.glyphScreen(c, cx, cy, true);  name = "开机"; break;
            case Painter.T_SHUTDOWN:   Painter.glyphScreen(c, cx, cy, false); name = "关机"; break;
            default:                   Painter.glyphDot(c, cx, cy, Painter.FAINT); name = e.label; break;
        }
        Painter.text(c, Painter.hm(e.ts), Painter.dp(50), cy + Painter.dp(4.5f), 12,
                live ? 0xFFB9BEF0 : Painter.MUTED, Painter.INTER);
        float right = w - Painter.dp(20);
        String durs = e.durMs > 0 ? Painter.durShort(e.durMs) : "";
        if (durs.length() > 0) {
            right -= Painter.width(durs, 11, Painter.INTER) + Painter.dp(8);
        }
        float nameMax = right - Painter.dp(112)
                - (action.length() > 0 ? Painter.width(action, 13, Painter.CJK) + Painter.dp(5) : 0f);
        float x = Painter.dp(112);
        x += Painter.text(c, Painter.ellipsize(name, nameMax, 15, Painter.CJK),
                x, cy + Painter.dp(5), 15, Painter.FG, Painter.CJK);
        if (action.length() > 0) {
            Painter.text(c, action, x + Painter.dp(5), cy + Painter.dp(5), 13, Painter.MUTED, Painter.CJK);
        }
        if (durs.length() > 0) {
            Painter.textR(c, durs, w - Painter.dp(20), cy + Painter.dp(4),
                    11, Painter.MUTED, Painter.INTER);
        }
        if (!live) Painter.hr(c, w, y + h);
    }

    // ------------------------------------------------------ 应用
    static float apps(Canvas c, float w, float y, Painter.VM v) {
        long total = 0;
        for (Painter.App a : v.apps) total += a.ms;

        if (v.apps.isEmpty()) {
            Painter.sectionTitle(c, w, y, "应用", "暂无", Painter.FAINT);
            Painter.empty(c, w, y + Painter.dp(70), "今天还没有应用使用时长");
            return y + Painter.dp(110);
        }

        if (total > 0 && !v.cats.isEmpty()) {
            stack(c, w, y, v.cats, total);
            y += Painter.dp(20);
            y += legend(c, w, y, v.cats, total);
            y += Painter.dp(10);
        }

        Painter.sectionTitle(c, w, y, "应用",
                v.apps.size() + " 个 · 共 " + Painter.durShort(total), Painter.FAINT);
        y += Painter.dp(12);

        for (Painter.App a : v.apps) {
            Painter.hit(y, y + Painter.dp(ROW_H), "app:" + (a.pkg == null ? "" : a.pkg));
            appRow(c, w, y, a, total);
            y += Painter.dp(ROW_H);
        }
        Painter.textC(c, "点一个应用看详情", w / 2f, y + Painter.dp(26), 11, Painter.FAINT, Painter.CJK);
        return y + Painter.dp(56);
    }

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
            if (x + need > maxX) { x = Painter.dp(20); ly += lineH; }
            Painter.round(c, x, ly - Painter.dp(8), x + Painter.dp(7), ly - Painter.dp(1), 3.5f, ct.color);
            Painter.text(c, s, x + Painter.dp(11), ly, 11, Painter.MUTED, Painter.CJK);
            x += need + Painter.dp(13);
        }
        return ly - start + Painter.dp(22);
    }

    static void appRow(Canvas c, float w, float y, Painter.App a, long total) {
        float h = Painter.dp(ROW_H);
        Painter.icon(c, a.icon, Painter.dp(20), y + Painter.dp(14), Painter.dp(40), a.label,
                Cats.color(a.cat));

        String dur = Painter.durShort(a.ms);
        float durW = Painter.width(dur, 13, Painter.INTER);
        float labelMax = (w - Painter.dp(20) - durW - Painter.dp(10)) - Painter.dp(74);
        Painter.text(c, Painter.ellipsize(a.label, labelMax, 15, Painter.CJK),
                Painter.dp(74), y + Painter.dp(32), 15, Painter.FG, Painter.CJK);
        Painter.textR(c, dur, w - Painter.dp(20), y + Painter.dp(32), 13,
                Painter.MUTED, Painter.INTER);

        String sub = a.cat;
        if (total > 0) sub += " · " + Math.round(a.ms * 100.0 / total) + "%";
        if (a.opens > 1) sub += " · 打开 " + a.opens + " 次";
        Painter.text(c, Painter.ellipsize(sub, w - Painter.dp(94), 11, Painter.CJK),
                Painter.dp(74), y + Painter.dp(52), 11, Painter.FAINT, Painter.CJK);

        float bx = Painter.dp(74), bw = w - Painter.dp(20) - bx;
        Painter.round(c, bx, y + Painter.dp(58), bx + bw, y + Painter.dp(61), 1.5f, Painter.TRACK);
        float f = total > 0 ? (float) a.ms / total : 0;
        if (f < 0.02f) f = 0.02f;
        Painter.round(c, bx, y + Painter.dp(58), bx + bw * f, y + Painter.dp(61), 1.5f,
                Cats.color(a.cat));

        Painter.hr(c, w, y + h);
    }
}
