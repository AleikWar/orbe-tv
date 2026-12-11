package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Reloj NDot vivo: se mide y se ubica como un TextView normal, pero se dibuja punto por punto.
 * Los puntos se sacan de la propia fuente NDot 57 (se dibuja cada caracter a un mapa y se buscan
 * sus puntos), asi que la forma es identica a la tipografia. Cuando cambia el minuto, en cada
 * digito que cambia los puntos que sobran se encogen y los nuevos aparecen con un pequeno rebote,
 * en una ola de arriba hacia abajo; los puntos que comparten ambos digitos se quedan quietos.
 */
final class RelojView extends TextView {
    private static final long OLA0 = 260, CRECE0 = 340;   // retraso maximo de la ola y duracion de cada punto
    static float lento = 1f;                               // solo para pruebas (cámara lenta)
    private long OLA = OLA0, CRECE = CRECE0;

    /** Puntos de un caracter: x, y (relativos al origen y la linea base) y radio. */
    private static final class Glifo { float[] x, y, r; }

    private final HashMap<Character, Glifo> cache = new HashMap<>();
    private float tamCache = -1;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String actual = "", anterior = "";
    private long tCambio = -1;

    RelojView(Context c) { super(c); }

    @Override
    protected void onTextChanged(CharSequence text, int start, int before, int after) {
        super.onTextChanged(text, start, before, after);
        String nuevo = text == null ? "" : text.toString();
        if (actual == null) actual = "";
        if (!nuevo.equals(actual)) {
            anterior = actual; actual = nuevo;
            OLA = (long) (OLA0 * lento); CRECE = (long) (CRECE0 * lento);
            // la primera vez (o tras mucho tiempo sin dibujarse) aparece sin animacion
            tCambio = anterior.isEmpty() || !isShown() ? -1 : SystemClock.uptimeMillis();
            postInvalidateOnAnimation();
        }
    }

    // rejilla de la fuente (NDot 57 = puntos en una rejilla de 5x7), calibrada con el "8"
    private float paso, x0, y0, radio;

    private byte[] pintar(char ch, int[] dim, float[] org) {
        float tam = getTextSize();
        Paint tp = new Paint(getPaint());
        tp.setColor(0xFF000000);
        String s = String.valueOf(ch);
        int w = Math.max(1, (int) Math.ceil(tp.measureText(s) + tam * 0.4f)), h = Math.max(1, (int) Math.ceil(tam * 1.6f));
        float ox = tam * 0.2f, base = tam * 1.2f;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
        new Canvas(b).drawText(s, ox, base, tp);
        byte[] a = new byte[b.getRowBytes() * h];
        b.copyPixelsToBuffer(java.nio.ByteBuffer.wrap(a));
        dim[0] = w; dim[1] = h; dim[2] = b.getRowBytes(); org[0] = ox; org[1] = base;
        b.recycle();
        return a;
    }

