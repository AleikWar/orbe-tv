package com.alejo.tv.orbe;

import android.os.SystemClock;

/**
 * Compas comun para las animaciones lentas (clima, fondo vivo, respiracion y Orbe en calma).
 * Todas se redibujan en el mismo instante de una rejilla de 33 ms, asi la pantalla se compone
 * ~30 veces por segundo en reposo en vez de ~60 (cada reloj por su lado llenaba todos los cuadros).
 */
final class Ritmo {
    static final long PASO = 33;

    private Ritmo() { }

    /** Milisegundos hasta el siguiente punto de la rejilla que este a >= minimo ms. */
    static long hasta(long minimo) {
        long now = SystemClock.uptimeMillis();
        long sig = (now / PASO + 1) * PASO;
        while (sig - now < minimo) sig += PASO;
        return sig - now;
    }
}
