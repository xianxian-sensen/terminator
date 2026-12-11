package com.xianxian.screentime;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Scroller;

import java.util.ArrayList;
import java.util.List;

/**
 * 整屏只有这一个 View：顶栏固定，下面的内容自己滚。
 * 不套 ScrollView——少一层测量，出问题也好查。
 */
public class UI {

    static void init(Context c) {
        Painter.DEN = c.getResources().getDisplayMetrics().density;
        try {
            Painter.INTER = Typeface.createFromAsset(c.getAssets(), "fonts/Inter.ttf");
        } catch (Throwable t) {
            Painter.INTER = Typeface.DEFAULT;
        }
        Painter.CJK = Typeface.DEFAULT;
        Painter.CJKB = Typeface.DEFAULT_BOLD;
    }

    static float dp(float v) { return Painter.dp(v); }

    public static class Root extends View {
        final MainActivity act;
        Data data;
        Painter.VM vm;
        java.util.ArrayList<Painter.Day> days = new java.util.ArrayList<>();
        java.util.ArrayList<String> diag = new java.util.ArrayList<>();
        int tab = 0;
        int filter = 0;
        boolean granted;

        float scrollY = 0;
        float maxScroll = 0;
        float headerH;
        int bodyTop, bodyBottom;

        float downY, lastY;
        boolean dragging;
        final Scroller scroller;
        final int slop;

        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable tick = new Runnable() {
            public void run() {
                reload();
                h.postDelayed(this, 60000L);
            }
        };

        public Root(MainActivity a) {
            super(a);
            act = a;
            init(a);
            setBackgroundColor(Painter.BG);
            scroller = new Scroller(a);
            slop = (int) dp(6);
            setOnApplyWindowInsetsListener(new OnApplyWindowInsetsListener() {
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
                    return insets;
                }
            });
            reload();
        }

        void setTab(int t) {
            if (tab == t) return;
            tab = t;
            scrollY = 0;
            rebuild();
        }

        void toggleFilter() {
            filter = filter == 0 ? 1 : 0;
            rebuild();
        }

        void reload() {
            granted = MainActivity.hasUsageAccess(act);
            try {
                data = granted ? Data.load(act) : null;
            } catch (Throwable t) {
                data = null;
            }
            rebuild();
        }

        void rebuild() {
            if (!granted || data == null) {
                vm = null;
            } else if (tab == 2) {
                vm = null;
                days.clear();
                diag.clear();
                try {
                    long first = Store.firstTs(act);
                    int cnt = Store.count(act);
                    java.text.SimpleDateFormat f =
                            new java.text.SimpleDateFormat("M月d日 HH:mm", java.util.Locale.CHINA);
                    diag.add("本地存了 " + cnt + " 条" + (first > 0
                            ? "，最早 " + f.format(new java.util.Date(first)) : "（还没开始存）"));
                    diag.add("打开 App 会补一次，每天 3:30 再补一次");
                    java.text.SimpleDateFormat fmt =
                            new java.text.SimpleDateFormat("M月d日", java.util.Locale.CHINA);
                    String[] wd = {"日", "一", "二", "三", "四", "五", "六"};
                    java.util.Calendar cal = java.util.Calendar.getInstance();
                    cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
                    cal.set(java.util.Calendar.MINUTE, 0);
                    cal.set(java.util.Calendar.SECOND, 0);
                    cal.set(java.util.Calendar.MILLISECOND, 0);
                    long todayStart = cal.getTimeInMillis();
                    for (int i = 0; i < 30; i++) {
                        long start = todayStart - i * 86400000L;
                        long end = start + 86400000L;
                        long[] st = Store.dayStats(act, start, end);
                        Painter.Day pd = new Painter.Day();
                        pd.date = fmt.format(new java.util.Date(start));
                        java.util.Calendar cc = java.util.Calendar.getInstance();
                        cc.setTimeInMillis(start);
                        pd.weekday = "周" + wd[cc.get(java.util.Calendar.DAY_OF_WEEK) - 1];
                        pd.events = (int) st[0];
                        pd.screenOnMs = st[1];
                        days.add(pd);
                    }
                } catch (Throwable ignored) {
                }
            } else {
                Painter.VM v = new Painter.VM();
                v.screenOnMs = data.screenOnMs;
                v.fgMs = data.fgMs;
                v.unlocks = data.unlocks;
                v.switches = data.switches;
                v.minuteOn = data.minuteOn;
                v.minuteApp = data.minuteApp;
                v.filter = filter;
                v.tab = tab;
                for (int i = 0; i < data.events.size(); i++) {
                    Data.Event e = data.events.get(i);
                    if (filter == 1 && e.type != Data.T_APP_OPEN && e.type != Data.T_APP_CLOSE) continue;
                    Painter.Ev ev = new Painter.Ev();
                    ev.type = e.type;
                    ev.ts = e.ts;
                    ev.label = e.label;
                    ev.durMs = e.durMs;
                    v.events.add(ev);
                    if (v.events.size() >= 200) break;
                }
                for (Data.AppUse a : data.apps) {
                    Painter.App pa = new Painter.App();
                    pa.label = a.label;
                    pa.ms = a.ms;
                    pa.icon = data.icons.get(a.pkg);
                    v.apps.add(pa);
                }
                vm = v;
            }
            requestLayout();
            invalidate();
        }

