package com.finance.view.component.stick;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/* 橡皮擦图标：粉色橡皮身、蓝色擦头、白色描边 */
public final class EraserDrawable extends Drawable {
    private final int size;

    public EraserDrawable(int size) {
        this.size = size;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float width = b.width();
        float stroke = Math.max(1f, width * 0.05f);
        float height = width * 0.85f - stroke;
        float left = b.left - width * 0.03f;
        float top = b.top + (b.height() - height) / 2f;
        float bottom = top + height;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStrokeWidth(stroke);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
        Path outline = new Path();
        outline.moveTo(left + width * 0.08f, top + height * 0.64f);
        outline.lineTo(left + width * 0.57f, top + height * 0.08f);
        outline.quadTo(left + width * 0.64f, top, left + width * 0.72f, top + height * 0.07f);
        outline.lineTo(left + width * 0.91f, top + height * 0.25f);
        outline.quadTo(left + width * 0.98f, top + height * 0.32f,
                left + width * 0.91f, top + height * 0.40f);
        outline.lineTo(left + width * 0.43f, bottom);
        outline.lineTo(left + width * 0.30f, bottom);
        outline.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(255, 128, 171));
        canvas.drawPath(outline, paint);
        Path tip = new Path();
        tip.moveTo(left + width * 0.08f, top + height * 0.64f);
        tip.lineTo(left + width * 0.29f, top + height * 0.40f);
        tip.lineTo(left + width * 0.62f, top + height * 0.68f);
        tip.lineTo(left + width * 0.43f, bottom);
        tip.lineTo(left + width * 0.30f, bottom);
        tip.close();
        paint.setColor(Color.rgb(128, 216, 255));
        canvas.drawPath(tip, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        canvas.drawPath(outline, paint);
        canvas.drawLine(left + width * 0.29f, top + height * 0.40f,
                left + width * 0.62f, top + height * 0.68f, paint);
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
