package android.graphics;

import java.awt.image.BufferedImage;

public class Bitmap {
    public enum Config { ARGB_8888 }
    public final BufferedImage img;
    private Bitmap(BufferedImage i) { img = i; }
    public static Bitmap createBitmap(int w, int h, Config c) {
        return new Bitmap(new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB));
    }
    public int getWidth() { return img.getWidth(); }
    public int getHeight() { return img.getHeight(); }
}
