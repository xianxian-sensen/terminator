package com.xianxian.screentime;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 历史：从本地存档里按天取，老 → 新，最后一个是今天。 */
public class History {

    static final String[] WD = {"日", "一", "二", "三", "四", "五", "六"};

    public static long todayStart() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** 一次查询把 n 天的事件全取回来，按天分桶。 */
    public static List<Painter.Day> load(Context ctx, int n) {
        List<Painter.Day> out = new ArrayList<>();
        if (n < 1) n = 1;
        long today = todayStart();
        long from = today - (n - 1) * 86400000L;
        SimpleDateFormat fmt = new SimpleDateFormat("M月d日", Locale.CHINA);
        for (int i = 0; i < n; i++) {
            long start = from + i * 86400000L;
            Painter.Day d = new Painter.Day();
            d.date = fmt.format(new Date(start));
            Calendar cc = Calendar.getInstance();
            cc.setTimeInMillis(start);
            d.dayOfMonth = cc.get(Calendar.DAY_OF_MONTH);
            d.weekday = "周" + WD[cc.get(Calendar.DAY_OF_WEEK) - 1];
            d.today = i == n - 1;
            out.add(d);
        }
        android.database.Cursor c = null;
        Store s = null;
        try {
            s = new Store(ctx);
            c = s.getReadableDatabase().rawQuery(
                    "SELECT ts, type FROM ev WHERE ts >= ? ORDER BY ts",
                    new String[]{"" + from});
            boolean on = false;
            long onStart = 0;
            int onDay = -1;
            long now = System.currentTimeMillis();
            while (c.moveToNext()) {
                long ts = c.getLong(0);
                int t = c.getInt(1);
                int di = (int) ((ts - from) / 86400000L);
                if (di < 0) di = 0;
                if (di >= n) di = n - 1;

                // 跨天：把上一段亮屏截到天界线
                if (on && onDay != di) {
                    if (onDay >= 0 && onDay < n) {
                        long boundary = from + di * 86400000L;
                        out.get(onDay).screenOnMs += Math.max(0, boundary - onStart);
                    }
                    onStart = from + di * 86400000L;
                    onDay = di;
                }

                Painter.Day d = out.get(di);
                d.hasData = true;
                if (t == Painter.T_UNLOCK) d.unlocks++;
                if (t == Painter.T_SCREEN_ON) {
                    if (!on) {
                        on = true;
                        onStart = ts;
                        onDay = di;
                    }
                } else if (t == Painter.T_SCREEN_OFF && on) {
                    on = false;
                    d.screenOnMs += Math.max(0, ts - onStart);
                }
            }
            if (on) {
                long end = Math.min(now, from + (onDay + 1) * 86400000L);
                if (onDay >= 0 && onDay < n) out.get(onDay).screenOnMs += Math.max(0, end - onStart);
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (c != null) c.close(); } catch (Throwable ignored) { }
            try { if (s != null) s.close(); } catch (Throwable ignored) { }
        }
        return out;
    }
}
