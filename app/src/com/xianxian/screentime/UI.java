package com.xianxian.screentime;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Scroller;

import java.util.ArrayList;
import java.util.List;

/**
 * 整屏只有这一个 View：顶栏固定，内容自己滚。
 * 页面绘制在 Page* 里，这里只负责路由、滚动和点击。
 */
public class UI {

    static void init(Context c) {
        Painter.DEN = c.getResources().getDisplayMetrics().density;
        try {
            Painter.INTER = Typeface.createFromAsset(c.getAssets(), "fonts/Inter.ttf");
        } catch (Throwable t) {
            Painter.INTER = Typeface.DEFAULT;
        }
        Painter.CJK = Typeface.DEFAULT;
        Painter.CJKB = Typeface.DEFAULT_BOLD;
    }

    static float dp(float v) { return Painter.dp(v); }

    public static class Root extends View {
        final MainActivity act;
        Data data;
        Painter.VM vm;
        final List<Painter.Day> days = new ArrayList<>();
        List<String> catNamesAll = new ArrayList<>();     // 自动 + 内置 + 自定义
        List<String> customCats = new ArrayList<>();
        List<Integer> customCounts = new ArrayList<>();
        String builtinSummary = "";
        int tab = 0;
        int pm = 0;
        int raw = 0;
        boolean settings = false;
        String detailPkg = null;
        Painter.App detailApp;
        int detailRank, detailTotal;
        long[] detailDaily;
        long detailInstall;
        String detailVersion;
        String detailCatOverride;
        boolean picking = false;
        int limitMin;
        boolean remind;
        boolean seconds;
        int stored;
        long firstTs;
        int bakFiles;
        long bakBytes;
        String version = "";
        boolean granted;

        float scrollY = 0;
        float maxScroll = 0;
        float contentH = 0;
        int bodyTop, bodyBottom;

        float downY, lastY;
        boolean dragging;
        String pressedKey;      // 按下去还没抬手的那一项，用来画按压反馈
        VelocityTracker vt;
        final Scroller scroller;
        final int slop;

        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable tick = new Runnable() {
            public void run() {
                reload();
                h.postDelayed(this, 60000L);
            }
        };

        public Root(MainActivity a) {
            super(a);
            act = a;
            init(a);
            setBackgroundColor(Painter.BG);
            scroller = new Scroller(a);
            slop = (int) dp(6);
            setOnApplyWindowInsetsListener(new OnApplyWindowInsetsListener() {
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
                    return insets;
                }
            });
            reload();
        }

        // ---------------------------------------------------------- 数据
        void setTab(int t) {
            if (!settings && tab == t) return;
            settings = false;
            tab = t;
            scrollY = 0;
            rebuild();
        }

        void openSettings() {
            settings = !settings;
            scrollY = 0;
            invalidate();
        }

        // 数据加载一律走这条后台线程，主线程只负责合并和绘制。
        // 以前每次 60 秒 tick 都在主线程里 query 事件 + 建几十张图标 + 扫 91 天存档，
        // 数据一多就会掉帧甚至 ANR。
        final java.util.concurrent.ExecutorService io =
                java.util.concurrent.Executors.newSingleThreadExecutor();
        int loadSeq = 0;
        boolean ready = false;

        void reload() {
            granted = MainActivity.hasUsageAccess(act);
            limitMin = Prefs.limitMin(act);
            remind = Prefs.remind(act);
            seconds = Prefs.seconds(act);
            Painter.SECONDS = seconds;
            version = appVersion(act);
            loadAsync();
        }

        static String appVersion(Context c) {
            try {
                String v = c.getPackageManager()
                        .getPackageInfo(c.getPackageName(), 0).versionName;
                return v == null ? "" : v;
            } catch (Throwable ignored) {
                return "";
            }
        }

