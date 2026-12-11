package com.xianxian.screentime;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** 只有一种通知：今天的亮屏超过上限了。 */
public class Notifier {

    static final String CH = "limit";
    static final int ID = 1001;

    static void ensure(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm == null) return;
                NotificationChannel ch = new NotificationChannel(
                        CH, "超时提醒", NotificationManager.IMPORTANCE_DEFAULT);
                ch.setDescription("亮屏超过每日上限时提醒");
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void limit(Context c, String text) {
        try {
            ensure(c);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Intent i = new Intent(c, MainActivity.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(c, 3, i, flags);

            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(c, CH);
            else b = new Notification.Builder(c);
            b.setContentTitle("今天亮屏有点久了")
                    .setContentText(text)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify(ID, b.build());
        } catch (Throwable ignored) {
        }
    }
}
