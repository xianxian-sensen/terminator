package preview;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.xianxian.screentime.Cats;
import com.xianxian.screentime.PageAppDetail;
import com.xianxian.screentime.PageHistory;
import com.xianxian.screentime.PageSettings;
import com.xianxian.screentime.PageToday;
import com.xianxian.screentime.Painter;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import com.xianxian.screentime.Cats;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** 用与手机完全相同的 Painter/Page 代码，在桌面渲染出预览图。 */
public class Preview {

    static final float DEN = 3f;
    static final int W = 390, H = 844, HEADER = 100;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Painter.DEN = DEN;
        Painter.INTER = Typeface.fromFile("/tmp/Inter.ttf");
        Painter.CJK = Typeface.DEFAULT;
        Painter.CJKB = Typeface.DEFAULT_BOLD;

        if (args.length >= 2) {
            BufferedImage one = render(args[0]);
            ImageIO.write(one, "png", new File(args[1]));
            System.out.println("wrote " + args[1] + " " + one.getWidth() + "x" + one.getHeight());
            return;
        }
        String out = args.length > 0 ? args[0] : "/tmp/preview.png";

        BufferedImage a = render("today");
        BufferedImage b = render("todayapps");
        BufferedImage c = render("history");
        BufferedImage d = render("detail");
        BufferedImage e = render("settings");

        int gap = 60;
        BufferedImage all = new BufferedImage(
                a.getWidth() * 5 + gap * 4, a.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = all.createGraphics();
        g.setColor(new Color(0x14, 0x15, 0x16));
        g.fillRect(0, 0, all.getWidth(), all.getHeight());
        BufferedImage[] arr = {a, b, c, d, e};
        for (int i = 0; i < arr.length; i++) {
            g.drawImage(arr[i], i * (a.getWidth() + gap), 0, null);
        }
        g.dispose();
        ImageIO.write(all, "png", new File(out));
        System.out.println("wrote " + out + " " + all.getWidth() + "x" + all.getHeight());
    }

