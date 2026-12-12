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
 * 共用底座：颜色、字体、模型、顶栏、图形小件。
 * 具体页面：PageToday（今天）/ PageHistory（历史）/ PageAppDetail / PageSettings。
 *
 * 只依赖 android.graphics，所以同一份代码能在电脑上用 Java2D 渲染预览图。
 * 注意：这里不能用 Canvas.save/restore/clipRect/translate（桌面垫片不支持）。
 */
public class Painter {

    // ------------------------------------------------------------ 颜色
    public static final int BG = 0xFF08090A;
    public static final int S1 = 0xFF141516;
    public static final int S2 = 0xFF1C1D1F;
    public static final int FG = 0xFFF7F8F8;
    public static final int MUTED = 0xFF8A8F98;
    public static final int FAINT = 0xFF6B6F7B;
    public static final int DIV = 0xFF17191D;
    public static final int BORDER = 0xFF23252A;
    public static final int ACC = 0xFF5E6AD2;
    public static final int AMBER = 0xFFF2C94C;
    public static final int RED = 0xFFEB5757;
    public static final int GREEN = 0xFF4FB286;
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

    // 页面：只有两页 + 设置
    public static final int TAB_TODAY = 0;
    public static final int TAB_HISTORY = 1;
    public static final int TAB_SETTINGS = 2;

    public static final String[] TAB_NAMES = {"今天", "历史"};

    public static final float HEADER_H = 100f;

    public static float DEN = 3f;
    public static Typeface INTER;
    public static Typeface CJK = Typeface.DEFAULT;
    public static Typeface CJKB = Typeface.DEFAULT_BOLD;

    static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    // 点击命中区：每次 draw 前清空，各页面往里登记
    public static final ArrayList<float[]> HIT_RECTS = new ArrayList<>();
    public static final ArrayList<String> HIT_KEYS = new ArrayList<>();

    public static void hitReset() {
        HIT_RECTS.clear();
        HIT_KEYS.clear();
    }

    public static void hit(float top, float bottom, String key) {
        hit(0f, top, Float.MAX_VALUE, bottom, key);
    }

    public static void hit(float left, float top, float right, float bottom, String key) {
        HIT_RECTS.add(new float[]{left, top, right, bottom});
        HIT_KEYS.add(key);
    }

    /** 在内容坐标 (x, y) 处命中的 key，没有就 null */
    public static String hitAt(float x, float y) {
        for (int i = HIT_RECTS.size() - 1; i >= 0; i--) {
            float[] r = HIT_RECTS.get(i);
            if (y >= r[1] && y < r[3] && x >= r[0] && x < r[2]) return HIT_KEYS.get(i);
        }
        return null;
    }

    static final SimpleDateFormat HM = new SimpleDateFormat("HH:mm", Locale.CHINA);
    static final SimpleDateFormat HMS = new SimpleDateFormat("HH:mm:ss", Locale.CHINA);

    /** 时间显示是否精确到秒 */
    public static boolean SECONDS = true;

    // ------------------------------------------------------------ 模型
    /** 一段连续的前台使用：打开 → 关闭/切走/息屏 */
    public static class Session {
        public long start, end;
        public String pkg;
        public String label;
        public Bitmap icon;
        public String cat;
        public int opens;      // 这段时间里打开了几次
        public boolean ongoing;
        public long durMs() { return Math.max(0, end - start); }
    }

    public static class App {
        public String pkg;
        public String label;
        public String cat;
        public long ms;
        public Bitmap icon;
        public boolean[] minutes;
        public int opens;
        public float share;    // 占今日应用总时长
    }

    public static class Day {
        public String date;        // M月d日
        public String weekday;     // 周二
        public int dayOfMonth;
        public long screenOnMs;
        public int unlocks;
        public boolean today;
        public boolean hasData;
    }

    public static class CatTotal {
        public String name;
        public long ms;
        public int color;
    }

    /** 原始事件（时间线的「原始事件」模式用） */
    public static class Raw {
        public int type;
        public long ts;
        public String label;
        public long durMs;
    }

    public static class VM {
        public long screenOnMs;
        public long fgMs;
        public int unlocks;
        public int switches;
        public boolean[] minuteOn = new boolean[1440];
        public final List<Session> sessions = new ArrayList<>();
        public final List<App> apps = new ArrayList<>();
        public final List<CatTotal> cats = new ArrayList<>();
        public final List<Raw> raw = new ArrayList<>();    // 倒序
        public final List<Day> days = new ArrayList<>();   // 老 → 新，最后一个是今天
        public int tab;
        public int pm;                // 今天页：0 时间线，1 应用
        public int mode;              // 时间线里：0 连续使用，1 原始事件
        public int limitMin;          // 每日上限分钟，0 = 没设
        public String hint;           // 空状态提示
    }

