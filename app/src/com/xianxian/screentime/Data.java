package com.xianxian.screentime;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 把系统里当天的事件读出来，折成「连续使用段 + 应用时长 + 分类」。 */
public class Data {

    public static final int T_SCREEN_ON = Painter.T_SCREEN_ON;
    public static final int T_SCREEN_OFF = Painter.T_SCREEN_OFF;
    public static final int T_UNLOCK = Painter.T_UNLOCK;
    public static final int T_LOCK = Painter.T_LOCK;
    public static final int T_APP_OPEN = Painter.T_APP_OPEN;
    public static final int T_APP_CLOSE = Painter.T_APP_CLOSE;
    public static final int T_BOOT = Painter.T_BOOT;
    public static final int T_SHUTDOWN = Painter.T_SHUTDOWN;

    public static class Event {
        public int type;
        public long ts;
        public String pkg;
        public String label;
        public long durMs;
    }

    public static class DayStat {
        public String date;
        public String weekday;
        public int events;
        public int appEvents;
        public long screenOnMs;
        public long aggMs;
    }

    public static class AppUse {
        public String pkg;
        public String label;
        public String cat;
        public long ms;
        public int opens;
        public boolean[] minutes;
    }

    public final List<Painter.Session> sessions = new ArrayList<>();
    public final List<AppUse> apps = new ArrayList<>();
    public final List<Painter.Raw> raw = new ArrayList<>();
    public final HashMap<String, Bitmap> icons = new HashMap<>();
    public final HashMap<String, String> labels = new HashMap<>();

    public long screenOnMs;
    public long fgMs;
    public int unlocks;
    public int switches;
    public final boolean[] minuteOn = new boolean[1440];

    private static class R {
        long ts;
        int type;
        String pkg;
        long dur;
    }

    /** (from, to) 之间有没有息屏事件；offs 按时间升序 */
    static boolean offBetween(ArrayList<Long> offs, long from, long to) {
        for (int i = 0; i < offs.size(); i++) {
            long t = offs.get(i);
            if (t >= to) break;
            if (t >= from) return true;
        }
        return false;
    }

    public static Data load(Context ctx) {
        Data d = new Data();
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        final long dayStart = cal.getTimeInMillis();

        PackageManager pm = ctx.getPackageManager();
        UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) return d;

        ArrayList<R> raws = new ArrayList<>();
        try {
            UsageEvents ue = usm.queryEvents(dayStart, now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ue != null && ue.hasNextEvent()) {
                ue.getNextEvent(e);
                int t = mapType(e.getEventType());
                if (t == 0) continue;
                R r = new R();
                r.ts = e.getTimeStamp();
                r.type = t;
                r.pkg = e.getPackageName();
                raws.add(r);
            }
        } catch (Throwable ignored) {
        }
        Collections.sort(raws, new Comparator<R>() {
            public int compare(R a, R b) { return Long.compare(a.ts, b.ts); }
        });

        // ---- 第一步：从事件流里切出连续使用段
        String curPkg = null;
        long curStart = 0;
        int curOpens = 0;
        boolean screenOn = false;
        long screenStart = 0;
        final HashMap<Long, Long> closeDur = new HashMap<>();
        final ArrayList<Painter.Session> tmp = new ArrayList<>();
        final ArrayList<Long> offs = new ArrayList<>();

        for (R r : raws) {
            switch (r.type) {
                case T_SCREEN_ON:
                    if (!screenOn) { screenOn = true; screenStart = r.ts; }
                    break;
                case T_SCREEN_OFF:
                    offs.add(r.ts);
                    if (screenOn) {
                        markRange(d.minuteOn, screenStart, r.ts, dayStart);
                        d.screenOnMs += Math.max(0, r.ts - screenStart);
                        screenOn = false;
                    }
                    if (curPkg != null) {
                        closeDur.put(r.ts, Math.max(0, r.ts - curStart));
                        tmp.add(seg(curPkg, curStart, r.ts, curOpens, false));
                        curPkg = null;
                    }
                    break;
                case T_UNLOCK:
                    d.unlocks++;
                    break;
                case T_APP_OPEN:
                    if (r.pkg == null) break;
                    if (curPkg != null && curPkg.equals(r.pkg)) {
                        curOpens++;
                        break;
                    }
                    if (curPkg != null) {
                        tmp.add(seg(curPkg, curStart, r.ts, curOpens, false));
                    }
                    curPkg = r.pkg;
                    curStart = r.ts;
                    curOpens = 1;
                    d.switches++;
                    break;
                case T_APP_CLOSE:
                    if (r.pkg != null && r.pkg.equals(curPkg)) {
                        closeDur.put(r.ts, Math.max(0, r.ts - curStart));
                        tmp.add(seg(curPkg, curStart, r.ts, curOpens, false));
                        curPkg = null;
                    }
                    break;
                default:
                    break;
            }
        }
        if (screenOn) {
            markRange(d.minuteOn, screenStart, now, dayStart);
            d.screenOnMs += Math.max(0, now - screenStart);
        }
        final boolean ongoing = curPkg != null;
        if (curPkg != null) {
            tmp.add(seg(curPkg, curStart, now, curOpens, true));
        }

