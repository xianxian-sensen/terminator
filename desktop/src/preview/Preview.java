package preview;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.xianxian.screentime.Painter;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 用与手机完全相同的 Painter 代码，在桌面渲染出预览图。 */
public class Preview {

    static final float DEN = 3f;
    static final int W = 390, H = 844, HEADER = 96;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Painter.DEN = DEN;
        Painter.INTER = Typeface.fromFile("/tmp/Inter.ttf");
        Painter.CJK = Typeface.DEFAULT;
        Painter.CJKB = Typeface.DEFAULT_BOLD;

        Bitmap a = render(Painter.TAB_TIMELINE);
        Bitmap b = render(Painter.TAB_APPS);

        BufferedImage out = new BufferedImage(a.getWidth() * 2 + 132, a.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0, 0, 0));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.drawImage(a.img, 0, 0, null);
        g.drawImage(b.img, a.getWidth() + 132, 0, null);
        g.dispose();
        ImageIO.write(out, "png", new File("/tmp/preview.png"));
        System.out.println("wrote /tmp/preview.png " + out.getWidth() + "x" + out.getHeight());
    }

    static Bitmap render(int tab) {
        int pw = (int) (W * DEN), ph = (int) (H * DEN), hh = (int) (HEADER * DEN);

        Bitmap head = Bitmap.createBitmap(pw, hh, Bitmap.Config.ARGB_8888);
        Canvas hc = new Canvas(head);
        hc.g.setColor(new Color(0x08090A));
        hc.g.fillRect(0, 0, pw, hh);
        Painter.header(hc, pw, tab, 0);

        Bitmap body = Bitmap.createBitmap(pw, ph - hh, Bitmap.Config.ARGB_8888);
        Canvas bc = new Canvas(body);
        bc.g.setColor(new Color(0x08090A));
        bc.g.fillRect(0, 0, pw, ph - hh);
        Painter.VM vm = vm();
        vm.tab = tab;
        if (tab == Painter.TAB_TIMELINE) Painter.timeline(bc, pw, vm);
        else Painter.apps(bc, pw, vm);

        Bitmap full = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        Graphics2D fg = full.img.createGraphics();
        fg.setColor(new Color(0x08090A));
        fg.fillRect(0, 0, pw, ph);
        fg.drawImage(head.img, 0, 0, null);
        fg.drawImage(body.img, 0, hh, null);
        fg.dispose();
        return full;
    }

    static Painter.VM vm() {
        Painter.VM v = new Painter.VM();
        v.screenOnMs = (5 * 60 + 12) * 60000L;
        v.fgMs = (long) (v.screenOnMs * 0.94);
        v.unlocks = 87;
        v.switches = 312;

        // 24 小时：亮屏段与前台段（示意）
        int[][] on = {{7, 9}, {10, 11}, {13, 17}, {18, 20}, {20, 22}};
        int[][] app = {{7, 8}, {10, 11}, {14, 17}, {20, 22}};
        for (int[] r : on) for (int m = r[0] * 60; m < r[1] * 60 && m < 1440; m++) v.minuteOn[m] = true;
        for (int[] r : app) for (int m = r[0] * 60; m < r[1] * 60 && m < 1440; m++) v.minuteApp[m] = true;

        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, 21);
        cal.set(java.util.Calendar.MINUTE, 56);
        cal.set(java.util.Calendar.SECOND, 0);
        long t = cal.getTimeInMillis();
        add(v, Painter.T_SCREEN_OFF, t, "", 2 * 60000L);
        add(v, Painter.T_APP_CLOSE, t - 15 * 60000L, "小红书", 15 * 60000L);
        add(v, Painter.T_APP_OPEN, t - 30 * 60000L, "小红书", 0);
        add(v, Painter.T_APP_CLOSE, t - 34 * 60000L, "微信", 4 * 60000L);
        add(v, Painter.T_APP_OPEN, t - 38 * 60000L, "微信", 0);
        add(v, Painter.T_UNLOCK, t - 39 * 60000L, "", 0);
        add(v, Painter.T_SCREEN_OFF, t - 58 * 60000L, "", 19 * 60000L);
        add(v, Painter.T_APP_CLOSE, t - 75 * 60000L, "哔哩哔哩", 17 * 60000L);
        add(v, Painter.T_APP_OPEN, t - 92 * 60000L, "哔哩哔哩", 0);
        add(v, Painter.T_UNLOCK, t - 94 * 60000L, "", 0);
        add(v, Painter.T_SCREEN_OFF, t - 97 * 60000L, "", 3 * 60000L);
        add(v, Painter.T_APP_CLOSE, t - 101 * 60000L, "设置", 4 * 60000L);
        add(v, Painter.T_APP_OPEN, t - 105 * 60000L, "设置", 0);

        String[][] apps = {{"小红书", "102"}, {"微信", "58"}, {"哔哩哔哩", "41"}, {"抖音", "36"},
                {"浏览器", "24"}, {"设置", "12"}, {"备忘录", "9"}, {"相册", "7"}};
        for (String[] a : apps) {
            Painter.App p = new Painter.App();
            p.label = a[0];
            p.ms = Long.parseLong(a[1]) * 60000L;
            p.icon = tile(a[0], (int) (26 * DEN));
            v.apps.add(p);
        }
        return v;
    }

    static void add(Painter.VM v, int type, long ts, String label, long dur) {
        Painter.Ev e = new Painter.Ev();
        e.type = type;
        e.ts = ts;
        e.label = label;
        e.durMs = dur;
        v.events.add(e);
    }

    /** 占位图标：圆角方块 + 一个字 */
    static Bitmap tile(String name, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        c.g.setColor(new Color(0x1E2030));
        c.g.fill(new java.awt.geom.RoundRectangle2D.Float(0, 0, size, size, size * 0.25f, size * 0.25f));
        c.g.setColor(new Color(0x9AA0E0));
        c.g.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, (int) (size * 0.5f)));
        String ch = name.substring(0, 1);
        int sw = c.g.getFontMetrics().stringWidth(ch);
        c.g.drawString(ch, (size - sw) / 2f, size * 0.68f);
        return b;
    }
}
