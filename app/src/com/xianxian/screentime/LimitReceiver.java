package com.xianxian.screentime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 每小时醒一次，看看今天是不是已经超过上限。
 * 以前只在打开 App 时检查，不开就永远不提醒，这个洞在这里补。
 */
public class LimitReceiver extends BroadcastReceiver {

    @Override public void onReceive(final Context ctx, Intent intent) {
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try {
                    check(ctx);
                } catch (Throwable ignored) {
                } finally {
                    Store.scheduleLimit(ctx);
                    try { pr.finish(); } catch (Throwable ignored) { }
                }
            }
        }).start();
    }

    static void check(Context ctx) {
        int lim = Prefs.limitMin(ctx);
        if (lim <= 0 || !Prefs.remind(ctx)) return;
        if (!MainActivity.hasUsageAccess(ctx)) return;

        long ms = Data.screenOnToday(ctx);
        if (ms < lim * 60000L) return;

        long today = History.todayStart();
        if (Prefs.notifiedDay(ctx) == today) return;   // 一天只提一次

        Prefs.setNotifiedDay(ctx, today);
        Notifier.limit(ctx, "已经亮屏 " + Painter.durShort(ms)
                + "，超过你定的 " + Painter.durShort(lim * 60000L));
    }
}
