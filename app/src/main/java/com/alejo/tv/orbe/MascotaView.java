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
 * Orbe, la mascota: una esfera de luz con dos ojos curvos (forma de frijol) que flota, mira hacia lo que
 * seleccionas, parpadea y cambia de expresion. Todo se dibuja con gradientes y trazos (acelerado por GPU);
 * el movimiento por la pantalla usa translationX/Y.
 *
 * Coordenadas publicas en pixeles de pantalla (centro de la esfera).
 */
final class MascotaView extends View {
    enum Cara { NORMAL, FELIZ, SORPRESA, ENTRECERRADO, DORMIDO, CERRADO }

    /** Animaciones cortas: cada una mueve el cuerpo, los ojos o la boca de forma distinta. */
    enum Acc { SALTITO, SORPRESA, FELIZ, LADEO, GUINO, PICARO, ESTIRON, MENEO, GIRO, BOSTEZO,
        PARPADEO_DOBLE, MIRAR_ARRIBA, AGACHARSE, TIMIDO }

    private final float r;                      // radio base en px
    private final Random rnd = new Random();
    private final Paint pGlow = new Paint(Paint.ANTI_ALIAS_FLAG), pCuerpo = new Paint(Paint.ANTI_ALIAS_FLAG),
            pBorde = new Paint(Paint.ANTI_ALIAS_FLAG), pOjo = new Paint(Paint.ANTI_ALIAS_FLAG),
            pRelleno = new Paint(Paint.ANTI_ALIAS_FLAG), pBoca = new Paint(Paint.ANTI_ALIAS_FLAG),
            pSombra = new Paint(Paint.ANTI_ALIAS_FLAG), pRubor = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ojo = new Path();
    private int cuerpo = 0xFF5228FF, claro = 0xFFB9A0FF;

    // estado animado
    private float x, y, tx, ty, vx, vy;
    private float esc = 1f, tEsc = 1f;
    private float mx, my, tmx, tmy;
    private float aper = 1f;
    private float salto, sacudida;
    private long tSalto = -1, tSacudida = -1, tParpadeo, tMirada, finCara, tFocoMirada;
    private Cara cara = Cara.NORMAL, caraBase = Cara.NORMAL;
    private float feliz;
    private boolean vivo, curioso = true, externo;
    private long ultimo;
    private final long t0 = SystemClock.uptimeMillis();
    private boolean inicial = true, quieto;
    private float rot, tRot, alturaSalto = 0.45f;
    private long durSalto = 520;

    // accion en curso y sus efectos sobre el dibujo
    private Acc acc; private long tAcc, durAcc;
    private float extraRot, estY = 1f, estX = 1f, boca, rubor, ojosGrandes = 1f, escAcc = 1f, cierre = 1f, alegre;
    private int guino;                 // -1 ojo izquierdo cerrado, 1 derecho, 0 ninguno

    MascotaView(Context c, float radio) {
        super(c);
        r = radio;
        pBorde.setStyle(Paint.Style.STROKE);
        pBorde.setStrokeWidth(Math.max(1f, r * 0.02f));
        pOjo.setStyle(Paint.Style.STROKE); pOjo.setStrokeCap(Paint.Cap.ROUND); pOjo.setColor(0xFFFFFFFF);
        pOjo.setStrokeJoin(Paint.Join.ROUND);
        pRelleno.setColor(0xFFFFFFFF);
        tParpadeo = SystemClock.uptimeMillis() + 2500;
    }

    int lado() { return Math.round(r * 2.6f * 2); }

    void setColores(int cuerpo, int claro) {
        this.cuerpo = cuerpo; this.claro = claro;
        shaders();
        invalidate();
    }