        // ---- 第二步：同包且间隔 < 90 秒的相邻段合并（切换时系统常给一对 pause/resume）
        for (Painter.Session s : tmp) {
            int n = d.sessions.size();
            if (n > 0) {
                Painter.Session last = d.sessions.get(n - 1);
                long gap = s.start - last.end;
                // 中间夹了息屏就不能合并，否则黑屏的几十秒会被算成使用时长
                if (eq(last.pkg, s.pkg) && gap >= 0 && gap < 90000L
                        && !offBetween(offs, last.end, s.start)) {
                    last.end = s.end;
                    last.ongoing = s.ongoing;
                    last.opens++;
                    continue;
                }
            }
            d.sessions.add(s);
        }

        // ---- 第三步：应用汇总
        final java.util.List<String> customCats = Prefs.customCats(ctx);
        final Map<String, AppUse> byPkg = new LinkedHashMap<>();
        for (Painter.Session s : d.sessions) {
            if (s.pkg == null) continue;
            AppUse au = byPkg.get(s.pkg);
            if (au == null) {
                au = new AppUse();
                au.pkg = s.pkg;
                au.label = labelOf(pm, s.pkg);
                String ov = Prefs.catOverride(ctx, s.pkg);
                if (ov != null && !Cats.isBuiltin(ov) && !customCats.contains(ov)) ov = null;
                au.cat = (ov != null && ov.length() > 0) ? ov : Cats.of(s.pkg, au.label);
                au.minutes = new boolean[1440];
                byPkg.put(s.pkg, au);
                d.labels.put(s.pkg, au.label);
                Bitmap bmp = iconOf(pm, s.pkg, ctx.getResources().getDisplayMetrics().density);
                if (bmp != null) d.icons.put(s.pkg, bmp);
            }
            long dur = s.durMs();
            au.ms += dur;
            au.opens += s.opens;
            d.fgMs += dur;
            markRange(au.minutes, s.start, s.end, dayStart, now);
            s.label = au.label;
            s.cat = au.cat;
            s.icon = d.icons.get(s.pkg);
        }
        d.apps.addAll(byPkg.values());
        Collections.sort(d.apps, new Comparator<AppUse>() {
            public int compare(AppUse a, AppUse b) { return Long.compare(b.ms, a.ms); }
        });

        // ---- 第四步：原始事件（倒序，供时间线切换）
        for (int i = raws.size() - 1; i >= 0 && d.raw.size() < 300; i--) {
            R r = raws.get(i);
            Painter.Raw ev = new Painter.Raw();
            ev.type = r.type;
            ev.ts = r.ts;
            ev.durMs = r.type == T_APP_CLOSE ? (closeDur.containsKey(r.ts) ? closeDur.get(r.ts) : 0) : 0;
            if (r.pkg != null) {
                String l = d.labels.get(r.pkg);
                if (l == null) {
                    l = labelOf(pm, r.pkg);
                    d.labels.put(r.pkg, l);
                }
                ev.label = l;
            }
            d.raw.add(ev);
        }
        return d;
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private static Painter.Session seg(String pkg, long start, long end, int opens, boolean ongoing) {
        Painter.Session s = new Painter.Session();
        s.pkg = pkg;
        s.start = start;
        s.end = end;
        s.opens = opens;
        s.ongoing = ongoing;
        return s;
    }