    // ------------------------------------------------------------ 基础工具
    public static float dp(float v) { return v * DEN; }

    public static String hm(long ts) { return (SECONDS ? HMS : HM).format(new Date(ts)); }
    public static String pad2(int v) { return v < 10 ? "0" + v : "" + v; }

    public static String durShort(long ms) {
        long s = Math.round(ms / 1000.0);
        if (s < 60) return s + "s";
        long m = s / 60;
        if (m < 60) return m + "m";
        long h = m / 60, r = m % 60;
        return r == 0 ? h + "h" : h + "h" + r + "m";
    }

    /** 大号时长："5 小时 12 分" 拆成三段供 hero 混排 */
    /** 拆成 {小时, 分钟}：不满一小时小时位留空，免得打出「0 小时 45 分」 */
    public static String[] durLong(long ms) {
        long m = Math.max(0, ms) / 60000L;
        if (m < 60) return new String[]{"", "" + m};
        return new String[]{"" + (m / 60), pad2((int) (m % 60))};
    }

    /** 太长就加省略号，别硬切也别压到右边的内容上 */
    public static String ellipsize(String s, float maxW, float sp, Typeface tf) {
        if (s == null || s.length() == 0) return "";
        if (maxW <= 0) return "";
        if (width(s, sp, tf) <= maxW) return s;
        String ell = "…";
        float ew = width(ell, sp, tf);
        int n = s.length();
        while (n > 0 && width(s.substring(0, n), sp, tf) + ew > maxW) n--;
        return n > 0 ? s.substring(0, n) + ell : ell;
    }

    /** 按 key 找命中矩形，给按压反馈用 */
    public static float[] hitRect(String key) {
        if (key == null) return null;
        for (int i = HIT_KEYS.size() - 1; i >= 0; i--) {
            if (key.equals(HIT_KEYS.get(i))) return HIT_RECTS.get(i);
        }
        return null;
    }

    public static String pct(long a, long b) {
        if (b <= 0) return "0%";
        return Math.round(a * 100.0 / b) + "%";
    }

