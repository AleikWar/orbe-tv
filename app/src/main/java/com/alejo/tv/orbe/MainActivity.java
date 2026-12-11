package com.alejo.tv.orbe;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Orbe: launcher de Android TV. Atmosfera de esfera luminosa, reloj NDot57, dock Blur de 6 apps con
 * foco en halo, panel "Todas las apps" al bajar y menu Personalizar (OK largo en Ajustes).
 *
 * La navegacion es un modelo de foco propio (zonas e indices) para que sea determinista con el D-pad.
 * Todas las medidas estan en unidades de un diseno 1080p (1 unidad = 1 px a 1920x1080).
 */
public class MainActivity extends Activity {
    private static final Locale ES = new Locale("es", "CO");
    private static final int PILDORAS = 0, DOCK = 1, PANEL = 2, MENU = 3, ORGANIZAR = 4, REEMPLAZAR = 5;
    private static final float TW = 229, TH = 128, PASO = 276, RAD = 18, DOCK_Y = 760, PANEL_DY = -400, FILA = 170, PANEL_Y = 540, GRID_Y = 612, ESCALA_FOCO = 1.155f, ESCALA_ORG = 1.2f, FILA_MENU = 88, ELEVA = 0, SOMBRA = 0,
            MARGEN_DOCK = 34 + (TW - TH) * (ESCALA_FOCO - 1f) / 2f;   // sin elevacion: el foco queda centrado en la banda como antes
    private int ultimoIDock;
    private long cascadaHasta;

