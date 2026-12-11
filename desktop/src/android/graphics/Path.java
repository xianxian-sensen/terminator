package android.graphics;

import java.awt.geom.Path2D;

public class Path {
    public final Path2D.Float p = new Path2D.Float();
    public enum Direction { CW, CCW }

    public void moveTo(float x, float y) { p.moveTo(x, y); }
    public void lineTo(float x, float y) { p.lineTo(x, y); }
    public void close() { p.closePath(); }
    public void addRoundRect(RectF r, float rx, float ry, Direction d) {
        p.append(new java.awt.geom.RoundRectangle2D.Float(r.left, r.top, r.width(), r.height(), rx * 2, ry * 2), false);
    }
}
