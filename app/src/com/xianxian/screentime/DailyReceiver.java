package com.xianxian.screentime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 每天凌晨 3:30 醒一次，把新事件抄进本地库，然后排下一天的闹钟。 */
public class DailyReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        final Context ctx = c.getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                Store.capture(ctx);
                Store.schedule(ctx);
            }
        }).start();
    }
}
