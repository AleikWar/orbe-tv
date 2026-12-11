package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * Portal de energia: un ovalo vertical con borde irregular que chisporrotea (brillo intenso), interior
 * oscuro y particulas de luz que giran en espiral hacia el centro. Toma los colores del tema.
 */
final class PortalView extends View {
    private final float R;
    private int color = 0xFF2F7BFF, claro = 0xFF9FD8FF;
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG), interior = new Paint(Paint.ANTI_ALIAS_FLAG),
            borde = new Paint(Paint.ANTI_ALIAS_FLAG), punto = new Paint(Paint.ANTI_ALIAS_FLAG),
            estela = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF arcoR = new android.graphics.RectF();
    private final Path forma = new Path();
    private final long t0 = SystemClock.uptimeMillis();
    private boolean vivo;
    private static final int N = 170;
    private final float[] pf = new float[N], pa = new float[N], pv = new float[N], pw = new float[N], ps = new float[N];

    PortalView(Context c, float radio) {
        super(c);
        R = radio;
        borde.setStyle(Paint.Style.STROKE);
        borde.setStrokeJoin(Paint.Join.ROUND);
        Random rnd = new Random(11);
        for (int i = 0; i < N; i++) {
            pf[i] = rnd.nextFloat(); pa[i] = rnd.nextFloat() * 6.283f;
            pv[i] = 0.25f + rnd.nextFloat() * 0.45f; pw[i] = 1.4f + rnd.nextFloat() * 1.6f;
            ps[i] = 0.008f + rnd.nextFloat() * 0.016f;
        }
    }

    int lado() { return Math.round(R * 2.8f); }

    void setColores(int c, int cl) { color = c; claro = cl; shaders(); invalidate(); }

    private static int a(int c, int al) { return (Math.max(0, Math.min(255, al)) << 24) | (c & 0xFFFFFF); }

    private static int mezcla(int c1, int c2, float t) {
        int r1 = (c1 >> 16) & 255, g1 = (c1 >> 8) & 255, b1 = c1 & 255;
        int r2 = (c2 >> 16) & 255, g2 = (c2 >> 8) & 255, b2 = c2 & 255;
        return 0xFF000000 | (Math.round(r1 + (r2 - r1) * t) << 16) | (Math.round(g1 + (g2 - g1) * t) << 8)
                | Math.round(b1 + (b2 - b1) * t);
    }

    private void shaders() {
        float c = lado() / 2f;
        glow.setShader(new RadialGradient(c, c, R * 1.5f, new int[]{a(claro, 0xC0), a(color, 0x80), a(color, 0x30), 0},
                new float[]{0.5f, 0.66f, 0.84f, 1f}, Shader.TileMode.CLAMP));
        interior.setShader(new RadialGradient(c, c, R, new int[]{0xFF010207, 0xFF040A1E, a(mezcla(color, 0xFF000000, 0.25f), 0xFF), a(mezcla(color, claro, 0.5f), 0xFF)},
                new float[]{0f, 0.38f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        estela.setStyle(Paint.Style.STROKE); estela.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { shaders(); }

    void en(float x, float y) { setTranslationX(x - lado() / 2f); setTranslationY(y - lado() / 2f); }

    void girar(boolean on) {
        vivo = on;
        if (on) postOnAnimation(tic); else removeCallbacks(tic);
    }

    private final Runnable tic = new Runnable() {
        @Override public void run() { if (!vivo) return; invalidate(); postOnAnimation(this); }
    };

    /** Radio del borde en el angulo th: se deforma y "chisporrotea" con el tiempo. */
    private float borde(float th, float t) {
        return 1f + 0.05f * (float) Math.sin(3 * th + 2.1f * t) + 0.035f * (float) Math.sin(5 * th - 3.4f * t)
                + 0.022f * (float) Math.sin(11 * th + 6.3f * t) + 0.012f * (float) Math.sin(23 * th - 9f * t);
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float t = (SystemClock.uptimeMillis() - t0) / 1000f;
        float rx = R * 0.8f, ry = R;      // ovalo vertical
        c.save();
        c.scale(0.8f, 1f, cx, cy);
        c.drawCircle(cx, cy, R * 1.5f, glow);
        c.restore();
        forma.reset();
        for (int i = 0; i <= 96; i++) {
            float th = (float) (i / 96.0 * Math.PI * 2), k = borde(th, t);
            float px = cx + (float) Math.cos(th) * rx * k, py = cy + (float) Math.sin(th) * ry * k;
            if (i == 0) forma.moveTo(px, py); else forma.lineTo(px, py);
        }
        forma.close();
        c.save();
        c.scale(0.8f, 1f, cx, cy);   // el gradiente interior tambien ovalado
        c.restore();
        c.drawPath(forma, interior);
        // particulas en espiral hacia el centro (vortice)
        c.save();
        c.clipPath(forma);
        for (int i = 0; i < N; i++) {
            float f = (pf[i] - t * pv[i] * 0.35f) % 1f; if (f < 0) f += 1f;
            f = 0.08f + f * 0.92f;                                   // distancia al centro 0..1
            float ang = pa[i] + t * pw[i] * (1.25f - f);             // mas rapido cerca del centro
            // estela: un arco corto en la direccion del giro (como chispas arrastradas por el remolino)
            arcoR.set(cx - rx * f, cy - ry * f, cx + rx * f, cy + ry * f);
            estela.setStrokeWidth(R * ps[i] * (0.6f + f));
            estela.setColor(a(f > 0.6f ? mezcla(claro, 0xFFFFFFFF, 0.5f) : claro, (int) (50 + 205 * f * f)));
            c.drawArc(arcoR, (float) Math.toDegrees(ang), -(14f + 30f * (1.2f - f)), false, estela);
        }
        c.restore();
        // borde electrico: varias pasadas (resplandor ancho -> nucleo blanco)
        borde.setStrokeWidth(R * 0.26f); borde.setColor(a(claro, 0x30)); c.drawPath(forma, borde);
        borde.setStrokeWidth(R * 0.14f); borde.setColor(a(claro, 0x70)); c.drawPath(forma, borde);
        borde.setStrokeWidth(R * 0.07f); borde.setColor(a(mezcla(claro, 0xFFFFFFFF, 0.4f), 0xC8)); c.drawPath(forma, borde);
        borde.setStrokeWidth(R * 0.028f); borde.setColor(0xF5FFFFFF); c.drawPath(forma, borde);
    }
}
