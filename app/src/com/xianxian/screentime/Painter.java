package com.xianxian.screentime;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 所有绘制都在这里，只依赖 android.graphics。
 * 这样同一份代码既能给手机上跑，也能在电脑上用 Java2D 渲染出预览图。
 */
public class Painter {

    public static final int BG = 0xFF08090A;
    public static final int S1 = 0xFF141516;
    public static final int S2 = 0xFF1C1D1F;
    public static final int FG = 0xFFF7F8F8;
    public static final int MUTED = 0xFF8A8F98;
    public static final int FAINT = 0xFF5C5F6A;
    public static final int DIV = 0xFF17191D;
    public static final int BORDER = 0xFF23252A;
    public static final int ACC = 0xFF5E6AD2;
    public static final int AMBER = 0xFFF2C94C;
    public static final int TRACK = 0xFF141518;

    // 事件类型（Data 里做别名引用）
    public static final int T_SCREEN_ON = 1;
    public static final int T_SCREEN_OFF = 2;
    public static final int T_UNLOCK = 3;
    public static final int T_LOCK = 4;
    public static final int T_APP_OPEN = 5;
    public static final int T_APP_CLOSE = 6;
    public static final int T_BOOT = 7;
    public static final int T_SHUTDOWN = 8;

    public static final int TAB_TIMELINE = 0;
    public static final int TAB_APPS = 1;

    public static float DEN = 3f;
    public static Typeface INTER;
    public static Typeface CJK = Typeface.DEFAULT;
    public static Typeface CJKB = Typeface.DEFAULT_BOLD;

    static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    static final SimpleDateFormat HM = new SimpleDateFormat("HH:mm", Locale.CHINA);

    // ------------------------------------------------------------ 数据模型
    public static class Ev {
        public int type;
        public long ts;
        public String label;
        public long durMs;
    }

    public static class App {
        public String label;
        public long ms;
        public Bitmap icon;
    }

    public static class Day {
        public String date;
        public String weekday;
        public int events;
        public long screenOnMs;
        public long aggMs;
    }

    public static class VM {
        public long screenOnMs;
        public long fgMs;
        public int unlocks;
        public int switches;
        public boolean[] minuteOn = new boolean[1440];
        public boolean[] minuteApp = new boolean[1440];
        public final List<Ev> events = new ArrayList<>();
        public final List<App> apps = new ArrayList<>();
        public int filter;   // 0 全部, 1 只看应用
        public int tab;
    }

    // ------------------------------------------------------------ 基础工具
    static float dp(float v) { return v * DEN; }

    public static String hm(long ts) { return HM.format(new Date(ts)); }
    public static String pad2(int v) { return v < 10 ? "0" + v : "" + v; }

    public static String durShort(long ms) {
        long m = ms / 60000L;
        if (m < 60) return m + "m";
        return (m / 60) + "h" + (m % 60) + "m";
    }

    static float text(Canvas c, String s, float x, float yb, float sp, int color, Typeface tf) {
        P.reset();
        P.setAntiAlias(true);
        P.setTypeface(tf);
        P.setTextSize(dp(sp));
        P.setColor(color);
        c.drawText(s, x, yb, P);
        return P.measureText(s);
    }

    static float width(String s, float sp, Typeface tf) {
        P.reset();
        P.setAntiAlias(true);
        P.setTypeface(tf);
        P.setTextSize(dp(sp));
        return P.measureText(s);
    }

