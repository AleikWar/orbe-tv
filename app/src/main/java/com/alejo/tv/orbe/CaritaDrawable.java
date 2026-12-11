package com.alejo.tv.orbe;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Icono del boton de Orbe: su carita. Encendido = color del tema y ojos abiertos; apagado = gris y ojos cerrados. */
final class CaritaDrawable extends Drawable {
    private final Paint cuerpo = new Paint(Paint.ANTI_ALIAS_FLAG), ojo = new Paint(Paint.ANTI_ALIAS_FLAG),
            borde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int color = 0xFF5228FF, claro = 0xFFB9A0FF;
    private boolean on = true;

    CaritaDrawable() {
        ojo.setStyle(Paint.Style.STROKE); ojo.setStrokeCap(Paint.Cap.ROUND); ojo.setColor(0xFFFFFFFF);
        borde.setStyle(Paint.Style.STROKE); borde.setColor(0x55FFFFFF);
    }

    void setColores(int c, int cl) { color = c; claro = cl; shader(); invalidateSelf(); }

    void setOn(boolean o) { on = o; shader(); invalidateSelf(); }

    @Override protected void onBoundsChange(Rect b) { shader(); }

    private void shader() {
        Rect b = getBounds();
        if (b.width() <= 0) return;
        float r = b.width() / 2f, cx = b.exactCenterX(), cy = b.exactCenterY();
        int c1 = on ? color : 0xFF4A4F57, c2 = on ? claro : 0xFF8A9099;
        cuerpo.setShader(new RadialGradient(cx - r * 0.28f, cy - r * 0.3f, r * 1.42f,
                new int[]{c1, c1, c2}, new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float r = b.width() / 2f, cx = b.exactCenterX(), cy = b.exactCenterY();
        c.drawCircle(cx, cy, r, cuerpo);
        borde.setStrokeWidth(Math.max(1f, r * 0.05f));
        c.drawCircle(cx, cy, r - borde.getStrokeWidth() / 2f, borde);
        float w = r * 0.2f, sep = r * 0.27f, ey = cy - r * 0.1f;
        for (int lado = -1; lado <= 1; lado += 2) {
            float ex = cx + lado * sep;
            path.reset();
            if (on) {
                ojo.setStrokeWidth(w);
                float hh = r * 0.42f - w;
                path.moveTo(ex + w * 0.14f, ey - hh / 2f);
                path.quadTo(ex + lado * 0.12f * w, ey, ex - w * 0.04f, ey + hh / 2f);
            } else {
                ojo.setStrokeWidth(w * 0.55f);
                path.moveTo(ex - w * 0.85f, ey);
                path.quadTo(ex, ey + w * 0.7f, ex + w * 0.85f, ey);
            }
            c.drawPath(path, ojo);
        }
    }

    @Override public void setAlpha(int a) { cuerpo.setAlpha(a); ojo.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter cf) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
