package com.wangzhenhua.pbvault;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** 密码强度：四段条 + 熵值文字。 */
public class StrengthView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private double bits = 0;
    private String label = "";
    private int color = 0xFF6B7280;

    public StrengthView(Context c) { super(c); }

    public void setStrength(double bits, String label, int color) {
        this.bits = bits;
        this.label = label;
        this.color = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float gap = 6 * getResources().getDisplayMetrics().density;
        float bw = (w - gap * 3) / 4f;
        int filled = bits >= 100 ? 4 : bits >= 75 ? 3 : bits >= 55 ? 2 : bits > 0 ? 1 : 0;
        for (int i = 0; i < 4; i++) {
            r.set(i * (bw + gap), 0, i * (bw + gap) + bw, h * 0.55f);
            p.setColor(i < filled ? color : 0x33FFFFFF);
            c.drawRoundRect(r, h * 0.27f, h * 0.27f, p);
        }
        if (bits > 0) {
            p.setColor(0xFF9AA1B2);
            p.setTextSize(h * 0.32f);
            c.drawText(String.format("%.0f bit · %s", bits, label), 0, h, p);
        }
    }
}
