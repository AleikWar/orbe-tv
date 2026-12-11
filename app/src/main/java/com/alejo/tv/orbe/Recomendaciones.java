package com.alejo.tv.orbe;

import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lo que Orbe le dice a Alejo en sus globos de dialogo.
 * Se mantiene al dia con el Top 10 semanal de Netflix Colombia (pagina publica, se consulta 1 vez al dia
 * como maximo y se guarda) y ademas usa la hora, el dia y el clima.
 */
final class Recomendaciones {
    static final class Titulo {
        final boolean serie; final int puesto, semanas; final String nombre;
        Titulo(boolean serie, int puesto, int semanas, String nombre) {
            this.serie = serie; this.puesto = puesto; this.semanas = semanas; this.nombre = nombre;
        }
    }

    private static final String URL_SERIES = "https://www.netflix.com/tudum/top10/colombia/tv";
    private static final String URL_PELIS = "https://www.netflix.com/tudum/top10/colombia";
    private static final Pattern FILA = Pattern.compile(
            "<span class=\"rank\">(\\d+)</span>.*?<button>(.*?)</button></td><td[^>]*>(\\d+)</td>");

    private final SharedPreferences prefs;
    private final Random rnd = new Random();
    private final List<Titulo> top = new ArrayList<>();
    private final List<String> recientes = new ArrayList<>();
    // mensajes generados por la IA (Worker "orbe": TMDB + Gemini)
    // URL de tu Worker de IA (ver README). Vacio = Orbe funciona sin IA, con el Top 10 de Netflix y frases propias.
    static String WORKER = "";
    private final List<String> ia = new ArrayList<>();
    // globos accionables: de cada frase se recuerda el titulo y donde verlo
    private final java.util.Map<String, String> tituloDe = new java.util.HashMap<>();
    private final java.util.Map<String, String> plataformaDe = new java.util.HashMap<>();
    private int iaPos;
    private volatile boolean pidiendo;
    private volatile long intentoIa;

    Recomendaciones(SharedPreferences prefs) {
        this.prefs = prefs;
        cargar(prefs.getString("top10", ""));
        cargarIa(prefs.getString("ia_json", null));
    }

