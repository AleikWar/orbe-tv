package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * Widget del clima: icono animado dibujado a mano (sol, luna, nubes, lluvia, tormenta, niebla, nieve)
 * con el color de acento del tema, temperatura en Ndot 57 y descripcion en Outfit.
 * Solo se anima mientras el launcher esta visible.
 */
final class ClimaView extends View {
    enum Cielo { SOL, LUNA, SOL_NUBE, LUNA_NUBE, NUBES, NIEBLA, LLOVIZNA, LLUVIA, NIEVE, TORMENTA }

    private final float u;
    private final Paint pTemp = new Paint(Paint.ANTI_ALIAS_FLAG), pDesc = new Paint(Paint.ANTI_ALIAS_FLAG),
            pSub = new Paint(Paint.ANTI_ALIAS_FLAG), pIco = new Paint(Paint.ANTI_ALIAS_FLAG),
            pGlow = new Paint(Paint.ANTI_ALIAS_FLAG), pNube = new Paint(Paint.ANTI_ALIAS_FLAG),
            pLinea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path nube = new Path(), luna = new Path(), corte = new Path(), rayo = new Path();

    /** Resplandor suave equivalente al desenfoque anterior (radio rad, difuminado de 14u). */
    private void brillo(Canvas c, float cx, float cy, float rad, int color) {
        float b = 14 * u, R = rad + b;
        pGlow.setShader(new android.graphics.RadialGradient(cx, cy, R,
                new int[]{color, color, color & 0x00FFFFFF}, new float[]{0f, Math.max(0f, (rad - b) / R), 1f},
                android.graphics.Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R, pGlow);
    }
    private final RectF r = new RectF();
    private Cielo cielo = Cielo.NUBES;
    private String temp = "--°", desc = "Cargando clima", sub = "MEDELLÍN";
    private int acento = 0xFFC8F546, texto = 0xFFEEF2EC, texto2 = 0xFFA9B3A9;
    private boolean animando;
    private final long t0 = SystemClock.uptimeMillis();
    private final Runnable tic = new Runnable() {
        @Override public void run() { if (!animando) return; invalidate(); postDelayed(this, Ritmo.hasta(30)); }
    };

    ClimaView(Context c, float u, Typeface ndot, Typeface outfit) {
        super(c);
        this.u = u;
        pTemp.setTypeface(ndot); pTemp.setTextSize(64 * u);
        pDesc.setTypeface(outfit); pDesc.setTextSize(28 * u);
        pSub.setTypeface(ndot); pSub.setTextSize(22 * u);
        pLinea.setStyle(Paint.Style.STROKE); pLinea.setStrokeCap(Paint.Cap.ROUND);
        // el resplandor se dibuja con un degradado radial (GPU); antes usaba BlurMaskFilter con capa por software,
        // que obligaba a la CPU a desenfocar el icono 25 veces por segundo
    }

    void setColores(int acento, int texto, int texto2) {
        this.acento = acento; this.texto = texto; this.texto2 = texto2; invalidate();
    }

    void setDatos(Cielo c, String temp, String desc, String sub) {
        cielo = c; this.temp = temp; this.desc = desc; this.sub = sub; invalidate();
    }

    void animar(boolean on) {
        if (on == animando) return;
        animando = on; removeCallbacks(tic);
        if (on) post(tic);
    }

    /** Ancho que necesita el widget (en px reales) para alinearlo a la derecha. */
    float anchoNecesario() {
        float tw = pTemp.measureText(temp);
        float dw = Math.max(pDesc.measureText(desc), pSub.measureText(sub));
        return 30 * u + 96 * u + 20 * u + tw + 24 * u + dw + 34 * u;
    }

    @Override
    protected void onDraw(Canvas c) {
        float h = getHeight(), t = (SystemClock.uptimeMillis() - t0) / 1000f;
        float icx = 30 * u + 48 * u, icy = h / 2f;
        dibujarIcono(c, icx, icy, t);
        float x = 30 * u + 96 * u + 20 * u;
        pTemp.setColor(texto);
        Paint.FontMetrics fm = pTemp.getFontMetrics();
        c.drawText(temp, x, icy - (fm.ascent + fm.descent) / 2f, pTemp);
        x += pTemp.measureText(temp) + 24 * u;
        pDesc.setColor(texto);
        c.drawText(desc, x, icy - 6 * u, pDesc);
        pSub.setColor(texto2);
        c.drawText(sub, x, icy + 28 * u, pSub);
    }

    // ------------------------------------------------------------------ iconos

    private void dibujarIcono(Canvas c, float cx, float cy, float t) {
        switch (cielo) {
            case SOL: sol(c, cx, cy, 1f, t); break;
            case LUNA: luna(c, cx, cy, 1f, t); estrellas(c, cx, cy, t); break;
            case SOL_NUBE: sol(c, cx - 12 * u, cy - 12 * u, 0.75f, t); nube(c, cx + 6 * u, cy + 12 * u, 0.8f, t, 0xF2); break;
            case LUNA_NUBE: luna(c, cx - 12 * u, cy - 14 * u, 0.75f, t); nube(c, cx + 6 * u, cy + 12 * u, 0.8f, t, 0xF2); break;
            case NUBES: nube(c, cx - 14 * u, cy - 10 * u, 0.65f, t * 0.7f + 1.3f, 0x80); nube(c, cx + 4 * u, cy + 6 * u, 0.9f, t, 0xF2); break;
            case NIEBLA: niebla(c, cx, cy, t); break;
            case LLOVIZNA: nube(c, cx, cy - 12 * u, 0.85f, t, 0xF2); gotas(c, cx, cy, t, 3, 1.2f); break;
            case LLUVIA: nube(c, cx, cy - 12 * u, 0.9f, t, 0xF2); gotas(c, cx, cy, t, 5, 1.8f); break;
            case NIEVE: nube(c, cx, cy - 12 * u, 0.85f, t, 0xF2); copos(c, cx, cy, t); break;
            case TORMENTA: tormenta(c, cx, cy, t); break;
        }
    }

    private void sol(Canvas c, float cx, float cy, float s, float t) {
        float pulso = 1f + 0.06f * (float) Math.sin(t * 2.2);
        brillo(c, cx, cy, 24 * u * s * pulso, (0x70 << 24) | (acento & 0xFFFFFF));
        pIco.setColor(acento);
        c.drawCircle(cx, cy, 17 * u * s, pIco);
        pLinea.setColor(acento); pLinea.setStrokeWidth(4.5f * u * s);
        float giro = t * 25f;   // grados por segundo
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(giro + i * 45);
            float r1 = 26 * u * s, r2 = (34 + 3 * (float) Math.sin(t * 3 + i)) * u * s;
            c.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                    cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, pLinea);
        }
    }

    private void luna(Canvas c, float cx, float cy, float s, float t) {
        float rad = 22 * u * s;
        brillo(c, cx, cy, rad * 1.15f, ((int) (0x50 + 0x20 * Math.sin(t * 1.5)) << 24) | (acento & 0xFFFFFF));
        luna.reset();
        luna.addCircle(cx, cy, rad, Path.Direction.CW);
        corte.reset();
        corte.addCircle(cx + rad * 0.55f, cy - rad * 0.4f, rad * 0.85f, Path.Direction.CW);
        luna.op(corte, Path.Op.DIFFERENCE);
        pIco.setColor(acento);
        c.drawPath(luna, pIco);
    }

    private void estrellas(Canvas c, float cx, float cy, float t) {
        float[][] e = {{30, -26, 0}, {38, 4, 1.7f}, {16, 30, 3.1f}};
        for (float[] p : e) {
            float a = 0.5f + 0.5f * (float) Math.sin(t * 2.4 + p[2]);
            pIco.setColor(((int) (a * 255) << 24) | (texto & 0xFFFFFF));
            c.drawCircle(cx + p[0] * u, cy + p[1] * u, 3.2f * u, pIco);
        }
    }

    private void nube(Canvas c, float cx, float cy, float s, float t, int alfa) {
        float dx = (float) Math.sin(t * 0.8) * 5 * u;
        float x = cx + dx, k = u * s;
        nube.reset();
        nube.addCircle(x - 16 * k, cy + 4 * k, 14 * k, Path.Direction.CW);
        nube.addCircle(x + 2 * k, cy - 6 * k, 19 * k, Path.Direction.CW);
        nube.addCircle(x + 20 * k, cy + 5 * k, 13 * k, Path.Direction.CW);
        r.set(x - 30 * k, cy + 2 * k, x + 33 * k, cy + 18 * k);
        nube.addRoundRect(r, 8 * k, 8 * k, Path.Direction.CW);
        pNube.setColor((alfa << 24) | (texto & 0xFFFFFF));
        c.drawPath(nube, pNube);
    }

    private void gotas(Canvas c, float cx, float cy, float t, int n, float vel) {
        pLinea.setColor(acento); pLinea.setStrokeWidth(3.5f * u);
        for (int i = 0; i < n; i++) {
            float fase = ((t * vel + i * 0.37f) % 1f);
            float x = cx - 22 * u + i * (44f / Math.max(1, n - 1)) * u - fase * 6 * u;
            float y = cy + 10 * u + fase * 30 * u;
            pLinea.setAlpha((int) (255 * (1 - fase)));
            c.drawLine(x, y, x - 3 * u, y + 9 * u, pLinea);
        }
        pLinea.setAlpha(255);
    }

    private void copos(Canvas c, float cx, float cy, float t) {
        for (int i = 0; i < 4; i++) {
            float fase = ((t * 0.6f + i * 0.27f) % 1f);
            float x = cx - 20 * u + i * 13 * u + (float) Math.sin(t * 2 + i) * 4 * u, y = cy + 10 * u + fase * 30 * u;
            pIco.setColor(((int) (255 * (1 - fase)) << 24) | (acento & 0xFFFFFF));
            c.drawCircle(x, y, 3.5f * u, pIco);
        }
    }

    private void niebla(Canvas c, float cx, float cy, float t) {
        pLinea.setStrokeWidth(5 * u);
        for (int i = 0; i < 4; i++) {
            float dx = (float) Math.sin(t * 0.9 + i * 1.3) * 8 * u, y = cy - 22 * u + i * 15 * u;
            float w = (i % 2 == 0 ? 30 : 22) * u;
            pLinea.setColor((((i % 2 == 0) ? 0xE0 : 0x90) << 24) | (texto & 0xFFFFFF));
            c.drawLine(cx - w + dx, y, cx + w + dx, y, pLinea);
        }
    }

    private void tormenta(Canvas c, float cx, float cy, float t) {
        float ciclo = t % 3.2f;
        boolean flash = ciclo < 0.12f || (ciclo > 0.22f && ciclo < 0.3f);
        if (flash) brillo(c, cx, cy, 40 * u, (0x60 << 24) | (acento & 0xFFFFFF));
        nube(c, cx, cy - 12 * u, 0.9f, t, 0xF2);
        rayo.reset();
        rayo.moveTo(cx + 2 * u, cy + 6 * u); rayo.lineTo(cx - 10 * u, cy + 24 * u); rayo.lineTo(cx - 1 * u, cy + 24 * u);
        rayo.lineTo(cx - 6 * u, cy + 40 * u); rayo.lineTo(cx + 10 * u, cy + 18 * u); rayo.lineTo(cx + 1 * u, cy + 18 * u);
        rayo.close();
        pIco.setColor(flash ? acento : ((0x90 << 24) | (acento & 0xFFFFFF)));
        c.drawPath(rayo, pIco);
    }
}
