package com.xianxian.screentime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 每天 23:50 醒一次，把新事件抄进本地库，然后排下一天的闹钟。 */
public class DailyReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        final Context ctx = c.getApplicationContext();
        // 必须 goAsync()：直接在 onReceive 里起线程返回后，进程随时会被系统杀掉，
        // 抄数据抄到一半就断了。这是每天唯一的兜底路径，不能省。
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try {
                    Store.capture(ctx);
                    Store.schedule(ctx);
                } catch (Throwable ignored) {
                } finally {
                    pr.finish();
                }
            }
        }).start();
    }
}
