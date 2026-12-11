package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Foco "halo": resplandor del color de acento + anillo que rodea exactamente el elemento enfocado.
 * Un solo halo para toda la pantalla que se desplaza suavemente de un elemento a otro.
 * El anillo usa el mismo radio que el banner mas su separacion, asi no quedan huecos en las esquinas.
 */
final class HaloView extends View {
    private final RectF cur = new RectF(), from = new RectF(), to = new RectF(), tmp = new RectF();
    private float radio, radioFrom, radioTo;
    private boolean anillo = true, visible;
    private int color;
    private final float sep, grosor, glow;
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);

    HaloView(Context c, float unidad) {
        super(c);
        sep = 6 * unidad; grosor = 5 * unidad; glow = 22 * unidad;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(grosor);
    }

    void setColor(int c) { color = c; ring.setColor(c); invalidate(); }

    void ocultar() { visible = false; moviendo = false; removeCallbacks(paso); invalidate(); }

    // ---- halo "liquido": un resorte lleva el centro y el tamano; en el viaje se estira hacia donde va
    private float cx, cy, w, h, vcx, vcy, vw, vh;
    private boolean moviendo;
    private long ultimo;
    private static final float K = 340f, AMORT = 2f * (float) Math.sqrt(340f) * 0.78f;   // poco rebote, se asienta en ~220 ms

    /** Mueve el halo al rectangulo (en coordenadas de esta vista) con el radio de esquina dado. */
    void moverA(RectF rect, float radioEsquina, boolean conAnillo, boolean animar) {
        anillo = conAnillo;
        to.set(rect); radioTo = radioEsquina;
        if (!visible || !animar) {
            cx = rect.centerX(); cy = rect.centerY(); w = rect.width(); h = rect.height();
            vcx = vcy = vw = vh = 0; radio = radioEsquina; visible = true;
            cur.set(rect); moviendo = false; removeCallbacks(paso); invalidate(); return;
        }
        radioFrom = radio;
        if (!moviendo) { moviendo = true; ultimo = android.os.SystemClock.uptimeMillis(); postOnAnimation(paso); }
    }

    private final Runnable paso = new Runnable() {
        @Override public void run() {
            if (!moviendo) return;
            long now = android.os.SystemClock.uptimeMillis();
            float dt = Math.min(0.032f, (now - ultimo) / 1000f); ultimo = now;
            vcx += ((to.centerX() - cx) * K - vcx * AMORT) * dt; cx += vcx * dt;
            vcy += ((to.centerY() - cy) * K - vcy * AMORT) * dt; cy += vcy * dt;
            vw += ((to.width() - w) * K - vw * AMORT) * dt; w += vw * dt;
            vh += ((to.height() - h) * K - vh * AMORT) * dt; h += vh * dt;
            radio += (radioTo - radio) * Math.min(1f, dt * 14f);
            // estiramiento: mas largo en la direccion del viaje, un poco mas delgado en la otra
            float ex = Math.min(Math.abs(vcx) * 0.018f, w * 0.22f), ey = Math.min(Math.abs(vcy) * 0.018f, h * 0.22f);
            float ew = w + ex - ey * 0.35f, eh = h + ey - ex * 0.25f;
            cur.set(cx - ew / 2f, cy - eh / 2f, cx + ew / 2f, cy + eh / 2f);
            invalidate();
            boolean quieto = Math.abs(to.centerX() - cx) + Math.abs(to.centerY() - cy) + Math.abs(to.width() - w) + Math.abs(to.height() - h) < 0.6f
                    && Math.abs(vcx) + Math.abs(vcy) + Math.abs(vw) + Math.abs(vh) < 8f;
            if (quieto) { cur.set(to); radio = radioTo; cx = to.centerX(); cy = to.centerY(); w = to.width(); h = to.height(); moviendo = false; invalidate(); }
            else postOnAnimation(this);
        }
    };

    /**
     * Resplandor con la forma EXACTA del elemento (circulo, pildora o banner): se genera una vez por
     * tamano a media resolucion y se guarda. Antes se estiraba un rectangulo fijo y en la X quedaba cuadrado.
     */
    private final java.util.HashMap<String, Bitmap> cache = new java.util.HashMap<>();
    private static final float ESC = 0.5f;

    private Bitmap glowPara(float w, float h, float r) {
        String k = Math.round(w) + "x" + Math.round(h) + "r" + Math.round(r);
        Bitmap b = cache.get(k);
        if (b != null) return b;
        float blur = glow * ESC, pad = blur * 2.6f;
        int bw = Math.max(1, Math.round(w * ESC + pad * 2)), bh = Math.max(1, Math.round(h * ESC + pad * 2));
        b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xA0000000);
        p.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        float rr = Math.min(r * ESC, Math.min(w, h) * ESC / 2f);
        c.drawRoundRect(pad, pad, pad + w * ESC, pad + h * ESC, rr, rr, p);
        cache.put(k, b);
        return b;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!visible) return;
        float w = cur.width(), h = cur.height();
        Bitmap g = glowPara(to.width(), to.height(), radioTo);
        float pad = glow * ESC * 2.6f / ESC;
        tmp.set(cur.left - pad, cur.top - pad, cur.right + pad, cur.bottom + pad);
        bmp.setColor(color);
        c.drawBitmap(g, null, tmp, bmp);
        if (anillo) {
            float o = sep + grosor / 2f;
            tmp.set(cur.left - o, cur.top - o, cur.right + o, cur.bottom + o);
            c.drawRoundRect(tmp, radio + o, radio + o, ring);
        }
    }
}
