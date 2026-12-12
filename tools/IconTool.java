import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * 把 docs/icon-raw.jpg（深色底 + 靛蓝圆弧时钟）做成安卓自适应图标的前景层。
 *
 * 步骤：按亮度把近黑背景抠成透明 → 裁到主体外接框 →
 * 缩到前景层的 ~59%（自适应图标安全区）→ 居中放进透明画布。
 */
public class IconTool {

    static final int FG = 432;   // 108dp @ xxxhdpi
    static final int FULL = 192; // 老式方图标
    static double FILL = 0.52;   // 主体占前景层比例：要装得进自适应图标的圆形安全区

    public static void main(String[] a) throws Exception {
        if (a.length > 3) FILL = Double.parseDouble(a[3]);
        File in = new File(a[0]);
        File outDir = new File(a[1]);
        outDir.mkdirs();

        BufferedImage src = ImageIO.read(in);
        int W = src.getWidth(), H = src.getHeight();

        // ---------- 1. 估背景亮度和前景色
        double bgLum = 0;
        int[] xs = {2, W - 3, 2, W - 3};
        int[] ys = {2, 2, H - 3, H - 3};
        for (int i = 0; i < 4; i++) bgLum += lum(rgb(src, xs[i], ys[i]));
        bgLum /= 4;

        long sr = 0, sg = 0, sb = 0, cnt = 0;
        double maxLum = 0;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int p = rgb(src, x, y);
                double l = lum(p);
                if (l > maxLum) maxLum = l;
            }
        }
        double cut = (bgLum + maxLum) / 2;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int p = rgb(src, x, y);
                if (lum(p) >= cut) {
                    sr += (p >> 16) & 0xFF;
                    sg += (p >> 8) & 0xFF;
                    sb += p & 0xFF;
                    cnt++;
                }
            }
        }
        if (cnt == 0) { System.out.println("没找到主体"); return; }
        int fgR = (int) (sr / cnt), fgG = (int) (sg / cnt), fgB = (int) (sb / cnt);
        // 背景色也从四角取
        int c0 = rgb(src, 2, 2);
        final int bgR = (c0 >> 16) & 0xFF, bgG = (c0 >> 8) & 0xFF, bgB = c0 & 0xFF;
        double fgLum = lum((fgR << 16) | (fgG << 8) | fgB);
        System.out.printf("bgLum=%.1f  fg=#%02X%02X%02X  fgLum=%.1f%n", bgLum, fgR, fgG, fgB, fgLum);

        // ---------- 2. 按亮度反推 alpha，颜色统一成前景色（边缘才不会发黑）
        BufferedImage cutImg = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        int minX = W, minY = H, maxX = -1, maxY = -1;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int p = rgb(src, x, y);
                double l = lum(p);
                double t = (l - bgLum) / Math.max(1e-6, fgLum - bgLum);
                if (t < 0) t = 0;
                if (t > 1) t = 1;
                // 黑底带 JPEG 噪点，太弱的一律当作背景，不然会留一片白麻点
                if (t < 0.12) { cutImg.setRGB(x, y, 0); continue; }
                int al = (int) Math.round(t * 255);
                // 反解出没被背景混过的原色，保留原图那点渐变，边缘也不发黑
                int or = fgR, og = fgG, ob = fgB;
                if (t >= 0.35) {   // 半透明的边缘直接用前景色，弱像素反解会放大噪声
                    int pr = (p >> 16) & 0xFF, pg = (p >> 8) & 0xFF, pb = p & 0xFF;
                    or = un(pr, bgR, t);
                    og = un(pg, bgG, t);
                    ob = un(pb, bgB, t);
                }
                cutImg.setRGB(x, y, (al << 24) | (or << 16) | (og << 8) | ob);
                if (al > 20) {
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
        }
        int bw = maxX - minX + 1, bh = maxY - minY + 1;
        System.out.printf("主体 bbox=%d,%d - %d,%d   (%dx%d, %.0f%% x %.0f%%)%n",
                minX, minY, maxX, maxY, bw, bh, bw * 100.0 / W, bh * 100.0 / H);

        // ---------- 3. 缩放居中
        BufferedImage fg = new BufferedImage(FG, FG, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = fg.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double scale = FG * FILL / Math.max(bw, bh);
        int dw = (int) Math.round(bw * scale), dh = (int) Math.round(bh * scale);
        int ox = (FG - dw) / 2, oy = (FG - dh) / 2;
        g.drawImage(cutImg, ox, oy, ox + dw, oy + dh, minX, minY, maxX + 1, maxY + 1, null);
        g.dispose();
        ImageIO.write(fg, "png", new File(outDir, "ic_fg.png"));

        // ---------- 4. 老式方图标（不透明，垫同色底）
        BufferedImage full = new BufferedImage(FULL, FULL, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = full.createGraphics();
        g2.setColor(new Color(0x08, 0x09, 0x0A));
        g2.fillRect(0, 0, FULL, FULL);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.drawImage(fg, 0, 0, FULL, FULL, null);
        g2.dispose();
        ImageIO.write(full, "png", new File(outDir, "ic_launcher.png"));

        System.out.printf("ic_fg.png %dx%d (主体占 %.0f%%)、ic_launcher.png %dx%d 已写出%n",
                FG, FG, FILL * 100, FULL, FULL);
    }

    static int rgb(BufferedImage b, int x, int y) { return b.getRGB(x, y) & 0xFFFFFF; }

    /** 把「前景色 a 混合在背景上」的像素反解回原色 */
    static int un(int p, int bg, double a) {
        if (a >= 0.995) return p;
        int v = (int) Math.round((p - (1 - a) * bg) / a);
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    static double lum(int p) {
        return 0.299 * ((p >> 16) & 0xFF) + 0.587 * ((p >> 8) & 0xFF) + 0.114 * (p & 0xFF);
    }
}
