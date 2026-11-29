package com.wangzhenhua.pbvault;

import android.content.Context;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;

/** 一个玻璃卡片：手指按下时触点反射增强，松手淡出。 */
public class GlassCard extends LinearLayout {
    private final GlassDrawable glass;
    private float lastX, lastY;

    public GlassCard(Context c, float density) {
        super(c);
        setOrientation(VERTICAL);
        glass = new GlassDrawable(22, density);
        setBackground(glass);
        setClipToOutline(false);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        lastX = e.getX();
        lastY = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                glass.setHotspot(lastX, lastY, 1f);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                glass.setHotspot(lastX, lastY, 0f);
                break;
        }
        return super.dispatchTouchEvent(e);
    }

    /** 让光点缓慢移动，模拟液体感。 */
    public void sweepTo(float x, float y, float intensity) {
        glass.setHotspot(x, y, intensity);
    }
}
