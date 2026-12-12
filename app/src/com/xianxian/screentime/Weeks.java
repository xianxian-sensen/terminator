package com.xianxian.screentime;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** 周计算的纯逻辑，不碰 Android，桌面预览也能用。 */
public class Weeks {

    /** 今天 0 点的时间戳 */
    public static long todayStart() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** 今天距本周一几天 */
    static int back() {
        Calendar cal = Calendar.getInstance();
        int dow = cal.get(Calendar.DAY_OF_WEEK);   // 1 = 周日
        return (dow == Calendar.SUNDAY) ? 6 : dow - 2;
    }

    /** 本周 7 天（周一 → 周日），缺的天给 0 */
    public static List<Painter.Day> week(List<Painter.Day> all) {
        return slice(all, back());
    }

    /** 上周 7 天 */
    public static List<Painter.Day> lastWeek(List<Painter.Day> all) {
        return slice(all, back() + 7);
    }

    static final String[] WD = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    static List<Painter.Day> slice(List<Painter.Day> all, int offset) {
        List<Painter.Day> out = new ArrayList<>();
        if (all == null || all.isEmpty()) return out;
        int n = all.size();
        for (int i = 0; i < 7; i++) {
            int idx = n - 1 - offset + i;
            if (idx >= 0 && idx < n) {
                out.add(all.get(idx));
            } else {
                Painter.Day d = new Painter.Day();
                d.weekday = WD[i];     // 还没到的日子也要有星期，不然图右侧是空的
                out.add(d);
            }
        }
        return out;
    }
}
