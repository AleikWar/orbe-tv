package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * Movimiento suave encima del fondo (debajo de todo lo demas):
 * - "bloques": algunos bloques de vidrio se encienden y apagan despacio, como si respiraran.
 * - "degradada": una luz recorre lentamente el interior de la esfera.
 * Coordenadas en unidades de 1080p (las mismas que usa el generador de los fondos).
 */
final class FondoVivoView extends View {
    private static final float CX = 1380, CY = 420, CEL = 92, GAP = 7, SIG = 300, R = 330;
    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), luz = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path esfera = new Path();
    private final Random rnd = new Random();
    private String modo = "esfera";
    private int acento = 0xFFC8F546, halo = 0xFF3CA028;
    private boolean claro, vivo;
    private final long t0 = SystemClock.uptimeMillis();
    // bloques que brillan: columna, fila, inicio
    private final int[] bc = new int[12], bf = new int[12];
    // degradados creados una sola vez; en cada cuadro solo se mueven con una matriz (antes se creaban ~15 por cuadro)
    private RadialGradient sBokeh, sBrillo, sLuz;
    private final Matrix m = new Matrix();
    private final long[] bt = new long[12];

    FondoVivoView(Context c, float u) {
        super(c);
        this.u = u;
        for (int i = 0; i < bt.length; i++) bt[i] = -1;
    }

    void configurar(String modo, int acento, int halo, boolean claro) {
        this.modo = modo; this.acento = acento; this.halo = halo; this.claro = claro;
        esfera.reset();
        esfera.addCircle(CX * u, CY * u, (R - 2) * u, Path.Direction.CW);
        sBokeh = new RadialGradient(0, 0, 1, new int[]{a(0xFFFFFF, 70), a(0xFFFFFF, 55), 0},
                new float[]{0f, 0.8f, 1f}, Shader.TileMode.CLAMP);
        sBrillo = new RadialGradient(CX * u, CY * u, SIG * 1.4f * u, new int[]{a(halo, 40), 0}, null, Shader.TileMode.CLAMP);
        sLuz = new RadialGradient(0, 0, R * 0.75f * u, new int[]{a(acento, 0x5A), a(acento, 0x18), 0},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
        setVisibility("esfera".equals(modo) ? INVISIBLE : VISIBLE);
        invalidate();
    }

    void animar(boolean on) {
        vivo = on && !"esfera".equals(modo);
        removeCallbacks(tic);
        if (vivo) postDelayed(tic, 50);
    }

    private final Runnable tic = new Runnable() {
        @Override public void run() { if (!vivo) return; invalidate(); postDelayed(this, Ritmo.hasta(50)); }
    };

    private static int a(int c, int al) { return (Math.max(0, Math.min(255, al)) << 24) | (c & 0xFFFFFF); }

    @Override
    protected void onDraw(Canvas c) {
        if (sBokeh == null) return;
        long now = SystemClock.uptimeMillis();
        if ("bloques".equals(modo)) dibujarBloques(c, now);
        else if ("degradada".equals(modo)) dibujarLuz(c, now);
        else if ("bosque".equals(modo)) dibujarBokeh(c, now);
    }

    // luces del bosque: discos suaves que aparecen cerca del sol, suben despacio y se desvanecen
    private final float[] kx = new float[14], ky = new float[14], kr = new float[14];
    private final long[] kt = new long[14];

    private void dibujarBokeh(Canvas c, long now) {
        for (int i = 0; i < kt.length; i++) {
            if (kt[i] == 0 || now - kt[i] > 7000) {
                if (kt[i] != 0 && rnd.nextInt(30) != 0) continue;
                kx[i] = (float) (1560 + rnd.nextGaussian() * 330); ky[i] = (float) (430 + rnd.nextGaussian() * 220);
                kr[i] = 16 + rnd.nextFloat() * 34; kt[i] = now - (kt[i] == 0 ? rnd.nextInt(7000) : 0);
            }
            float t = (now - kt[i]) / 7000f, k = (float) Math.sin(t * Math.PI);
            float x = (kx[i] + (float) Math.sin(t * 6 + i) * 10) * u, y = (ky[i] - t * 60) * u, r = kr[i] * u;
            m.setScale(r, r); m.postTranslate(x, y);
            sBokeh.setLocalMatrix(m);
            luz.setShader(sBokeh);
            luz.setAlpha(Math.max(0, Math.min(255, (int) (255 * k))));
            c.drawCircle(x, y, r, luz);
        }
    }

    private void dibujarBloques(Canvas c, long now) {
        // cada tanto se enciende un bloque nuevo cerca del centro del brillo
        for (int i = 0; i < bt.length; i++) {
            if (bt[i] >= 0 && now - bt[i] > 2600) bt[i] = -1;
            if (bt[i] < 0 && rnd.nextInt(40) == 0) {
                double ang = rnd.nextDouble() * Math.PI * 2, dist = Math.abs(rnd.nextGaussian()) * SIG * 0.8;
                bc[i] = (int) ((CX + Math.cos(ang) * dist) / CEL); bf[i] = (int) ((CY + Math.sin(ang) * dist) / CEL);
                bt[i] = now;
            }
        }
        for (int i = 0; i < bt.length; i++) {
            if (bt[i] < 0) continue;
            float t = (now - bt[i]) / 2600f, k = (float) Math.sin(t * Math.PI);
            float x0 = bc[i] * CEL + GAP, y0 = bf[i] * CEL + GAP, x1 = (bc[i] + 1) * CEL - GAP, y1 = (bf[i] + 1) * CEL - GAP;
            p.setColor(a(claro ? 0xFFFFFF : acento, (int) ((claro ? 150 : 120) * k)));
            c.drawRect(x0 * u, y0 * u, x1 * u, y1 * u, p);
        }
        // respiracion general del brillo central
        float res = 0.5f + 0.5f * (float) Math.sin((now - t0) / 1000.0 * Math.PI * 2 / 7);
        luz.setShader(sBrillo);
        luz.setAlpha((int) (255 * res));
        c.drawCircle(CX * u, CY * u, SIG * 1.4f * u, luz);
    }

    private void dibujarLuz(Canvas c, long now) {
        // un reflejo que da la vuelta dentro de la esfera cada 18 s, y el borde que respira
        double ang = (now - t0) / 18000.0 * Math.PI * 2;
        float lx = (float) (CX + Math.cos(ang) * R * 0.55), ly = (float) (CY + Math.sin(ang) * R * 0.55);
        c.save();
        c.clipPath(esfera);
        m.setTranslate(lx * u, ly * u);
        sLuz.setLocalMatrix(m);
        luz.setShader(sLuz);
        luz.setAlpha(255);
        c.drawCircle(lx * u, ly * u, R * 0.75f * u, luz);
        c.restore();
        float res = 0.5f + 0.5f * (float) Math.sin((now - t0) / 1000.0 * Math.PI * 2 / 6);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(6 * u);
        p.setColor(a(acento, (int) (30 + 50 * res)));
        c.drawCircle(CX * u, CY * u, (R + 2) * u, p);
        p.setStyle(Paint.Style.FILL);
    }
}