    private void shaders() {
        float c = lado() / 2f;
        pGlow.setShader(new RadialGradient(c, c, r * 2.5f,
                new int[]{a(cuerpo, 0x88), a(cuerpo, 0x55), a(cuerpo, 0x18), 0},
                new float[]{0.3f, 0.42f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        pCuerpo.setShader(new RadialGradient(c - r * 0.28f, c - r * 0.3f, r * 1.42f,
                new int[]{cuerpo, cuerpo, mezcla(cuerpo, claro, 0.55f), claro},
                new float[]{0f, 0.55f, 0.85f, 1f}, Shader.TileMode.CLAMP));
        pBorde.setColor(a(0xFFFFFF, 0x55));
        pSombra.setShader(new RadialGradient(c, c + r * 1.55f, r * 0.8f, new int[]{0x50000000, 0}, null, Shader.TileMode.CLAMP));
        pBoca.setColor(mezcla(cuerpo, 0xFF000000, 0.68f));
        pRubor.setColor(a(0xFF8FB8, 0x70));
    }

    private static int a(int color, int alfa) { return (alfa << 24) | (color & 0xFFFFFF); }

    private static int mezcla(int c1, int c2, float t) {
        int r1 = (c1 >> 16) & 255, g1 = (c1 >> 8) & 255, b1 = c1 & 255;
        int r2 = (c2 >> 16) & 255, g2 = (c2 >> 8) & 255, b2 = c2 & 255;
        return 0xFF000000 | (Math.round(r1 + (r2 - r1) * t) << 16) | (Math.round(g1 + (g2 - g1) * t) << 8)
                | Math.round(b1 + (b2 - b1) * t);
    }

    // ------------------------------------------------------------------ API para el launcher

    void irA(float px, float py, boolean animar) {
        tx = px; ty = py;
        if (!animar || inicial) { x = px; y = py; vx = vy = 0; inicial = false; colocar(); }
    }

    float actualX() { return x; }
    float actualY() { return y; }
    float radio() { return r; }

    void escala(float e, boolean animar) { tEsc = e; if (!animar) esc = e; }

    void mirarA(float px, float py) {
        float dx = px - tx, dy = py - ty, d = (float) Math.hypot(dx, dy);
        if (d < 1) { tmx = tmy = 0; } else {
            float k = Math.min(1f, d / (r * 4f));
            tmx = dx / d * k; tmy = dy / d * k * 0.8f;
        }
        tFocoMirada = SystemClock.uptimeMillis();
    }

    void mirarAlFrente() { tmx = 0; tmy = 0; tFocoMirada = SystemClock.uptimeMillis(); }

    void cara(Cara c, long ms) { cara = c; finCara = SystemClock.uptimeMillis() + ms; }

    void caraBase(Cara c) { caraBase = c; if (finCara < SystemClock.uptimeMillis()) cara = c; }

    void saltar() { alturaSalto = 0.45f; durSalto = 520; tSalto = SystemClock.uptimeMillis(); }

    void saltarAlto(float alto, long ms) { alturaSalto = alto; durSalto = ms; tSalto = SystemClock.uptimeMillis(); }

    void quieto(boolean q) { quieto = q; }

    void inclinar(float grados) { tRot = grados; }

    void sacudir() { tSacudida = SystemClock.uptimeMillis(); cara(Cara.ENTRECERRADO, 450); }

    void parpadear() { tParpadeo = SystemClock.uptimeMillis(); }

    void curioso(boolean c) { curioso = c; }

    /** Mientras es true, el launcher mueve la vista directamente (animacion del portal). */
    void externo(boolean e) { externo = e; if (!e) colocar(); }

    boolean ocupado() { return acc != null; }

    /** Lanza una animacion corta. */
    void accion(Acc a) {
        acc = a; tAcc = SystemClock.uptimeMillis();
        switch (a) {
            case SALTITO: durAcc = 520; saltar(); break;
            case SORPRESA: durAcc = 700; break;
            case FELIZ: durAcc = 900; cara(Cara.FELIZ, 900); break;
            case LADEO: durAcc = 900; break;
            case GUINO: durAcc = 650; break;
            case PICARO: durAcc = 900; break;
            case ESTIRON: durAcc = 600; break;
            case MENEO: durAcc = 800; break;
            case GIRO: durAcc = 750; break;
            case BOSTEZO: durAcc = 2600; break;
            case PARPADEO_DOBLE: durAcc = 520; parpadear(); break;
            case MIRAR_ARRIBA: durAcc = 900; break;
            case AGACHARSE: durAcc = 700; break;
            case TIMIDO: durAcc = 1200; break;
        }
    }

    void animar(boolean on) {
        if (on == vivo) return;
        vivo = on;
        if (on) { ultimo = SystemClock.uptimeMillis(); postOnAnimation(paso); }
        else removeCallbacks(paso);
    }

    float objetivoX() { return tx; }
    float objetivoY() { return ty; }

    // ------------------------------------------------------------------ bucle de animacion

    private final Runnable paso = new Runnable() {
        @Override public void run() {
            if (!vivo) return;
            long now = SystemClock.uptimeMillis();
            float dt = Math.min(0.05f, (now - ultimo) / 1000f);
            ultimo = now;
            actualizar(now, dt);
            // en calma (solo flotando) basta con 30 cuadros por segundo: ahorra la mitad del trabajo de CPU/GPU.
            // Cualquier movimiento, salto, accion o parpadeo vuelve a 60 al instante.
            if (enCalma(now)) postDelayed(this, Ritmo.hasta(20)); else postOnAnimation(this);
        }
    };

    private boolean enCalma(long now) {
        long dp = now - tParpadeo;
        return !externo && acc == null && tSalto < 0 && tSacudida < 0
                && Math.abs(vx) + Math.abs(vy) < r * 0.05f && Math.abs(tx - x) + Math.abs(ty - y) < r * 0.05f
                && Math.abs(tEsc - esc) < 0.01f && Math.abs(tmx - mx) + Math.abs(tmy - my) < 0.02f
                && !(dp >= -40 && dp < 380) && finCara < now;
    }

    private static float campana(float t) { return (float) Math.sin(Math.max(0, Math.min(1, t)) * Math.PI); }

    private static float rampa(float t, float a, float b) { return Math.max(0f, Math.min(1f, (t - a) / (b - a))); }

    // energia segun la hora del dia: cambia el ritmo y la amplitud con que flota
    private float energia = 1f, faseFlota;

    void setEnergia(float e) { energia = e; }

    private void actualizar(long now, float dt) {
        faseFlota += dt * 2.1f * (0.55f + 0.45f * energia);
        float k = 38f, amort = 2f * (float) Math.sqrt(k) * 0.95f;
        vx += ((tx - x) * k - vx * amort) * dt; vy += ((ty - y) * k - vy * amort) * dt;
        x += vx * dt; y += vy * dt;
        esc += (tEsc - esc) * Math.min(1f, dt * 5f);

        if (curioso && now - tFocoMirada > (caraBase == Cara.DORMIDO ? 99999999L : 5000) && now > tMirada) {
            if (rnd.nextFloat() < 0.25f) { tmx = 0; tmy = 0; }
            else { tmx = rnd.nextFloat() * 2 - 1; tmy = (rnd.nextFloat() * 2 - 1) * 0.7f; }
            tMirada = now + 1400 + rnd.nextInt(2600);
        }

        // ---- efectos de la accion en curso
        extraRot = 0; estX = 1f; estY = 1f; boca = 0; rubor = 0; ojosGrandes = 1f; guino = 0;
        escAcc = 1f; cierre = 1f;
        float ox = 0, oy = 0;   // empuje de la mirada por la accion
        if (acc != null) {
            float t = (now - tAcc) / (float) durAcc;
            if (t >= 1f) acc = null;
            else switch (acc) {
                case SALTITO: escAcc = 1f + 0.07f * campana(t); break;
                case FELIZ: {
                    // contento: crece en dos pulsos y entrecierra un poco los ojos, sin cambiar su forma
                    float pul = (float) Math.abs(Math.sin(t * Math.PI * 2));
                    escAcc = 1f + 0.1f * pul * (1 - t * 0.4f); cierre = 1f - 0.35f * campana(t); oy = -0.25f * campana(t); break;
                }
                case SORPRESA:
                    ojosGrandes = 1f + 0.22f * campana(t); estY = 1f + 0.06f * campana(t); escAcc = 1f + 0.14f * campana(t); break;
                case LADEO:
                    extraRot = 16f * campana(t) * (tmx >= 0 ? -1 : 1); oy = -0.2f * campana(t); escAcc = 1f + 0.04f * campana(t); break;
                case GUINO:
                    guino = mx >= 0 ? 1 : -1; if (t > 0.85f) guino = 0; extraRot = -6f * campana(t) * guino; escAcc = 1f + 0.05f * campana(t); break;
                case PICARO:
                    cierre = 0.5f; ox = (float) Math.sin(t * Math.PI * 2) * 0.6f; extraRot = 8f * (float) Math.sin(t * Math.PI * 2); break;
                case ESTIRON: {
                    float s = (float) Math.sin(t * Math.PI * 2) * (1 - t);
                    estY = 1f + 0.16f * s; estX = 1f - 0.12f * s; break;
                }
                case MENEO:
                    extraRot = 12f * (float) Math.sin(t * Math.PI * 4) * (1 - t);
                    escAcc = 1f + 0.05f * (float) Math.abs(Math.sin(t * Math.PI * 4)) * (1 - t); break;
                case GIRO: {
                    float e = t < 0.5f ? 2 * t * t : 1 - (float) Math.pow(-2 * t + 2, 2) / 2;
                    extraRot = 360f * e; escAcc = 1f - 0.15f * campana(t); break;
                }
                case BOSTEZO: {
                    // inhala (se encoge), abre la boca grande estirandose, cierra y parpadea despacio
                    float abre = rampa(t, 0.12f, 0.38f), cierra = 1f - rampa(t, 0.7f, 0.86f);
                    boca = Math.min(abre, cierra);
                    // los mismos ojos, entrecerrandose hasta cerrarse mientras abre la boca
                    cierre = 1f - 0.85f * Math.min(1f, rampa(t, 0.05f, 0.3f) * (1f - rampa(t, 0.82f, 0.95f)));
                    escAcc = 1f + 0.06f * boca;
                    estY = 1f - 0.05f * campana(rampa(t, 0f, 0.15f)) + 0.1f * boca;
                    estX = 1f - 0.04f * boca;
                    extraRot = 7f * boca * (float) Math.sin(t * Math.PI * 1.5);
                    oy = -0.35f * boca;
                    if (t > 0.9f && tParpadeo < now - 400) tParpadeo = now;
                    break;
                }
                case MIRAR_ARRIBA:
                    oy = -1.2f * campana(t); ox = 0.3f * (float) Math.sin(t * Math.PI * 2); escAcc = 1f + 0.05f * campana(t); break;
                case AGACHARSE: {
                    float s = campana(t);
                    estY = 1f - 0.14f * s; estX = 1f + 0.08f * s; oy = 0.4f * s; escAcc = 1f - 0.1f * s; break;
                }
                case TIMIDO:
                    rubor = campana(t); ox = -0.8f * campana(t); oy = 0.5f * campana(t);
                    extraRot = 10f * campana(t); escAcc = 1f - 0.12f * campana(t); break;
                default: break;
            }
        }
        float vel = Math.min(1f, dt * 9f);
        mx += (Math.max(-1.2f, Math.min(1.2f, tmx + ox)) - mx) * vel;
        my += (Math.max(-1.2f, Math.min(1.2f, tmy + oy)) - my) * vel;

        long dp = now - tParpadeo;
        if (dp >= 0 && dp < 170) aper = 1f - (float) Math.sin(dp / 170.0 * Math.PI) * 0.92f;
        else if (acc == Acc.PARPADEO_DOBLE && dp >= 170 && dp < 340) aper = 1f - (float) Math.sin((dp - 170) / 170.0 * Math.PI) * 0.92f;
        else { aper = 1f; if (dp >= 340) tParpadeo = now + 2500 + rnd.nextInt(3500) - (rnd.nextFloat() < 0.15f ? 2300 : 0); }

        if (now > finCara) cara = caraBase;
        feliz += ((cara == Cara.FELIZ ? 1f : 0f) - feliz) * Math.min(1f, dt * 12f);
        alegre = feliz;

        float incl = tRot != 0 ? tRot : -mx * 6f;
        rot += (incl - rot) * Math.min(1f, dt * 6f);

        salto = 0;
        if (tSalto >= 0) {
            float t = (now - tSalto) / (float) durSalto;
            if (t >= 1) tSalto = -1; else salto = (float) Math.sin(t * Math.PI) * r * alturaSalto;
        }
        sacudida = 0;
        if (tSacudida >= 0) {
            float t = (now - tSacudida) / 420f;
            if (t >= 1) tSacudida = -1; else sacudida = (float) (Math.sin(t * Math.PI * 5) * (1 - t)) * r * 0.16f;
        }
        colocar();
        invalidate();
    }

    private void colocar() {
        if (externo) return;
        float flota = quieto ? 0f : (float) Math.sin(faseFlota) * r * 0.07f * (0.75f + 0.25f * energia);
        setTranslationX(x - lado() / 2f + sacudida);
        setTranslationY(y - lado() / 2f + flota - salto);
        setScaleX(esc * escAcc); setScaleY(esc * escAcc);
        setRotation(rot + extraRot);
    }

    /** Sincroniza la posicion interna con donde el launcher dejo la vista (al terminar el portal). */
    void fijarEn(float px, float py) { x = tx = px; y = ty = py; vx = vy = 0; }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) { shaders(); }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        if (!quieto && !externo) {
            c.save();
            c.scale(1f, 0.22f, cx, cy + r * 1.55f);
            c.drawCircle(cx, cy + r * 1.55f, r * (0.75f - salto / r * 0.4f), pSombra);
            c.restore();
        }
        float st = salto / r;
        c.save();
        c.scale((1f - st * 0.08f) * estX, (1f + st * 0.1f) * estY, cx, cy + r);
        c.drawCircle(cx, cy, r * 2.5f, pGlow);
        c.drawCircle(cx, cy, r, pCuerpo);
        c.drawCircle(cx, cy, r - pBorde.getStrokeWidth() / 2f, pBorde);
        if (rubor > 0.01f) {
            pRubor.setAlpha((int) (0x70 * rubor));
            float ry = cy + r * 0.18f;
            c.drawOval(cx - r * 0.62f, ry - r * 0.07f, cx - r * 0.32f, ry + r * 0.07f, pRubor);
            c.drawOval(cx + r * 0.32f, ry - r * 0.07f, cx + r * 0.62f, ry + r * 0.07f, pRubor);
        }
        dibujarOjos(c, cx, cy);
        if (boca > 0.02f) {
            // boca solo existe mientras bosteza: cerrada no se ve
            float bw = r * 0.34f * (0.55f + 0.45f * boca), bh = r * 0.46f * boca;
            float bx = cx + mx * r * 0.32f, by = cy + r * 0.32f;
            c.drawOval(bx - bw / 2f, by - bh / 2f, bx + bw / 2f, by + bh / 2f, pBoca);
        }
        c.restore();
    }

    private void dibujarOjos(Canvas c, float cx, float cy) {
        float ancho = r * 0.185f, alto = r * 0.40f;
        float sep = r * 0.265f;
        float sorpresa = (cara == Cara.SORPRESA ? 1.15f : 1f) * ojosGrandes;
        // apertura: parpadeo x estado x accion (contento = un poco entrecerrado, sin cambiar la forma)
        float abre = aper * cierre * (1f - 0.3f * alegre);
        if (cara == Cara.ENTRECERRADO) abre *= 0.5f;
        if (cara == Cara.DORMIDO) abre *= 0.2f;
        if (cara == Cara.CERRADO) abre = 0f;
        float w = ancho * (sorpresa > 1.05f ? 1.06f : 1f);
        float ox = mx * r * 0.40f, oy = my * r * 0.26f - r * 0.12f - alegre * r * 0.04f;
        if (boca > 0.02f) oy -= r * 0.06f * boca;
        for (int lado = -1; lado <= 1; lado += 2) {
            float ex = cx + lado * sep + ox, ey = cy + oy;
            float haciaBorde = Math.max(0f, mx * lado);
            float wl = w * (1f - haciaBorde * 0.18f);
            float ab = guino == lado ? 0f : abre;
            ojo.reset();
            if (ab < 0.3f) {
                // ojo cerrado: el mismo trazo redondeado, acostado y un poco mas delgado
                pOjo.setStrokeWidth(wl * 0.62f);
                float l = wl * 0.62f;
                ojo.moveTo(ex - l, ey);
                ojo.quadTo(ex, ey + wl * 0.18f, ex + l, ey);
            } else {
                // frijol: trazo vertical levemente curvo; su largo crece o se encoge en proporcion
                pOjo.setStrokeWidth(wl);
                float h = Math.max(0f, alto * sorpresa * ab - wl);
                float curva = (mx * 0.55f + lado * 0.12f) * wl;
                ojo.moveTo(ex + wl * 0.14f, ey - h / 2f);
                ojo.quadTo(ex + curva, ey, ex - wl * 0.04f, ey + h / 2f);
                if (h < 1f) { ojo.reset(); ojo.moveTo(ex - 0.5f, ey); ojo.lineTo(ex + 0.5f, ey); }
            }
            c.drawPath(ojo, pOjo);
        }
    }
}