    // -------------------------------------------------------------- 顶栏
    public static void header(Canvas c, float w, int tab, int filter) {
        P.reset();
        P.setColor(MUTED);
        P.setStrokeWidth(dp(1.4f));
        for (int i = 0; i < 3; i++) c.drawLine(dp(20), dp(22 + i * 5), dp(34), dp(22 + i * 5), P);

        text(c, "Terminator", dp(46), dp(30), 22, FG, CJKB);

        P.reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(dp(1.5f));
        P.setColor(MUTED);
        c.drawCircle(w - dp(62), dp(24), dp(5.5f), P);
        c.drawLine(w - dp(58), dp(28), w - dp(54), dp(32), P);

        P.setColor(filter == 0 ? MUTED : ACC);
        for (int i = 0; i < 3; i++) {
            float half = (14 - i * 4.5f) / 2f;
            c.drawLine(w - dp(24) - dp(half), dp(20 + i * 4.6f),
                       w - dp(24) + dp(half), dp(20 + i * 4.6f), P);
        }

        String[] tabs = {"时间线", "应用", "回溯"};
        float x = dp(20);
        for (int i = 0; i < tabs.length; i++) {
            boolean on = tab == i;
            float tw = text(c, tabs[i], x, dp(62), 14, on ? FG : MUTED, on ? CJKB : CJK);
            if (on) {
                P.reset();
                P.setColor(ACC);
                c.drawRoundRect(new RectF(x, dp(72), x + tw, dp(74.5f)), dp(1.2f), dp(1.2f), P);
            }
            x += tw + dp(24);
        }
        P.reset();
        P.setColor(BORDER);
        P.setStrokeWidth(dp(1));
        c.drawLine(0, dp(95), w, dp(95), P);
    }

    /** 顶栏 tab 的可点范围（返回 {left,right}），在 Android 端用于命中测试 */
    public static void tabBounds(Canvas c, float tabWidths0, float tabWidths1, float[] out) {
        out[0] = dp(20);
        out[1] = dp(20) + tabWidths0;
        out[2] = dp(20) + tabWidths0 + dp(24);
        out[3] = out[2] + tabWidths1;
    }

    // -------------------------------------------------------------- 权限页
    public static void permission(Canvas c, float w) {
        float cy = dp(180);
        text(c, "需要一项系统权限", dp(20), cy, 12, MUTED, CJK);
        text(c, "使用情况访问", dp(20), cy + dp(34), 24, FG, CJKB);
        String[] lines = {
                "屏幕时间不读你的内容，只读系统里记的事件：",
                "亮屏、息屏、解锁、哪个应用在前台。",
                "",
                "打开「使用情况访问」，在列表里找到「屏幕时间」，允许即可。"
        };
        float y = cy + dp(70);
        for (String s : lines) {
            if (s.length() > 0) text(c, s, dp(20), y, 13, MUTED, CJK);
            y += dp(22);
        }
        float bw = dp(112), bh = dp(40);
        RectF btn = new RectF(dp(20), y + dp(24), dp(20) + bw, y + dp(24) + bh);
        P.reset();
        P.setColor(ACC);
        c.drawRoundRect(btn, dp(8), dp(8), P);
        float tw = width("去开启", 14, CJKB);
        text(c, "去开启", btn.centerX() - tw / 2f, btn.centerY() + dp(5), 14, 0xFFFFFFFF, CJKB);
        text(c, "回来之后会自动刷新", dp(20), btn.bottom + dp(26), 12, FAINT, CJK);
    }

    public static float permissionButtonTop = 0;

    // -------------------------------------------------------------- 总览
    static void hero(Canvas c, float w, long ms, String label, String left, String right) {
        text(c, label, dp(20), dp(14), 11, MUTED, CJK);
        long m = ms / 60000L;
        String h = "" + (m / 60), mm = pad2((int) (m % 60));
        float x = dp(20);
        x += text(c, h, x, dp(64), 38, FG, INTER);
        x += text(c, " 小时 ", x, dp(64), 15, MUTED, CJK);
        x += text(c, mm, x, dp(64), 38, FG, INTER);
        x += text(c, " 分", x, dp(64), 15, MUTED, CJK);
        float tw = width(right, 12, CJK);
        text(c, right, w - dp(20) - tw, dp(64), 12, MUTED, CJK);
        text(c, left, dp(20), dp(88), 12, MUTED, CJK);
    }

