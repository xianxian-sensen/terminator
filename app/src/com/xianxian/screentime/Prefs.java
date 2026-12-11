package com.xianxian.screentime;

import android.content.Context;
import android.content.SharedPreferences;

/** 设置都存本地，没有账号也没有网络。 */
public class Prefs {

    static final String NAME = "cfg";

    static SharedPreferences p(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    /** 每日亮屏上限（分钟），0 = 不限 */
    public static int limitMin(Context c) {
        try { return p(c).getInt("limit", 0); } catch (Throwable t) { return 0; }
    }

    public static void setLimitMin(Context c, int v) {
        try { p(c).edit().putInt("limit", v).apply(); } catch (Throwable ignored) { }
    }

    public static boolean remind(Context c) {
        try { return p(c).getBoolean("remind", true); } catch (Throwable t) { return true; }
    }

    public static void setRemind(Context c, boolean v) {
        try { p(c).edit().putBoolean("remind", v).apply(); } catch (Throwable ignored) { }
    }

    /** 时间显示精确到秒 */
    public static boolean seconds(Context c) {
        try { return p(c).getBoolean("seconds", true); } catch (Throwable t) { return true; }
    }

    public static void setSeconds(Context c, boolean v) {
        try { p(c).edit().putBoolean("seconds", v).apply(); } catch (Throwable ignored) { }
    }

    /** 已经提醒过的那一天（0 点时间戳），避免同一天重复提醒 */
    public static long notifiedDay(Context c) {
        try { return p(c).getLong("notified", 0); } catch (Throwable t) { return 0; }
    }

    public static void setNotifiedDay(Context c, long day) {
        try { p(c).edit().putLong("notified", day).apply(); } catch (Throwable ignored) { }
    }
}
