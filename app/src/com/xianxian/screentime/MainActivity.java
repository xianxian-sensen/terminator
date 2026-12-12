package com.xianxian.screentime;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    UI.Root root;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(Painter.BG);
            getWindow().setNavigationBarColor(Painter.BG);
        }
        root = new UI.Root(this);
        setContentView(root);
        Store.schedule(this);
        Notifier.ensure(this);
        askNotification();
    }

    @Override protected void onResume() {
        super.onResume();
        if (root != null) {
            root.reload();
            root.onShow();
            checkLimit();
            final MainActivity self = this;
            new Thread(new Runnable() {
                public void run() {
                    // 库像是丢了（清数据、损坏）就先从私有目录的备份补回来
                    Store.autoRestore(self);
                    Store.capture(self);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            if (root != null) root.reload();
                        }
                    });
                }
            }).start();
        }
    }

    static final int REQ_EXPORT = 21;
    static final int REQ_IMPORT = 22;

    /** 导出备份：让用户选位置，不申请任何存储权限 */
    void exportBackup() {
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("text/csv");
            String name = "terminator-backup-"
                    + new SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(new Date()) + ".csv";
            i.putExtra(Intent.EXTRA_TITLE, name);
            startActivityForResult(i, REQ_EXPORT);
        } catch (Throwable t) {
            toast("这台手机没有文件选择器");
        }
    }

    void importBackup() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_IMPORT);
        } catch (Throwable t) {
            toast("这台手机没有文件选择器");
        }
    }

    void toast(final String s) {
        try {
            Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        if (req == REQ_EXPORT) {
            new Thread(new Runnable() {
                public void run() {
                    final String n = Store.writeCsvToUri(MainActivity.this, uri);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            toast(n == null ? "导出失败" : "已导出 " + n + " 条事件");
                        }
                    });
                }
            }).start();
        } else if (req == REQ_IMPORT) {
            new Thread(new Runnable() {
                public void run() {
                    final long n = Store.importCsvFromUri(MainActivity.this, uri);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            if (n < 0) {
                                toast("导入失败，文件格式不对");
                            } else {
                                toast("已恢复 " + n + " 条事件");
                                if (root != null) root.reload();
                            }
                        }
                    });
                }
            }).start();
        }
    }

    @Override public void onBackPressed() {
        if (root != null && root.back()) return;
        super.onBackPressed();
    }

    void askNotification() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                if (checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                        != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 11);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    /** 到上限就提醒一次，一天只提一次 */
    void checkLimit() {
        try {
            int lim = Prefs.limitMin(this);
            if (lim <= 0 || !Prefs.remind(this)) return;
            if (!hasUsageAccess(this)) return;
            long ms = (root != null && root.data != null) ? root.data.screenOnMs : 0;
            if (ms < lim * 60000L) return;
            long today = History.todayStart();
            if (Prefs.notifiedDay(this) == today) return;
            Prefs.setNotifiedDay(this, today);
            Notifier.limit(this, "已经亮屏 " + Painter.durShort(ms)
                    + "，超过你定的 " + Painter.durShort(lim * 60000L));
        } catch (Throwable ignored) {
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if (root != null) root.onHide();
    }

    static boolean hasUsageAccess(Context c) {
        try {
            AppOpsManager aom = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (aom == null) return false;
            int mode;
            if (Build.VERSION.SDK_INT >= 29) {
                mode = aom.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(), c.getPackageName());
            } else {
                mode = aom.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(), c.getPackageName());
            }
            if (mode == AppOpsManager.MODE_DEFAULT) {
                return c.checkCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS")
                        == android.content.pm.PackageManager.PERMISSION_GRANTED;
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }
}
