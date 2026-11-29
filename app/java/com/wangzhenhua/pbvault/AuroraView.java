package com.wangzhenhua.pbvault;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** 动态背景：几团缓慢漂移的光斑，供上层玻璃面板模糊。 */
public class AuroraView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long t0 = SystemClock.uptimeMillis();

    public AuroraView(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float t = (SystemClock.uptimeMillis() - t0) / 1000f;

        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF0A0C12, 0xFF141826, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        drawBlob(c, w * (0.28f + 0.08f * (float) Math.sin(t * 0.33)), h * 0.24f, w * 0.72f, 0x887C6CF5, t);
        drawBlob(c, w * (0.78f + 0.06f * (float) Math.cos(t * 0.27)), h * 0.42f, w * 0.66f, 0x556FE7DD, t + 2);
        drawBlob(c, w * (0.45f + 0.10f * (float) Math.sin(t * 0.19 + 1.7)), h * 0.80f, w * 0.85f, 0x55FF6FA5, t + 4);
    }

    private void drawBlob(Canvas c, float cx, float cy, float r, int color, float t) {
        int a = color & 0x00FFFFFF;
        p.setShader(new RadialGradient(cx, cy, r,
                new int[]{a | 0xC0000000, a | 0x40000000, 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
    }
}