        void loadAsync() {
            final int seq = ++loadSeq;
            final Context app = act.getApplicationContext();
            final boolean grant = granted;
            io.execute(new Runnable() {
                public void run() {
                    int st = 0;
                    long ft = 0;
                    Data d = null;
                    final List<Painter.Day> ds = new ArrayList<>();
                    try {
                        st = Store.count(app);
                        ft = Store.firstTs(app);
                    } catch (Throwable ignored) {
                    }
                    long[] bs = Store.backupStats(app);
                    try {
                        d = grant ? Data.load(app) : null;
                    } catch (Throwable ignored) {
                        d = null;
                    }
                    if (grant) {
                        try {
                            ds.addAll(History.load(app, 91));
                        } catch (Throwable ignored) {
                        }
                    }
                    final Data fd = d;
                    final int fst = st;
                    final long fft = ft;
                    final int fbf = (int) bs[0];
                    final long fbb = bs[1];
                    h.post(new Runnable() {
                        public void run() {
                            if (seq != loadSeq) return;   // 已有更新的一次在排队，旧的作废
                            stored = fst;
                            firstTs = fft;
                            bakFiles = fbf;
                            bakBytes = fbb;
                            data = fd;
                            days.clear();
                            days.addAll(ds);
                            ready = true;
                            rebuild();
                        }
                    });
                }
            });
        }

        // 只做合并 + 建 VM，重的取数在 loadAsync 里
        void rebuild() {
            // 今天用内存里的实时值覆盖（DB 可能还没抄完）
            if (granted && !days.isEmpty() && data != null) {
                Painter.Day td = days.get(days.size() - 1);
                if (data.screenOnMs > td.screenOnMs) td.screenOnMs = data.screenOnMs;
                if (data.unlocks > td.unlocks) td.unlocks = data.unlocks;
                if (data.screenOnMs > 0) td.hasData = true;
            }
            if (data != null) {
                vm = data.toVM(tab, raw);
                vm.pm = pm;
                vm.limitMin = limitMin;
                vm.days.addAll(days);
            } else {
                vm = null;
            }
            buildCats();
            if (detailPkg != null) loadDetail();
            requestLayout();
            invalidate();
        }