    private void calibrar() {
        int[] d = new int[3]; float[] o = new float[2];
        byte[] a = pintar('8', d, o);
        int l = Integer.MAX_VALUE, r = -1, t = Integer.MAX_VALUE, bo = -1, area = 0;
        for (int y = 0; y < d[1]; y++) for (int x = 0; x < d[0]; x++) {
            if ((a[y * d[2] + x] & 0xFF) <= 110) continue;
            area++; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); bo = Math.max(bo, y);
        }
        if (r < 0) { paso = 0; return; }
        paso = (bo - t + 1) / 7f;
        x0 = l + paso / 2f - o[0]; y0 = t + paso / 2f - o[1];
        radio = paso * 0.5f;
        int n = 0;
        for (int fy = 0; fy < 7; fy++) for (int fx = 0; fx < 5; fx++) {
            int X = Math.round(l + paso / 2f + fx * paso), Y = Math.round(t + paso / 2f + fy * paso);
            if ((a[Y * d[2] + X] & 0xFF) > 128) n++;
        }
        radio = paso * 0.43f;   // igual que la fuente: puntos separados por un espacio fino
    }

    private Glifo glifo(char ch) {
        float tam = getTextSize();
        if (tam != tamCache) { cache.clear(); tamCache = tam; calibrar(); }
        Glifo g = cache.get(ch);
        if (g != null) return g;
        List<float[]> pts = new ArrayList<>();
        if (paso > 0) {
            int[] d = new int[3]; float[] o = new float[2];
            byte[] a = pintar(ch, d, o);
            for (int fy = -2; fy < 10; fy++) for (int fx = -1; fx < 9; fx++) {
                float px = x0 + fx * paso, py = y0 + fy * paso;
                int X = Math.round(px + o[0]), Y = Math.round(py + o[1]);
                if (X < 0 || Y < 0 || X >= d[0] || Y >= d[1]) continue;
                if ((a[Y * d[2] + X] & 0xFF) > 128) pts.add(new float[]{px, py});
            }
        }
        g = new Glifo();
        g.x = new float[pts.size()]; g.y = new float[pts.size()]; g.r = new float[pts.size()];
        for (int i = 0; i < pts.size(); i++) { g.x[i] = pts.get(i)[0]; g.y[i] = pts.get(i)[1]; g.r[i] = radio; }
        cache.put(ch, g);
        return g;
    }

    private static boolean tiene(Glifo g, float x, float y) {
        for (int i = 0; i < g.x.length; i++) if (Math.abs(g.x[i] - x) < 2.5f && Math.abs(g.y[i] - y) < 2.5f) return true;
        return false;
    }

    private static float rebote(float t) {          // overshoot suave
        float s = 1.7f; t -= 1f;
        return t * t * ((s + 1) * t + s) + 1f;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (actual.isEmpty()) return;
        p.setColor(getCurrentTextColor());
        float base = getBaseline(), x0 = getPaddingLeft();
        long now = SystemClock.uptimeMillis();
        float alto = getTextSize();
        boolean animando = tCambio >= 0 && now - tCambio < OLA + CRECE + 60;
        boolean mismoLargo = anterior.length() == actual.length();
        float[] anchosN = new float[actual.length()];
        getPaint().getTextWidths(actual, anchosN);
        if (animando && !mismoLargo) {
            float[] anchosV = new float[anterior.length()];
            getPaint().getTextWidths(anterior, anchosV);
            float xv = x0;
            for (int i = 0; i < anterior.length(); i++) {
                Glifo gv = glifo(anterior.charAt(i));
                for (int k = 0; k < gv.x.length; k++) {
                    float ola = Math.max(0f, Math.min(1f, 1f + gv.y[k] / (alto * 0.75f)));
                    float t = Math.max(0f, Math.min(1f, (now - tCambio - ola * OLA * 0.7f) / (CRECE * 0.7f)));
                    float rr = gv.r[k] * (1f - t * t);
                    if (rr > 0.2f) c.drawCircle(xv + gv.x[k], base + gv.y[k], rr, p);
                }
                xv += anchosV[i];
            }
        }
        float x = x0;
        for (int i = 0; i < actual.length(); i++) {
            char cn = actual.charAt(i);
            Glifo gn = glifo(cn);
            boolean cambia = animando && (!mismoLargo || anterior.charAt(i) != cn);
            if (!cambia) {
                for (int k = 0; k < gn.x.length; k++) c.drawCircle(x + gn.x[k], base + gn.y[k], gn.r[k], p);
            } else {
                Glifo gv = mismoLargo ? glifo(anterior.charAt(i)) : null;
                // puntos que se van: se encogen en ola de arriba hacia abajo
                if (gv != null) for (int k = 0; k < gv.x.length; k++) {
                    boolean queda = tiene(gn, gv.x[k], gv.y[k]);
                    float ola = Math.max(0f, Math.min(1f, 1f + gv.y[k] / (alto * 0.75f)));   // 0 arriba .. 1 abajo
                    float t = Math.max(0f, Math.min(1f, (now - tCambio - ola * OLA * 0.7f) / (CRECE * 0.7f)));
                    float rr = queda ? gv.r[k] : gv.r[k] * (1f - t * t);
                    if (rr > 0.2f) c.drawCircle(x + gv.x[k], base + gv.y[k], rr, p);
                }
                // puntos que llegan: aparecen con rebote un poco despues
                for (int k = 0; k < gn.x.length; k++) {
                    if (gv != null && tiene(gv, gn.x[k], gn.y[k])) continue;
                    float ola = Math.max(0f, Math.min(1f, 1f + gn.y[k] / (alto * 0.75f)));
                    float t = Math.max(0f, Math.min(1f, (now - tCambio - 120 * lento - ola * OLA) / CRECE));
                    float rr = gn.r[k] * Math.max(0f, rebote(t));
                    if (rr > 0.2f) c.drawCircle(x + gn.x[k], base + gn.y[k], rr, p);
                }
            }
            x += anchosN[i];
        }
        if (animando) postInvalidateOnAnimation();
    }
}
