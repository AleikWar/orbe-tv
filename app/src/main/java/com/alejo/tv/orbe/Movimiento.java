package com.alejo.tv.orbe;

import android.animation.TimeInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;

/**
 * Lenguaje de movimiento de Orbe: tres ritmos y pocas curvas, usados en todo el launcher
 * para que cada animacion se sienta de la misma familia.
 */
final class Movimiento {
    private Movimiento() { }

    /** Foco, cambios pequenos. */
    static final long RAPIDO = 160;
    /** Paneles, menus, desplazamientos. */
    static final long ESTANDAR = 260;
    /** Momentos especiales: aparecer, cambiar de tema, abrir. */
    static final long ENFATICO = 420;

    /** Entra rapido y se asienta suave (para todo lo que aparece o llega). */
    static final TimeInterpolator ENTRA = new PathInterpolator(0.05f, 0.7f, 0.1f, 1f);
    /** Curva estandar para desplazamientos entre dos estados visibles. */
    static final TimeInterpolator NORMAL = new PathInterpolator(0.2f, 0f, 0f, 1f);
    /** Sale acelerando (para lo que se va). */
    static final TimeInterpolator SALE = new PathInterpolator(0.3f, 0f, 0.8f, 0.15f);
    /** Con un pequeno rebote al final (foco de las apps). */
    static final TimeInterpolator REBOTE = new OvershootInterpolator(1.6f);
}
