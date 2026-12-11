package com.alejo.tv.orbe;

/**
 * Temas aprobados: verde (predeterminado), azul, morado y rojo, cada uno en modo oscuro y modo claro.
 * Una paleta resuelve todos los colores de la interfaz para la combinacion tema + modo.
 */
final class Tema {
    final String id, nombre;
    final int acentoOscuro, acentoClaro, tinteOscuro, haloOscuro, haloClaro;
    int mascota, mascotaClara;   // cuerpo y borde luminoso de Orbe

    private Tema(String id, String nombre, int acentoOscuro, int acentoClaro, int tinteOscuro, int haloOscuro, int haloClaro) {
        this.id = id; this.nombre = nombre; this.acentoOscuro = acentoOscuro; this.acentoClaro = acentoClaro;
        this.tinteOscuro = tinteOscuro; this.haloOscuro = haloOscuro; this.haloClaro = haloClaro;
    }

    static final Tema[] TODOS = {
            new Tema("verde", "Verde", 0xFFC8F546, 0xFF3F7D0A, 0xFF0C140E, 0xFF3CA028, 0xFF8CD25A),
            new Tema("azul", "Azul", 0xFF50D7FF, 0xFF0B63C9, 0xFF080E1C, 0xFF1E50DC, 0xFF6E9BF0),
            new Tema("morado", "Morado", 0xFFB9A0FF, 0xFF5B36D6, 0xFF100C1E, 0xFF5A32E6, 0xFFA690F0),
            new Tema("rojo", "Rojo", 0xFFFF3B4A, 0xFFC8102E, 0xFF1C080A, 0xFFE01E32, 0xFFF08A8A),
    };

    static {
        TODOS[0].mascota = 0xFF2FB41E; TODOS[0].mascotaClara = 0xFFC8F546;
        TODOS[1].mascota = 0xFF1F5BFF; TODOS[1].mascotaClara = 0xFF8ED8FF;
        TODOS[2].mascota = 0xFF5228FF; TODOS[2].mascotaClara = 0xFFB9A0FF;
        TODOS[3].mascota = 0xFFE8162E; TODOS[3].mascotaClara = 0xFFFF8E8E;
    }

    static int indice(String id) {
        for (int i = 0; i < TODOS.length; i++) if (TODOS[i].id.equals(id)) return i;
        return 0;
    }

    /** Colores ya resueltos para un tema y un modo. */
    static final class Paleta {
        final boolean claro;
        final int acento, halo, texto, texto2, sobreAcento, tinte, alfaBorde;
        final String fondo, fondoBlur;

        Paleta(Tema t, boolean claro) { this(t, claro, "esfera"); }

        /** fondo: "esfera" (original), "bloques" (bloques de vidrio) o "degradada" (esfera degradada). */
        Paleta(Tema t, boolean claro, String estilo) {
            this.claro = claro;
            acento = claro ? t.acentoClaro : t.acentoOscuro;
            halo = claro ? t.haloClaro : t.haloOscuro;
            texto = claro ? 0xFF121A16 : 0xFFEEF2EC;
            texto2 = claro ? 0xFF4E5C54 : 0xFFA9B3A9;
            sobreAcento = claro ? 0xFFFFFFFF : 0xFF10180C;
            tinte = claro ? 0xFFFFFFFF : t.tinteOscuro;     // cristal claro = blanco translucido
            alfaBorde = claro ? 0x8C : 0x3C;
            String m = claro ? "claro" : "oscuro";
            String pre = "esfera".equals(estilo) ? "bg/bg_" : "bg/" + estilo + "_";
            fondo = pre + t.id + "_" + m + ".jpg";
            fondoBlur = pre + t.id + "_" + m + "_blur.jpg";
        }
    }
}