    public static int mix(int c1, int c2, float f) {
        if (f < 0) f = 0;
        if (f > 1) f = 1;
        int a1 = (c1 >>> 24) & 255, r1 = (c1 >> 16) & 255, g1 = (c1 >> 8) & 255, b1 = c1 & 255;
        int a2 = (c2 >>> 24) & 255, r2 = (c2 >> 16) & 255, g2 = (c2 >> 8) & 255, b2 = c2 & 255;
        return (((int) (a1 + (a2 - a1) * f)) << 24)
                | (((int) (r1 + (r2 - r1) * f)) << 16)
                | (((int) (g1 + (g2 - g1) * f)) << 8)
                | ((int) (b1 + (b2 - b1) * f));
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

    /** 右对齐：right 是右边缘 */
    static float textR(Canvas c, String s, float right, float yb, float sp, int color, Typeface tf) {
        float wd = width(s, sp, tf);
        text(c, s, right - wd, yb, sp, color, tf);
        return wd;
    }

    /** 居中 */
    static void textC(Canvas c, String s, float cx, float yb, float sp, int color, Typeface tf) {
        float wd = width(s, sp, tf);
        text(c, s, cx - wd / 2f, yb, sp, color, tf);
    }

    static float width(String s, float sp, Typeface tf) {
        P.reset();
        P.setAntiAlias(true);
        P.setTypeface(tf);
        P.setTextSize(dp(sp));
        return P.measureText(s);
    }

    static void rect(Canvas c, float l, float t, float r, float b, int color) {
        P.reset();
        P.setColor(color);
        c.drawRect(l, t, r, b, P);
    }

    static void round(Canvas c, float l, float t, float r, float b, float rad, int color) {
        P.reset();
        P.setColor(color);
        c.drawRoundRect(new RectF(l, t, r, b), dp(rad), dp(rad), P);
    }

    static void line(Canvas c, float x1, float y1, float x2, float y2, float sw, int color) {
        P.reset();
        P.setColor(color);
        P.setStrokeWidth(dp(sw));
        c.drawLine(x1, y1, x2, y2, P);
    }

    /** 横向分隔线（1px） */
    static void hr(Canvas c, float w, float y) {
        rect(c, 0f, y, w, y + dp(1), DIV);
    }

    /** 页首小标题：左边标题，右边附注 */
    static void sectionTitle(Canvas c, float w, float y, String title, String note, int noteColor) {
        text(c, title, dp(20), y, 17, FG, CJKB);
        if (note != null && note.length() > 0) textR(c, note, w - dp(20), y - dp(1), 11, noteColor, CJK);
    }

    // ------------------------------------------------------------ 顶栏
    public static void header(Canvas c, float w, int tab) {
        // 标题
        text(c, "Terminator", dp(20), dp(35), 21, FG, CJKB);

        // 齿轮
        float gx = w - dp(30), gy = dp(26);
        P.reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(dp(1.6f));
        P.setColor(tab == TAB_SETTINGS ? ACC : MUTED);
        c.drawCircle(gx, gy, dp(5.6f), P);
        P.setStrokeWidth(dp(2.2f));
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8.0 + Math.PI / 8.0;
            float c1 = (float) Math.cos(a), s1 = (float) Math.sin(a);
            c.drawLine(gx + c1 * dp(6.2f), gy + s1 * dp(6.2f),
                    gx + c1 * dp(8.0f), gy + s1 * dp(8.0f), P);
        }
        P.setStyle(Paint.Style.FILL);
        c.drawCircle(gx, gy, dp(1.9f), P);

        // tabs
        float x = dp(20);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            boolean on = tab == i;
            float tw = text(c, TAB_NAMES[i], x, dp(68), 14, on ? FG : MUTED, on ? CJKB : CJK);
            if (on) {
                round(c, x, dp(75), x + tw, dp(77.5f), 1.2f, ACC);
            }
            x += tw + dp(26);
        }
        // 今天是几号
        java.util.Calendar nc = java.util.Calendar.getInstance();
        String[] wdn = {"日", "一", "二", "三", "四", "五", "六"};
        SimpleDateFormat dfDay = new SimpleDateFormat("M月d日", Locale.CHINA);
        textR(c, dfDay.format(new Date()) + " 周" + wdn[nc.get(java.util.Calendar.DAY_OF_WEEK) - 1],
                w - dp(20), dp(68), 11, FAINT, CJK);
        hr(c, w, dp(HEADER_H - 1));
    }

    /** 详情页顶栏：返回箭头 + 标题 */
    public static void headerDetail(Canvas c, float w, String title) {
        P.reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(dp(1.8f));
        P.setColor(MUTED);
        c.drawLine(dp(30), dp(20), dp(22), dp(26), P);
        c.drawLine(dp(22), dp(26), dp(30), dp(32), P);

        String t = title == null ? "" : title;
        float maxW = w - dp(80);
        float tw = width(t, 18, CJKB);
        if (tw > maxW) {
            int n = t.length();
            while (n > 1 && width(t.substring(0, n) + "…", 18, CJKB) > maxW) n--;
            t = t.substring(0, n) + "…";
        }
        text(c, t, dp(46), dp(32), 18, FG, CJKB);
        hr(c, w, dp(HEADER_H - 1));
    }

    /** 返回箭头的可点矩形 */
    public static RectF backHit() {
        return new RectF(0f, 0f, dp(48), dp(52));
    }

    /** 设置齿轮的可点矩形 */
    public static RectF gearHit(float w) {
        return new RectF(w - dp(44), 0, w - dp(16), dp(44));
    }

    // ------------------------------------------------------------ 总览（hero + 24h 条）
    /** 返回占用的高度 */
    public static float hero(Canvas c, float w, VM v, String label) {
        text(c, label, dp(20), dp(20), 11, MUTED, CJK);
        String[] d = durLong(v.screenOnMs);
        float x = dp(20);
        if (d[0].length() > 0) {
            x += text(c, d[0], x, dp(72), 40, FG, INTER);
            x += text(c, " 小时 ", x, dp(72), 15, MUTED, CJK);
        }
        x += text(c, d[1], x, dp(72), 40, FG, INTER);
        x += text(c, " 分", x, dp(72), 15, MUTED, CJK);

        // 右上角：超时提示或占比
        if (v.limitMin > 0) {
            long limMs = v.limitMin * 60000L;
            boolean over = v.screenOnMs > limMs;
            String s = over ? "超 " + durShort(v.screenOnMs - limMs) : "上限 " + durShort(limMs);
            textR(c, s, w - dp(20), dp(34), 12, over ? AMBER : FAINT, CJK);
            // 进度条
            float bw = dp(84);
            round(c, w - dp(20) - bw, dp(46), w - dp(20), dp(50), 2f, TRACK);
            float f = Math.min(1f, (float) v.screenOnMs / (float) limMs);
            round(c, w - dp(20) - bw, dp(46), w - dp(20) - bw + bw * f, dp(50), 2f,
                    over ? AMBER : ACC);
        }

        String left = v.unlocks + " 次解锁 · " + v.switches + " 次切换";
        if (v.fgMs > 0) left += " · 应用占亮屏 " + pct(v.fgMs, v.screenOnMs);
        text(c, left, dp(20), dp(94), 12, MUTED, CJK);

        strip(c, w, v);
        return dp(158);
    }

    public static final float STRIP_TOP = 108f;

    static void strip(Canvas c, float w, VM v) {
        float x0 = dp(20), x1 = w - dp(20);
        float gap = dp(2);
        int n = 24;
        float bw = (x1 - x0 - gap * (n - 1)) / n;
        float top = dp(STRIP_TOP), h = dp(20);
        for (int i = 0; i < n; i++) {
            int onCnt = 0;
            for (int k = 0; k < 60; k++) {
                int mi = i * 60 + k;
                if (mi < 1440 && v.minuteOn[mi]) onCnt++;
            }
            int color;
            if (onCnt >= 50) color = ACC;
            else if (onCnt >= 30) color = 0xB35E6AD2;
            else if (onCnt > 0) color = 0x595E6AD2;
            else color = TRACK;
            round(c, x0 + i * (bw + gap), top, x0 + i * (bw + gap) + bw, top + h, 2.5f, color);
        }
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE);
        float nx = x0 + (x1 - x0) * (nowMin / 1440f);
        if (nx < x0) nx = x0;
        if (nx > x1) nx = x1;
        rect(c, nx - dp(0.5f), top - dp(4), nx + dp(0.5f), top + h + dp(4), FG);
        String[] marks = {"00", "06", "12", "18"};
        int[] hrs = {0, 6, 12, 18};
        for (int i = 0; i < 4; i++) {
            text(c, marks[i], x0 + (bw + gap) * hrs[i], top + h + dp(14), 10, FAINT, INTER);
        }
        textR(c, "现在", x1, top + h + dp(14), 10, MUTED, CJK);
    }

    // ------------------------------------------------------------ 小件
    /** 应用图标：有图就画，没有就画圆角底色块 + 名字首字 */
    static void icon(Canvas c, Bitmap bmp, float left, float top, float size, String label, int tint) {
        if (bmp != null) {
            P.reset();
            c.drawBitmap(bmp, null, new RectF(left, top, left + size, top + size), P);
            return;
        }
        float rad = (size / DEN) * 0.22f;
        round(c, left, top, left + size, top + size, rad, mix(S2, tint, 0.30f));
        if (label != null && label.length() > 0) {
            String ch = label.substring(0, 1);
            float sp = size / DEN * 0.44f;
            float wd = width(ch, sp, CJKB);
            text(c, ch, left + size / 2f - wd / 2f, top + size / 2f + size * 0.16f,
                    sp, 0xFFEDEEF2, CJKB);
        }
    }

    /** 分段控件（会话 / 原始；按时长 / 按分类） */
    public static float segment(Canvas c, float x, float y, String[] items, int sel) {
        float padH = dp(12), h = dp(28), gap = dp(3);
        float total = gap * 2;
        float[] ws = new float[items.length];
        for (int i = 0; i < items.length; i++) {
            ws[i] = width(items[i], 12, CJK);
            total += ws[i] + padH * 2;
        }
        round(c, x, y, x + total, y + h, 14, S1);
        float cx = x + gap;
        for (int i = 0; i < items.length; i++) {
            boolean on = i == sel;
            if (on) round(c, cx, y + gap, cx + ws[i] + padH * 2, y + h - gap, 11, S2);
            textC(c, items[i], cx + padH + ws[i] / 2f, y + h / 2f + dp(4), 12,
                    on ? FG : MUTED, on ? CJKB : CJK);
            cx += ws[i] + padH * 2 + gap;
        }
        return total;
    }

    public static float segmentHeight() { return dp(28); }

    /** 右对齐的文字切换，比药丸轻，用在二级切换上 */
    public static float miniSeg(Canvas c, float right, float y, String[] items, int sel) {
        float gap = dp(16);
        float total = 0;
        for (int i = 0; i < items.length; i++) {
            total += width(items[i], 11, sel == i ? CJKB : CJK);
        }
        total += gap * (items.length - 1);
        float x = right - total;
        for (int i = 0; i < items.length; i++) {
            boolean on = i == sel;
            float tw = text(c, items[i], x, y, 11, on ? FG : FAINT, on ? CJKB : CJK);
            if (on) round(c, x, y + dp(5), x + tw, y + dp(6.6f), 1f, ACC);
            x += tw + gap;
        }
        return total;
    }

    // ------------------------------------------------------------ 图形小件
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
        P.setColor(open ? MUTED : 0xFF3A3D45);
        c.drawRoundRect(new RectF(cx - dp(4.5f), cy - dp(1), cx + dp(4.5f), cy + dp(6)),
                dp(2.2f), dp(2.2f), P);
        c.drawArc(new RectF(cx - dp(3), cy - dp(7f), cx + dp(3), cy - dp(1)), 180, 180, false, P);
    }

    static void glyphDot(Canvas c, float cx, float cy, int color) {
        P.reset();
        P.setColor(color);
        c.drawCircle(cx, cy, dp(3.5f), P);
    }

    /** 空状态 */
    static void empty(Canvas c, float w, float y, String msg) {
        textC(c, msg, w / 2f, y, 13, FAINT, CJK);
    }
}
