package com.alejo.tv.orbe;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

/** Sonidos de navegacion del launcher (reemplazan el clic del sistema solo dentro del Home). */
final class Sonidos {
    static final int MOVER = 0, OK = 1, ATRAS = 2, PANEL = 3, BOTON = 4, BORDE = 5;
    private final SoundPool pool;
    private final int[] ids = new int[6];
    boolean activos = true;
    interface Oyente { void evento(int tipo); }
    Oyente oyente;   // Orbe reacciona a cada evento, aunque los sonidos esten apagados

    Sonidos(Context c) {
        pool = new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        ids[MOVER] = pool.load(c, R.raw.s_move, 1);
        ids[OK] = pool.load(c, R.raw.s_ok, 1);
        ids[ATRAS] = pool.load(c, R.raw.s_back, 1);
        ids[PANEL] = pool.load(c, R.raw.s_panel, 1);
        ids[BOTON] = pool.load(c, R.raw.s_button, 1);
        ids[BORDE] = pool.load(c, R.raw.s_edge, 1);
    }

    void play(int which) {
        if (oyente != null) oyente.evento(which);
        if (!activos) return;
        float v = which == MOVER ? 0.55f : 0.8f;
        pool.play(ids[which], v, v, 1, 0, 1f);
    }

    void release() { pool.release(); }
}
