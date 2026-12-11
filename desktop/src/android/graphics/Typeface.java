package android.graphics;

import java.awt.Font;
import java.io.File;

public class Typeface {
    public final Font base;
    public static final Typeface DEFAULT = new Typeface(new Font("Dialog", Font.PLAIN, 12));
    public static final Typeface DEFAULT_BOLD = new Typeface(new Font("Dialog", Font.BOLD, 12));

    public Typeface(Font f) { base = f; }

    public static Typeface fromFile(String path) {
        try {
            Font f = Font.createFont(Font.TRUETYPE_FONT, new File(path));
            return new Typeface(f);
        } catch (Throwable t) {
            System.err.println("字体加载失败 " + path + ": " + t);
            return DEFAULT;
        }
    }
}