    private void cargarIa(String json) {
        if (json == null) return;
        try {
            org.json.JSONObject raiz = new org.json.JSONObject(json);
            org.json.JSONArray a = raiz.getJSONArray("mensajes");
            java.util.Map<String, String> plat = new java.util.HashMap<>();
            org.json.JSONArray cat = raiz.optJSONArray("catalogo");
            if (cat != null) for (int i = 0; i < cat.length(); i++) {
                org.json.JSONObject c = cat.getJSONObject(i);
                String ti = c.optString("titulo", "").trim().toLowerCase();
                String pl = c.isNull("plataforma") ? ("proximo_en_cines".equals(c.optString("origen")) ? "cines" : "") : c.optString("plataforma", "");
                if (!ti.isEmpty()) plat.put(ti, pl);
            }
            List<String> l = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONObject m = a.getJSONObject(i);
                String t = m.optString("texto", "").trim();
                if (t.isEmpty() || t.length() > 160) continue;
                l.add(t);
                String ti = m.optString("titulo", "").trim();
                if (!ti.isEmpty() && !"dato".equals(m.optString("tipo"))) {
                    synchronized (tituloDe) {
                        tituloDe.put(t, ti);
                        String pl = plat.get(ti.toLowerCase());
                        plataformaDe.put(t, pl == null ? "" : pl);
                    }
                }
            }
            java.util.Collections.shuffle(l, rnd);
            synchronized (ia) { ia.clear(); ia.addAll(l); iaPos = 0; }
        } catch (Exception ignored) { }
    }

    boolean esDeIa(String t) { synchronized (ia) { return ia.contains(t); } }

    boolean tieneIa() { synchronized (ia) { return !ia.isEmpty(); } }

    /** Siguiente mensaje de la IA (recorre la lista sin repetir hasta acabarla). */
    String siguienteIa() {
        synchronized (ia) {
            if (ia.isEmpty()) return null;
            String t = ia.get(iaPos % ia.size());
            iaPos++;
            return t;
        }
    }

    /** Pide mensajes nuevos al Worker cada 3 horas (Gemini gratis + datos de TMDB). */
    void actualizarIa(String nombre, List<String> apps, String clima) {
        if (WORKER == null || WORKER.isEmpty()) return;
        long hace = System.currentTimeMillis() - prefs.getLong("ia_hora", 0);
        if (hace < 3 * 3600 * 1000L && tieneIa()) return;
        // si el ultimo intento fallo, espera 10 min antes de volver a intentar (antes reintentaba en cada regreso al inicio)
        long ahora = android.os.SystemClock.elapsedRealtime();
        if (pidiendo || (intentoIa > 0 && ahora - intentoIa < 10 * 60 * 1000L)) return;
        pidiendo = true; intentoIa = ahora;
        android.util.Log.i("OrbeIA", "pidiendo mensajes al Worker");
        new Thread(() -> {
            HttpURLConnection con = null;
            try {
                org.json.JSONObject in = new org.json.JSONObject();
                in.put("nombre", nombre);
                in.put("gustos", prefs.getString("gustos", ""));
                in.put("apps", new org.json.JSONArray(apps));
                if (clima != null) in.put("clima", clima);
                org.json.JSONArray t10 = new org.json.JSONArray();
                synchronized (top) { for (Titulo t : top) t10.put((t.serie ? "Serie" : "Película") + " #" + t.puesto + ": " + t.nombre); }
                in.put("top10", t10);
                byte[] cuerpo = in.toString().getBytes("UTF-8");
                con = (HttpURLConnection) new URL(WORKER).openConnection();
                con.setConnectTimeout(10000); con.setReadTimeout(45000);
                con.setRequestMethod("POST"); con.setDoOutput(true);
                con.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                con.getOutputStream().write(cuerpo);
                int code = con.getResponseCode();
                android.util.Log.i("OrbeIA", "respuesta " + code);
                if (code != 200) return;
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"))) {
                    String l; while ((l = br.readLine()) != null) sb.append(l);
                }
                String json = sb.toString();
                android.util.Log.i("OrbeIA", "bytes " + json.length());
                if (!json.contains("\"mensajes\"")) return;
                prefs.edit().putString("ia_json", json).putLong("ia_hora", System.currentTimeMillis()).apply();
                cargarIa(json);
                intentoIa = 0;
            } catch (Exception e) {
                android.util.Log.w("OrbeIA", "fallo: " + e);
            } finally { pidiendo = false; if (con != null) con.disconnect(); }
        }, "orbe-ia").start();
    }

    // ------------------------------------------------------------------ datos

    private void cargar(String guardado) {
        top.clear();
        for (String l : guardado.split("\n")) {
            String[] p = l.split("\\|", 4);
            if (p.length < 4) continue;
            try { top.add(new Titulo(p[0].equals("S"), Integer.parseInt(p[1]), Integer.parseInt(p[2]), p[3])); }
            catch (Exception ignored) { }
        }
    }

    /** Actualiza el Top 10 en segundo plano si tiene mas de 20 horas. */
    void actualizarSiHaceFalta() {
        long hace = System.currentTimeMillis() - prefs.getLong("top10_hora", 0);
        if (hace < 20 * 3600 * 1000L && !top.isEmpty()) return;
        new Thread(() -> {
            StringBuilder out = new StringBuilder();
            int n = leer(URL_SERIES, true, out) + leer(URL_PELIS, false, out);
            if (n >= 5) {
                String s = out.toString();
                prefs.edit().putString("top10", s).putLong("top10_hora", System.currentTimeMillis()).apply();
                synchronized (top) { cargar(s); }
            }
        }, "top10").start();
    }

    private int leer(String url, boolean serie, StringBuilder out) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(10000); con.setReadTimeout(15000);
            con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Safari/537.36");
            con.setRequestProperty("Accept-Language", "es-CO,es;q=0.9");
            if (con.getResponseCode() != 200) return 0;
            StringBuilder sb = new StringBuilder(64 * 1024);
            boolean dentro = false;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"))) {
                char[] buf = new char[16384]; int k;
                // la tabla aparece cerca del final: solo se guarda desde el primer "rank" hasta cerrar la tabla
                StringBuilder ventana = new StringBuilder();
                while ((k = br.read(buf)) > 0) {
                    if (!dentro) {
                        ventana.append(buf, 0, k);
                        int i = ventana.indexOf("class=\"rank\"");
                        if (i >= 0) { dentro = true; sb.append(ventana, Math.max(0, i - 20), ventana.length()); }
                        else if (ventana.length() > 64) ventana.delete(0, ventana.length() - 64);
                    } else {
                        sb.append(buf, 0, k);
                        if (sb.indexOf("</table>") > 0) break;
                    }
                }
            }
            Matcher m = FILA.matcher(sb);
            int n = 0;
            while (m.find() && n < 10) {
                String t = limpiar(m.group(2));
                out.append(serie ? "S" : "P").append('|').append(Integer.parseInt(m.group(1))).append('|')
                        .append(m.group(3)).append('|').append(t).append('\n');
                n++;
            }
            return n;
        } catch (Exception e) {
            return 0;
        } finally { if (con != null) con.disconnect(); }
    }

    private static String limpiar(String t) {
        t = t.replace("&#x27;", "'").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'");
        t = t.replaceAll(":\\s*(Season|Temporada|Part|Parte|Limited Series|Volume|Vol\\.)\\b.*$", "");
        return t.replace("|", " ").trim();
    }

    // ------------------------------------------------------------------ frases

    /** Una frase para el globo: a veces del Top 10, a veces segun la hora, el dia o el clima. */
    String frase(String nombre, String clima, int temperatura) {
        List<Titulo> copia;
        synchronized (top) { copia = new ArrayList<>(top); }
        if (tieneIa() && rnd.nextFloat() < 0.7f) {
            String m = siguienteIa();
            if (m != null && !recientes.contains(m)) { recientes.add(m); if (recientes.size() > 12) recientes.remove(0); return m; }
        }
        for (int intento = 0; intento < 6; intento++) {
            String f = (!copia.isEmpty() && rnd.nextFloat() < 0.6f) ? deTop(copia) : general(nombre, clima, temperatura);
            if (f != null && !recientes.contains(f)) {
                recientes.add(f);
                if (recientes.size() > 12) recientes.remove(0);
                return f;
            }
        }
        return "¿Qué vamos a ver hoy, " + nombre + "?";
    }

    /** {titulo, plataforma} si el globo se puede abrir, o null. plataforma puede ser "" (desconocida) o "cines". */
    String[] accion(String frase) {
        synchronized (tituloDe) {
            String t = tituloDe.get(frase);
            if (t == null) return null;
            String pl = plataformaDe.containsKey(frase) ? plataformaDe.get(frase) : "";
            if (pl == null || pl.isEmpty()) pl = plataformaEnTexto(frase);   // p. ej. "...en Disney+ tiene un 8.8"
            return new String[]{t, pl};
        }
    }

    /** Busca el nombre de una plataforma dentro del propio mensaje. */
    static String plataformaEnTexto(String f) {
        String s = f.toLowerCase();
        if (s.contains("netflix")) return "Netflix";
        if (s.contains("disney")) return "Disney+";
        if (s.contains("prime video") || s.contains("amazon")) return "Prime Video";
        if (s.contains("hbo") || s.matches(".*\\bmax\\b.*")) return "Max";
        if (s.contains("apple tv")) return "Apple TV+";
        if (s.contains("crunchyroll")) return "Crunchyroll";
        if (s.contains("cine")) return "cines";
        return "";
    }

    private String deTop(List<Titulo> lista) {
        String f = deTopTexto(lista);
        return f;
    }

    private String deTopTexto(List<Titulo> lista) {
        // prioriza los puestos altos y las novedades
        Titulo t = lista.get(rnd.nextInt(lista.size()));
        for (int i = 0; i < 2; i++) { Titulo o = lista.get(rnd.nextInt(lista.size())); if (o.puesto < t.puesto) t = o; }
        String que = t.serie ? "la serie" : "la peli";
        String f = deTopFrase(t, que);
        synchronized (tituloDe) { tituloDe.put(f, t.nombre); plataformaDe.put(f, "Netflix"); }
        return f;
    }

    private String deTopFrase(Titulo t, String que) {
        switch (rnd.nextInt(7)) {
            case 0: return "¿Ya viste " + t.nombre + "? Es " + que + " #" + t.puesto + " en Netflix Colombia.";
            case 1: return t.semanas > 1
                    ? t.nombre + " lleva " + t.semanas + " semanas en el top de Netflix. ¡Dicen que es muy buena!"
                    : "Nueva en el top de Netflix: " + t.nombre + ". ¿Le damos una oportunidad?";
            case 2: return t.serie ? "¿Ya empezaste " + t.nombre + "? Todo el mundo la está viendo."
                    : "Si te provoca una peli, " + t.nombre + " está arrasando en Netflix.";
            case 3: return "Me contaron que " + t.nombre + " está muy buena. ¿La vemos?";
            case 4: return t.puesto == 1 ? t.nombre + " es lo más visto en Netflix Colombia esta semana."
                    : "¿Y si vemos " + t.nombre + "? Está en el top " + t.puesto + " de Netflix.";
            case 5: return "Tengo curiosidad por " + t.nombre + ". ¿Tú ya la viste?";
            default: return "Plan: " + t.nombre + " en Netflix. ¿Qué dices?";
        }
    }

    private String general(String nombre, String clima, int temp) {
        Calendar c = Calendar.getInstance();
        int h = c.get(Calendar.HOUR_OF_DAY), d = c.get(Calendar.DAY_OF_WEEK);
        List<String> f = new ArrayList<>();
        f.add("¿Qué vamos a ver hoy, " + nombre + "?");
        f.add("¿Serie o película? Yo voto por una serie.");
        f.add("¿Seguimos con lo que estabas viendo?");
        if (h >= 5 && h < 12) { f.add("¡Buenos días, " + nombre + "! ¿Algo para arrancar el día?"); f.add("¿Música para la mañana?"); }
        else if (h < 19 && h >= 12) { f.add("¿Una serie para la tarde?"); f.add("Buena hora para un capítulo, ¿no?"); }
        else if (h >= 19) { f.add("¿Una peli antes de dormir?"); f.add("La noche está perfecta para una película."); }
        else { f.add("Ya es tarde... ¿un capítulo más y a dormir?"); f.add("Shh... es de madrugada. ¿Algo tranquilo?"); }
        if (d == Calendar.FRIDAY && h >= 17) f.add("¡Es viernes! ¿Maratón de series?");
        if (d == Calendar.SATURDAY) f.add("Sábado de pelis, ¿qué dices?");
        if (d == Calendar.SUNDAY) f.add("Domingo de descanso... ¿una peli?");
        if (clima != null) {
            String cl = clima.toLowerCase();
            if (cl.contains("lluvia") || cl.contains("llovizna") || cl.contains("chubasco") || cl.contains("tormenta"))
                f.add("Está lloviendo afuera... plan perfecto para una película.");
            if (cl.contains("niebla") || cl.contains("nublado")) f.add("Día gris, ideal para una serie.");
        }
        if (temp >= 28) f.add("Qué calor... ¿algo ligero para ver?");
        if (temp > -50 && temp <= 15) f.add("Hace frío, ¿cobija y película?");
        return f.get(rnd.nextInt(f.size()));
    }
}
