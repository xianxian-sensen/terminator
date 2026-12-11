package com.xianxian.screentime;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Build;

import java.util.Calendar;

/**
 * 本地存档：系统只留几天，所以自己抄一份。
 * 只在打开 App 时和每天凌晨那次闹钟里写，不常驻。
 */
public class Store extends SQLiteOpenHelper {

    private static final String DB = "events.db";

    public Store(Context c) {
        super(c, DB, null, 1);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE ev (" +
                "ts INTEGER NOT NULL," +
                "type INTEGER NOT NULL," +
                "pkg TEXT NOT NULL DEFAULT ''," +
                "dur INTEGER NOT NULL DEFAULT 0," +
                "PRIMARY KEY (ts, type, pkg))");
        db.execSQL("CREATE INDEX idx_ts ON ev(ts)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {
    }

    // ------------------------------------------------------------ 抄数据
    public static int capture(Context ctx) {
        try {
            Store s = new Store(ctx);
            SQLiteDatabase db = s.getWritableDatabase();
            long now = System.currentTimeMillis();
            long last = 0;
            Cursor c = db.rawQuery("SELECT MAX(ts) FROM ev", null);
            if (c.moveToFirst()) last = c.getLong(0);
            c.close();

            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long dayStart = cal.getTimeInMillis();

            long from;
            if (last <= 0) {
                // 第一次：只抄今天，太早的系统也没有
                from = dayStart;
            } else {
                from = Math.max(dayStart, last - 60000L);
                // 跨天时把昨天剩下的也补上
                if (last < dayStart) from = dayStart - 86400000L;
            }

            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ue = usm.queryEvents(from, now);
            if (ue == null) return 0;
            UsageEvents.Event e = new UsageEvents.Event();
            int n = 0;
            db.beginTransaction();
            try {
                while (ue.hasNextEvent()) {
                    ue.getNextEvent(e);
                    int t = Data.mapType(e.getEventType());
                    if (t == 0) continue;
                    ContentValues v = new ContentValues();
                    v.put("ts", e.getTimeStamp());
                    v.put("type", t);
                    String pk = e.getPackageName();
                    v.put("pkg", pk == null ? "" : pk);
                    if (db.insertWithOnConflict("ev", null, v, SQLiteDatabase.CONFLICT_IGNORE) > 0) n++;
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            s.close();
            return n;
        } catch (Throwable t) {
            return -1;
        }
    }

    public static long firstTs(Context ctx) {
        try {
            Store s = new Store(ctx);
            Cursor c = s.getReadableDatabase().rawQuery("SELECT MIN(ts) FROM ev", null);
            long r = 0;
            if (c.moveToFirst()) r = c.getLong(0);
            c.close();
            s.close();
            return r;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static int count(Context ctx) {
        try {
            Store s = new Store(ctx);
            Cursor c = s.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM ev", null);
            int r = 0;
            if (c.moveToFirst()) r = c.getInt(0);
            c.close();
            s.close();
            return r;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 某一天（按本地日界线）的本地存档统计 */
    public static long[] dayStats(Context ctx, long dayStart, long dayEnd) {
        long events = 0, screenOn = 0, appEvents = 0;
        try {
            Store s = new Store(ctx);
            Cursor c = s.getReadableDatabase().rawQuery(
                    "SELECT ts, type FROM ev WHERE ts >= ? AND ts < ? ORDER BY ts",
                    new String[]{"" + dayStart, "" + dayEnd});
            boolean on = false;
            long onStart = 0;
            while (c.moveToNext()) {
                long ts = c.getLong(0);
                int t = c.getInt(1);
                events++;
                if (t == Painter.T_APP_OPEN || t == Painter.T_APP_CLOSE) appEvents++;
                if (t == Painter.T_SCREEN_ON) {
                    on = true;
                    onStart = ts;
                } else if (t == Painter.T_SCREEN_OFF && on) {
                    on = false;
                    screenOn += Math.max(0, ts - onStart);
                }
            }
            if (on) screenOn += Math.max(0, Math.min(dayEnd, System.currentTimeMillis()) - onStart);
            c.close();
            s.close();
        } catch (Throwable t) {
        }
        return new long[]{events, screenOn, appEvents};
    }

    // ------------------------------------------------------------ 定时
    public static void schedule(Context ctx) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, DailyReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 7, i, flags);

            Calendar cal = Calendar.getInstance();
            // 放在 23:50：赶在跨天之前把这一天的数据抄走，
            // 万一厂家在半夜清库，也已经在本地留了一份。
            cal.set(Calendar.HOUR_OF_DAY, 23);
            cal.set(Calendar.MINUTE, 50);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                cal.add(Calendar.DAY_OF_MONTH, 1);
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
        } catch (Throwable t) {
        }
    }
}