    static BufferedImage render(String page) throws Exception {
        int pw = (int) (W * DEN), ph = (int) (H * DEN), hh = (int) (HEADER * DEN);
        BufferedImage out = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0x08, 0x09, 0x0A));
        g.fillRect(0, 0, pw, ph);
        g.dispose();

        Bitmap head = Bitmap.createBitmap(pw, hh, Bitmap.Config.ARGB_8888);
        Canvas hc = new Canvas(head);
        hc.g.setColor(new java.awt.Color(0x08090A));
        hc.g.fillRect(0, 0, pw, hh);
        if ("detail".equals(page) || "detailpick".equals(page)) {
            Painter.VM vm = vm();
            Painter.headerDetail(hc, pw, vm.apps.get(0).label);
        } else {
        int tab = "history".equals(page) ? Painter.TAB_HISTORY
                : "settings".equals(page) ? Painter.TAB_SETTINGS
                : Painter.TAB_TODAY;
        Painter.header(hc, pw, tab);
        }

        Bitmap body = Bitmap.createBitmap(pw, ph - hh, Bitmap.Config.ARGB_8888);
        Canvas bc = new Canvas(body);
        bc.g.setColor(new java.awt.Color(0x08090A));
        bc.g.fillRect(0, 0, pw, ph - hh);

        Painter.hitReset();
        if ("today".equals(page)) PageToday.draw(bc, pw, vm());
        else if ("todayapps".equals(page)) { Painter.VM t = vm(); t.pm = 1; PageToday.draw(bc, pw, t); }
        else if ("history".equals(page)) PageHistory.draw(bc, pw, vm(), 18432, ts(0));
        else if ("settings".equals(page)) {
            List<String> cats = new ArrayList<>();
            cats.add("健身");
            cats.add("副业");
            List<Integer> counts = new ArrayList<>();
            counts.add(2);
            counts.add(1);
            PageSettings.draw(bc, pw, 300, true, true, cats, counts,
                    "社交 2 · 视频 2 · 工具 4 · 影像 1", 18432, ts(0), 12, 328192, "1.0.0");
        }
        else {
            Painter.VM v = vm();
            long[] daily = new long[91];
            long now = System.currentTimeMillis();
            for (int i = 0; i < 91; i++) {
                int seed = (int) (((now - (90 - i) * 86400000L) / 86400000L) % 71);
                double rnd = Math.abs(Math.sin(seed * 7.771) * 43758.5453) % 1.0;
                daily[i] = (long) (rnd * 1.6 * 3600000L);
            }
            daily[90] = v.apps.get(0).ms;
            boolean pick = "detailpick".equals(page);
            List<String> catNames = new ArrayList<>();
            catNames.add("自动");
            for (String b : Cats.BUILTIN) catNames.add(b);
            catNames.add("健身");
            catNames.add("副业");
            PageAppDetail.draw(bc, pw, v, v.apps.get(0), 1, v.apps.size(), daily,
                    now - 137L * 86400000L, "5.67.230005679", pick ? "社交" : null, pick, catNames);
        }

        g = out.createGraphics();
        g.drawImage(head.img, 0, 0, null);
        g.drawImage(body.img, 0, hh, null);
        g.dispose();
        return out;
    }

    static long ts(int hour) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static Painter.VM vm() {
        Painter.VM v = new Painter.VM();
        v.limitMin = 300;
        v.unlocks = 87;
        v.switches = 312;

        // 亮屏分钟
        int[][] onRanges = {{8, 9}, {12, 13}, {18, 20}, {20, 22}, {22, 23}};
        for (int[] r : onRanges) {
            for (int m = r[0] * 60; m < r[1] * 60 && m < 1440; m++) v.minuteOn[m] = true;
        }
        v.screenOnMs = 5 * 3600000L + 12 * 60000L;
        v.fgMs = 4 * 3600000L + 52 * 60000L;

        // 会话
        String[][] apps = {
                {"小红书", "社交", "102", "com.xingin.xhs"},
                {"微信", "社交", "58", "com.tencent.mm"},
                {"哔哩哔哩", "视频", "41", "tv.danmaku.bili"},
                {"抖音", "视频", "36", "com.ss.android.ugc.aweme"},
                {"浏览器", "工具", "24", "com.android.chrome"},
                {"设置", "工具", "12", "com.android.settings"},
                {"备忘录", "工具", "9", "com.miui.notes"},
                {"相册", "影像", "7", "com.miui.gallery"},
        };
        // 用真实时间构造一段段
        long[] starts = {ts(20) + 11 * 60000L + 23000L, ts(20) + 15 * 60000L + 7000L,
                ts(20) + 41 * 60000L + 51000L, ts(21) + 4 * 60000L + 12000L,
                ts(21) + 26 * 60000L + 38000L, ts(21) + 41 * 60000L + 9000L,
                ts(22) + 0 * 60000L + 44000L, ts(22) + 30 * 60000L + 15000L};
        int[] durMin = {36, 26, 17, 5, 15, 4, 9, 12};
        for (int i = 0; i < 8; i++) {
            Painter.Session s = new Painter.Session();
            s.start = starts[i];
            s.end = starts[i] + durMin[i] * 60000L + 17000L;
            s.pkg = apps[i][3];
            s.label = apps[i][0];
            s.cat = apps[i][1];
            s.opens = i % 3 == 0 ? 2 : 1;
            s.ongoing = i == 7;
            v.sessions.add(s);
        }

        // 应用
        for (String[] a : apps) {
            Painter.App p = new Painter.App();
            p.pkg = a[3];
            p.label = a[0];
            p.cat = a[1];
            p.ms = Long.parseLong(a[2]) * 60000L;
            p.opens = 2 + a[0].length();
            p.share = p.ms / 292.0f;
            p.minutes = new boolean[1440];
            int base = (a[0].hashCode() & 0x7fffffff) % 900 + 300;
            for (int m = base; m < base + 20 && m < 1440; m++) p.minutes[m] = true;
            v.apps.add(p);
        }
        // 分类
        String[] cats = {Cats.SOCIAL, Cats.VIDEO, Cats.TOOL, Cats.PHOTO};
        long[] ms = {160, 77, 45, 7};
        for (int i = 0; i < cats.length; i++) {
            Painter.CatTotal ct = new Painter.CatTotal();
            ct.name = cats[i];
            ct.ms = ms[i] * 60000L;
            ct.color = Cats.color(cats[i]);
            v.cats.add(ct);
        }

        // 91 天
        long now = System.currentTimeMillis();
        for (int i = 90; i >= 0; i--) {
            long t = now - i * 86400000L;
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(t);
            Painter.Day d = new Painter.Day();
            d.date = (c.get(Calendar.MONTH) + 1) + "月" + c.get(Calendar.DAY_OF_MONTH) + "日";
            d.dayOfMonth = c.get(Calendar.DAY_OF_MONTH);
            int dow = c.get(Calendar.DAY_OF_WEEK);
            String[] wd = {"日", "一", "二", "三", "四", "五", "六"};
            d.weekday = "周" + wd[dow - 1];
            d.today = i == 0;
            d.hasData = true;
            int seed = (int) ((t / 86400000L) % 97);
            long base = (long) (Math.abs(Math.sin(seed * 12.9898) * 43758.5453)) % 1;
            double rnd = Math.abs(Math.sin(seed * 12.9898) * 43758.5453) % 1.0;
            d.screenOnMs = (long) ((2.2 + rnd * 4.4) * 3600000L);
            d.unlocks = 40 + (int) (rnd * 90);
            if (i == 0) d.screenOnMs = 5 * 3600000L + 12 * 60000L;
            v.days.add(d);
        }
        return v;
    }
}
