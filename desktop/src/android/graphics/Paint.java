package android.graphics;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class Paint {
    public enum Style { FILL, STROKE, FILL_AND_STROKE }
    public static final int ANTI_ALIAS_FLAG = 1;

    private static Graphics2D GM;

    int color = 0xFF000000;
    float textSize = 12f;
    Typeface typeface = Typeface.DEFAULT;
    Style style = Style.FILL;
    float strokeWidth = 1f;
    boolean aa = true;

    public Paint() {}
    public Paint(int flags) { aa = (flags & ANTI_ALIAS_FLAG) != 0; }

    public void reset() {
        color = 0xFF000000; textSize = 12f; typeface = Typeface.DEFAULT;
        style = Style.FILL; strokeWidth = 1f; aa = true;
    }
    public void setAntiAlias(boolean v) { aa = v; }
    public void setColor(int c) { color = c; }
    public void setTextSize(float v) { textSize = v; }
    public void setTypeface(Typeface tf) { typeface = tf == null ? Typeface.DEFAULT : tf; }
    public void setStyle(Style s) { style = s; }
    public void setStrokeWidth(float w) { strokeWidth = w; }

    public Font font() { return typeface.base.deriveFont(Font.PLAIN, textSize); }
    public Color awtColor() { return new Color(color, true); }
    public BasicStroke stroke() { return new BasicStroke(strokeWidth); }

    public float measureText(String s) {
        if (s == null || s.isEmpty()) return 0;
        if (GM == null) GM = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        FontMetrics fm = GM.getFontMetrics(font());
        return fm.stringWidth(s);
    }
}
