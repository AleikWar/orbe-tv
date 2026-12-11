package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Mensaje flotante de Orbe con el mismo estilo del widget del clima: cristal desenfocado con borde fino
 * (GlassView), texto en Outfit y los detalles pequenos ("ORBE", "DATOS: TMDB") en Ndot 57.
 * Se ubica junto a Orbe; la esquina inferior mas cercana a el es el punto de anclaje.
 */
final class BurbujaView extends FrameLayout {
    private final float u;
    private final GlassView cristal;
    private final Contenido contenido;
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG), tpChico = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private StaticLayout texto;
    private String pie;
    private boolean colaIzquierda = true;
    private float w, h;
    private final float padX, padY, radio;

    BurbujaView(Context c, float u, Typeface outfit, Typeface ndot) {
        super(c);
        this.u = u;
        padX = 30 * u; padY = 22 * u; radio = 30 * u;
        setClipChildren(false);
        cristal = new GlassView(c, GlassView.BLUR, radio, 0xFFFFFF, 0x10, 0x6E, Math.max(1f, 2 * u));
        addView(cristal, new LayoutParams(-1, -1));
        contenido = new Contenido(c);
        addView(contenido, new LayoutParams(-1, -1));
        tp.setTypeface(outfit); tp.setTextSize(24 * u); tp.setColor(0xFFEEF2EC);
        tpChico.setTypeface(ndot); tpChico.setTextSize(15 * u); tpChico.setColor(0xFFA9B3A9);
        tpChico.setLetterSpacing(0.04f);
    }

    /** Colores y cristal del tema actual (los mismos que usa el widget del clima). */
    void setTema(int texto, int texto2, boolean claro) {
        tp.setColor(texto); tpChico.setColor(texto2);
        cristal.setEstilo(0xFFFFFF, claro ? 0x2E : 0x10, claro ? 0xB4 : 0x6E);
        contenido.invalidate();
    }

    float[] preparar(String s, boolean colaIzq) { return preparar(s, colaIzq, null); }

    /** Prepara el mensaje; devuelve {ancho, alto} en px. pie: credito opcional de la fuente. */
    float[] preparar(String s, boolean colaIzq, String pie) {
        colaIzquierda = colaIzq;
        this.pie = pie;
        float maxW = 400 * u;
        float w0 = Math.min(maxW, tp.measureText(s));
        texto = StaticLayout.Builder.obtain(s, 0, s.length(), tp, (int) Math.ceil(w0))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0, 1.08f).build();
        float tw = 0;
        for (int i = 0; i < texto.getLineCount(); i++) tw = Math.max(tw, texto.getLineWidth(i));
        float cab = tpChico.getTextSize() + 10 * u;                       // linea "ORBE"
        float pieW = pie != null ? tpChico.measureText(pie.toUpperCase()) : 0;
        w = Math.max(tw, Math.max(pieW, tpChico.measureText("ORBE"))) + padX * 2;
        h = padY * 2 + cab + texto.getHeight() + (pie != null ? tpChico.getTextSize() + 12 * u : 0);
        setPivotX(puntaX()); setPivotY(puntaY());
        contenido.invalidate(); cristal.invalidate();
        return new float[]{w, h};
    }

    boolean colaIzquierda() { return colaIzquierda; }

    /** Punto de anclaje (esquina inferior del lado de Orbe), en coordenadas de la vista. */
    float puntaX() { return colaIzquierda ? radio * 0.6f : w - radio * 0.6f; }
    float puntaY() { return h; }

    /** El cristal toma el fondo de donde esta: hay que redibujarlo cuando el mensaje se mueve. */
    void refrescarCristal() { cristal.invalidate(); }

    private final class Contenido extends View {
        Contenido(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) {
            if (texto == null) return;
            float x = padX, y = padY + tpChico.getTextSize();
            c.drawText("ORBE", x, y, tpChico);
            y += 10 * u;
            c.save(); c.translate(x, y); texto.draw(c); c.restore();
            if (pie != null) c.drawText(pie.toUpperCase(), x, y + texto.getHeight() + tpChico.getTextSize() + 10 * u, tpChico);
        }
    }
}
