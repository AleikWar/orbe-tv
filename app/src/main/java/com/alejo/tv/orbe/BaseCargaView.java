package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * Base de carga de Orbe para la animacion de encendido: una plataforma circular (vista en perspectiva)
 * con un anillo que se llena mientras carga, una barra de luces al frente y un haz de luz suave.
 */
final class BaseCargaView extends View {
    private float bx, by, R;                       // centro de la cara superior y tamano (px)
    private int color = 0xFF5228FF, claro = 0xFFB9A0FF;
    private float progreso;                        // 0..1
    private long tInicio = -1, dur = 2400, tFlash = -1;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), arco = new Paint(Paint.ANTI_ALIAS_FLAG),
            haz = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF o = new RectF();

    BaseCargaView(Context c) {
        super(c);
        arco.setStyle(Paint.Style.STROKE);
        arco.setStrokeCap(Paint.Cap.ROUND);
    }

    void colocar(float x, float y, float tam) { bx = x; by = y; R = tam; invalidate(); }

    void setColores(int c, int cl) { color = c; claro = cl; invalidate(); }

    /** Empieza a llenar el anillo de carga durante ms milisegundos. */
    void cargar(long ms) { dur = ms; tInicio = SystemClock.uptimeMillis(); tFlash = -1; progreso = 0; postOnAnimation(tic); }

    void lleno() { progreso = 1; tInicio = -1; tFlash = SystemClock.uptimeMillis(); postOnAnimation(tic); }

    private final Runnable tic = new Runnable() {
        @Override public void run() {
            long now = SystemClock.uptimeMillis();
            boolean seguir = false;
            if (tInicio >= 0) {
                float t = Math.min(1f, (now - tInicio) / (float) dur);
                progreso = 1f - (1f - t) * (1f - t);        // desacelera al final
                seguir = t < 1f;
            }
            if (tFlash >= 0 && now - tFlash < 900) seguir = true;
            invalidate();
            if (seguir && getVisibility() == VISIBLE) postOnAnimation(this);
        }
    };

    private static int a(int c, int alfa) { return (Math.max(0, Math.min(255, alfa)) << 24) | (c & 0xFFFFFF); }

    @Override
    protected void onDraw(Canvas c) {
        if (R <= 0) return;
        float w = R * 1.45f, h = R * 0.34f, alto = R * 0.2f;  // semiejes de la cara superior y altura del costado
        float flash = 0f;
        if (tFlash >= 0) { float t = (SystemClock.uptimeMillis() - tFlash) / 900f; if (t < 1) flash = 1 - t; }

        // haz de luz que sube desde la base
        c.save();
        c.scale(1f, 1.7f, bx, by);
        haz.setShader(new RadialGradient(bx, by, w * 1.1f,
                new int[]{a(color, (int) (60 + 90 * progreso + 80 * flash)), a(color, (int) (20 + 30 * progreso)), 0},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(bx, by, w * 1.1f, haz);
        c.restore();

        // costado (cilindro): elipse inferior + rectangulo
        p.setShader(new LinearGradient(bx - w, 0, bx + w, 0,
                new int[]{0xFF0B0C0F, 0xFF1E2127, 0xFF0B0C0F}, null, Shader.TileMode.CLAMP));
        o.set(bx - w, by - h + alto, bx + w, by + h + alto);
        c.drawOval(o, p);
        c.drawRect(bx - w, by, bx + w, by + alto, p);
        // luces de carga al frente (5 segmentos)
        p.setShader(null);
        float seg = w * 0.16f, gap = w * 0.06f, total = 5 * seg + 4 * gap, x0 = bx - total / 2f, ly = by + h + alto * 0.45f;
        for (int i = 0; i < 5; i++) {
            boolean on = progreso >= (i + 1) / 5f - 0.02f;
            p.setColor(on ? a(claro, (int) (220 + 35 * flash)) : 0x33FFFFFF);
            c.drawRoundRect(x0 + i * (seg + gap), ly - R * 0.018f, x0 + i * (seg + gap) + seg, ly + R * 0.018f, R * 0.02f, R * 0.02f, p);
        }
        // cara superior: vidrio oscuro
        o.set(bx - w, by - h, bx + w, by + h);
        p.setShader(new LinearGradient(0, by - h, 0, by + h, 0xFF2A2E35, 0xFF111317, Shader.TileMode.CLAMP));
        c.drawOval(o, p);
        p.setShader(new RadialGradient(bx, by, w, new int[]{a(color, (int) (70 * progreso + 90 * flash)), 0},
                null, Shader.TileMode.CLAMP));
        c.drawOval(o, p);
        p.setShader(null);
        // anillo de aterrizaje interior
        arco.setStrokeWidth(R * 0.015f);
        arco.setColor(0x22FFFFFF);
        o.set(bx - w * 0.6f, by - h * 0.6f, bx + w * 0.6f, by + h * 0.6f);
        c.drawOval(o, arco);
        // borde y anillo de carga (se llena alrededor)
        o.set(bx - w * 0.92f, by - h * 0.92f, bx + w * 0.92f, by + h * 0.92f);
        arco.setStrokeWidth(R * 0.045f);
        arco.setColor(0x2EFFFFFF);
        c.drawOval(o, arco);
        arco.setColor(a(claro, (int) (200 + 55 * flash)));
        if (progreso > 0) c.drawArc(o, 90, 360 * progreso, false, arco);
        arco.setStrokeWidth(R * 0.012f);
        arco.setColor(0x40FFFFFF);
        o.set(bx - w, by - h, bx + w, by + h);
        c.drawOval(o, arco);
    }
}
