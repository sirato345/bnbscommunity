package com.finance.view.component.stick;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/* 画线显示开关图标：睁眼为轮廓加瞳孔，闭眼为斜线 */
public final class EyeDrawable extends Drawable {
    private final int size;
    private final boolean closed;
    private final int color;

    public EyeDrawable(int size, boolean closed, int color) {
        this.size = size;
        this.closed = closed;
        this.color = color;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float width = b.width();
        float height = b.height();
        float stroke = Math.max(1f, width * 0.07f);
        float cx = b.left + width / 2f;
        float cy = b.top + height / 2f;
        float halfWidth = width * 0.45f;
        float halfHeight = width * 0.22f;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setStrokeWidth(stroke);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        Path outline = new Path();
        outline.moveTo(cx - halfWidth, cy);
        // 二次贝塞尔曲线的控制点取两倍高度，使曲线顶点正好在 halfHeight 处
        outline.quadTo(cx, cy - 2 * halfHeight, cx + halfWidth, cy);
        outline.quadTo(cx, cy + 2 * halfHeight, cx - halfWidth, cy);
        canvas.drawPath(outline, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, width * 0.13f, paint);
        if (closed) {
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(b.left + width * 0.15f, b.bottom - height * 0.15f,
                    b.right - width * 0.15f, b.top + height * 0.15f, paint);
        }
    }

    @Override
    public int getIntrinsicWidth() {
        return size;
    }

    @Override
    public int getIntrinsicHeight() {
        return size;
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