    private float u;
    private Typeface ndot;
    private FrameLayout root, gridClip, gridInner;
    private ImageView fondoView;
    private RespiraView respira;
    private FondoVivoView fondoVivo;
    private String fondoId = "esfera";
    private static final String[] FONDOS = {"esfera", "bloques", "degradada", "bosque"};
    private static final String[] FONDOS_NOMBRE = {"Esfera", "Bloques", "Degradada", "Bosque"};
    private TextView menuValorFondo;
    private HaloView halo;
    private TextView saludo, reloj, ampm, fecha, nombre, lblAjustes, panelNombre, panelTitulo, menuTitulo;
    private ImageView icoCerrar;
    private GlassView pAjustes, pCerrar, banda, panelGlass, menuGlass, climaGlass;
    private ClimaView clima;
    private MascotaView mascota;
    private BaseCargaView base;
    private BurbujaView burbuja;
    private Recomendaciones reco;
    private boolean burbujaVisible;
    private long proximaBurbuja = android.os.SystemClock.uptimeMillis() + 60000;
    private String climaDesc;
    private int climaTemp = -99;
    private final Runnable seguirBurbuja = new Runnable() {
        @Override public void run() {
            if (!burbujaVisible) return;
            colocarBurbuja();
            burbuja.postOnAnimation(this);
        }
    };
    private PortalView portal;
    private GlassView pOrbe;
    private ImageView icoOrbe;
    private final CaritaDrawable carita = new CaritaDrawable();
    private boolean mascotaOn = true, enArranque;
    private long encendido = -1;
    private static final Object ARR = new Object();
    private final BroadcastReceiver pantalla = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            encendido = android.os.SystemClock.uptimeMillis();
            if (hasWindowFocus()) root.postDelayed(MainActivity.this::iniciarArranque, 400);
        }
    };
    private EsperaView espera;
    private boolean enEspera;
    private int teclaTragada = -1;
    private long ultimaTecla = android.os.SystemClock.uptimeMillis(), entroEspera;
    private static final long ESPERA_MS = 5 * 60 * 1000L;
    private final java.util.Random azar = new java.util.Random();
    private boolean jugando, bostezoHecho, portalActivo;
    private long bostezoEn = 30000;
    private final Runnable vigila = new Runnable() {
        @Override public void run() {
            long quieto = android.os.SystemClock.uptimeMillis() - ultimaTecla;
            // menu abierto y olvidado: tras 5 min se cierra y entra el protector de pantalla
            if (zona == MENU && mascotaOn && !enEspera && android.os.SystemClock.uptimeMillis() - ultimaTecla >= ESPERA_MS) cerrarMenu(false);
            if (mascotaOn && !enEspera && !enArranque && !portalActivo && zona != MENU) {
                if (quieto >= ESPERA_MS) { terminarJuego(false); entrarEspera(); }
                else if (quieto >= 60000 && !jugando && !panelAbierto) empezarJuego();
                else if (!bostezoHecho && quieto >= bostezoEn && !jugando) { bostezoHecho = true; mascota.accion(MascotaView.Acc.BOSTEZO); }
                if (android.os.SystemClock.uptimeMillis() >= proximaBurbuja && quieto >= 4000 && !burbujaVisible) {
                    mostrarBurbuja();
                    proximaBurbuja = android.os.SystemClock.uptimeMillis() + 180000 + azar.nextInt(150000);
                }
            }
            if (++tics % 60 == 0) {
                ajustarEnergia();
                int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
                if ((hr >= 22 || hr < 6) && mascotaOn && !enEspera && !jugando && azar.nextInt(3) == 0)
                    mascota.cara(MascotaView.Cara.ENTRECERRADO, 1800);         // somnoliento de noche
            }
            h.postDelayed(this, 1000);
        }
    };
    private int tics;

    // modo jugueton: tras 1 minuto sin usar el control, Orbe explora la zona libre de la pantalla
    private final Runnable juego = new Runnable() {
        @Override public void run() {
            if (!jugando) return;
            int n = azar.nextInt(12);
            long sig = 2600 + azar.nextInt(2600);
            float x = 1040 + azar.nextFloat() * 740, y = 150 + azar.nextFloat() * 480;
            switch (n) {
                case 0: case 1: case 2: {      // pasea a otro lugar y mira hacia donde va
                    mascota.mirarA(x * u, y * u);
                    mascota.irA(x * u, y * u, true);
                    MascotaView.Acc[] llegar = {MascotaView.Acc.SALTITO, MascotaView.Acc.FELIZ, MascotaView.Acc.ESTIRON};
                    h.postDelayed(() -> { if (jugando) mascota.accion(llegar[azar.nextInt(3)]); }, 900);
                    break;
                }
                case 3:                        // se acerca a curiosear el reloj
                    mascota.irA(1060 * u, 330 * u, true);
                    h.postDelayed(() -> { if (jugando) { mascota.mirarA(300 * u, 200 * u); mascota.accion(MascotaView.Acc.LADEO); } }, 900);
                    break;
                case 4:                        // zigzag, como persiguiendo algo
                    mascota.irA(x * u, y * u, true);
                    h.postDelayed(() -> { if (jugando) mascota.irA((x + (x > 1400 ? -260 : 260)) * u, Math.min(630, y + 90) * u, true); }, 450);
                    h.postDelayed(() -> { if (jugando) { mascota.irA(x * u, Math.max(150, y - 60) * u, true); mascota.accion(MascotaView.Acc.SORPRESA); } }, 900);
                    break;
                case 5: mascota.accion(MascotaView.Acc.GIRO); break;
                case 6: mascota.accion(MascotaView.Acc.MENEO); break;
                case 7: mascota.mirarAlFrente(); mascota.accion(MascotaView.Acc.FELIZ); break;
                case 8: mascota.accion(MascotaView.Acc.MIRAR_ARRIBA); break;
                case 9: mascota.mirarAlFrente(); mascota.accion(MascotaView.Acc.GUINO); break;
                case 10: mascota.accion(MascotaView.Acc.TIMIDO); break;
                default:
                    if (azar.nextInt(3) == 0) mascota.accion(MascotaView.Acc.BOSTEZO);
                    else { mascota.accion(MascotaView.Acc.SALTITO); h.postDelayed(() -> { if (jugando) mascota.saltar(); }, 560); }
            }
            h.postDelayed(this, sig);
        }
    };

    private void empezarJuego() {
        jugando = true;
        mascota.accion(MascotaView.Acc.ESTIRON);
        h.removeCallbacks(juego); h.postDelayed(juego, 1200);
    }

    /** Al tocar el control, Orbe deja de jugar y vuelve a su lugar. */
    private void terminarJuego(boolean volver) {
        if (!jugando) return;
        jugando = false;
        h.removeCallbacks(juego);
        if (volver) { ubicarMascota(true); mascota.accion(MascotaView.Acc.SORPRESA); }
    }

    // expresiones al cambiar de app: una bolsa barajada para que no se repitan seguidas
    private final java.util.ArrayList<MascotaView.Acc> bolsa = new java.util.ArrayList<>(), bolsaDock = new java.util.ArrayList<>();
    private MascotaView.Acc ultimaExp, ultimaDock;
    // elegidas por Alejo para el dock
    private static final MascotaView.Acc[] EXP_DOCK = {MascotaView.Acc.SALTITO, MascotaView.Acc.ESTIRON,
            MascotaView.Acc.AGACHARSE, MascotaView.Acc.SORPRESA, MascotaView.Acc.MIRAR_ARRIBA, MascotaView.Acc.LADEO};

    private MascotaView.Acc expresionDock() {
        if (bolsaDock.isEmpty()) {
            java.util.Collections.addAll(bolsaDock, EXP_DOCK);
            java.util.Collections.shuffle(bolsaDock, azar);
            if (bolsaDock.get(0) == ultimaDock) java.util.Collections.swap(bolsaDock, 0, bolsaDock.size() - 1);
        }
        ultimaDock = bolsaDock.remove(0);
        return ultimaDock;
    }

    private MascotaView.Acc siguienteExpresion() {
        if (bolsa.isEmpty()) {
            for (MascotaView.Acc a : MascotaView.Acc.values()) if (a != MascotaView.Acc.BOSTEZO) bolsa.add(a);
            java.util.Collections.shuffle(bolsa, azar);
            if (bolsa.get(0) == ultimaExp) java.util.Collections.swap(bolsa, 0, bolsa.size() - 1);
        }
        ultimaExp = bolsa.remove(0);
        return ultimaExp;
    }
    private final Runnable paseo = new Runnable() {
        @Override public void run() {
            if (!enEspera) return;
            long dentro = android.os.SystemClock.uptimeMillis() - entroEspera;
            boolean sueno = dentro > 3 * 60 * 1000L;
            mascota.caraBase(sueno ? MascotaView.Cara.DORMIDO : MascotaView.Cara.NORMAL);
            float x = 960 + (azar.nextFloat() * 2 - 1) * 200, y = 530 + azar.nextFloat() * 170;   // debajo del reloj grande, centrado
            mascota.irA(x * u, y * u, true);
            espera.luzEn(x * u, y * u);
            // mientras espera: bosteza a veces, ladea la cabeza o mira hacia arriba
            MascotaView.Acc[] esperando = {MascotaView.Acc.BOSTEZO, MascotaView.Acc.LADEO, MascotaView.Acc.MIRAR_ARRIBA,
                    MascotaView.Acc.PARPADEO_DOBLE, MascotaView.Acc.BOSTEZO};
            if (!sueno || azar.nextInt(3) == 0) h.postDelayed(() -> { if (enEspera) mascota.accion(esperando[azar.nextInt(esperando.length)]); }, 1800);
            h.postDelayed(this, sueno ? 14000 : 6500 + azar.nextInt(5000));
        }
    };
    private long climaHora;
    private float ampmDerecha = 700;
    private static final float ESC_CLIMA = 0.68f, ALTO_CLIMA = 120 * ESC_CLIMA;
    private static final String CLIMA_URL = "https://api.open-meteo.com/v1/forecast?latitude=6.2518&longitude=-75.5636"
            + "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min"
            + "&forecast_days=1&timezone=America%2FBogota";
    private final Runnable refrescarClima = new Runnable() {
        @Override public void run() { pedirClima(); h.postDelayed(this, 20 * 60 * 1000L); }
    };
    private View resaltado;
    private final ImageView[] dockTiles = new ImageView[6];
    private final List<ImageView> panelTiles = new ArrayList<>();
    private final List<View> capaDock = new ArrayList<>(), capaCabecera = new ArrayList<>(),
            capaPanel = new ArrayList<>(), capaMenu = new ArrayList<>();
    private final TextView[] menuLbl = new TextView[6];
    private TextView menuValorSonido, menuValorModo;
    private final View[] puntosTema = new View[4];

    private final List<App> dock = new ArrayList<>(), panel = new ArrayList<>();
    private Map<String, App> instaladas = new HashMap<>();
    private Sonidos sfx;
    private SharedPreferences prefs;
    private int tema;
    private boolean claro;
    private Tema.Paleta pal;
    private int zona = DOCK, iPildora = 0, iDock = 0, iPanel = 0, iMenu = 0, filaVisible = 0;
    private App pendiente;
    private boolean okLargo, registrado, panelAbierto;
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    private long t0 = android.os.SystemClock.uptimeMillis();
    private boolean respirando;
    private final Runnable paso = new Runnable() {
        @Override public void run() {
            if (!respirando) return;
            double fase = ((android.os.SystemClock.uptimeMillis() - t0) % 8000) / 8000.0 * Math.PI * 2;
            respira.setAlpha((float) (0.675 - 0.325 * Math.cos(fase)));   // 0,35 .. 1, ciclo de 8 s
            h.postDelayed(this, Ritmo.hasta(60));                           // ~15 fps, en el mismo compas que lo demas
        }
    };
    private float pildoraAjustesW;

    private final BroadcastReceiver tiempo = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { actualizarReloj(); }
    };
    private final BroadcastReceiver paquetes = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { cargarApps(); enfocarZona(false); }
    };

    private int px(float v) { return Math.round(v * u); }

    // ------------------------------------------------------------------ construccion

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int sw = getResources().getDisplayMetrics().widthPixels, sh = getResources().getDisplayMetrics().heightPixels;
        u = sw / 1920f;
        GlassView.screenW = sw; GlassView.screenH = sh;
        prefs = getSharedPreferences("orbe", MODE_PRIVATE);
        tema = Tema.indice(prefs.getString("tema", "verde"));
        claro = prefs.getBoolean("claro", false);
        sfx = new Sonidos(this);
        sfx.activos = prefs.getBoolean("sonidos", true);
        // NDot 57 no viene en el repositorio (licencia de Nothing): si no la agregas, se usa una monoespaciada
        try { ndot = Typeface.createFromAsset(getAssets(), "fonts/ndot57.ttf"); } catch (Exception e) { ndot = Typeface.MONOSPACE; }
        Recomendaciones.WORKER = getString(R.string.worker_url);

        root = new FrameLayout(this);
        root.setSoundEffectsEnabled(false);
        root.setClipChildren(false);
        fondoView = new ImageView(this);
        fondoView.setScaleType(ImageView.ScaleType.FIT_XY);
        root.addView(fondoView, new FrameLayout.LayoutParams(-1, -1));
        respira = new RespiraView(this, px(1380), px(420), px(560));
        root.addView(respira, new FrameLayout.LayoutParams(-1, -1));
        fondoVivo = new FondoVivoView(this, u);
        root.addView(fondoVivo, new FrameLayout.LayoutParams(-1, -1));

        // --- cristales (debajo del halo)
        TextView medidor = texto(outfit(400), 30, 0xFFFFFFFF);
        pildoraAjustesW = medidor.getPaint().measureText("Ajustes") / u + 70;
        pAjustes = new GlassView(this, GlassView.BLUR, px(35), 0xFFFFFF, 0x10, 0x6E, px(2));
        place(pAjustes, 96, 420, pildoraAjustesW, 70); capaCabecera.add(pAjustes);
        pCerrar = new GlassView(this, GlassView.BLUR, px(35), 0xFFFFFF, 0x10, 0x6E, px(2));
        place(pCerrar, 96 + pildoraAjustesW + 16, 420, 70, 70); capaCabecera.add(pCerrar);
        pOrbe = new GlassView(this, GlassView.BLUR, px(35), 0xFFFFFF, 0x10, 0x6E, px(2));
        place(pOrbe, 96 + pildoraAjustesW + 16 + 70 + 16, 420, 70, 70); capaCabecera.add(pOrbe);
        banda = new GlassView(this, GlassView.BLUR, px(40), 0, 0x78, 0x32, px(2));
        float dockX = (1920 - (5 * PASO + TW)) / 2f;
        // margen lateral calculado para que el anillo de foco tenga EXACTAMENTE el mismo aire arriba, abajo y a los lados:
        // 34 (aire vertical de la banda) + diferencia de crecimiento entre ancho y alto al enfocar
        place(banda, dockX - MARGEN_DOCK, DOCK_Y - 34, 5 * PASO + TW + 2 * MARGEN_DOCK, TH + 68); capaDock.add(banda);
        panelGlass = new GlassView(this, GlassView.BLUR, px(40), 0, 0x96, 0x32, px(2));
        place(panelGlass, dockX - MARGEN_DOCK, PANEL_Y, 5 * PASO + TW + 2 * MARGEN_DOCK, 450); capaPanel.add(panelGlass);   // alineado con el dock

        // --- clima (arriba a la derecha, cristal claro como las pildoras)
        climaGlass = new GlassView(this, GlassView.BLUR, px(60 * ESC_CLIMA), 0xFFFFFF, 0x10, 0x6E, px(2));
        place(climaGlass, 700, 166, 280, ALTO_CLIMA); capaCabecera.add(climaGlass);
        clima = new ClimaView(this, u * ESC_CLIMA, ndot, outfit(400));
        place(clima, 700, 166, 280, ALTO_CLIMA); capaCabecera.add(clima);

        halo = new HaloView(this, u);
        root.addView(halo, new FrameLayout.LayoutParams(-1, -1));

        // --- cabecera: saludo, reloj NDot57, fecha, pildoras
        saludo = texto(ndot, 30, 0); place(saludo, 96, 90, -2, -2); capaCabecera.add(saludo);
        reloj = new RelojView(this); reloj.setTypeface(ndot);   // reloj vivo: se dibuja punto por punto
        reloj.setTextSize(TypedValue.COMPLEX_UNIT_PX, 190 * u); reloj.setTextColor(0xFFEEF2EC); reloj.setIncludeFontPadding(false); place(reloj, 86, 130, -2, -2); capaCabecera.add(reloj);
        ampm = texto(ndot, 40, 0); place(ampm, 600, 272, -2, -2); capaCabecera.add(ampm);
        fecha = texto(ndot, 30, 0xFFA9B3A9); place(fecha, 96, 350, -2, -2); capaCabecera.add(fecha);
        lblAjustes = texto(outfit(400), 30, 0xFFEEF2EC);
        lblAjustes.setText("Ajustes");
        place(lblAjustes, 96 + 35, 420 + 15, -2, -2); capaCabecera.add(lblAjustes);
        icoCerrar = new ImageView(this);
        icoCerrar.setImageDrawable(new CruzDrawable(px(4)));
        place(icoCerrar, 96 + pildoraAjustesW + 16 + 21, 441, 28, 28); capaCabecera.add(icoCerrar);
        icoOrbe = new ImageView(this);
        icoOrbe.setImageDrawable(carita);
        place(icoOrbe, 96 + pildoraAjustesW + 16 + 70 + 16 + 14, 434, 42, 42); capaCabecera.add(icoOrbe);

        // --- nombre de la app enfocada: grande y a la izquierda, como en Clean Your TV
        nombre = texto(outfit(500), 76, 0xFFF5F8F2);
        nombre.setSingleLine(true);
        nombre.setEllipsize(TextUtils.TruncateAt.END);
        place(nombre, dockX, 620, 1200, -2);

        // --- dock de 6 con banners originales
        for (int i = 0; i < 6; i++) {
            ImageView t = tile();
            place(t, dockX + i * PASO, DOCK_Y, TW, TH);
            dockTiles[i] = t; capaDock.add(t);
        }

        // --- panel Todas las apps
        panelTitulo = texto(ndot, 26, 0); panelTitulo.setText("TODAS LAS APPS");
        enLinea(panelTitulo, 156, PANEL_Y + 62); capaPanel.add(panelTitulo);
        panelNombre = texto(outfit(600), 32, 0xFFF5F8F2);
        enLinea(panelNombre, 156 + PASO, PANEL_Y + 62); capaPanel.add(panelNombre);
        gridClip = new FrameLayout(this);
        gridClip.setClipChildren(true);
        gridClip.setOutlineProvider(ViewOutlineProvider.BOUNDS);
        gridClip.setClipToOutline(true);   // recorte fiable: la fila que sale del panel no se dibuja encima del dock
        place(gridClip, 96, GRID_Y, 1728, 338); capaPanel.add(gridClip);
        gridInner = new FrameLayout(this);
        gridInner.setClipChildren(false);
        gridClip.addView(gridInner, new FrameLayout.LayoutParams(-1, px(3000)));

        // --- menu Personalizar (encima de todo)
        menuGlass = new GlassView(this, GlassView.BLUR, px(32), 0, 0xAF, 0x37, px(2));
        place(menuGlass, 96, 400, 620, 620); capaMenu.add(menuGlass);
        resaltado = new View(this);
        place(resaltado, 114, 476, 584, 80); capaMenu.add(resaltado);
        menuTitulo = texto(ndot, 28, 0); menuTitulo.setText("PERSONALIZAR");
        place(menuTitulo, 132, 428, -2, -2); capaMenu.add(menuTitulo);
        String[] items = {"Tema", "Modo", "Fondo", "Sonidos de navegación", "Organizar dock", "Ajustes del TV"};
        for (int i = 0; i < 6; i++) {
            menuLbl[i] = texto(outfit(400), 32, 0xFFEEF2EC);
            menuLbl[i].setText(items[i]);
            place(menuLbl[i], 140, 494 + i * FILA_MENU, -2, -2); capaMenu.add(menuLbl[i]);
        }
        for (int k = 0; k < 4; k++) {
            View p = new View(this);
            place(p, 400 + k * 70, 494, 44, 44); puntosTema[k] = p; capaMenu.add(p);
        }
        menuValorModo = texto(outfit(400), 30, 0);
        menuValorModo.setGravity(android.view.Gravity.END);
        place(menuValorModo, 480, 496 + FILA_MENU, 200, -2); capaMenu.add(menuValorModo);
        menuValorFondo = texto(outfit(400), 30, 0);
        menuValorFondo.setGravity(android.view.Gravity.END);
        place(menuValorFondo, 380, 496 + 2 * FILA_MENU, 300, -2); capaMenu.add(menuValorFondo);
        menuValorSonido = texto(outfit(400), 30, 0);
        menuValorSonido.setGravity(android.view.Gravity.END);
        place(menuValorSonido, 520, 496 + 3 * FILA_MENU, 160, -2); capaMenu.add(menuValorSonido);

        for (View v : capaPanel) { v.setAlpha(0f); v.setVisibility(View.INVISIBLE); }
        for (View v : capaMenu) { v.setAlpha(0f); v.setVisibility(View.INVISIBLE); }

        // --- pantalla de espera y la mascota Orbe (encima de todo)
        espera = new EsperaView(this, u, ndot);
        espera.setAlpha(0f); espera.setVisibility(View.INVISIBLE);
        root.addView(espera, new FrameLayout.LayoutParams(-1, -1));
        base = new BaseCargaView(this);
        base.setVisibility(View.INVISIBLE);
        root.addView(base, new FrameLayout.LayoutParams(-1, -1));
        tinta = new TintaView(this, u);
        tinta.setVisibility(View.INVISIBLE);
        portal = new PortalView(this, 125 * u);
        portal.setVisibility(View.INVISIBLE);
        root.addView(portal, new FrameLayout.LayoutParams(portal.lado(), portal.lado()));
        mascota = new MascotaView(this, 64 * u);
        root.addView(mascota, new FrameLayout.LayoutParams(mascota.lado(), mascota.lado()));
        sfx.oyente = this::reaccion;
        burbuja = new BurbujaView(this, u, outfit(400), ndot);
        burbuja.setVisibility(View.INVISIBLE);
        root.addView(burbuja, new FrameLayout.LayoutParams(px(500), px(200)));
        root.addView(tinta, new FrameLayout.LayoutParams(-1, -1));   // encima de todo: la foto del tema anterior
        reco = new Recomendaciones(prefs);
        mascotaOn = prefs.getBoolean("mascota", true);
        carita.setOn(mascotaOn);
        if (!mascotaOn) mascota.setVisibility(View.INVISIBLE);
        registerReceiver(pantalla, new IntentFilter(Intent.ACTION_SCREEN_ON));
        // recien encendido el TV (arranque en frio): animacion de encendido
        if (android.os.SystemClock.elapsedRealtime() < 4 * 60 * 1000L) encendido = android.os.SystemClock.uptimeMillis();

        setContentView(root);
        aplicarTema(false);
        mostrarClima(prefs.getString("clima_json", null));
        cargarApps();
        actualizarReloj();
        root.post(() -> enfocarZona(false));
    }

    private void place(View v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w < 0 ? (int) w : px(w), h < 0 ? (int) h : px(h));
        lp.leftMargin = px(x); lp.topMargin = px(y);
        if (v.getParent() == null) root.addView(v, lp); else v.setLayoutParams(lp);
    }

    /** Coloca el texto para que su linea base quede en y (asi titulos de distinto tamano quedan alineados). */
    private void enLinea(TextView tv, float x, float base) {
        float asc = tv.getPaint().getFontMetrics().ascent;   // negativo
        place(tv, x, base + asc / u, -2, -2);
    }

    private TextView texto(Typeface tf, float size, int color) {
        TextView t = new TextView(this);
        t.setTypeface(tf);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    private Typeface outfit(int peso) {
        return new Typeface.Builder(getAssets(), "fonts/outfit.ttf").setFontVariationSettings("'wght' " + peso).build();
    }

    private ImageView tile() {
        ImageView t = new ImageView(this);
        t.setScaleType(ImageView.ScaleType.CENTER_CROP);
        t.setClipToOutline(true);
        final float r = RAD * u;
        t.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        t.setBackgroundColor(0xFF1C2320);
        return t;
    }

    // ------------------------------------------------------------------ tema

    // ------------------------------------------------------------------ cambio de tema "como tinta"

    private TintaView tinta;
    private boolean tintaOcupada;

    /** Toma una foto de la pantalla, aplica el cambio debajo y la tinta nueva se expande desde (ox, oy). */
    private void conTinta(float ox, float oy, Runnable aplicar) {
        if (tinta == null || tintaOcupada || root.getWidth() <= 0) { aplicar.run(); return; }
        tintaOcupada = true;
        final Bitmap foto;
        try { foto = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888); }
        catch (Throwable e) { tintaOcupada = false; aplicar.run(); return; }
        try {
            android.view.PixelCopy.request(getWindow(), foto, res -> {
                if (res != android.view.PixelCopy.SUCCESS || isFinishing()) { foto.recycle(); tintaOcupada = false; aplicar.run(); return; }
                aplicar.run();
                tinta.preparar(foto, px(ox), px(oy), pal.acento);
                if (mascota != null && mascotaOn) { mascota.sacudir(); }
                android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0f, 1f);
                va.setDuration(Movimiento.ENFATICO + 220);
                va.setInterpolator(Movimiento.NORMAL);
                va.addUpdateListener(an -> tinta.avance((float) an.getAnimatedValue()));
                va.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(android.animation.Animator an) {
                        Bitmap b = tinta.soltar(); if (b != null) b.recycle(); tintaOcupada = false;
                    }
                });
                va.start();
            }, h);
        } catch (Exception e) { foto.recycle(); tintaOcupada = false; aplicar.run(); }
    }

    private void aplicarTema(boolean conSonido) {
        Tema t = Tema.TODOS[tema];
        fondoId = prefs.getString("fondo", "esfera");
        pal = new Tema.Paleta(t, claro, fondoId);
        final Bitmap viejo = GlassView.fondo, viejoBlur = GlassView.fondoBlur;
        GlassView.fondo = leer(pal.fondo, Bitmap.Config.ARGB_8888, 1);
        // el fondo desenfocado no pierde nada a media resolucion (ahorra ~3 MB)
        GlassView.fondoBlur = leer(pal.fondoBlur, Bitmap.Config.RGB_565, 2);
        fondoView.setImageBitmap(GlassView.fondo);
        // los fondos anteriores se liberan cuando ya se dibujo el nuevo (antes se acumulaban al cambiar de tema)
        if (viejo != null || viejoBlur != null) h.postDelayed(() -> {
            if (viejo != null && viejo != GlassView.fondo && !viejo.isRecycled()) viejo.recycle();
            if (viejoBlur != null && viejoBlur != GlassView.fondoBlur && !viejoBlur.isRecycled()) viejoBlur.recycle();
        }, 1500);
        // cristal mas translucido: poco tinte para que se vea el fondo a traves
        pAjustes.setEstilo(0xFFFFFF, claro ? 0x2E : 0x10, claro ? 0xB4 : 0x6E);
        pCerrar.setEstilo(0xFFFFFF, claro ? 0x2E : 0x10, claro ? 0xB4 : 0x6E);
        climaGlass.setEstilo(0xFFFFFF, claro ? 0x2E : 0x10, claro ? 0xB4 : 0x6E);
        if (burbuja != null) burbuja.setTema(pal.texto, pal.texto2, claro);
        clima.setColores(pal.acento, pal.texto, pal.texto2);
        banda.setEstilo(pal.tinte, claro ? 0x32 : 0x3A, pal.alfaBorde);
        panelGlass.setEstilo(pal.tinte, claro ? 0x3C : 0x52, pal.alfaBorde);
        menuGlass.setEstilo(pal.tinte, claro ? 0x78 : 0x80, pal.alfaBorde);
        halo.setColor(pal.acento);
        mascota.setColores(t.mascota, t.mascotaClara);
        base.setColores(t.mascota, t.mascotaClara);
        carita.setColores(t.mascota, t.mascotaClara);
        pOrbe.setEstilo(0xFFFFFF, claro ? 0x2E : 0x10, claro ? 0xB4 : 0x6E);
        espera.setColor(t.mascota);
        respira.setColor(pal.halo);
        fondoVivo.configurar(fondoId, pal.acento, pal.halo, claro);
        fondoVivo.animar(!isFinishing());
        int fi = java.util.Arrays.asList(FONDOS).indexOf(fondoId);
        menuValorFondo.setText("‹ " + FONDOS_NOMBRE[Math.max(0, fi)] + " ›");
        menuValorFondo.setTextColor(pal.acento);
        saludo.setTextColor(pal.acento); ampm.setTextColor(pal.acento);
        reloj.setTextColor(pal.texto); fecha.setTextColor(pal.texto2); nombre.setTextColor(pal.texto);
        panelTitulo.setTextColor(pal.acento); panelNombre.setTextColor(pal.texto);
        menuTitulo.setTextColor(pal.acento); menuValorSonido.setTextColor(pal.acento); menuValorModo.setTextColor(pal.acento);
        for (TextView l : menuLbl) l.setTextColor(pal.texto);
        menuValorModo.setText(claro ? "Claro" : "Oscuro");
        menuValorSonido.setText(sfx.activos ? "Sí" : "No");
        GradientDrawable r = new GradientDrawable();
        r.setCornerRadius(24 * u); r.setColor(claro ? 0x33FFFFFF : 0x1AFFFFFF); r.setStroke(px(3), pal.acento);
        resaltado.setBackground(r);
        for (int k = 0; k < 4; k++) {
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL); d.setColor(claro ? Tema.TODOS[k].acentoClaro : Tema.TODOS[k].acentoOscuro);
            if (k == tema) d.setStroke(px(4), pal.texto);
            puntosTema[k].setBackground(d);
        }
        enfocarZona(false);
        if (conSonido) sfx.play(Sonidos.BOTON);
    }

    private Bitmap leer(String asset, Bitmap.Config cfg, int muestreo) {
        try (InputStream in = getAssets().open(asset)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = cfg;
            o.inSampleSize = muestreo;
            return BitmapFactory.decodeStream(in, null, o);
        } catch (Exception e) { return null; }
    }

    // ------------------------------------------------------------------ apps

    private void cargarApps() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> list = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0);
        Set<String> ocultas = new HashSet<>(Arrays.asList(getResources().getStringArray(R.array.ocultas)));
        Map<String, App> m = new HashMap<>();
        for (ResolveInfo ri : list) {
            ActivityInfo ai = ri.activityInfo;
            if (ocultas.contains(ai.packageName) || m.containsKey(ai.packageName)) continue;
            Drawable ban = ai.loadBanner(pm);
            if (ban == null) ban = ai.applicationInfo.loadBanner(pm);
            boolean esBanner = ban != null;
            m.put(ai.packageName, new App(ai.packageName, ri.loadLabel(pm).toString(), esBanner ? ban : ai.loadIcon(pm), esBanner));
        }
        instaladas = m;

        dock.clear();
        String guardado = prefs.getString("dock", null);
        List<String> orden = guardado != null ? Arrays.asList(guardado.split(","))
                : Arrays.asList(getResources().getStringArray(R.array.dock_default));
        for (String p : orden) { App a = m.get(p); if (a != null && !dock.contains(a) && dock.size() < 6) dock.add(a); }
        List<App> resto = ordenPanel(m);
        for (App a : resto) { if (dock.size() >= 6) break; if (!dock.contains(a)) dock.add(a); }
        panel.clear();
        for (App a : resto) if (!dock.contains(a)) panel.add(a);

        for (int i = 0; i < 6; i++) pintar(dockTiles[i], i < dock.size() ? dock.get(i) : null);
        gridInner.removeAllViews();
        panelTiles.clear();
        for (int k = 0; k < panel.size(); k++) {
            ImageView t = tile();
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(TW), px(TH));
            lp.leftMargin = px(60 + (k % 6) * PASO);
            lp.topMargin = px(20 + (k / 6) * FILA);
            gridInner.addView(t, lp);
            pintar(t, panel.get(k));
            panelTiles.add(t);
        }
        iDock = Math.min(iDock, Math.max(0, dock.size() - 1));
        iPanel = Math.min(iPanel, Math.max(0, panel.size() - 1));
    }

    private List<App> ordenPanel(Map<String, App> m) {
        List<App> out = new ArrayList<>();
        Map<String, App> copia = new HashMap<>(m);
        for (String p : getResources().getStringArray(R.array.orden_panel)) { App a = copia.remove(p); if (a != null) out.add(a); }
        for (String p : getResources().getStringArray(R.array.dock_default)) copia.remove(p);
        List<App> alfa = new ArrayList<>(copia.values());
        Collections.sort(alfa, (a, b) -> a.label.compareToIgnoreCase(b.label));
        out.addAll(alfa);
        // las del dock predeterminado que no esten en el dock guardado tambien van al panel
        for (String p : getResources().getStringArray(R.array.dock_default)) { App a = m.get(p); if (a != null && !out.contains(a)) out.add(a); }
        return out;
    }

    private void pintar(ImageView t, App a) {
        if (a == null) { t.setImageDrawable(null); t.setVisibility(View.INVISIBLE); return; }
        t.setVisibility(View.VISIBLE);
        t.setImageDrawable(a.arte);
        if (a.esBanner) { t.setScaleType(ImageView.ScaleType.CENTER_CROP); t.setPadding(0, 0, 0, 0); }
        else { t.setScaleType(ImageView.ScaleType.FIT_CENTER); int p = px(24); t.setPadding(p, p, p, p); }
    }

    private void guardarDock() {
        StringBuilder sb = new StringBuilder();
        for (App a : dock) { if (sb.length() > 0) sb.append(','); sb.append(a.pkg); }
        prefs.edit().putString("dock", sb.toString()).apply();
    }

    // ------------------------------------------------------------------ reloj

    private void actualizarReloj() {
        Calendar now = Calendar.getInstance();
        int h = now.get(Calendar.HOUR_OF_DAY), h12 = h % 12 == 0 ? 12 : h % 12;
        String hora = String.format(Locale.US, "%d:%02d", h12, now.get(Calendar.MINUTE));
        reloj.setText(hora);
        ampm.setText(h < 12 ? "A.M." : "P.M.");
        float derecha = alinear(reloj, 130);
        place(ampm, derecha / u + 20, 272, -2, -2);
        ampmDerecha = derecha / u + 20 + ampm.getPaint().measureText(ampm.getText().toString()) / u;
        if (clima != null) colocarClima();
        String s = h >= 5 && h < 12 ? "BUENOS DÍAS" : h >= 12 && h < 19 ? "BUENAS TARDES" : "BUENAS NOCHES";
        saludo.setText(s + ", " + getString(R.string.nombre).toUpperCase(ES));
        alinear(saludo, 90);
        fecha.setText(new SimpleDateFormat("EEEE d 'de' MMMM", ES).format(now.getTime()).toUpperCase(ES));
        alinear(fecha, 350);
    }

    /** Coloca el texto para que su primer pixel de tinta quede en x = 96. Devuelve el borde derecho de la tinta (px). */
    private float alinear(TextView tv, float y) {
        android.graphics.Rect b = new android.graphics.Rect();
        String txt = tv.getText().toString();
        tv.getPaint().getTextBounds(txt, 0, txt.length(), b);
        float x = 96 - b.left / u;
        place(tv, x, y, -2, -2);
        return px(96) + b.width();
    }

    // ------------------------------------------------------------------ ciclo de vida

    @Override
    protected void onResume() {
        super.onResume();
        if (!registrado) {
            IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
            tf.addAction(Intent.ACTION_TIME_CHANGED); tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            registerReceiver(tiempo, tf);
            IntentFilter pf = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
            pf.addAction(Intent.ACTION_PACKAGE_REMOVED); pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
            pf.addDataScheme("package");
            registerReceiver(paquetes, pf);
            registrado = true;
        }
        actualizarReloj();
        if (!respirando) { respirando = true; h.post(paso); }
        clima.animar(true);
        fondoVivo.animar(true);
        mascota.animar(mascotaOn);
        reco.actualizarSiHaceFalta();
        java.util.List<String> nombresDock = new java.util.ArrayList<>();
        for (App a : dock) nombresDock.add(a.label);
        reco.actualizarIa(getString(R.string.nombre), nombresDock,
                climaDesc == null ? null : climaDesc + (climaTemp > -50 ? " " + climaTemp + "°C" : ""));
        if (azar.nextFloat() < 0.4f) proximaBurbuja = Math.min(proximaBurbuja, android.os.SystemClock.uptimeMillis() + 5000);
        if (encendido > 0 && android.os.SystemClock.uptimeMillis() - encendido < 8000) root.postDelayed(this::iniciarArranque, 300);
        ultimaTecla = android.os.SystemClock.uptimeMillis();
        h.removeCallbacks(vigila);
        terminarJuego(false); h.postDelayed(vigila, 1000);
        bostezoHecho = false; bostezoEn = 25000 + azar.nextInt(25000);
        h.removeCallbacks(refrescarClima);
        long falta = 20 * 60 * 1000L - (System.currentTimeMillis() - climaHora);
        h.postDelayed(refrescarClima, Math.max(0, falta));
        root.post(() -> enfocarZona(false));
        ajustarEnergia();
        saludarAlVolver();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (registrado) { unregisterReceiver(tiempo); unregisterReceiver(paquetes); registrado = false; }
        respirando = false; h.removeCallbacks(paso);
        clima.animar(false);
        fondoVivo.animar(false);
        ocultarBurbuja(false);
        despertar(false);
        if (enArranque) terminarArranque();
        mascota.animar(false);
        h.removeCallbacks(vigila);
        h.removeCallbacks(refrescarClima);
    }

    // ------------------------------------------------------------------ clima (Open-Meteo, sin cuenta)

    private void pedirClima() {
        new Thread(() -> {
            java.net.HttpURLConnection con = null;
            try {
                con = (java.net.HttpURLConnection) new java.net.URL(CLIMA_URL).openConnection();
                con.setConnectTimeout(8000); con.setReadTimeout(8000);
                if (con.getResponseCode() != 200) throw new java.io.IOException("clima " + con.getResponseCode());
                StringBuilder sb = new StringBuilder();
                try (java.io.BufferedReader br = new java.io.BufferedReader(
                        new java.io.InputStreamReader(con.getInputStream(), "UTF-8"))) {
                    String l; while ((l = br.readLine()) != null) sb.append(l);
                }
                String json = sb.toString();
                new org.json.JSONObject(json);   // valida antes de guardar
                prefs.edit().putString("clima_json", json).apply();
                runOnUiThread(() -> { climaHora = System.currentTimeMillis(); mostrarClima(json); });
            } catch (Exception e) {
                // sin red (p. ej. justo al encender el TV): reintenta en 1 minuto en vez de esperar 20
                runOnUiThread(() -> { if (climaHora == 0 && !isFinishing()) { h.removeCallbacks(refrescarClima); h.postDelayed(refrescarClima, 60000); } });
            } finally { if (con != null) con.disconnect(); }
        }, "clima").start();
    }

    /** Junto al reloj: despues del A.M./P.M., centrado en la altura de los numeros. */
    private void colocarClima() {
        float w = clima.anchoNecesario() / u, x = ampmDerecha + 44, y = 212 - ALTO_CLIMA / 2f;
        place(climaGlass, x, y, w, ALTO_CLIMA);
        place(clima, x, y, w, ALTO_CLIMA);
    }

    private void mostrarClima(String json) {
        ClimaView.Cielo cielo = ClimaView.Cielo.NUBES;
        String temp = "--°", desc = "Sin conexión", sub = "MEDELLÍN";
        if (json != null) {
            try {
                org.json.JSONObject o = new org.json.JSONObject(json);
                org.json.JSONObject cur = o.getJSONObject("current");
                int code = cur.getInt("weather_code");
                boolean dia = cur.optInt("is_day", 1) == 1;
                temp = Math.round(cur.getDouble("temperature_2m")) + "°";
                org.json.JSONObject d = o.getJSONObject("daily");
                sub = "MEDELLÍN  " + Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)) + "°/"
                        + Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)) + "°";
                if (code == 0) { cielo = dia ? ClimaView.Cielo.SOL : ClimaView.Cielo.LUNA; desc = "Despejado"; }
                else if (code == 1) { cielo = dia ? ClimaView.Cielo.SOL : ClimaView.Cielo.LUNA; desc = "Casi despejado"; }
                else if (code == 2) { cielo = dia ? ClimaView.Cielo.SOL_NUBE : ClimaView.Cielo.LUNA_NUBE; desc = "Parcialmente nublado"; }
                else if (code == 3) { cielo = ClimaView.Cielo.NUBES; desc = "Nublado"; }
                else if (code == 45 || code == 48) { cielo = ClimaView.Cielo.NIEBLA; desc = "Niebla"; }
                else if (code >= 51 && code <= 57) { cielo = ClimaView.Cielo.LLOVIZNA; desc = "Llovizna"; }
                else if (code == 61 || code == 80) { cielo = ClimaView.Cielo.LLOVIZNA; desc = "Lluvia ligera"; }
                else if ((code >= 63 && code <= 67) || code == 81 || code == 82) { cielo = ClimaView.Cielo.LLUVIA; desc = code >= 81 ? "Chubascos" : "Lluvia"; }
                else if ((code >= 71 && code <= 77) || code == 85 || code == 86) { cielo = ClimaView.Cielo.NIEVE; desc = "Nieve"; }
                else if (code >= 95) { cielo = ClimaView.Cielo.TORMENTA; desc = "Tormenta"; }
            } catch (Exception ignored) { }
        }
        clima.setDatos(cielo, temp, desc, sub);
        climaDesc = desc;
        try { climaTemp = Integer.parseInt(temp.replace("°", "").trim()); } catch (Exception ignored) { }
        colocarClima();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy(); sfx.release();
        try { unregisterReceiver(pantalla); } catch (Exception ignored) { }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // prueba de la pantalla de espera sin esperar 5 minutos: am start ... --ez espera true
        if (intent != null && intent.getBooleanExtra("espera", false)) { root.postDelayed(this::entrarEspera, 800); return; }
        if (intent != null && intent.getBooleanExtra("mensaje", false)) { root.postDelayed(this::mostrarBurbuja, 900); return; }
        if (intent != null && intent.getBooleanExtra("jugar", false)) { root.postDelayed(() -> ultimaTecla -= 61000, 600); return; }
        if (intent != null && intent.getBooleanExtra("bostezo", false)) { root.postDelayed(() -> mascota.accion(MascotaView.Acc.BOSTEZO), 500); return; }
        // prueba de la accion de un globo: am start ... --es titulo "VisionQuest" --es plataforma "Disney+"
        if (intent != null && intent.getStringExtra("titulo") != null) {
            final String ti = intent.getStringExtra("titulo"), pl = intent.getStringExtra("plataforma");
            root.postDelayed(() -> ejecutarAccion(ti, pl == null ? "" : pl), 600); return;
        }
        // prueba del reloj vivo: muestra varios cambios de minuto seguidos
        if (intent != null && intent.getBooleanExtra("reloj", false)) {
            RelojView.lento = intent.getFloatExtra("lento", 1f);
            final long gap = (long) (1300 * RelojView.lento);
            String[] h2 = {"9:58", "9:59", "10:00", "10:01", "12:34", "8:47"};
            for (int i = 0; i < h2.length; i++) { final String v = h2[i]; root.postDelayed(() -> reloj.setText(v), 800 + i * gap); }
            root.postDelayed(() -> { RelojView.lento = 1f; actualizarReloj(); }, 800 + h2.length * gap); return;
        }
        if (intent != null && intent.getBooleanExtra("arranque", false)) { encendido = android.os.SystemClock.uptimeMillis(); root.postDelayed(this::iniciarArranque, 800); return; }
        // boton Home estando en el Home: cierra paneles y vuelve al dock
        if (zona == MENU) cerrarMenu(false);
        if (panelAbierto) cerrarPanel(false);
        zona = DOCK;
        root.post(() -> enfocarZona(false));
    }

    // ------------------------------------------------------------------ teclas (modelo de foco propio)

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode(), a = e.getAction();
        boolean sistema = k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN
                || k == KeyEvent.KEYCODE_VOLUME_MUTE || k == KeyEvent.KEYCODE_POWER;
        if (!sistema) {
            ultimaTecla = android.os.SystemClock.uptimeMillis();
            bostezoHecho = false; bostezoEn = 25000 + azar.nextInt(25000);
            if (jugando) terminarJuego(true);
            if (teclaTragada == k) { if (a == KeyEvent.ACTION_UP) teclaTragada = -1; return true; }
            if (enEspera) { if (a == KeyEvent.ACTION_DOWN) { teclaTragada = k; despertar(true); } return true; }
            if (enArranque) { if (a == KeyEvent.ACTION_DOWN) { teclaTragada = k; terminarArranque(); } return true; }
        }
        if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER
                || k == KeyEvent.KEYCODE_BUTTON_A) {
            if (a == KeyEvent.ACTION_DOWN) {
                if (e.getRepeatCount() == 0) okLargo = false;
                else if (!okLargo && ((e.getFlags() & KeyEvent.FLAG_LONG_PRESS) != 0 || e.getRepeatCount() >= 2)) {
                    okLargo = true; okLargo();
                }
            } else if (a == KeyEvent.ACTION_UP) {
                if (!okLargo) ok();
                okLargo = false;
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE) {
            if (a == KeyEvent.ACTION_UP) atras();
            return true;
        }
        if (a == KeyEvent.ACTION_DOWN) {
            switch (k) {
                case KeyEvent.KEYCODE_DPAD_LEFT: mover(-1, 0); return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT: mover(1, 0); return true;
                case KeyEvent.KEYCODE_DPAD_UP: mover(0, -1); return true;
                case KeyEvent.KEYCODE_DPAD_DOWN: mover(0, 1); return true;
            }
        } else if (a == KeyEvent.ACTION_UP && (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT
                || k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN)) {
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private void mover(int dx, int dy) {
        switch (zona) {
            case PILDORAS:
                if (dy > 0) { zona = DOCK; ok(Sonidos.MOVER); enfocarZona(true); }
                else if (dy < 0) sfx.play(Sonidos.BORDE);
                else cambiar(iPildora + dx, 3, v -> iPildora = v);
                break;
            case DOCK:
            case REEMPLAZAR:
                if (dy < 0) {
                    if (zona == REEMPLAZAR) { sfx.play(Sonidos.BORDE); break; }
                    zona = PILDORAS; ok(Sonidos.MOVER); enfocarZona(true);
                } else if (dy > 0) {
                    if (zona == REEMPLAZAR || panel.isEmpty()) sfx.play(Sonidos.BORDE); else abrirPanel();
                } else cambiar(iDock + dx, dock.size(), v -> iDock = v);
                break;
            case ORGANIZAR:
                if (dx == 0) { sfx.play(Sonidos.BORDE); break; }
                int j = iDock + dx;
                if (j < 0 || j >= dock.size()) { sfx.play(Sonidos.BORDE); break; }
                Collections.swap(dock, iDock, j);
                pintar(dockTiles[iDock], dock.get(iDock)); pintar(dockTiles[j], dock.get(j));
                iDock = j; sfx.play(Sonidos.MOVER); enfocarZona(true);
                break;
            case PANEL: {
                int col = iPanel % 6, fila = iPanel / 6, filas = (panel.size() + 5) / 6;
                if (dy < 0 && fila == 0) { cerrarPanel(true); break; }
                if (dx != 0) {
                    int c2 = col + dx;
                    if (c2 < 0 || c2 > 5 || iPanel + dx >= panel.size()) { sfx.play(Sonidos.BORDE); break; }
                    iPanel += dx;
                } else {
                    int f2 = fila + dy;
                    if (f2 >= filas) { sfx.play(Sonidos.BORDE); break; }
                    iPanel = Math.min(f2 * 6 + col, panel.size() - 1);
                }
                sfx.play(Sonidos.MOVER); enfocarZona(true);
                break;
            }
            case MENU:
                if (dy != 0) {
                    int n = iMenu + dy;
                    if (n < 0 || n > 5) { sfx.play(Sonidos.BORDE); break; }
                    iMenu = n; sfx.play(Sonidos.MOVER); enfocarZona(true);
                } else if (iMenu == 0) {
                    int t = tema + dx;
                    if (t < 0 || t >= Tema.TODOS.length) { sfx.play(Sonidos.BORDE); break; }
                    tema = t; prefs.edit().putString("tema", Tema.TODOS[t].id).apply();
                    conTinta(400 + t * 70 + 22, 494 + 22, () -> aplicarTema(true));
                } else if (iMenu == 1) {
                    boolean nuevo = dx > 0;
                    if (nuevo == claro) { sfx.play(Sonidos.BORDE); break; }
                    claro = nuevo; prefs.edit().putBoolean("claro", claro).apply(); conTinta(620, 516 + FILA_MENU, () -> aplicarTema(true));
                } else if (iMenu == 2) {
                    int fi = java.util.Arrays.asList(FONDOS).indexOf(fondoId) + dx;
                    if (fi < 0 || fi >= FONDOS.length) { sfx.play(Sonidos.BORDE); break; }
                    prefs.edit().putString("fondo", FONDOS[fi]).apply(); sfx.play(Sonidos.MOVER); conTinta(560, 516 + 2 * FILA_MENU, () -> aplicarTema(true));
                } else sfx.play(Sonidos.BORDE);
                break;
        }
    }

    private interface Setter { void set(int v); }

    private void cambiar(int nuevo, int n, Setter s) {
        if (nuevo < 0 || nuevo >= n) { sfx.play(Sonidos.BORDE); return; }
        s.set(nuevo); sfx.play(Sonidos.MOVER); enfocarZona(true);
    }

    private void ok(int sonido) { sfx.play(sonido); }

    private void ok() {
        switch (zona) {
            case PILDORAS:
                sfx.play(Sonidos.BOTON);
                if (iPildora == 0) abrir(new Intent(Settings.ACTION_SETTINGS));
                else if (iPildora == 1) cerrarApps();
                else hablarConOrbe();
                break;
            case DOCK:
                if (iDock < dock.size()) lanzar(dock.get(iDock), dockTiles[iDock]);
                break;
            case PANEL:
                if (iPanel < panel.size()) lanzar(panel.get(iPanel), panelTiles.get(iPanel));
                break;
            case ORGANIZAR:
                guardarDock(); zona = DOCK; sfx.play(Sonidos.OK); enfocarZona(true);
                break;
            case REEMPLAZAR:
                App sale = dock.get(iDock);
                dock.set(iDock, pendiente);
                pendiente = null; guardarDock(); cargarApps();
                zona = DOCK; sfx.play(Sonidos.OK); enfocarZona(true);
                Toast.makeText(this, sale.label + " pasó a Todas las apps", Toast.LENGTH_SHORT).show();
                break;
            case MENU:
                if (iMenu == 0) { tema = (tema + 1) % Tema.TODOS.length; prefs.edit().putString("tema", Tema.TODOS[tema].id).apply(); conTinta(400 + tema * 70 + 22, 494 + 22, () -> aplicarTema(true)); }
                else if (iMenu == 1) { claro = !claro; prefs.edit().putBoolean("claro", claro).apply(); conTinta(620, 516 + FILA_MENU, () -> aplicarTema(true)); }
                else if (iMenu == 2) {
                    int fi = (java.util.Arrays.asList(FONDOS).indexOf(fondoId) + 1) % FONDOS.length;
                    prefs.edit().putString("fondo", FONDOS[fi]).apply(); sfx.play(Sonidos.BOTON); conTinta(560, 516 + 2 * FILA_MENU, () -> aplicarTema(true));
                }
                else if (iMenu == 3) {
                    sfx.activos = !sfx.activos; prefs.edit().putBoolean("sonidos", sfx.activos).apply();
                    menuValorSonido.setText(sfx.activos ? "Sí" : "No"); sfx.play(Sonidos.BOTON);
                } else if (iMenu == 4) { cerrarMenu(false); zona = ORGANIZAR; iDock = 0; sfx.play(Sonidos.OK); enfocarZona(true); }
                else { sfx.play(Sonidos.BOTON); cerrarMenu(false); zona = PILDORAS; enfocarZona(false); abrir(new Intent(Settings.ACTION_SETTINGS)); }
                break;
        }
    }

    private void okLargo() {
        if (zona == PILDORAS && iPildora == 0) abrirMenu();
        else if (zona == PILDORAS && iPildora == 2) { sfx.play(Sonidos.PANEL); alternarMascota(); }
        else if (zona == DOCK && !dock.isEmpty()) { zona = ORGANIZAR; sfx.play(Sonidos.PANEL); enfocarZona(true); }
        else if (zona == PANEL && iPanel < panel.size()) {
            pendiente = panel.get(iPanel); cerrarPanel(false); zona = REEMPLAZAR; sfx.play(Sonidos.PANEL); enfocarZona(true);
        }
    }

    private void atras() {
        switch (zona) {
            case MENU: cerrarMenu(true); break;
            case PANEL: cerrarPanel(true); break;
            case ORGANIZAR: guardarDock(); zona = DOCK; sfx.play(Sonidos.ATRAS); enfocarZona(true); break;
            case REEMPLAZAR: pendiente = null; zona = DOCK; sfx.play(Sonidos.ATRAS); enfocarZona(true); break;
            case PILDORAS: zona = DOCK; sfx.play(Sonidos.ATRAS); enfocarZona(true); break;
            default: break; // en el dock, Atras no hace nada: el Home no se cierra
        }
    }

    // ------------------------------------------------------------------ foco visual

    private void enfocarZona(boolean animar) {
        Tema.Paleta t = pal;
        // pildoras
        boolean enP = zona == PILDORAS;
        pAjustes.setRelleno((enP && iPildora == 0) || zona == MENU, t.acento);
        pCerrar.setRelleno(enP && iPildora == 1, t.acento);
        pOrbe.setRelleno(enP && iPildora == 2, t.acento);
        lblAjustes.setTextColor((enP && iPildora == 0) || zona == MENU ? t.sobreAcento : t.texto);
        ((CruzDrawable) icoCerrar.getDrawable()).setColor(enP && iPildora == 1 ? t.sobreAcento : t.texto);
        // dock
        boolean enDock = zona == DOCK || zona == ORGANIZAR || zona == REEMPLAZAR;
        for (int i = 0; i < 6; i++) {
            boolean f = enDock && i == iDock;
            float s = f ? (zona == ORGANIZAR ? ESCALA_ORG : ESCALA_FOCO) : 1f;
            float ty = f ? (zona == ORGANIZAR ? -14 : -ELEVA) * u : 0;
            dockTiles[i].animate().scaleX(s).scaleY(s).translationY((panelAbierto ? PANEL_DY * u : 0) + ty)   // destino final, no el valor a mitad de animacion
                   
                    .translationZ(0).alpha(enDock && !f ? 0.85f : 1f)
                    .setInterpolator(f ? Movimiento.REBOTE : Movimiento.NORMAL)
                    .setDuration(animar ? (f ? Movimiento.ESTANDAR : Movimiento.RAPIDO) : 0).start();
        }
        // panel
        boolean enCascada = android.os.SystemClock.uptimeMillis() < cascadaHasta;
        for (int k = 0; k < panelTiles.size(); k++) {
            boolean f = zona == PANEL && k == iPanel;
            if (enCascada && !f && panelTiles.get(k).getScaleX() <= 1.01f) continue;
            panelTiles.get(k).animate().setStartDelay(0).scaleX(f ? ESCALA_FOCO : 1f).scaleY(f ? ESCALA_FOCO : 1f).alpha(zona == PANEL && !f ? 0.85f : 1f)
                    .translationY(f ? -ELEVA * u : 0).translationZ(0)
                    .setInterpolator(f ? Movimiento.REBOTE : Movimiento.NORMAL)
                    .setDuration(animar ? (f ? Movimiento.ESTANDAR : Movimiento.RAPIDO) : 0).start();
        }
        // nombre
        String n = null;
        if (enDock && iDock < dock.size()) {
            App a = dock.get(iDock);
            n = zona == ORGANIZAR ? "Mover · " + a.label : zona == REEMPLAZAR && pendiente != null
                    ? "Poner " + pendiente.label + " aquí" : a.label;
        }
        if (n != null && !n.contentEquals(nombre.getText())) {
            nombre.setText(n);
            if (animar && !panelAbierto) {
                // el nombre nuevo entra deslizandose desde el lado hacia donde te moviste
                nombre.animate().cancel();
                nombre.setAlpha(0f); nombre.setTranslationX((iDock >= ultimoIDock ? 18 : -18) * u);
                nombre.animate().alpha(1f).translationX(0).setInterpolator(Movimiento.ENTRA).setDuration(Movimiento.ESTANDAR).start();
            }
            ultimoIDock = iDock;
        }
        // halo
        if (zona == MENU) {
            halo.ocultar();
            resaltado.animate().translationY(iMenu * FILA_MENU * u).setStartDelay(0)
                    .setInterpolator(Movimiento.REBOTE).setDuration(animar ? Movimiento.ESTANDAR - 40 : 0).start();
            menuValorSonido.setText(sfx.activos ? "Sí" : "No");
        } else if (enP) {
            float x = iPildora == 0 ? 96 : 96 + pildoraAjustesW + 16 + (iPildora == 2 ? 86 : 0), w = iPildora == 0 ? pildoraAjustesW : 70;
            halo.moverA(new RectF(px(x), px(420), px(x + w), px(490)), 35 * u, false, animar);
        } else if (enDock && iDock < dock.size()) {
            float dockX = (1920 - (5 * PASO + TW)) / 2f;
            float s = zona == ORGANIZAR ? ESCALA_ORG : ESCALA_FOCO, cx = dockX + iDock * PASO + TW / 2f;
            float cy = DOCK_Y + TH / 2f + (zona == ORGANIZAR ? -14 : -ELEVA) + (panelAbierto ? PANEL_DY : 0);
            halo.moverA(new RectF(px(cx - TW * s / 2), px(cy - TH * s / 2), px(cx + TW * s / 2), px(cy + TH * s / 2)),
                    RAD * s * u, true, animar);
        } else if (zona == PANEL && iPanel < panelTiles.size()) {
            int fila = iPanel / 6;
            if (fila < filaVisible) filaVisible = fila;
            if (fila > filaVisible + 1) filaVisible = fila - 1;
            float ty = -filaVisible * FILA;
            gridInner.animate().translationY(ty * u).setInterpolator(Movimiento.NORMAL).setDuration(animar ? Movimiento.ESTANDAR : 0).start();
            panelNombre.setText(panel.get(iPanel).label);
            float cx = 96 + 60 + (iPanel % 6) * PASO + TW / 2f, cy = GRID_Y + 20 + fila * FILA + ty + TH / 2f - ELEVA;
            halo.moverA(new RectF(px(cx - TW * ESCALA_FOCO / 2), px(cy - TH * ESCALA_FOCO / 2), px(cx + TW * ESCALA_FOCO / 2), px(cy + TH * ESCALA_FOCO / 2)),
                    RAD * ESCALA_FOCO * u, true, animar);
        } else halo.ocultar();
        ubicarMascota(animar);
    }

    // ------------------------------------------------------------------ Orbe, la mascota

    /** Orbe se mueve por las zonas libres (nunca encima del dock, el panel o el menu) y mira lo seleccionado. */
    private void ubicarMascota(boolean animar) {
        if (mascota == null || enEspera || enArranque || jugando || portalActivo) return;
        float dockX = (1920 - (5 * PASO + TW)) / 2f, fx, fy, mx, my;
        switch (zona) {
            case PILDORAS:
                fx = iPildora == 0 ? 96 + pildoraAjustesW / 2 : 96 + pildoraAjustesW + 16 + 35 + (iPildora == 2 ? 86 : 0); fy = 455;
                mx = 960; my = 445; break;
            case MENU:
                fx = 400; fy = 516 + iMenu * FILA_MENU; mx = 960; my = 470; break;
            case PANEL: {
                int fila = iPanel / 6;
                fx = 156 + (iPanel % 6) * PASO + TW / 2f; fy = GRID_Y + 20 + (fila - filaVisible) * FILA + TH / 2f;
                mx = Math.max(220, Math.min(1700, fx)); my = 190; break;
            }
            default: {
                fx = dockX + iDock * PASO + TW / 2f; fy = DOCK_Y + TH / 2f + (panelAbierto ? PANEL_DY : 0);
                // centrado en la pantalla, entre el nombre de la app y el dock; se corre un poco hacia la app
                mx = 960 + (iDock - 2.5f) * 110; my = 648;
                // si el nombre es largo (p. ej. "Mover · YouTube") Orbe se corre para no taparlo
                CharSequence txt = nombre.getText();
                float finNombre = dockX + (txt == null ? 0 : nombre.getPaint().measureText(txt.toString()) / u);
                if (!panelAbierto) mx = Math.max(mx, finNombre + 110);
            }
        }
        mascota.irA(mx * u, my * u, animar);
        mascota.mirarA(fx * u, fy * u);
    }

    private void reaccion(int tipo) {
        if (mascota == null || !mascotaOn || enArranque || portalActivo) return;
        switch (tipo) {
            case Sonidos.OK: mascota.cara(MascotaView.Cara.FELIZ, 900); mascota.saltar(); break;
            case Sonidos.BOTON: mascota.cara(MascotaView.Cara.FELIZ, 700); mascota.saltar(); break;
            case Sonidos.PANEL: mascota.cara(MascotaView.Cara.SORPRESA, 650); break;
            case Sonidos.ATRAS: mascota.parpadear(); break;
            case Sonidos.MOVER:
                if (zona == DOCK || zona == ORGANIZAR) mascota.accion(expresionDock());
                else if (zona == PANEL) mascota.accion(siguienteExpresion());
                break;
            case Sonidos.BORDE: mascota.sacudir(); break;
        }
    }

    // ------------------------------------------------------------------ globos de dialogo de Orbe

    /** OK en la carita: Orbe te cuenta algo enseguida (recomendacion, estreno o dato). */
    private void hablarConOrbe() {
        if (!mascotaOn) { alternarMascota(); return; }
        if (burbujaVisible && accionGlobo != null) { ejecutarAccion(accionGlobo[0], accionGlobo[1]); return; }
        ocultarBurbuja(false);
        forzarIa = true;
        mostrarBurbuja();
        forzarIa = false;
    }

    private boolean forzarIa;

    private String[] accionGlobo;

    private void mostrarBurbuja() { mostrarBurbuja(null); }

    private void mostrarBurbuja(String fija) {
        if (!mascotaOn || enEspera || enArranque || portalActivo || zona == MENU || panelAbierto || burbujaVisible) return;
        String f = fija;
        if (f == null && forzarIa && reco.tieneIa()) f = reco.siguienteIa();
        if (f == null) f = reco.frase(getString(R.string.nombre), climaDesc, climaTemp);
        accionGlobo = fija == null ? reco.accion(f) : null;
        String pie = reco.esDeIa(f) ? "Datos: TMDB" : null;
        if (accionGlobo != null) {
            // con plataforma instalada: OK abre esa app; si no, el trailer en YouTube
            String que = appDe(accionGlobo[1]) != null ? "abrir " + accionGlobo[1] : "ver tráiler";
            boolean enCarita = zona == PILDORAS && iPildora == 2;
            pie = (enCarita ? "OK: " : "Mi carita + OK: ") + que + (pie != null ? " · TMDB" : "");
        }
        boolean derecha = mascota.actualX() < 1400 * u;          // el globo sale hacia donde hay espacio
        float[] tam = burbuja.preparar(f, derecha, pie);
        burbuja.setLayoutParams(new FrameLayout.LayoutParams(Math.round(tam[0]), Math.round(tam[1])));
        burbujaVisible = true;
        colocarBurbuja();
        burbuja.animate().cancel();
        burbuja.setAlpha(0f); burbuja.setScaleX(0.3f); burbuja.setScaleY(0.3f);
        burbuja.setVisibility(View.VISIBLE);
        burbuja.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(0)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.8f)).setDuration(380).start();
        burbuja.postOnAnimation(seguirBurbuja);
        mascota.mirarAlFrente();
        mascota.accion(azar.nextBoolean() ? MascotaView.Acc.FELIZ : MascotaView.Acc.LADEO);
        h.removeCallbacks(quitarBurbuja);
        h.postDelayed(quitarBurbuja, accionGlobo != null ? 11000 : 7500);   // da tiempo de subir a la carita
    }

    private static final String[][] PLATAFORMAS = {{"Netflix", "com.netflix.ninja"}, {"Disney+", "com.disney.disneyplus"},
            {"Prime Video", "com.amazon.amazonvideo.livingroom"}, {"Max", "com.wbd.stream"}, {"Max", "com.hbo.hbonow"},
            {"Crunchyroll", "com.crunchyroll.crunchyroid"}, {"Apple TV+", "com.apple.atve.androidtv.appletv"}};

    /** App instalada de la plataforma, o null. */
    private Intent appDe(String plataforma) {
        if (plataforma == null) return null;
        for (String[] a : PLATAFORMAS) if (a[0].equalsIgnoreCase(plataforma)) {
            Intent li = getPackageManager().getLeanbackLaunchIntentForPackage(a[1]);
            if (li != null) return li;
        }
        return null;
    }

    /**
     * Abre lo que Orbe recomendo: la app de la plataforma donde esta (Netflix, Disney+, Max...).
     * Si no se sabe la plataforma o es un estreno de cine, abre el trailer en YouTube.
     * (La busqueda del Asistente de Google falla en este TV, por eso no se usa.)
     */
    private void ejecutarAccion(String titulo, String plataforma) {
        ocultarBurbuja(true);
        mascota.accion(MascotaView.Acc.FELIZ); mascota.saltar();
        sfx.play(Sonidos.OK);
        java.util.List<Intent> intentos = new java.util.ArrayList<>();
        Intent app = appDe(plataforma);
        if (app != null) intentos.add(app);
        intentos.add(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/results?search_query="
                + android.net.Uri.encode(titulo + " tráiler oficial"))).setPackage("com.google.android.youtube.tv"));
        final java.util.List<Intent> lista = intentos;
        final String nombreSalida = app != null ? plataforma : titulo;
        h.postDelayed(() -> {
            for (Intent i : lista) {
                try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); saliEn = android.os.SystemClock.uptimeMillis(); ultimaApp = nombreSalida; return; }
                catch (Exception ignored) { }
            }
            Toast.makeText(this, "No encontré dónde abrir " + titulo, Toast.LENGTH_SHORT).show();
        }, 350);
    }

    // ------------------------------------------------------------------ Orbe con contexto

    private long saliEn;
    private String ultimaApp;

    /** Energia segun la hora: de noche flota lento y somnoliento; en la manana va con mas brio. */
    private void ajustarEnergia() {
        int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        float e = hr >= 22 || hr < 6 ? 0.45f : hr < 11 ? 1.15f : hr >= 19 ? 0.8f : 1f;
        mascota.setEnergia(e);
    }

    /** Al volver al inicio: saluda segun cuanto tiempo estuviste fuera y segun el clima. */
    private void saludarAlVolver() {
        if (saliEn <= 0 || !mascotaOn || enArranque || enEspera) { saliEn = 0; return; }
        long fuera = android.os.SystemClock.uptimeMillis() - saliEn;
        String app = ultimaApp;
        saliEn = 0;
        root.postDelayed(() -> {
            if (!mascotaOn || enArranque || enEspera || portalActivo) return;
            if (fuera > 15 * 60 * 1000L) {
                mascota.accion(MascotaView.Acc.SORPRESA); mascota.saltar();
                if (app != null && azar.nextFloat() < 0.6f) {
                    String nom = getString(R.string.nombre);
                    String[] f = {"¡Volviste, " + nom + "! ¿Qué tal estuvo " + app + "?", "Te extrañé un poquito. ¿Cómo estuvo " + app + "?",
                            "¡Hola otra vez! ¿Seguimos con algo más?"};
                    root.postDelayed(() -> mostrarBurbuja(f[azar.nextInt(f.length)]), 700);
                }
            } else if (climaDesc != null && (climaDesc.contains("Lluvia") || climaDesc.contains("Llovizna") || climaDesc.contains("Chubascos") || climaDesc.contains("Tormenta"))) {
                mascota.accion(MascotaView.Acc.MIRAR_ARRIBA);          // mira la lluvia
            } else mascota.accion(azar.nextBoolean() ? MascotaView.Acc.LADEO : MascotaView.Acc.FELIZ);
        }, 650);
    }

    private final Runnable quitarBurbuja = () -> ocultarBurbuja(true);

    private void ocultarBurbuja(boolean animar) {
        if (burbuja == null || !burbujaVisible) return;
        h.removeCallbacks(quitarBurbuja);
        burbuja.animate().cancel();
        if (!animar) { burbujaVisible = false; burbuja.setVisibility(View.INVISIBLE); return; }
        burbuja.animate().alpha(0f).scaleX(0.7f).scaleY(0.7f).setStartDelay(0).setDuration(240)
                .withEndAction(() -> { burbujaVisible = false; burbuja.setVisibility(View.INVISIBLE); }).start();
    }

    /** La colita apunta a Orbe y el globo lo sigue si se mueve, sin salirse de la pantalla. */
    private void colocarBurbuja() {
        float r = mascota.radio(), ox = mascota.actualX(), oy = mascota.actualY();
        boolean derecha = burbuja.colaIzquierda();
        float tx = ox + (derecha ? 0.72f : -0.72f) * r - burbuja.puntaX();
        float ty = oy - 0.95f * r - burbuja.puntaY();
        float w = burbuja.getWidth() > 0 ? burbuja.getWidth() : burbuja.getLayoutParams().width;
        tx = Math.max(30 * u, Math.min(1890 * u - w, tx));
        ty = Math.max(20 * u, ty);
        burbuja.setTranslationX(tx); burbuja.setTranslationY(ty);
        burbuja.refrescarCristal();
    }

    // ------------------------------------------------------------------ boton de Orbe (activar / desactivar)

    private void alternarMascota() {
        if (portalActivo) return;
        mascotaOn = !mascotaOn;
        prefs.edit().putBoolean("mascota", mascotaOn).apply();
        carita.setOn(mascotaOn);
        if (mascotaOn) salirDelPortal(); else entrarAlPortal();
    }

    private void abrirPortal(float px, float py) {
        Tema t = Tema.TODOS[tema];
        portal.setColores(t.mascota, t.mascotaClara);
        portal.en(px, py);
        portal.animate().cancel();
        portal.setScaleX(0f); portal.setScaleY(0.2f); portal.setRotation(0);
        portal.setVisibility(View.VISIBLE); portal.girar(true);
        portal.animate().scaleX(1f).scaleY(1f).setStartDelay(0)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).setDuration(380).start();
    }

    private void cerrarPortal(long retraso) {
        portal.animate().scaleX(0f).scaleY(0.3f).setStartDelay(retraso)
                .setInterpolator(new android.view.animation.AccelerateInterpolator()).setDuration(300)
                .withEndAction(() -> { portal.setVisibility(View.INVISIBLE); portal.girar(false); }).start();
    }

    /** Desactivar: se abre un portal al lado, Orbe se asusta, se resiste y lo succiona girando. */
    private void entrarAlPortal() {
        ocultarBurbuja(true);
        portalActivo = true;
        terminarJuego(false);
        final float ox = mascota.actualX(), oy = mascota.actualY();
        final float px = ox + (ox > 1450 * u ? -270 : 270) * u, py = oy - 40 * u;
        abrirPortal(px, py);
        mascota.mirarA(px, py);
        mascota.accion(MascotaView.Acc.SORPRESA);
        h.postDelayed(mascota::sacudir, 420);
        h.postDelayed(() -> {
            mascota.externo(true);
            final float L = mascota.lado() / 2f;
            android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(700);
            va.setInterpolator(new android.view.animation.AccelerateInterpolator(1.8f));
            va.addUpdateListener(an -> {
                float p = (float) an.getAnimatedValue(), b = (float) Math.sin(p * Math.PI);
                float x = ox + (px - ox) * p, y = oy + (py - oy) * p - b * 30 * u;
                float sc = 1f - 0.95f * p;
                mascota.setTranslationX(x - L); mascota.setTranslationY(y - L);
                mascota.setScaleX(sc * (1f + 0.4f * b)); mascota.setScaleY(sc * (1f - 0.22f * b));
                mascota.setRotation(620f * p * p);
            });
            va.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator an) {
                    mascota.setVisibility(View.INVISIBLE);
                    mascota.animar(false);
                    mascota.externo(false);
                    mascota.fijarEn(px, py);
                    cerrarPortal(120);
                    h.postDelayed(() -> portalActivo = false, 450);
                }
            });
            va.start();
        }, 760);
    }

    /** Activar: se abre el portal y Orbe sale disparado girando hasta su lugar, feliz. */
    private void salirDelPortal() {
        portalActivo = true;
        mascota.externo(true);
        ubicarMascotaForzado();
        final float hx = mascota.objetivoX(), hy = mascota.objetivoY();
        final float px = hx + (hx > 1450 * u ? -270 : 270) * u, py = hy - 40 * u;
        abrirPortal(px, py);
        h.postDelayed(() -> {
            final float L = mascota.lado() / 2f;
            mascota.setAlpha(1f);
            mascota.setTranslationX(px - L); mascota.setTranslationY(py - L);
            mascota.setScaleX(0.05f); mascota.setScaleY(0.05f);
            mascota.setVisibility(View.VISIBLE);
            mascota.escala(1f, false);
            mascota.animar(true);
            mascota.cara(MascotaView.Cara.SORPRESA, 900);
            android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(760);
            va.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
            final android.view.animation.OvershootInterpolator ov = new android.view.animation.OvershootInterpolator(2.2f);
            va.addUpdateListener(an -> {
                float p = (float) an.getAnimatedValue(), b = (float) Math.sin(p * Math.PI);
                float x = px + (hx - px) * p, y = py + (hy - py) * p - b * 90 * u;
                float sc = 0.05f + 0.95f * ov.getInterpolation(Math.min(1f, p * 1.25f));
                mascota.setTranslationX(x - L); mascota.setTranslationY(y - L);
                mascota.setScaleX(sc * (1f - 0.18f * b)); mascota.setScaleY(sc * (1f + 0.25f * b));
                mascota.setRotation(-540f * (1f - p));
            });
            va.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator an) {
                    mascota.fijarEn(hx, hy);
                    mascota.externo(false);
                    mascota.accion(MascotaView.Acc.FELIZ); mascota.saltar();
                    cerrarPortal(0);
                    h.postDelayed(() -> { portalActivo = false; ubicarMascota(true); }, 450);
                }
            });
            va.start();
        }, 300);
    }

    /** Calcula el lugar de Orbe aunque el portal este activo. */
    private void ubicarMascotaForzado() {
        boolean p = portalActivo; portalActivo = false;
        ubicarMascota(false);
        portalActivo = p;
    }

    // ------------------------------------------------------------------ encendido: Orbe despierta en su base de carga

    private void en(long ms, Runnable r) { h.postAtTime(r, ARR, android.os.SystemClock.uptimeMillis() + ms); }

    private void iniciarArranque() {
        encendido = -1;
        if (!mascotaOn || enArranque || isFinishing()) return;
        if (enEspera) despertar(false);
        if (zona == MENU) cerrarMenu(false);
        if (panelAbierto) cerrarPanel(false);
        zona = DOCK; enfocarZona(false);
        enArranque = true;
        halo.ocultar();
        final float bx = 960 * u, by = 760 * u, R = 64 * u * 2f;
        espera.animate().cancel(); espera.setVisibility(View.VISIBLE); espera.setAlpha(1f); espera.luzEn(bx, by - R);
        base.animate().cancel(); base.setTranslationY(0); base.setAlpha(1f); base.setVisibility(View.VISIBLE);
        base.colocar(bx, by, R);
        mascota.animate().cancel();
        mascota.setVisibility(View.VISIBLE); mascota.setAlpha(0.45f);
        mascota.animar(true);
        mascota.quieto(true); mascota.curioso(false); mascota.inclinar(0);
        mascota.escala(2f, false);
        mascota.irA(bx, by - R * 0.86f, false);
        mascota.mirarAlFrente();
        mascota.caraBase(MascotaView.Cara.CERRADO);
        // 1) carga
        base.cargar(2400);
        mascota.animate().setStartDelay(0).alpha(1f).setDuration(2400).start();
        en(2450, () -> { base.lleno(); sfx.play(Sonidos.PANEL); });
        // 2) despierta: entreabre, parpadea dos veces
        en(2800, () -> { mascota.caraBase(MascotaView.Cara.NORMAL); mascota.cara(MascotaView.Cara.ENTRECERRADO, 650); });
        en(3550, mascota::parpadear);
        en(3850, mascota::parpadear);
        // 3) mira a su alrededor, ladeando la cabeza con curiosidad
        en(4200, () -> { mascota.mirarA(bx - 900 * u, by - 300 * u); mascota.inclinar(9f); });
        en(4850, () -> { mascota.mirarA(bx + 900 * u, by - 250 * u); mascota.inclinar(-9f); });
        en(5500, () -> { mascota.mirarAlFrente(); mascota.inclinar(0); mascota.cara(MascotaView.Cara.FELIZ, 900); mascota.saltar(); });
        // 4) se prepara y despega de la base hacia su lugar en el inicio
        en(6500, () -> { mascota.cara(MascotaView.Cara.SORPRESA, 500); mascota.quieto(false); mascota.saltarAlto(1.4f, 950); sfx.play(Sonidos.OK); });
        en(6700, () -> {
            base.animate().alpha(0f).translationY(40 * u).setDuration(600).start();
            espera.animate().alpha(0f).setDuration(700).withEndAction(() -> espera.setVisibility(View.INVISIBLE)).start();
            mascota.escala(1f, true);
            mascota.curioso(true);
            enArranque = false;
            ubicarMascota(true);
        });
        en(7700, () -> { base.setVisibility(View.INVISIBLE); mascota.cara(MascotaView.Cara.FELIZ, 800); mascota.saltar(); });
    }

    /** Cualquier boton durante la animacion la salta: Orbe va directo a su lugar. */
    private void terminarArranque() {
        h.removeCallbacksAndMessages(ARR);
        enArranque = false;
        base.animate().cancel(); base.setVisibility(View.INVISIBLE);
        espera.animate().cancel(); espera.setAlpha(0f); espera.setVisibility(View.INVISIBLE);
        mascota.animate().cancel(); mascota.setAlpha(1f);
        mascota.quieto(false); mascota.curioso(true); mascota.inclinar(0);
        mascota.caraBase(MascotaView.Cara.NORMAL);
        mascota.escala(1f, true);
        ubicarMascota(true);
        mascota.cara(MascotaView.Cara.FELIZ, 700);
    }

    private void entrarEspera() {
        ocultarBurbuja(true);
        enEspera = true; entroEspera = android.os.SystemClock.uptimeMillis();
        halo.ocultar();
        espera.setVisibility(View.VISIBLE);
        espera.animate().alpha(1f).setDuration(900).start();
        mascota.escala(2.4f, true);
        mascota.mirarAlFrente();
        mascota.irA(960 * u, 600 * u, true);
        espera.luzEn(960 * u, 600 * u);
        espera.setClima(climaDesc == null ? null : (climaTemp > -50 ? climaTemp + "°  " : "") + climaDesc);
        h.postDelayed(paseo, 5000);
    }

    private void despertar(boolean animar) {
        if (!enEspera) return;
        enEspera = false;
        h.removeCallbacks(paseo);
        espera.animate().alpha(0f).setDuration(animar ? 350 : 0).withEndAction(() -> espera.setVisibility(View.INVISIBLE)).start();
        mascota.escala(1f, animar);
        mascota.caraBase(MascotaView.Cara.NORMAL);
        if (animar) { mascota.cara(MascotaView.Cara.SORPRESA, 700); mascota.saltar(); }
        enfocarZona(false);
        ubicarMascota(animar);
    }

    // ------------------------------------------------------------------ panel y menu

    private void abrirPanel() {
        ocultarBurbuja(true);
        panelAbierto = true; zona = PANEL; filaVisible = 0; iPanel = Math.min(iPanel, panel.size() - 1);
        sfx.play(Sonidos.PANEL);
        halo.ocultar();
        for (View v : capaDock) v.animate().translationY(PANEL_DY * u).setInterpolator(Movimiento.NORMAL).setDuration(Movimiento.ESTANDAR).start();
        for (View v : capaCabecera) v.animate().alpha(0f).setInterpolator(Movimiento.SALE).setDuration(Movimiento.RAPIDO).start();
        nombre.animate().alpha(0f).setInterpolator(Movimiento.SALE).setDuration(Movimiento.RAPIDO).start();
        for (View v : capaPanel) {
            v.setVisibility(View.VISIBLE); v.setTranslationY(40 * u);
            v.animate().alpha(1f).translationY(0).setInterpolator(Movimiento.ENTRA).setDuration(Movimiento.ESTANDAR).start();
        }
        // las apps entran en cascada, en diagonal, empezando por la esquina superior izquierda
        long fin = 0;
        for (int k = 0; k < panelTiles.size(); k++) {
            View t = panelTiles.get(k);
            if (k == iPanel) continue;                       // la enfocada llega primero, con su rebote
            t.animate().cancel();
            if (k >= 12) { t.setAlpha(0.85f); t.setScaleX(1f); t.setScaleY(1f); t.setTranslationY(0); t.setTranslationZ(0); continue; }
            long d = 90 + (k / 6) * 45 + (k % 6) * 28;
            t.setAlpha(0f); t.setScaleX(0.9f); t.setScaleY(0.9f); t.setTranslationY(26 * u); t.setTranslationZ(0);
            t.animate().alpha(0.85f).scaleX(1f).scaleY(1f).translationY(0).setStartDelay(d)
                    .setInterpolator(Movimiento.ENTRA).setDuration(Movimiento.ESTANDAR)
                    .withEndAction(() -> t.animate().setStartDelay(0)).start();
            fin = Math.max(fin, d + Movimiento.ESTANDAR);
        }
        cascadaHasta = android.os.SystemClock.uptimeMillis() + fin;
        banda.postOnAnimation(new Runnable() { int n = 0; @Override public void run() { banda.invalidate(); if (n++ < 20) banda.postOnAnimation(this); } });
        root.postDelayed(() -> enfocarZona(true), 260);
    }

    private void cerrarPanel(boolean conSonido) {
        panelAbierto = false; zona = DOCK;
        if (conSonido) sfx.play(Sonidos.ATRAS);
        halo.ocultar();
        cascadaHasta = 0;
        for (View v : capaDock) v.animate().translationY(0).setInterpolator(Movimiento.NORMAL).setDuration(Movimiento.ESTANDAR).start();
        for (View v : capaCabecera) v.animate().alpha(1f).setInterpolator(Movimiento.ENTRA).setDuration(Movimiento.ESTANDAR).start();
        nombre.animate().alpha(1f).translationX(0).setInterpolator(Movimiento.ENTRA).setDuration(Movimiento.ESTANDAR).start();
        for (View v : capaPanel) v.animate().alpha(0f).translationY(40 * u).setInterpolator(Movimiento.SALE).setDuration(Movimiento.RAPIDO + 40)
                .withEndAction(() -> v.setVisibility(View.INVISIBLE)).start();
        banda.postOnAnimation(new Runnable() { int n = 0; @Override public void run() { banda.invalidate(); if (n++ < 20) banda.postOnAnimation(this); } });
        root.postDelayed(() -> enfocarZona(true), 260);
    }

    private void abrirMenu() {
        ocultarBurbuja(true);
        zona = MENU; iMenu = 0; sfx.play(Sonidos.PANEL);
        pAjustes.setRelleno(true, pal.acento);
        // el menu crece desde la pildora "Ajustes"; las opciones llegan una tras otra
        float ox = px(96 + pildoraAjustesW / 2f), oy = px(455);
        for (View v : capaMenu) {
            v.animate().cancel();
            v.setVisibility(View.VISIBLE);
            v.setPivotX(ox - v.getLeft()); v.setPivotY(oy - v.getTop());
            v.setScaleX(0.55f); v.setScaleY(0.55f); v.setAlpha(0f);
            int fila = Math.max(0, Math.round((v.getTop() / u - 476) / FILA_MENU));
            long d = v == menuGlass || v == resaltado ? 0 : 40 + Math.min(5, fila) * 22;
            v.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(d)
                    .setInterpolator(Movimiento.ENTRA).setDuration(Movimiento.ESTANDAR + 60).start();
        }
        resaltado.setTranslationY(0);
        enfocarZona(true);
    }

    private void cerrarMenu(boolean conSonido) {
        if (conSonido) sfx.play(Sonidos.ATRAS);
        for (View v : capaMenu) v.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setStartDelay(0)
                .setInterpolator(Movimiento.SALE).setDuration(Movimiento.RAPIDO + 20)
                .withEndAction(() -> v.setVisibility(View.INVISIBLE)).start();
        zona = PILDORAS; iPildora = 0;
        enfocarZona(true);
    }

    // ------------------------------------------------------------------ acciones

    /** La app se abre creciendo desde su tarjeta; la tarjeta hace un pequeno "clic" y Orbe salta hacia ella. */
    private void lanzar(App a, View desde) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(a.pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(a.pkg);
        if (i == null) return;
        sfx.play(Sonidos.OK);
        final Intent fi = i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (desde == null) { abrir(fi); return; }
        float s0 = desde.getScaleX();
        desde.animate().cancel();
        desde.animate().scaleX(s0 * 0.94f).scaleY(s0 * 0.94f).setInterpolator(Movimiento.SALE).setDuration(90)
                .withEndAction(() -> desde.animate().scaleX(s0).scaleY(s0).setInterpolator(Movimiento.REBOTE).setDuration(Movimiento.RAPIDO).start())
                .start();
        if (mascotaOn && mascota != null && !enEspera) { mascota.mirarA(desde.getX() + desde.getWidth() / 2f, desde.getY()); mascota.saltar(); }
        h.postDelayed(() -> {
            android.os.Bundle op = null;
            try {
                op = android.app.ActivityOptions.makeScaleUpAnimation(desde, 0, 0, desde.getWidth(), desde.getHeight()).toBundle();
            } catch (Exception ignored) { }
            try { startActivity(fi, op); saliEn = android.os.SystemClock.uptimeMillis(); ultimaApp = a.label; }
            catch (Exception e) { Toast.makeText(this, "No se pudo abrir", Toast.LENGTH_SHORT).show(); }
        }, 110);
    }

    private void cerrarApps() {
        Intent i = new Intent().setComponent(new ComponentName("com.alejo.tv.cerrarapps", "com.alejo.tv.cerrarapps.CloseAppsActivity"));
        abrir(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void abrir(Intent i) {
        try { startActivity(i); } catch (Exception e) { Toast.makeText(this, "No se pudo abrir", Toast.LENGTH_SHORT).show(); }
    }
}