        void contentHeight() {
            if (tab == 2) {
                float hgt = dp(59 + diag.size() * 20 + 5 + days.size() * 52 + 40);
                maxScroll = Math.max(0, hgt - (bodyBottom - bodyTop));
                return;
            }
            if (vm == null) {
                maxScroll = Math.max(0, dp(560) - (bodyBottom - bodyTop));
                return;
            }
            float hgt = (tab == 0)
                    ? dp(186 + vm.events.size() * 44 + 60)
                    : dp(148 + vm.apps.size() * 52 + 60);
            maxScroll = Math.max(0, hgt - (bodyBottom - bodyTop));
        }

        void onShow() {
            h.removeCallbacks(tick);
            h.postDelayed(tick, 60000L);
        }

        void onHide() {
            h.removeCallbacks(tick);
        }

        void openSettings() {
            try {
                act.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            } catch (Throwable t) {
                try {
                    act.startActivity(new Intent(Settings.ACTION_SETTINGS));
                } catch (Throwable ignored) {
                }
            }
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), hh = getHeight();
            headerH = dp(96);
            int pt = getPaddingTop();
            int pb = getPaddingBottom();
            bodyTop = (int) (pt + headerH);
            bodyBottom = hh - pb;
            contentHeight();
            if (scrollY > maxScroll) scrollY = maxScroll;
            if (scrollY < 0) scrollY = 0;

            Paint P = new Paint();
            P.setColor(Painter.BG);
            c.drawRect(0f, 0f, w, hh, P);

            // 内容区
            c.save();
            c.clipRect(0f, bodyTop, w, bodyBottom);
            c.translate(0f, bodyTop - scrollY);
            try {
                if (tab == 2) Painter.probe(c, w, days, diag);
                else if (vm == null) Painter.permission(c, w);
                else if (tab == 0) Painter.timeline(c, w, vm);
                else Painter.apps(c, w, vm);
            } catch (Throwable t) {
                drawError(c, w, t);
            }
            c.restore();

            // 顶栏盖在内容上
            P.setColor(Painter.BG);
            c.drawRect(0f, 0f, w, bodyTop, P);
            c.save();
            c.translate(0f, pt);
            try {
                Painter.header(c, w, tab, filter);
            } catch (Throwable t) {
                drawError(c, w, t);
            }
            c.restore();
        }

        void drawError(Canvas c, float w, Throwable t) {
            Paint P = new Paint();
            P.setColor(0xFFEB5757);
            P.setTextSize(dp(11));
            P.setTypeface(Painter.CJK);
            c.drawText("绘制出错：" + t, dp(12), dp(40), P);
            StackTraceElement[] st = t.getStackTrace();
            for (int i = 0; i < Math.min(6, st.length); i++) {
                c.drawText(st[i].toString(), dp(12), dp(56 + i * 16), P);
            }
        }

        // ------------------------------------------------------------ 触摸
        @Override public boolean onTouchEvent(MotionEvent e) {
            int w = getWidth();
            float x = e.getX(), y = e.getY();
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downY = lastY = y;
                    dragging = false;
                    scroller.forceFinished(true);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dy = lastY - y;
                    lastY = y;
                    if (Math.abs(y - downY) > slop || dragging) {
                        dragging = true;
                        scrollY += dy;
                        if (scrollY < 0) scrollY = 0;
                        if (scrollY > maxScroll) scrollY = maxScroll;
                        invalidate();
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!dragging) {
                        tap(x, y, w);
                    } else if (e.getAction() == MotionEvent.ACTION_UP) {
                        // 惯性
                        float v = -(lastY - downY) * 8f;
                        scroller.fling(0, (int) scrollY, 0, (int) v, 0, 0, 0, (int) maxScroll);
                        invalidate();
                    }
                    dragging = false;
                    return true;
                default:
                    return true;
            }
        }

        void tap(float x, float y, int w) {
            int pt = getPaddingTop();
            float hy = y - pt;
            if (hy >= 0 && hy < dp(44) && x > w - dp(44)) {
                toggleFilter();
                return;
            }
            if (hy > dp(44) && hy < dp(84)) {
                float tx = dp(20);
                String[] labels = {"时间线", "应用", "回溯"};
                for (int i = 0; i < labels.length; i++) {
                    String label = labels[i];
                    float tw = Painter.width(label, 14, i == tab ? Painter.CJKB : Painter.CJK);
                    if (x > tx - dp(12) && x < tx + tw + dp(12)) {
                        setTab(i);
                        return;
                    }
                    tx += tw + dp(24);
                }
                return;
            }
            if (vm == null && tab != 2) {
                // 权限页按钮
                float by = y - bodyTop + scrollY;
                if (by > dp(356) && by < dp(408)) openSettings();
            }
        }

        @Override public void computeScroll() {
            if (scroller.computeScrollOffset()) {
                scrollY = scroller.getCurrY();
                if (scrollY < 0) scrollY = 0;
                if (scrollY > maxScroll) scrollY = maxScroll;
                invalidate();
            }
        }
    }
}