        /** 把私有目录里的备份文件补回数据库，重复执行不会产生重复记录 */
        void confirmRestore() {
            new android.app.AlertDialog.Builder(act)
                    .setTitle("从备份恢复")
                    .setMessage("把 App 私有目录里的备份文件重新写回数据库。"
                            + "已有的记录会跳过，不会重复。")
                    .setPositiveButton("恢复", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int which) {
                            final Context app = act.getApplicationContext();
                            new Thread(new Runnable() {
                                public void run() {
                                    final int n = Store.restoreFromBackup(app);
                                    h.post(new Runnable() {
                                        public void run() {
                                            android.widget.Toast.makeText(act,
                                                    n > 0 ? "补回 " + n + " 条记录" : "没有需要补的记录",
                                                    android.widget.Toast.LENGTH_SHORT).show();
                                            reload();
                                        }
                                    });
                                }
                            }).start();
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
        }

        void buildCats() {
            catNamesAll = new ArrayList<>();
            catNamesAll.add("自动");
            for (String b : Cats.BUILTIN) catNamesAll.add(b);

            List<String> custom = new ArrayList<>();
            try {
                custom = Prefs.customCats(act);
            } catch (Throwable ignored) {
            }
            catNamesAll.addAll(custom);

            customCats = custom;
            customCounts = new ArrayList<>();
            for (int i = 0; i < custom.size(); i++) customCounts.add(0);

            int[] builtinCount = new int[Cats.BUILTIN.length];
            if (vm != null) {
                for (Painter.App a : vm.apps) {
                    if (a.cat == null) continue;
                    int ci = custom.indexOf(a.cat);
                    if (ci >= 0) {
                        customCounts.set(ci, customCounts.get(ci) + 1);
                        continue;
                    }
                    for (int i = 0; i < Cats.BUILTIN.length; i++) {
                        if (Cats.BUILTIN[i].equals(a.cat)) {
                            builtinCount[i]++;
                            break;
                        }
                    }
                }
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Cats.BUILTIN.length; i++) {
                if (builtinCount[i] <= 0) continue;
                if (sb.length() > 0) sb.append(" · ");
                sb.append(Cats.BUILTIN[i]).append(' ').append(builtinCount[i]);
            }
            builtinSummary = sb.toString();
        }

        void newCategory() {
            final android.widget.EditText et = new android.widget.EditText(act);
            et.setHint("比如：健身、副业");
            et.setSingleLine(true);
            new android.app.AlertDialog.Builder(act)
                    .setTitle("新建分类")
                    .setView(et)
                    .setPositiveButton("创建", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int which) {
                            String name = et.getText().toString().trim();
                            if (name.length() == 0 || name.length() > 10) return;
                            if (Cats.isBuiltin(name) || "自动".equals(name)) return;
                            List<String> l = new ArrayList<>();
                            try {
                                l = Prefs.customCats(act);
                            } catch (Throwable ignored) {
                            }
                            if (l.contains(name)) return;
                            l.add(name);
                            Prefs.setCustomCats(act, l);
                            reload();
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
        }

        void deleteCategory(final String name) {
            new android.app.AlertDialog.Builder(act)
                    .setTitle("删除分类「" + name + "」")
                    .setMessage("归到这个分类的应用会回到自动判断")
                    .setPositiveButton("删除", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int which) {
                            Prefs.removeCustomCat(act, name);
                            reload();
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
        }

        void openDetail(String pkg) {
            if (pkg == null || pkg.length() == 0) return;
            detailPkg = pkg;
            picking = false;
            scrollY = 0;
            loadDetail();
            invalidate();
        }

        void loadDetail() {
            detailApp = null;
            detailRank = 0;
            detailTotal = 0;
            detailDaily = null;
            detailInstall = 0;
            detailVersion = null;
            detailCatOverride = null;
            if (detailPkg == null || vm == null) return;
            try {
                detailCatOverride = Prefs.catOverride(act, detailPkg);
            } catch (Throwable ignored) {
            }
            for (int i = 0; i < vm.apps.size(); i++) {
                Painter.App a = vm.apps.get(i);
                if (detailPkg.equals(a.pkg)) {
                    detailApp = a;
                    detailRank = i + 1;
                    break;
                }
            }
            detailTotal = vm.apps.size();
            try {
                detailDaily = Store.appDaily(act, detailPkg, 91);
                String[] info = Store.appInfo(act, detailPkg);
                detailInstall = Long.parseLong(info[0]);
                detailVersion = info[1];
            } catch (Throwable ignored) {
            }
        }

        // ---------------------------------------------------------- 绘制
        @Override protected void onDraw(Canvas c) {
            if (!ready) return;          // 首次取数还没回来，先留背景色，别闪一下"没有数据"
            int w = getWidth(), hh = getHeight();
            int pt = getPaddingTop();
            int pb = getPaddingBottom();
            bodyTop = (int) (pt + dp(Painter.HEADER_H));
            bodyBottom = hh - pb;
            if (bodyBottom < bodyTop) bodyBottom = bodyTop;

            Paint P = new Paint();
            P.setColor(Painter.BG);
            c.drawRect(0f, 0f, w, hh, P);

            c.save();
            c.clipRect(0f, bodyTop, w, bodyBottom);
            c.translate(0f, bodyTop - scrollY);
            Painter.hitReset();
            try {
                contentH = drawPage(c, w);
            } catch (Throwable t) {
                contentH = dp(600);
                drawError(c, w, t);
            }
            // 按压反馈：手指按住哪一行，哪一行就亮一点
            if (pressedKey != null) {
                float[] r = Painter.hitRect(pressedKey);
                if (r != null) {
                    P.setColor(0x16FFFFFF);
                    c.drawRect(r[0], r[1], r[2], r[3], P);
                }
            }
            c.restore();

            maxScroll = Math.max(0, contentH - (bodyBottom - bodyTop));
            if (scrollY > maxScroll) scrollY = maxScroll;
            if (scrollY < 0) scrollY = 0;

            // 顶栏压在上面
            P.setColor(Painter.BG);
            c.drawRect(0f, 0f, w, bodyTop, P);
            c.save();
            c.translate(0f, pt);
            try {
                if (detailPkg != null) {
                    Painter.headerDetail(c, w, detailApp == null ? "应用" : detailApp.label);
                } else {
                    Painter.header(c, w, settings ? Painter.TAB_SETTINGS : tab);
                }
            } catch (Throwable t) {
                drawError(c, w, t);
            }
            c.restore();
        }

        float drawPage(Canvas c, float w) {
            if (detailPkg != null) {
                if (detailApp == null) {
                    Painter.empty(c, w, dp(160), "这个应用今天没有记录");
                    return dp(300);
                }
                return PageAppDetail.draw(c, w, vm, detailApp, detailRank, detailTotal,
                        detailDaily, detailInstall, detailVersion, detailCatOverride, picking,
                        catNamesAll);
            }
            if (settings) {
                return PageSettings.draw(c, w, limitMin, remind, seconds,
                        customCats, customCounts, builtinSummary, stored, firstTs,
                        bakFiles, bakBytes, version);
            }
            if (!granted || vm == null) {
                return drawPermission(c, w);
            }
            if (tab == Painter.TAB_HISTORY) {
                return PageHistory.draw(c, w, vm, stored, firstTs);
            }
            return PageToday.draw(c, w, vm);
        }

        float drawPermission(Canvas c, float w) {
            float y = dp(36);
            Painter.text(c, "需要一项系统权限", dp(20), y, 12, Painter.MUTED, Painter.CJK);
            Painter.text(c, "使用情况访问", dp(20), y + dp(34), 24, Painter.FG, Painter.CJKB);
            String[] lines = {
                    "屏幕时间不读你的内容，只读系统里记的事件：",
                    "亮屏、息屏、解锁、哪个应用在前台。",
                    "",
                    "打开「使用情况访问」，在列表里找到",
                    "「Terminator」，允许即可。",
            };
            float ly = y + dp(70);
            for (String s : lines) {
                if (s.length() > 0) Painter.text(c, s, dp(20), ly, 13, Painter.MUTED, Painter.CJK);
                ly += dp(22);
            }
            float by = ly + dp(20);
            float bw = dp(112), bh = dp(40);
            Painter.round(c, dp(20), by, dp(20) + bw, by + bh, 8f, Painter.ACC);
            Painter.textC(c, "去开启", dp(20) + bw / 2f, by + bh / 2f + dp(5), 14, 0xFFFFFFFF, Painter.CJKB);
            Painter.hit(dp(16), by - dp(6), dp(20) + bw + dp(12), by + bh + dp(6), "grant");
            Painter.text(c, "回来之后会自动刷新", dp(20), by + bh + dp(26), 12, Painter.FAINT, Painter.CJK);
            return by + bh + dp(60);
        }

        void drawError(Canvas c, float w, Throwable t) {
            Paint P = new Paint();
            P.setColor(Painter.RED);
            P.setTextSize(dp(11));
            P.setTypeface(Painter.CJK);
            c.drawText("绘制出错：" + t, dp(12), dp(40), P);
            StackTraceElement[] st = t.getStackTrace();
            for (int i = 0; i < Math.min(6, st.length); i++) {
                c.drawText(st[i].toString(), dp(12), dp(56 + i * 16), P);
            }
        }

        // ---------------------------------------------------------- 交互
        void onShow() {
            h.removeCallbacks(tick);
            h.postDelayed(tick, 60000L);
        }

        void onHide() {
            h.removeCallbacks(tick);
        }

        boolean back() {
            if (detailPkg != null) {
                detailPkg = null;
                picking = false;
                scrollY = 0;
                invalidate();
                return true;
            }
            if (settings) {
                settings = false;
                scrollY = 0;
                invalidate();
                return true;
            }
            return false;
        }

        void openUsageSettings() {
            try {
                act.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            } catch (Throwable t) {
                try {
                    act.startActivity(new Intent(Settings.ACTION_SETTINGS));
                } catch (Throwable ignored) {
                }
            }
        }

        void onHit(String key) {
            if (key.startsWith("limit:")) {
                limitMin = Integer.parseInt(key.substring(6));
                Prefs.setLimitMin(act, limitMin);
                Store.scheduleLimit(act);
                if (vm != null) vm.limitMin = limitMin;
                invalidate();
                return;
            }
            if (key.equals("seconds")) {
                seconds = !seconds;
                Prefs.setSeconds(act, seconds);
                Painter.SECONDS = seconds;
                invalidate();
                return;
            }
            if (key.equals("restorebak")) {
                confirmRestore();
                invalidate();
                return;
            }
            if (key.equals("remind")) {
                remind = !remind;
                Prefs.setRemind(act, remind);
                Store.scheduleLimit(act);
                invalidate();
                return;
            }
            if (key.equals("export")) {
                act.exportBackup();
                return;
            }
            if (key.equals("import")) {
                act.importBackup();
                return;
            }
            if (key.equals("grant")) {
                openUsageSettings();
                return;
            }
            if (key.startsWith("seg:")) {
                int m = Integer.parseInt(key.substring(4));
                if (raw != m) {
                    raw = m;
                    scrollY = 0;
                    rebuild();
                }
                return;
            }
            if (key.startsWith("pm:")) {
                int m = Integer.parseInt(key.substring(3));
                if (pm != m) {
                    pm = m;
                    scrollY = 0;
                    rebuild();
                }
                return;
            }
            if (key.equals("newcat")) {
                newCategory();
                return;
            }
            if (key.startsWith("delcat:")) {
                deleteCategory(key.substring(7));
                return;
            }
            if (key.equals("pickcat")) {
                picking = !picking;
                invalidate();
                return;
            }
            if (key.startsWith("setcat:")) {
                String v = key.substring(7);
                if (detailPkg != null) {
                    Prefs.setCatOverride(act, detailPkg, "auto".equals(v) ? null : v);
                }
                picking = false;
                // 分类是在 Data.load 里算的，必须重新读一遍数据
                reload();
                return;
            }
            if (key.startsWith("app:")) {
                openDetail(key.substring(4));
                return;
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            int w = getWidth();
            float x = e.getX(), y = e.getY();
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downY = lastY = y;
                    dragging = false;
                    scroller.forceFinished(true);
                    if (vt == null) vt = VelocityTracker.obtain();
                    else vt.clear();
                    vt.addMovement(e);
                    pressedKey = ready ? Painter.hitAt(x, y - bodyTop + scrollY) : null;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    if (vt != null) vt.addMovement(e);
                    float dy = lastY - y;
                    lastY = y;
                    if (Math.abs(y - downY) > slop || dragging) {
                        dragging = true;
                        if (pressedKey != null) {
                            pressedKey = null;
                            invalidate();
                        }
                        scrollY += dy;
                        if (scrollY < 0) scrollY = 0;
                        if (scrollY > maxScroll) scrollY = maxScroll;
                        invalidate();
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (pressedKey != null) {
                        pressedKey = null;
                        invalidate();
                    }
                    if (!dragging) {
                        tap(x, y, w);
                    } else if (e.getAction() == MotionEvent.ACTION_UP) {
                        // 用真实速度，别再用「位移乘 8」——那样快滑慢滑手感一样
                        float v = 0;
                        if (vt != null) {
                            vt.addMovement(e);
                            vt.computeCurrentVelocity(1000);
                            v = -vt.getYVelocity();
                        }
                        if (Math.abs(v) < 120f) v = 0;
                        scroller.fling(0, (int) scrollY, 0, (int) v,
                                0, 0, 0, (int) Math.max(0, maxScroll));
                        invalidate();
                    }
                    if (vt != null) vt.recycle();
                    vt = null;
                    dragging = false;
                    return true;
                default:
                    return true;
            }
        }

        void tap(float x, float y, int w) {
            int pt = getPaddingTop();
            float hy = y - pt;

            // 详情页只认返回箭头
            if (detailPkg != null) {
                if (Painter.backHit().contains(x, hy)) back();
                return;
            }

            // 齿轮
            RectF gear = Painter.gearHit(w);
            if (gear.contains(x, hy)) {
                openSettings();
                return;
            }
            // tabs
            if (hy > dp(44) && hy < dp(84)) {
                if (settings) {
                    settings = false;
                    scrollY = 0;
                    invalidate();
                    return;
                }
                float tx = dp(20);
                for (int i = 0; i < Painter.TAB_NAMES.length; i++) {
                    String label = Painter.TAB_NAMES[i];
                    float tw = Painter.width(label, 14, i == tab ? Painter.CJKB : Painter.CJK);
                    if (x > tx - dp(10) && x < tx + tw + dp(10)) {
                        setTab(i);
                        return;
                    }
                    tx += tw + dp(22);
                }
                return;
            }
            // 内容
            if (hy <= bodyTop - pt) return;
            float cx = x;
            float cy = y - bodyTop + scrollY;
            String key = Painter.hitAt(cx, cy);
            if (key != null) onHit(key);
        }

        @Override public void computeScroll() {
            if (scroller.computeScrollOffset()) {
                scrollY = scroller.getCurrY();
                if (scrollY < 0) scrollY = 0;
                if (scrollY > maxScroll) scrollY = maxScroll;
                invalidate();
            }
        }
    }
}