    static void strip(Canvas c, float w, VM v) {
        float x0 = dp(20), x1 = w - dp(20);
        float gap = dp(2);
        int n = 24;
        float bw = (x1 - x0 - gap * (n - 1)) / n;
        float top = dp(104), h = dp(18);
        for (int i = 0; i < n; i++) {
            int onCnt = 0, appCnt = 0;
            for (int k = 0; k < 60; k++) {
                int mi = i * 60 + k;
                if (mi < 1440) {
                    if (v.minuteOn[mi]) onCnt++;
                    if (v.minuteApp[mi]) appCnt++;
                }
            }
            int color;
            if (appCnt >= 30) color = ACC;
            else if (onCnt >= 18) color = 0x735E6AD2;
            else color = TRACK;
            P.reset();
            P.setColor(color);
            float bx = x0 + i * (bw + gap);
            c.drawRoundRect(new RectF(bx, top, bx + bw, top + h), dp(2.5f), dp(2.5f), P);
        }
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE);
        float nx = x0 + (x1 - x0) * (nowMin / 1440f);
        if (nx < x0) nx = x0;
        if (nx > x1 + dp(2)) nx = x1 + dp(2);
        P.reset();
        P.setColor(FG);
        P.setStrokeWidth(dp(1.2f));
        c.drawLine(nx, top - dp(4), nx, top + h + dp(5), P);
        String[] marks = {"00", "06", "12", "18"};
        int[] hrs = {0, 6, 12, 18};
        for (int i = 0; i < 4; i++) {
            text(c, marks[i], x0 + (bw + gap) * hrs[i], top + dp(30), 10, FAINT, INTER);
        }
        float nw = width("现在", 10, CJK);
        text(c, "现在", x1 - nw, top + dp(30), 10, MUTED, CJK);
    }

    // -------------------------------------------------------------- 时间线
    public static void timeline(Canvas c, float w, VM v) {
        hero(c, w, v.screenOnMs, "今日亮屏",
                v.unlocks + " 次解锁 · " + v.switches + " 次切换", "");
        strip(c, w, v);

        text(c, "今天", dp(20), dp(172), 17, FG, CJKB);
        float cx = dp(20) + width("今天", 17, CJKB) + dp(8);
        cx += text(c, "" + v.events.size(), cx, dp(172), 11, MUTED, INTER);
        text(c, v.filter == 1 ? " 条应用事件" : " 条事件", cx, dp(172), 11, MUTED, CJK);
        P.reset(); P.setColor(DIV); c.drawRect(0f, dp(185), w, dp(186), P);

        float y = dp(186);
        for (int i = 0; i < v.events.size(); i++) {
            eventRow(c, w, y, v.events.get(i), i == 0);
            y += dp(44);
        }
        if (v.events.isEmpty()) {
            String empty = "今天还没有任何记录";
            text(c, empty, w / 2f - width(empty, 13, CJK) / 2f, y + dp(70), 13, FAINT, CJK);
        }
        String hint = "每 60 秒自动刷新";
        text(c, hint, w / 2f - width(hint, 11, CJK) / 2f, y + dp(28), 11, FAINT, CJK);
    }

    static void eventRow(Canvas c, float w, float y, Ev e, boolean live) {
        float h = dp(44);
        if (live) {
            P.reset();
            P.setColor(0x1A5E6AD2);
            c.drawRect(0f, y, w, y + h, P);
            P.reset();
            P.setColor(ACC);
            c.drawRect(0f, y, dp(1.8f), y + h, P);
        }
        float cx = dp(28), cy = y + h / 2f;
        String name = "", action = "";
        switch (e.type) {
            case T_SCREEN_ON: glyphScreen(c, cx, cy, true); name = "亮屏"; break;
            case T_SCREEN_OFF: glyphScreen(c, cx, cy, false); name = "息屏"; break;
            case T_UNLOCK: glyphLock(c, cx, cy, true); name = "解锁"; break;
            case T_LOCK: glyphLock(c, cx, cy, false); name = "锁屏"; break;
            case T_APP_OPEN: glyphAppOpen(c, cx, cy); name = e.label; action = "打开"; break;
            case T_APP_CLOSE: glyphAppClose(c, cx, cy); name = e.label; action = "关闭"; break;
            case T_BOOT: glyphScreen(c, cx, cy, true); name = "开机"; break;
            case T_SHUTDOWN: glyphScreen(c, cx, cy, false); name = "关机"; break;
            default: glyphScreen(c, cx, cy, false); name = e.label; break;
        }
        text(c, hm(e.ts), dp(48), cy + dp(4.5f), 12, live ? 0xFFB9BEF0 : MUTED, INTER);
        float x = dp(96);
        x += text(c, name, x, cy + dp(5), 15, FG, CJK);
        if (action.length() > 0) text(c, action, x + dp(5), cy + dp(5), 13, MUTED, CJK);
        if (e.durMs > 0) {
            String ds = durShort(e.durMs);
            float dw = width(ds, 11, INTER);
            text(c, ds, w - dp(20) - dw, cy + dp(4), 11, MUTED, INTER);
        }
        if (!live) {
            P.reset();
            P.setColor(DIV);
            c.drawRect(0f, y + h, w, y + h + dp(1), P);
        }
    }

    // -------------------------------------------------------------- 应用
    public static void apps(Canvas c, float w, VM v) {
        hero(c, w, v.screenOnMs, "今日亮屏",
                "共 " + v.apps.size() + " 个应用", "占亮屏 " + pct(v.fgMs, v.screenOnMs));
        P.reset(); P.setColor(DIV); c.drawRect(0f, dp(100), w, dp(101), P);

        text(c, "应用", dp(20), dp(130), 17, FG, CJKB);
        float ax = dp(20) + width("应用", 17, CJKB) + dp(8);
        ax += text(c, "" + v.apps.size(), ax, dp(130), 11, MUTED, INTER);
        text(c, " 个", ax, dp(130), 11, MUTED, CJK);
        P.reset(); P.setColor(DIV); c.drawRect(0f, dp(147), w, dp(148), P);

        long max = 1;
        for (App a : v.apps) if (a.ms > max) max = a.ms;
        float y = dp(148);
        for (App a : v.apps) {
            appRow(c, w, y, a, max);
            y += dp(52);
        }
        if (v.apps.isEmpty()) {
            String empty = "今天还没有应用时长";
            text(c, empty, w / 2f - width(empty, 13, CJK) / 2f, y + dp(70), 13, FAINT, CJK);
        }
        String hint = "按今日累计排序";
        text(c, hint, w / 2f - width(hint, 11, CJK) / 2f, y + dp(28), 11, FAINT, CJK);
    }

    static void appRow(Canvas c, float w, float y, App a, long max) {
        float h = dp(52);
        P.reset();
        if (a.icon != null) {
            c.drawBitmap(a.icon, null, new RectF(dp(16), y + dp(14), dp(42), y + dp(40)), P);
        } else {
            P.setColor(S2);
            c.drawRoundRect(new RectF(dp(16), y + dp(14), dp(42), y + dp(40)), dp(7), dp(7), P);
        }
        text(c, a.label, dp(50), y + dp(22), 15, FG, CJK);
        String ds = durShort(a.ms);
        float dw = width(ds, 12, INTER);
        text(c, ds, w - dp(20) - dw, y + dp(22), 12, MUTED, INTER);
        P.reset();
        P.setColor(TRACK);
        c.drawRoundRect(new RectF(dp(50), y + dp(34), w - dp(20), y + dp(37)), dp(1.5f), dp(1.5f), P);
        P.setColor(ACC);
        float frac = Math.max(0.02f, (float) a.ms / (float) max);
        c.drawRoundRect(new RectF(dp(50), y + dp(34), dp(50) + (w - dp(70)) * frac, y + dp(37)),
                dp(1.5f), dp(1.5f), P);
        P.reset();
        P.setColor(DIV);
        c.drawRect(0f, y + h, w, y + h + dp(1), P);
    }

    public static String pct(long a, long b) {
        if (b <= 0) return "0%";
        return Math.round(a * 100.0 / b) + "%";
    }

    // -------------------------------------------------------------- 回溯
    public static void probe(Canvas c, float w, java.util.List<Day> days, java.util.List<String> head) {
        text(c, "本地存档", dp(20), dp(28), 17, FG, CJKB);
        float dy = dp(54);
        if (head != null) {
            for (String s : head) {
                text(c, s, dp(20), dy, 12, MUTED, CJK);
                dy += dp(20);
            }
        }
        P.reset(); P.setColor(DIV); c.drawRect(0f, dy + dp(4), w, dy + dp(5), P);

        float y = dy + dp(5);
        for (Day d : days) {
            float cy = y + dp(22);
            float x = dp(20);
            x += text(c, d.date, x, cy + dp(5), 15, FG, CJK);
            text(c, d.weekday, x + dp(6), cy + dp(4), 12, MUTED, CJK);

            // 第一行：事件
            String l1 = d.events > 0 ? d.events + " 条事件" : "无事件";
            float w1 = width(l1, 12, INTER);
            text(c, l1, w - dp(20) - w1, cy + dp(4), 12, d.events > 0 ? MUTED : FAINT, INTER);
            // 第二行：聚合统计里的前台时长
            String l2 = d.aggMs > 0 ? "聚合 " + durShort(d.aggMs) : "无聚合数据";
            float w2 = width(l2, 11, INTER);
            text(c, l2, w - dp(20) - w2, cy + dp(24), 11, d.aggMs > 0 ? 0xFF8A8F98 : FAINT, INTER);
            if (d.screenOnMs > 0) {
                String l3 = "亮屏 " + durShort(d.screenOnMs);
                text(c, l3, dp(20) + width(d.date, 15, CJK) + dp(6), cy + dp(24), 11, FAINT, CJK);
            }
            P.reset(); P.setColor(DIV);
            c.drawRect(0f, y + dp(52), w, y + dp(53), P);
            y += dp(52);
        }
    }

    // -------------------------------------------------------------- 图形
    static void glyphScreen(Canvas c, float cx, float cy, boolean on) {
        P.reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(dp(1.4f));
        P.setColor(on ? ACC : 0xFF3A3D45);
        c.drawRoundRect(new RectF(cx - dp(5.5f), cy - dp(7.5f), cx + dp(5.5f), cy + dp(7.5f)),
                dp(2.5f), dp(2.5f), P);
        if (on) {
            P.setStyle(Paint.Style.FILL);
            P.setColor(ACC);
            c.drawRoundRect(new RectF(cx - dp(1.5f), cy - dp(2), cx + dp(1.5f), cy + dp(2)),
                    dp(1), dp(1), P);
        }
    }

    static void glyphLock(Canvas c, float cx, float cy, boolean open) {
        P.reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(dp(1.4f));
        P.setColor(open ? ACC : 0xFF3A3D45);
        c.drawRoundRect(new RectF(cx - dp(5), cy - dp(1.5f), cx + dp(5), cy + dp(6.5f)),
                dp(2.2f), dp(2.2f), P);
        c.drawArc(new RectF(cx - dp(3.2f), cy - dp(8f), cx + dp(3.2f), cy - dp(1.5f)),
                180, 180, false, P);
        if (open) {
            P.setStyle(Paint.Style.FILL);
            c.drawRoundRect(new RectF(cx - dp(2.8f), cy + dp(1.6f), cx + dp(2.8f), cy + dp(3.4f)),
                    dp(0.9f), dp(0.9f), P);
        }
    }

    static void glyphAppOpen(Canvas c, float cx, float cy) {
        RectF r = new RectF(cx - dp(7), cy - dp(7), cx + dp(7), cy + dp(7));
        P.reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(dp(1.4f));
        P.setColor(AMBER);
        c.drawOval(r, P);
        P.setStyle(Paint.Style.FILL);
        c.drawArc(r, 90, 180, true, P);
    }

    static void glyphAppClose(Canvas c, float cx, float cy) {
        P.reset();
        P.setStyle(Paint.Style.FILL);
        P.setColor(0xFF33363E);
        c.drawCircle(cx, cy, dp(7), P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(dp(1.4f));
        P.setColor(0xFF6B6E78);
        Path p = new Path();
        p.moveTo(cx - dp(3), cy);
        p.lineTo(cx - dp(1), cy + dp(2.5f));
        p.lineTo(cx + dp(3), cy - dp(2.5f));
        c.drawPath(p, P);
    }
}
