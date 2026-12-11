package com.xianxian.screentime;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;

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
    }

    @Override protected void onResume() {
        super.onResume();
        if (root != null) {
            root.reload();
            root.onShow();
            final MainActivity self = this;
            new Thread(new Runnable() {
                public void run() {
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
