package com.alejo.tv.orbe;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Icono de la accion Cerrar apps: una X de trazo redondeado. */
final class CruzDrawable extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    CruzDrawable(float grosor) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(grosor);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFFEEF2EC);
    }

    void setColor(int c) { p.setColor(c); invalidateSelf(); }

    @Override public void draw(Canvas c) {
        Rect b = getBounds(); float s = p.getStrokeWidth();
        c.drawLine(b.left + s, b.top + s, b.right - s, b.bottom - s, p);
        c.drawLine(b.right - s, b.top + s, b.left + s, b.bottom - s, p);
    }

    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
