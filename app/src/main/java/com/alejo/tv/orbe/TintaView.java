package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Cambio de tema "como tinta": encima de la pantalla nueva se muestra una foto de la pantalla
 * anterior con un circulo que se agranda desde el punto elegido; dentro del circulo ya se ve el
 * tema nuevo. Un anillo fino del color nuevo marca el borde de la tinta mientras se expande.
 */
final class TintaView extends View {
    private Bitmap foto;
    private float cx, cy, r;
    private int color;
    private final Path hueco = new Path();
    private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG), borde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progreso;

    TintaView(Context c, float u) {
        super(c);
        borde.setStyle(Paint.Style.STROKE);
        borde.setStrokeWidth(5 * u);
    }

    void preparar(Bitmap foto, float x, float y, int color) {
        this.foto = foto; cx = x; cy = y; this.color = color; r = 0; progreso = 0;
        setVisibility(foto != null ? VISIBLE : INVISIBLE);
        invalidate();
    }

    /** p de 0 a 1; el radio llega a la esquina mas lejana. */
    void avance(float p) {
        progreso = p;
        float w = getWidth(), h = getHeight();
        float max = (float) Math.max(Math.max(Math.hypot(cx, cy), Math.hypot(w - cx, cy)), Math.max(Math.hypot(cx, h - cy), Math.hypot(w - cx, h - cy)));
        r = max * p;
        invalidate();
    }

    Bitmap soltar() {
        Bitmap b = foto; foto = null;
        setVisibility(INVISIBLE);
        return b;
    }

    boolean activa() { return foto != null; }

    @Override
    protected void onDraw(Canvas c) {
        if (foto == null) return;
        c.save();
        hueco.reset();
        hueco.addCircle(cx, cy, Math.max(0.1f, r), Path.Direction.CW);
        c.clipOutPath(hueco);
        c.drawBitmap(foto, 0, 0, bmp);
        c.restore();
        int a = (int) (200 * (1f - progreso));
        if (a > 0 && r > 1) {
            borde.setColor((a << 24) | (color & 0xFFFFFF));
            c.drawCircle(cx, cy, r, borde);
        }
    }
}
