package com.wangzhenhua.pbvault;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** 液态玻璃：半透明底 + 高光 + 触点反射（手指按下时增强）。 */
public class GlassDrawable extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hi = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float radius;

    private float hx = -1, hy = -1;
    private float intensity = 0f; // 0..1，手指按下时 1

    public GlassDrawable(float radiusDp, float density) {
        this.radius = radiusDp * density;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(density);
    }

    public void setHotspot(float x, float y, float intensity) {
        this.hx = x;
        this.hy = y;
        this.intensity = intensity;
        invalidateSelf();
    }

    public float intensity() { return intensity; }

    @Override
    public void draw(Canvas c) {
        r.set(getBounds());
        float w = r.width(), h = r.height();

        int base = (int) (0x33 + 0x26 * intensity) << 24;
        fill.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[]{base | 0x00FFFFFF, 0x14FFFFFF, 0x0AFFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, fill);

        // 顶部折射亮边
        int hiA = (int) (0x40 + 0x50 * intensity) << 24;
        hi.setShader(new LinearGradient(r.left, r.top, r.left, r.top + h * 0.5f,
                new int[]{hiA | 0x00FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, hi);

        // 触点反射：手指附近泛起一圈光
        if (intensity > 0.01f && hx >= 0) {
            float rr = Math.max(w, h) * 0.55f;
            int a = (int) (0x59 * intensity) << 24;
            hot.setShader(new RadialGradient(hx, hy, rr,
                    new int[]{a | 0x00FFFFFF, 0x1AFFFFFF, 0x00000000},
                    new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, radius, radius, hot);
        }

        edge.setColor(0x3DFFFFFF + 0);
        edge.setAlpha((int) (0x3D + 0x60 * intensity));
        c.drawRoundRect(r, radius, radius, edge);
    }

    @Override public void setAlpha(int a) { fill.setAlpha(a); }
    @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
}