    /** 折成画图要用的 VM */
    public Painter.VM toVM(int tab, int mode) {
        Painter.VM v = new Painter.VM();
        v.screenOnMs = screenOnMs;
        v.fgMs = fgMs;
        v.unlocks = unlocks;
        v.switches = switches;
        v.minuteOn = minuteOn;
        v.tab = tab;
        v.mode = mode;
        v.sessions.addAll(sessions);
        v.raw.addAll(raw);

        long total = 0;
        for (AppUse au : apps) total += au.ms;
        for (AppUse au : apps) {
            Painter.App a = new Painter.App();
            a.pkg = au.pkg;
            a.label = au.label;
            a.cat = au.cat;
            a.ms = au.ms;
            a.opens = au.opens;
            a.minutes = au.minutes;
            a.icon = icons.get(au.pkg);
            a.share = total > 0 ? (float) au.ms / total : 0;
            v.apps.add(a);
        }

        // 分类汇总
        LinkedHashMap<String, Long> catMs = new LinkedHashMap<>();
        for (AppUse au : apps) {
            Long old = catMs.get(au.cat);
            catMs.put(au.cat, (old == null ? 0 : old) + au.ms);
        }
        List<Map.Entry<String, Long>> cls = new ArrayList<>(catMs.entrySet());
        Collections.sort(cls, new Comparator<Map.Entry<String, Long>>() {
            public int compare(Map.Entry<String, Long> a, Map.Entry<String, Long> b) {
                return Long.compare(b.getValue(), a.getValue());
            }
        });
        for (Map.Entry<String, Long> e : cls) {
            if (e.getValue() <= 0) continue;
            Painter.CatTotal ct = new Painter.CatTotal();
            ct.name = e.getKey();
            ct.ms = e.getValue();
            ct.color = Cats.color(e.getKey());
            v.cats.add(ct);
        }
        return v;
    }

