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

            // 系统只留大约 10 天的 UsageEvents。每次往回抄满整个窗口，
            // 靠主键去重所以幂等；这样万一一两天没抄到（闹钟被 ROM 掐掉），
            // 中间那几天也不会永久丢失。
            long horizon = now - 9L * 86400000L;
            long from;
            if (last <= 0) {
                from = horizon;                       // 第一次装：把系统里还剩的全抄下来
            } else {
                from = Math.max(last - 60000L, horizon);
            }

            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ue = usm.queryEvents(from, now);
            if (ue == null) return 0;
            UsageEvents.Event e = new UsageEvents.Event();
            int n = 0;
            // 同时把每段「打开了多久」算进 dur 列，导出的 CSV 才有信息量
            java.util.HashMap<String, Long> openAt = new java.util.HashMap<>();
            // 真正新入库的行，抄完顺手写进自有目录的备份文件
            final java.util.ArrayList<Long> bTs = new java.util.ArrayList<>();
            final java.util.ArrayList<Integer> bType = new java.util.ArrayList<>();
            final java.util.ArrayList<Long> bDur = new java.util.ArrayList<>();
            final java.util.ArrayList<String> bPkg = new java.util.ArrayList<>();
            db.beginTransaction();
            try {
                while (ue.hasNextEvent()) {
                    ue.getNextEvent(e);
                    int t = Data.mapType(e.getEventType());
                    if (t == 0) continue;
                    String pk = e.getPackageName();
                    if (pk == null) pk = "";
                    long dur = 0;
                    if (t == Data.T_APP_OPEN) {
                        openAt.put(pk, e.getTimeStamp());
                    } else if (t == Data.T_APP_CLOSE) {
                        Long st = openAt.remove(pk);
                        if (st != null) dur = Math.max(0, e.getTimeStamp() - st);
                    } else if (t == Data.T_SCREEN_OFF) {
                        openAt.clear();
                    }
                    ContentValues v = new ContentValues();
                    v.put("ts", e.getTimeStamp());
                    v.put("type", t);
                    v.put("dur", dur);
                    v.put("pkg", pk);
                    if (db.insertWithOnConflict("ev", null, v, SQLiteDatabase.CONFLICT_IGNORE) > 0) {
                        n++;
                        bTs.add(e.getTimeStamp());
                        bType.add(t);
                        bDur.add(dur);
                        bPkg.add(pk);
                    }
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            s.close();
            writeBackup(ctx, bTs, bType, bDur, bPkg);
            return n;
        } catch (Throwable t) {
            return -1;
        }
    }

    // ------------------------------------------------------ 自有目录备份
    /**
     * 系统给的事件抄进来之后，再往 App 私有目录里写一份纯文本日志
     * （files/backup/ev-YYYY-MM-DD.tsv，一行一条）。数据库坏掉或者被清掉时，
     * 这份文件就是最后一道保险，不依赖任何权限，也不用用户动手。
     */
    public static java.io.File backupDir(Context ctx) {
        java.io.File d = new java.io.File(ctx.getFilesDir(), "backup");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static void writeBackup(Context ctx, java.util.ArrayList<Long> ts,
                            java.util.ArrayList<Integer> type, java.util.ArrayList<Long> dur,
                            java.util.ArrayList<String> pkg) {
        if (ts == null || ts.isEmpty()) return;
        try {
            java.io.File dir = backupDir(ctx);
            java.text.SimpleDateFormat dayFmt =
                    new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA);
            java.util.LinkedHashMap<String, StringBuilder> byDay = new java.util.LinkedHashMap<>();
            for (int i = 0; i < ts.size(); i++) {
                String day = dayFmt.format(new java.util.Date(ts.get(i)));
                StringBuilder sb = byDay.get(day);
                if (sb == null) {
                    sb = new StringBuilder();
                    byDay.put(day, sb);
                }
                sb.append(ts.get(i)).append('\t')
                        .append(type.get(i)).append('\t')
                        .append(dur.get(i)).append('\t')
                        .append(pkg.get(i)).append('\n');
            }
            for (java.util.Map.Entry<String, StringBuilder> en : byDay.entrySet()) {
                java.io.File f = new java.io.File(dir, "ev-" + en.getKey() + ".tsv");
                java.io.FileOutputStream fo = new java.io.FileOutputStream(f, true);
                try {
                    fo.write(en.getValue().toString().getBytes("UTF-8"));
                } finally {
                    fo.close();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** 备份文件数量与总字节数 */
    public static long[] backupStats(Context ctx) {
        long cnt = 0, bytes = 0;
        try {
            java.io.File[] fs = backupDir(ctx).listFiles();
            if (fs != null) {
                for (java.io.File f : fs) {
                    if (!f.getName().endsWith(".tsv")) continue;
                    cnt++;
                    bytes += f.length();
                }
            }
        } catch (Throwable ignored) {
        }
        return new long[]{cnt, bytes};
    }

    /** 把备份文件里的记录补回数据库（主键去重，重复执行无损），返回新增条数 */
    public static int restoreFromBackup(Context ctx) {
        int n = 0;
        Store s = null;
        try {
            java.io.File[] fs = backupDir(ctx).listFiles();
            if (fs == null || fs.length == 0) return 0;
            java.util.Arrays.sort(fs, new java.util.Comparator<java.io.File>() {
                public int compare(java.io.File a, java.io.File b) {
                    return a.getName().compareTo(b.getName());
                }
            });
            s = new Store(ctx);
            SQLiteDatabase db = s.getWritableDatabase();
            db.beginTransaction();
            try {
                for (java.io.File f : fs) {
                    if (!f.getName().endsWith(".tsv")) continue;
                    java.io.BufferedReader br = new java.io.BufferedReader(
                            new java.io.InputStreamReader(
                                    new java.io.FileInputStream(f), "UTF-8"));
                    try {
                        String line;
                        while ((line = br.readLine()) != null) {
                            String[] p = line.split("\t", -1);   // -1：包名为空的那几行（亮屏/息屏）也要算一条
                            if (p.length < 4) continue;
                            ContentValues v = new ContentValues();
                            try {
                                v.put("ts", Long.parseLong(p[0]));
                                v.put("type", Integer.parseInt(p[1]));
                                v.put("dur", Long.parseLong(p[2]));
                            } catch (NumberFormatException bad) {
                                continue;
                            }
                            v.put("pkg", p[3]);
                            if (db.insertWithOnConflict("ev", null, v,
                                    SQLiteDatabase.CONFLICT_IGNORE) > 0) n++;
                        }
                    } finally {
                        br.close();
                    }
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } catch (Throwable ignored) {
        } finally {
            if (s != null) s.close();
        }
        return n;
    }

    /** 库看起来丢了（空库，或最早记录比备份晚两天以上）就从备份补回来 */
    public static int autoRestore(Context ctx) {
        try {
            java.io.File[] fs = backupDir(ctx).listFiles();
            if (fs == null) return 0;
            long earliest = Long.MAX_VALUE;
            for (java.io.File f : fs) {
                String nm = f.getName();
                if (!nm.endsWith(".tsv") || nm.length() < 13) continue;
                try {
                    long t = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA)
                            .parse(nm.substring(3, 13)).getTime();
                    if (t < earliest) earliest = t;
                } catch (Throwable ignored) {
                }
            }
            if (earliest == Long.MAX_VALUE) return 0;
            long cnt = 0, first = 0;
            try {
                cnt = count(ctx);
                first = firstTs(ctx);
            } catch (Throwable ignored) {
            }
            if (cnt <= 0 || (first > 0 && first > earliest + 2L * 86400000L)) {
                return restoreFromBackup(ctx);
            }
            return 0;
        } catch (Throwable ignored) {
            return 0;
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

    /** 某一天（按本地日界线）的本地存档统计：{事件数, 亮屏毫秒, 解锁次数, 应用事件数} */
    public static long[] dayFull(Context ctx, long dayStart, long dayEnd) {
        long events = 0, screenOn = 0, unlocks = 0, appEvents = 0;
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
                if (t == Painter.T_UNLOCK) unlocks++;
                if (t == Painter.T_SCREEN_ON) {
                    if (!on) { on = true; onStart = ts; }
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
        return new long[]{events, screenOn, unlocks, appEvents};
    }

    public static long[] dayStats(Context ctx, long dayStart, long dayEnd) {
        return dayFull(ctx, dayStart, dayEnd);
    }

    /** 单个应用最近 n 天每天的前台时长（毫秒），最后一个是今天 */
    public static long[] appDaily(Context ctx, String pkg, int n) {
        if (n < 1) n = 1;
        long[] out = new long[n];
        Cursor c = null;
        Store s = null;
        try {
            long today = History.todayStart();
            final long from = today - (n - 1) * 86400000L;
            s = new Store(ctx);
            c = s.getReadableDatabase().rawQuery(
                    "SELECT ts, type FROM ev WHERE pkg = ? AND ts >= ? ORDER BY ts",
                    new String[]{pkg, "" + from});
            boolean open = false;
            long start = 0;
            long now = System.currentTimeMillis();
            while (c.moveToNext()) {
                long ts = c.getLong(0);
                int t = c.getInt(1);
                if (t == Painter.T_APP_OPEN) {
                    if (!open) { open = true; start = ts; }
                } else if (t == Painter.T_APP_CLOSE && open) {
                    open = false;
                    addRange(out, from, start, ts);
                }
            }
            if (open) addRange(out, from, start, now);
        } catch (Throwable ignored) {
        } finally {
            try { if (c != null) c.close(); } catch (Throwable ignored) { }
            try { if (s != null) s.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    /** 按天切开一段区间，累加进数组 */
    static void addRange(long[] out, long from, long a, long b) {
        if (b <= a) return;
        int guard = 0;
        while (a < b && guard++ < 400) {
            int di = (int) ((a - from) / 86400000L);
            if (di < 0) { a = from; continue; }
            if (di >= out.length) break;
            long dayEnd = from + (di + 1) * 86400000L;
            long e = Math.min(b, dayEnd);
            if (e > a) out[di] += e - a;
            a = e;
        }
    }

    /** {安装时间戳, 版本名} */
    public static String[] appInfo(Context ctx, String pkg) {
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            android.content.pm.PackageInfo pi = pm.getPackageInfo(pkg, 0);
            String v = pi.versionName == null ? "" : pi.versionName;
            return new String[]{"" + pi.firstInstallTime, v};
        } catch (Throwable t) {
            return new String[]{"0", ""};
        }
    }

    /** 把本地存档导成 CSV，放进 App 的外部目录（不用申请存储权限） */
    public static String exportCsv(Context ctx) {
        Cursor c = null;
        Store s = null;
        try {
            s = new Store(ctx);
            c = s.getReadableDatabase().rawQuery(
                    "SELECT ts, type, pkg, dur FROM ev ORDER BY ts", null);
            java.io.File dir = ctx.getExternalFilesDir(null);
            if (dir == null) dir = ctx.getFilesDir();
            if (dir != null && !dir.exists()) dir.mkdirs();
            java.io.File f = new java.io.File(dir, "terminator-events.csv");
            java.io.BufferedWriter bw = new java.io.BufferedWriter(
                    new java.io.OutputStreamWriter(new java.io.FileOutputStream(f), "UTF-8"));
            java.text.SimpleDateFormat fmt =
                    new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.CHINA);
            bw.write("time,type,package,duration_sec\n");
            while (c.moveToNext()) {
                bw.write(fmt.format(new java.util.Date(c.getLong(0))));
                bw.write(',');
                bw.write(typeName(c.getInt(1)));
                bw.write(',');
                bw.write(c.getString(2) == null ? "" : c.getString(2));
                bw.write(',');
                bw.write("" + (c.getLong(3) / 1000L));
                bw.write('\n');
            }
            bw.close();
            return f.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (c != null) c.close(); } catch (Throwable ignored) { }
            try { if (s != null) s.close(); } catch (Throwable ignored) { }
        }
    }

    /** 备份：把整张表写成 CSV，写到用户选的 Uri */
    public static String writeCsvToUri(Context ctx, android.net.Uri uri) {
        Cursor c = null;
        Store s = null;
        try {
            s = new Store(ctx);
            c = s.getReadableDatabase().rawQuery(
                    "SELECT ts, type, pkg, dur FROM ev ORDER BY ts", null);
            java.io.OutputStream os = ctx.getContentResolver().openOutputStream(uri);
            if (os == null) return null;
            java.io.BufferedWriter bw = new java.io.BufferedWriter(
                    new java.io.OutputStreamWriter(os, "UTF-8"));
            java.text.SimpleDateFormat fmt =
                    new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.CHINA);
            bw.write("ts,time,type,type_name,package,dur_sec\n");
            int n = 0;
            while (c.moveToNext()) {
                long ts = c.getLong(0);
                int type = c.getInt(1);
                String pkg = c.getString(2);
                long dur = c.getLong(3);
                bw.write("" + ts);
                bw.write(',');
                bw.write(fmt.format(new java.util.Date(ts)));
                bw.write(',');
                bw.write("" + type);
                bw.write(',');
                bw.write(typeName(type));
                bw.write(',');
                bw.write(pkg == null ? "" : pkg);
                bw.write(',');
                bw.write("" + (dur / 1000L));
                bw.write('\n');
                n++;
            }
            bw.flush();
            bw.close();
            s.close();
            return "" + n;
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (c != null) c.close(); } catch (Throwable ignored) { }
            try { if (s != null) s.close(); } catch (Throwable ignored) { }
        }
    }

    /** 恢复：读 CSV，按 (ts,type,pkg) 去重插入，返回新增条数 */
    public static long importCsvFromUri(Context ctx, android.net.Uri uri) {
        java.io.BufferedReader br = null;
        Store s = null;
        try {
            java.io.InputStream is = ctx.getContentResolver().openInputStream(uri);
            if (is == null) return -1;
            br = new java.io.BufferedReader(new java.io.InputStreamReader(is, "UTF-8"));
            s = new Store(ctx);
            SQLiteDatabase db = s.getWritableDatabase();
            long added = 0;
            String line;
            db.beginTransaction();
            try {
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.length() == 0) continue;
                    if (line.startsWith("ts,")) continue;   // 表头
                    String[] f = line.split(",", -1);
                    if (f.length < 3) continue;
                    long ts;
                    int type;
                    try {
                        ts = Long.parseLong(f[0].trim());
                        type = Integer.parseInt(f[2].trim());
                    } catch (Throwable t) {
                        continue;
                    }
                    ContentValues v = new ContentValues();
                    v.put("ts", ts);
                    v.put("type", type);
                    String pkg = f.length > 4 ? f[4] : "";
                    v.put("pkg", pkg == null ? "" : pkg);
                    long dur = 0;
                    if (f.length > 5) {
                        try { dur = Long.parseLong(f[5].trim()) * 1000L; } catch (Throwable ignored) { }
                    }
                    v.put("dur", dur);
                    if (db.insertWithOnConflict("ev", null, v, SQLiteDatabase.CONFLICT_IGNORE) > 0) {
                        added++;
                    }
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            s.close();
            return added;
        } catch (Throwable t) {
            return -1;
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) { }
            try { if (s != null) s.close(); } catch (Throwable ignored) { }
        }
    }

    static String typeName(int t) {
        switch (t) {
            case Painter.T_SCREEN_ON: return "screen_on";
            case Painter.T_SCREEN_OFF: return "screen_off";
            case Painter.T_UNLOCK: return "unlock";
            case Painter.T_LOCK: return "lock";
            case Painter.T_APP_OPEN: return "app_open";
            case Painter.T_APP_CLOSE: return "app_close";
            case Painter.T_BOOT: return "boot";
            case Painter.T_SHUTDOWN: return "shutdown";
            default: return "other";
        }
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
        scheduleLimit(ctx);
    }

    /** 每小时检查一次是否超上限（不依赖用户打开 App） */
    public static void scheduleLimit(Context ctx) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, LimitReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 9, i, flags);
            // 没设上限就别每小时醒一次，白耗电
            if (Prefs.limitMin(ctx) <= 0 || !Prefs.remind(ctx)) {
                am.cancel(pi);
                return;
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + 3600000L, pi);
        } catch (Throwable t) {
        }
    }
}
