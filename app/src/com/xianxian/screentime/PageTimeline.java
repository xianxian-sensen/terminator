package com.xianxian.screentime;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.List;

/**
 * 时间线：默认按「一段连续使用」展示，不再是打开/关闭各占一行。
 * 右上角分段控件可以切回原始事件流，想看开屏/息屏/解锁的原始记录就切过去。
 */
public class PageTimeline {

    static final float ROW_H = 72f;
    static final float GAP_H = 30f;
    static final float RAW_H = 46f;
    static final float LIST_TOP = 250f;
    static final float SEG_Y = 204f;

    public static float draw(Canvas c, float w, Painter.VM v) {
        float y = Painter.hero(c, w, v, "今日亮屏");
        y -= Painter.dp(6);
        Painter.hr(c, w, y);
        y += Painter.dp(30);

        // 段数
        int n = v.sessions.size();
        String note = n == 0 ? "暂无记录" : n + " 段 · " + Painter.durShort(v.fgMs);
        Painter.sectionTitle(c, w, y, "今天", note, Painter.FAINT);

        // 分段控件
        float segW = Painter.segment(c, Painter.dp(20), Painter.dp(SEG_Y),
                new String[]{"连续使用", "原始事件"}, v.mode);
        float segTop = Painter.dp(SEG_Y), segBot = segTop + Painter.segmentHeight();
        float mid = Painter.dp(20) + segW / 2f;
        Painter.hit(Painter.dp(20), segTop, mid, segBot, "seg:0");
        Painter.hit(mid, segTop, Painter.dp(20) + segW, segBot, "seg:1");

        float top = Painter.dp(LIST_TOP);
        float cy = top;

        if (v.mode == 1) {
            cy = drawRaw(c, w, cy, v);
        } else if (n == 0) {
            Painter.empty(c, w, cy + Painter.dp(60), "今天还没有可以展示的使用段");
            cy += Painter.dp(90);
        } else {
            cy = drawSessions(c, w, cy, v);
        }

        String hint = v.mode == 1 ? "系统记录的原样事件，倒序排列" : "打开一次应用算一段，间隔超过 2 分钟会标出来";
        Painter.textC(c, hint, w / 2f, cy + Painter.dp(26), 11, Painter.FAINT, Painter.CJK);
        return cy + Painter.dp(56);
    }

    // ------------------------------------------------------ 连续使用
    static float drawSessions(Canvas c, float w, float y, Painter.VM v) {
        List<Painter.Session> ss = v.sessions;
        for (int i = ss.size() - 1; i >= 0; i--) {
            Painter.Session s = ss.get(i);
            sessionRow(c, w, y, s);
            y += Painter.dp(ROW_H);

            // 和更早一段之间的空档
            if (i > 0) {
                Painter.Session prev = ss.get(i - 1);
                long gap = s.start - prev.end;
                if (gap > 120000L) {
                    gapRow(c, w, y, gap);
                    y += Painter.dp(GAP_H);
                }
            }
        }
        return y;
    }

    static void sessionRow(Canvas c, float w, float y, Painter.Session s) {
        float h = Painter.dp(ROW_H);
        if (s.ongoing) {
            Painter.rect(c, 0f, y, w, y + h, 0x1A5E6AD2);
            Painter.rect(c, 0f, y, Painter.dp(1.8f), y + h, Painter.ACC);
        }
        int tint = s.cat == null ? Painter.ACC : Cats.color(s.cat);
        Painter.icon(c, s.icon, Painter.dp(20), y + Painter.dp(16), Painter.dp(40),
                s.label, tint);

        Painter.text(c, s.label, Painter.dp(74), y + Painter.dp(30), 15, Painter.FG, Painter.CJK);

        String ds = Painter.durShort(s.durMs());
        if (s.ongoing) ds = "进行中";
        Painter.textR(c, ds, w - Painter.dp(20), y + Painter.dp(30), 13,
                s.ongoing ? Painter.ACC : Painter.MUTED,
                s.ongoing ? Painter.CJK : Painter.INTER);

        // 数字用 Inter（等宽、紧凑），中文部分换 CJK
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
        Painter.text(c, "空 " + Painter.durShort(gap), Painter.dp(70), cy + Painter.dp(4), 11,
                Painter.FAINT, Painter.CJK);
    }

    // ------------------------------------------------------ 原始事件
    static float drawRaw(Canvas c, float w, float y, Painter.VM v) {
        int n = v.raw.size();
        if (n == 0) {
            Painter.empty(c, w, y + Painter.dp(60), "今天还没有任何事件");
            return y + Painter.dp(90);
        }
        for (int i = 0; i < n; i++) {
            rawRow(c, w, y, v.raw.get(i), i == 0);
            y += Painter.dp(RAW_H);
        }
        return y;
    }

    static void rawRow(Canvas c, float w, float y, Painter.Raw e, boolean live) {
        float h = Painter.dp(RAW_H);
        if (live) {
            Painter.rect(c, 0f, y, w, y + h, 0x145E6AD2);
        }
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
        float x = Painter.dp(100);
        x += Painter.text(c, name, x, cy + Painter.dp(5), 15, Painter.FG, Painter.CJK);
        if (action.length() > 0) {
            Painter.text(c, action, x + Painter.dp(5), cy + Painter.dp(5), 13, Painter.MUTED, Painter.CJK);
        }
        if (e.durMs > 0) {
            Painter.textR(c, Painter.durShort(e.durMs), w - Painter.dp(20), cy + Painter.dp(4),
                    11, Painter.MUTED, Painter.INTER);
        }
        if (!live) Painter.hr(c, w, y + h);
    }
}
