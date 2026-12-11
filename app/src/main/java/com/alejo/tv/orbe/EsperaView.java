package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Pantalla de espera: fondo oscuro con un resplandor suave del color del tema y la hora pequena abajo.
 * Orbe (otra vista, encima) pasea y mira a su alrededor mientras espera.
 */
final class EsperaView extends View {
    private final float u;
    private final Paint fondo = new Paint(), luz = new Paint(Paint.ANTI_ALIAS_FLAG), hora = new Paint(Paint.ANTI_ALIAS_FLAG),
            fecha = new Paint(Paint.ANTI_ALIAS_FLAG), clima = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String textoClima;
    private static final Locale ES = new Locale("es", "CO");
    private int color = 0xFF5228FF;
    private float lx = -1, ly;

    EsperaView(Context c, float u, Typeface ndot) {
        super(c);
        this.u = u;
        fondo.setColor(0xFF07080A);
        // reloj grande en NDot, fecha y clima; tenues para no encandilar en la oscuridad
        hora.setTypeface(ndot); hora.setTextSize(150 * u); hora.setTextAlign(Paint.Align.CENTER);
        hora.setColor(0x8CFFFFFF);
        fecha.setTypeface(ndot); fecha.setTextSize(30 * u); fecha.setTextAlign(Paint.Align.CENTER);
        fecha.setColor(0x5CFFFFFF);
        clima.setTypeface(ndot); clima.setTextSize(30 * u); clima.setTextAlign(Paint.Align.CENTER);
        clima.setColor(0x5CFFFFFF);
    }

    void setColor(int c) { color = c; lx = -1; fecha.setColor((0x80 << 24) | (c & 0xFFFFFF) | 0x404040); invalidate(); }

    /** Texto corto del clima, p. ej. "24° CASI DESPEJADO". */
    void setClima(String t) { textoClima = t; invalidate(); }

    // mientras esta visible se redibuja cada 20 s para que la hora siga al dia
    private final Runnable refrescar = new Runnable() {
        @Override public void run() { if (getVisibility() != VISIBLE) return; invalidate(); postDelayed(this, 20000); }
    };

    @Override
    protected void onVisibilityChanged(View v, int vis) {
        super.onVisibilityChanged(v, vis);
        removeCallbacks(refrescar);
        if (vis == VISIBLE && getVisibility() == VISIBLE) postDelayed(refrescar, 20000);
    }

    /** El resplandor sigue a Orbe muy despacio (se llama poco, no en cada cuadro). */
    void luzEn(float x, float y) { lx = x; ly = y; luz.setShader(null); invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, fondo);
        if (lx < 0) { lx = w / 2f; ly = h / 2f; }
        if (luz.getShader() == null)
            luz.setShader(new RadialGradient(lx, ly, 900 * u,
                    new int[]{(0x3A << 24) | (color & 0xFFFFFF), (0x12 << 24) | (color & 0xFFFFFF), 0},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, luz);
        Date ahora = new Date();
        // el bloque se corre unos pixeles cada minuto (evita marcas en la pantalla)
        long min = ahora.getTime() / 60000;
        float dx = (float) Math.sin(min * 0.7) * 24 * u, dy = (float) Math.cos(min * 0.5) * 14 * u;
        String t = new SimpleDateFormat("h:mm", Locale.US).format(ahora);
        c.drawText(t, w / 2f + dx, 250 * u + dy, hora);
        String f = new SimpleDateFormat("EEEE d 'de' MMMM", ES).format(ahora).toUpperCase(ES);
        c.drawText(f, w / 2f + dx, 310 * u + dy, fecha);
        if (textoClima != null) c.drawText(textoClima.toUpperCase(ES), w / 2f + dx, h - 80 * u + dy, clima);
    }
}
