package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Cristal de bajo costo: dibuja, recortada a la forma del panel, la porcion del fondo que esta detras
 * (version nitida para Clear, version pre-desenfocada para Blur). Sin desenfoque en tiempo real.
 */
final class GlassView extends View {
    static final int CLEAR = 0, BLUR = 1;
    static Bitmap fondo, fondoBlur;
    static int screenW, screenH;

    private final int modo;
    private final float radio;
    private int tinte;
    private int alfaTinte;
    private boolean relleno;   // estado enfocado de una pildora
    private int colorRelleno;
    private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF r = new RectF(), dst = new RectF();
    private final int[] loc = new int[2];

    GlassView(Context c, int modo, float radio, int tinte, int alfaTinte, int alfaBorde, float grosorBorde) {
        super(c);
        this.modo = modo; this.radio = radio; this.tinte = tinte; this.alfaTinte = alfaTinte;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(grosorBorde);
        stroke.setColor((alfaBorde << 24) | 0xFFFFFF);
        alfaBordeBase = alfaBorde;
    }

    void setTinte(int t) { tinte = t; invalidate(); }

    /** Tinte, opacidad del tinte y opacidad del borde (cambian con el modo claro/oscuro). */
    void setEstilo(int t, int alfa, int alfaBorde) {
        tinte = t; alfaTinte = alfa;
        stroke.setColor((alfaBorde << 24) | 0xFFFFFF);
        alfaBordeBase = alfaBorde; actualizarBorde();
        invalidate();
    }

    void setRelleno(boolean on, int color) { relleno = on; colorRelleno = color; invalidate(); }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        r.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(r, radio, radio, Path.Direction.CW);
    }

    // ---- capas de vidrio: reflejo diagonal, grano esmerilado y borde iluminado
    private static Bitmap grano;
    private final Paint brillo = new Paint(Paint.ANTI_ALIAS_FLAG), granoP = new Paint(Paint.ANTI_ALIAS_FLAG),
            borde = new Paint(Paint.ANTI_ALIAS_FLAG), luzSup = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int alfaBordeBase = 0x50;

    private static Bitmap grano() {
        if (grano != null) return grano;
        int n = 128;
        int[] px = new int[n * n];
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < px.length; i++) {
            int v = rnd.nextInt(256);
            px[i] = (v > 128 ? 0xFFFFFFFF : 0xFF000000) & ((Math.abs(v - 128) * 2 / 3) << 24 | 0xFFFFFF);
        }
        grano = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
        return grano;
    }

    private void prepararCapas(int w, int h) {
        if (w <= 0 || h <= 0) return;
        // reflejo: luz que entra por la esquina superior izquierda y se desvanece en diagonal
        brillo.setShader(new android.graphics.LinearGradient(0, 0, w * 0.55f, h * 1.1f,
                new int[]{0x0CFFFFFF, 0x04FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.45f, 1f},
                android.graphics.Shader.TileMode.CLAMP));
        // franja de luz pegada al borde superior (grosor del vidrio)
        luzSup.setShader(new android.graphics.LinearGradient(0, 0, 0, Math.min(h, radio * 1.2f + 1),
                0x1FFFFFFF, 0x00FFFFFF, android.graphics.Shader.TileMode.CLAMP));
        granoP.setShader(new android.graphics.BitmapShader(grano(),
                android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT));
        granoP.setAlpha(0x07);
        actualizarBorde();
    }

    private void actualizarBorde() {
        int w = getWidth(), h = getHeight();
        if (w <= 0) return;
        int a = alfaBordeBase;
        int fuerte = Math.min(255, a * 13 / 10), debil = a * 55 / 100, medio = a * 75 / 100;
        borde.setStyle(Paint.Style.STROKE);
        borde.setStrokeWidth(stroke.getStrokeWidth());
        borde.setShader(new android.graphics.LinearGradient(0, 0, w, h,
                new int[]{(fuerte << 24) | 0xFFFFFF, (debil << 24) | 0xFFFFFF, (debil << 24) | 0xFFFFFF, (medio << 24) | 0xFFFFFF},
                new float[]{0f, 0.35f, 0.7f, 1f}, android.graphics.Shader.TileMode.CLAMP));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int rr, int b) {
        super.onLayout(changed, l, t, rr, b);
        if (changed) prepararCapas(rr - l, b - t);
    }

    @Override
    protected void onDraw(Canvas c) {
        Bitmap b = modo == BLUR ? fondoBlur : fondo;
        c.save();
        c.clipPath(clip);
        if (!relleno) {
            if (b != null) {
                getLocationOnScreen(loc);
                dst.set(-loc[0], -loc[1], -loc[0] + screenW, -loc[1] + screenH);
                c.drawBitmap(b, null, dst, bmp);
            }
            fill.setColor((alfaTinte << 24) | (tinte & 0xFFFFFF));
            c.drawRect(r, fill);
            c.drawRect(r, brillo);
            c.drawRect(r, granoP);
        } else {
            fill.setColor(colorRelleno);
            c.drawRect(r, fill);
        }
        c.restore();
        if (!relleno) {
            float hh = stroke.getStrokeWidth() / 2f;
            c.drawRoundRect(hh, hh, getWidth() - hh, getHeight() - hh, radio - hh, radio - hh, borde);
        }
    }
}
