package com.xianxian.screentime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 开机后把每日闹钟重新排上，顺手抄一次。 */
public class BootReceiver extends BroadcastReceiver {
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
