package android.graphics;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

public class Canvas {
    public final Graphics2D g;

    public Canvas(Bitmap b) {
        g = b.img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private void style(Paint p) {
        if (p.style == Paint.Style.FILL || p.style == Paint.Style.FILL_AND_STROKE) {
            g.setPaint(p.awtColor());
            g.setStroke(new BasicStroke(0f));
        } else {
            g.setPaint(null);
        }
    }

    private void fill(Paint p) { g.setPaint(p.awtColor()); }
    private void stroke(Paint p) { g.setPaint(p.awtColor()); g.setStroke(p.stroke()); }

    public void drawText(String s, float x, float y, Paint p) {
        g.setFont(p.font());
        g.setPaint(p.awtColor());
        g.drawString(s, x, y);
    }

    public void drawLine(float x1, float y1, float x2, float y2, Paint p) {
        g.setPaint(p.awtColor());
        g.setStroke(p.stroke());
        g.draw(new java.awt.geom.Line2D.Float(x1, y1, x2, y2));
    }

    public void drawRect(float l, float t, float r, float b, Paint p) {
        drawRectFloat(l, t, r, b, p);
    }

    public void drawRect(RectF rc, Paint p) {
        drawRectFloat(rc.left, rc.top, rc.right, rc.bottom, p);
    }

    private void drawRectFloat(float l, float t, float r, float b, Paint p) {
        Rectangle2D.Float sh = new Rectangle2D.Float(l, t, r - l, b - t);
        if (p.style == Paint.Style.FILL || p.style == Paint.Style.FILL_AND_STROKE) { fill(p); g.fill(sh); }
        if (p.style != Paint.Style.FILL) { stroke(p); g.draw(sh); }
    }

    public void drawRoundRect(RectF rc, float rx, float ry, Paint p) {
        RoundRectangle2D.Float sh = new RoundRectangle2D.Float(rc.left, rc.top, rc.width(), rc.height(), rx * 2, ry * 2);
        if (p.style == Paint.Style.FILL || p.style == Paint.Style.FILL_AND_STROKE) { fill(p); g.fill(sh); }
        if (p.style != Paint.Style.FILL) { stroke(p); g.draw(sh); }
    }

    public void drawCircle(float cx, float cy, float r, Paint p) {
        Ellipse2D.Float sh = new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2);
        if (p.style == Paint.Style.FILL || p.style == Paint.Style.FILL_AND_STROKE) { fill(p); g.fill(sh); }
        if (p.style != Paint.Style.FILL) { stroke(p); g.draw(sh); }
    }

    public void drawOval(RectF rc, Paint p) {
        Ellipse2D.Float sh = new Ellipse2D.Float(rc.left, rc.top, rc.width(), rc.height());
        if (p.style == Paint.Style.FILL || p.style == Paint.Style.FILL_AND_STROKE) { fill(p); g.fill(sh); }
        if (p.style != Paint.Style.FILL) { stroke(p); g.draw(sh); }
    }

    public void drawArc(RectF rc, float start, float sweep, boolean useCenter, Paint p) {
        Arc2D.Float sh = new Arc2D.Float(rc.left, rc.top, rc.width(), rc.height(), -start, -sweep,
                useCenter ? Arc2D.PIE : Arc2D.OPEN);
        if (p.style == Paint.Style.FILL || p.style == Paint.Style.FILL_AND_STROKE) { fill(p); g.fill(sh); }
        if (p.style != Paint.Style.FILL) { stroke(p); g.draw(sh); }
    }

    public void drawPath(Path path, Paint p) {
        Path2D.Float sh = path.p;
        if (p.style == Paint.Style.FILL || p.style == Paint.Style.FILL_AND_STROKE) { fill(p); g.fill(sh); }
        if (p.style != Paint.Style.FILL) { stroke(p); g.draw(sh); }
    }

    public void drawBitmap(Bitmap b, Rect src, RectF dst, Paint p) {
        g.drawImage(b.img, (int) dst.left, (int) dst.top, (int) dst.width(), (int) dst.height(), null);
    }

    public void clipPath(Path path) { g.clip(path.p); }
}