    /** 只要今天的亮屏总时长，不读图标不建会话，给后台定时检查用 */
    public static long screenOnToday(Context ctx) {
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return 0;
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long dayStart = cal.getTimeInMillis();
            long now = System.currentTimeMillis();
            UsageEvents ue = usm.queryEvents(dayStart, now);
            UsageEvents.Event e = new UsageEvents.Event();
            boolean on = false;
            long onStart = 0, total = 0;
            while (ue != null && ue.hasNextEvent()) {
                ue.getNextEvent(e);
                int t = mapType(e.getEventType());
                if (t == T_SCREEN_ON) {
                    if (!on) { on = true; onStart = e.getTimeStamp(); }
                } else if (t == T_SCREEN_OFF && on) {
                    on = false;
                    total += Math.max(0, e.getTimeStamp() - onStart);
                }
            }
            if (on) total += Math.max(0, now - onStart);
            return total;
        } catch (Throwable t) {
            return 0;
        }
    }

    // ------------------------------------------------------------ 系统诊断 / 旧接口
    public static java.util.ArrayList<DayStat> probe(Context ctx, int daysBack) {
        java.util.ArrayList<DayStat> out = new java.util.ArrayList<>();
        UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long todayStart = c.getTimeInMillis();
        long now = System.currentTimeMillis();
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("M月d日", java.util.Locale.CHINA);
        String[] wd = {"日", "一", "二", "三", "四", "五", "六"};
        for (int i = 0; i <= daysBack; i++) {
            long start = todayStart - i * 86400000L;
            long end = (i == 0) ? now : start + 86400000L;
            DayStat st = new DayStat();
            st.date = fmt.format(new java.util.Date(start));
            Calendar cc = Calendar.getInstance();
            cc.setTimeInMillis(start);
            st.weekday = "周" + wd[cc.get(Calendar.DAY_OF_WEEK) - 1];
            try {
                UsageEvents ue = usm.queryEvents(start, end);
                UsageEvents.Event e = new UsageEvents.Event();
                boolean on = false;
                long onStart = 0;
                while (ue != null && ue.hasNextEvent()) {
                    ue.getNextEvent(e);
                    int t = mapType(e.getEventType());
                    if (t == 0) continue;
                    st.events++;
                    if (t == T_APP_OPEN || t == T_APP_CLOSE) st.appEvents++;
                    if (t == T_SCREEN_ON) {
                        on = true;
                        onStart = e.getTimeStamp();
                    } else if (t == T_SCREEN_OFF && on) {
                        on = false;
                        st.screenOnMs += Math.max(0, e.getTimeStamp() - onStart);
                    }
                }
                if (on) st.screenOnMs += Math.max(0, end - onStart);
                java.util.List<android.app.usage.UsageStats> agg =
                        usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end);
                if (agg != null) {
                    for (android.app.usage.UsageStats us : agg) {
                        if (us == null) continue;
                        long t = us.getTotalTimeInForeground();
                        if (t > 0) st.aggMs += t;
                    }
                }
            } catch (Throwable ignored) {
            }
            out.add(st);
        }
        return out;
    }

    /** 原始诊断：直接看 API 到底吐了什么，不加工。 */
    public static java.util.ArrayList<String> diag(Context ctx) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
        long now = System.currentTimeMillis();
        long d30 = 30L * 86400000L;
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA);

        int cnt = 0;
        long min = Long.MAX_VALUE, max = 0;
        try {
            UsageEvents ue = usm.queryEvents(now - d30, now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ue != null && ue.hasNextEvent()) {
                ue.getNextEvent(e);
                cnt++;
                long ts = e.getTimeStamp();
                if (ts < min) min = ts;
                if (ts > max) max = ts;
            }
        } catch (Throwable t) {
            out.add("A 出错 " + t);
        }
        out.add("A 近30天事件 " + cnt);
        if (cnt > 0) out.add("  最早 " + fmt.format(new java.util.Date(min)) + " 最晚 " + fmt.format(new java.util.Date(max)));

        int fc = 0;
        long fmin = Long.MAX_VALUE;
        try {
            UsageEvents ue = usm.queryEvents(now, now + d30);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ue != null && ue.hasNextEvent()) {
                ue.getNextEvent(e);
                fc++;
                if (e.getTimeStamp() < fmin) fmin = e.getTimeStamp();
            }
        } catch (Throwable t) {
            out.add("B 出错 " + t);
        }
        out.add("B 未来30天事件 " + fc + (fc > 0 ? " 从 " + fmt.format(new java.util.Date(fmin)) : ""));

        try {
            java.util.List<android.app.usage.UsageStats> l = usm.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY, now - d30, now);
            long total = 0;
            int n = l == null ? 0 : l.size();
            if (l != null) for (android.app.usage.UsageStats u : l) if (u != null) total += u.getTotalTimeInForeground();
            out.add("C 日聚合桶 " + n + " 总 " + (total / 60000L) + " 分");
        } catch (Throwable t) {
            out.add("C 出错 " + t);
        }
        try {
            java.util.List<android.app.usage.UsageStats> l = usm.queryUsageStats(
                    UsageStatsManager.INTERVAL_MONTHLY, now - 365L * 86400000L, now);
            out.add("D 月聚合桶 " + (l == null ? 0 : l.size()));
        } catch (Throwable t) {
            out.add("D 出错 " + t);
        }
        return out;
    }

    static int mapType(int et) {
        switch (et) {
            case UsageEvents.Event.SCREEN_INTERACTIVE: return T_SCREEN_ON;
            case UsageEvents.Event.SCREEN_NON_INTERACTIVE: return T_SCREEN_OFF;
            case UsageEvents.Event.KEYGUARD_HIDDEN: return T_UNLOCK;
            case UsageEvents.Event.KEYGUARD_SHOWN: return T_LOCK;
            case UsageEvents.Event.ACTIVITY_RESUMED: return T_APP_OPEN;
            case UsageEvents.Event.ACTIVITY_PAUSED:
            case UsageEvents.Event.ACTIVITY_STOPPED: return T_APP_CLOSE;
            case UsageEvents.Event.DEVICE_STARTUP: return T_BOOT;
            case UsageEvents.Event.DEVICE_SHUTDOWN: return T_SHUTDOWN;
            default: return 0;
        }
    }

    private static void markRange(boolean[] arr, long from, long to, long dayStart) {
        markRange(arr, from, to, dayStart, Long.MAX_VALUE);
    }

    private static void markRange(boolean[] arr, long from, long to, long dayStart, long now) {
        if (to <= from) return;
        if (to > now) to = now;
        int m0 = (int) ((from - dayStart) / 60000L);
        int m1 = (int) ((to - dayStart) / 60000L);
        if (m1 < 0 || m0 > 1439) return;
        if (m0 < 0) m0 = 0;
        if (m1 > 1439) m1 = 1439;
        for (int i = m0; i <= m1 && i < 1440; i++) arr[i] = true;
    }

    private static String labelOf(PackageManager pm, String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence cs = pm.getApplicationLabel(ai);
            if (cs != null && cs.length() > 0) return cs.toString();
        } catch (Throwable ignored) {
        }
        return pkg;
    }

    // 图标缓存：每次 reload 都重新建几十张 26dp 的 Bitmap 纯属浪费
    private static final java.util.LinkedHashMap<String, Bitmap> ICON_CACHE =
            new java.util.LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Bitmap> eldest) {
                    return size() > 96;
                }
            };

    private static Bitmap iconOf(PackageManager pm, String pkg, float density) {
        Bitmap hit = ICON_CACHE.get(pkg);
        if (hit != null) return hit;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            Drawable dr = pm.getApplicationIcon(ai);
            int size = (int) (26 * density);
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            dr.setBounds(0, 0, size, size);
            dr.draw(c);
            // 圆角用 DST_IN 蒙版裁：clipPath 不带抗锯齿，实机上四个角是毛的
            float r = size * 0.24f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setColor(0xFFFFFFFF);
            mp.setXfermode(new android.graphics.PorterDuffXfermode(
                    android.graphics.PorterDuff.Mode.DST_IN));
            c.drawRoundRect(new android.graphics.RectF(0, 0, size, size), r, r, mp);
            ICON_CACHE.put(pkg, bmp);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }
}
