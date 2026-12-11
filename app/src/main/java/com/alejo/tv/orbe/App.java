package com.alejo.tv.orbe;

import android.graphics.drawable.Drawable;

/** App instalada con su banner original (o su icono si no trae banner). */
final class App {
    final String pkg, label;
    final Drawable arte;
    final boolean esBanner;

    App(String pkg, String label, Drawable arte, boolean esBanner) {
        this.pkg = pkg; this.label = label; this.arte = arte; this.esBanner = esBanner;
    }
}
