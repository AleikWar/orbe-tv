# Orbe · launcher para Android TV / Google TV

Orbe es un launcher (pantalla de inicio) hecho desde cero para Android TV, con estética de vidrio esmerilado,
un reloj de puntos animado y **Orbe**, una mascota de luz que te acompaña, reacciona a lo que haces y te recomienda
qué ver.

Nació para un TV TCL 43" P7K (Google TV, Android 12, 1080p), pero funciona en cualquier Android TV con Android 8 o superior.

![Inicio de Orbe](docs/inicio.jpg)

## Qué tiene

**Inicio**
- Saludo, reloj grande de puntos y fecha. Cuando cambia el minuto, los puntos de cada dígito se reacomodan con una pequeña ola.
- Widget del clima (Open-Meteo, sin cuenta) con íconos animados.
- Dock de 6 apps sobre una banda de vidrio, con un halo de foco "líquido" que se estira hacia donde te mueves.
- "Todas las apps" (flecha abajo): el dock sube y las demás apps entran en cascada.
- Las apps se abren creciendo desde su tarjeta.

**Personalizar** (mantén OK sobre "Ajustes")
- 4 temas (verde, azul, morado, rojo), cada uno en modo claro u oscuro. El cambio se expande como tinta desde el color elegido.
- 4 fondos: Esfera, Bloques de vidrio, Esfera degradada y Bosque, los últimos tres con movimiento suave.
- Sonidos de navegación, organizar el dock y acceso a los ajustes del TV.

**Orbe, la mascota**
- Flota, mira lo que seleccionas y hace expresiones distintas al moverte por el dock y por las apps.
- Bosteza, juega cuando no tocas el control y de noche se pone somnoliento.
- Al encender el TV despierta en su base de carga.
- Tras 5 minutos sin uso aparece el protector de pantalla, con un reloj grande, el clima y Orbe paseando.
- Te habla con globos de vidrio y recomendaciones del Top 10 de Netflix Colombia, la hora y el clima.
- OK sobre su carita: te recomienda algo. Si el globo nombra una plataforma instalada, OK abre esa app; si no, abre el tráiler en YouTube.
- Mantén OK sobre su carita para desactivarlo o activarlo: lo succiona un portal.

| Todas las apps | Personalizar |
|---|---|
| ![Todas las apps](docs/todas-las-apps.jpg) | ![Personalizar](docs/personalizar.jpg) |
| **Fondo Bloques** | **Un globo de Orbe** |
| ![Bloques](docs/inicio-bloques.jpg) | ![Globo](docs/globo-orbe.jpg) |

## Compilar e instalar

Requisitos: JDK 17 y Android SDK (API 34). No necesita Android Studio.

```bash
./gradlew assembleRelease
adb connect IP_DEL_TV:5555
adb install -r app/build/outputs/apk/release/app-release.apk
# dejar Orbe como pantalla de inicio
adb shell cmd package set-home-activity --user 0 com.alejo.tv.orbe/.MainActivity
```

> En Google TV, el inicio de Google (`com.google.android.apps.tv.launcherx`) se impone sobre cualquier otro
> launcher. Para que Orbe sea el inicio hay que desactivarlo
> (`adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx`). El Asistente de Google sigue funcionando.
> Para volver atrás: `adb shell pm enable com.google.android.apps.tv.launcherx`.

## Configuración

Todo está en `app/src/main/res/values/config.xml`:

| Ajuste | Para qué |
|---|---|
| `nombre` | Tu nombre para el saludo ("BUENOS DÍAS, ALEJO"). |
| `dock_default` | Las 6 apps del dock al instalar (paquetes). Luego se reorganiza desde el TV. |
| `orden_panel` | Apps que van primero en "Todas las apps". |
| `ocultas` | Apps que no se muestran. |
| `worker_url` | Opcional: tu servicio de IA para las recomendaciones (ver abajo). |

El clima está configurado para Medellín: cambia la latitud y la longitud en `CLIMA_URL`, dentro de `MainActivity.java`.

### Fuente NDot 57 (opcional)
El reloj y los números usan **NDot 57**, de Nothing, que no se incluye en el repositorio por su licencia.
Si la tienes, cópiala como `app/src/main/assets/fonts/ndot57.ttf`. Sin ella, Orbe usa una fuente monoespaciada.

### Recomendaciones con IA (opcional)
Orbe puede pedir mensajes a un **Cloudflare Worker** propio que combina datos de **TMDB** (tendencias y novedades
por plataforma en Colombia) con **Gemini** (plan gratuito) para escribir recomendaciones, estrenos y datos curiosos.
El Worker recibe por `POST` `{nombre, gustos, apps, clima, top10}` y responde
`{"mensajes":[{"tipo":"recomendacion|estreno|dato","texto":"...","titulo":"..."}], "catalogo":[...]}`.
Las claves de Gemini y TMDB deben vivir como secretos del Worker, nunca dentro de la app.
Pon la URL del Worker en `worker_url`. Si lo dejas vacío, Orbe funciona igual sin IA.

## Pruebas rápidas (desarrollo)

```bash
adb shell am start -n com.alejo.tv.orbe/.MainActivity --ez espera true      # protector de pantalla
adb shell am start -n com.alejo.tv.orbe/.MainActivity --ez arranque true    # animación de encendido
adb shell am start -n com.alejo.tv.orbe/.MainActivity --ez reloj true       # cambios de minuto del reloj
adb shell am start -n com.alejo.tv.orbe/.MainActivity --ez mensaje true     # un globo de Orbe
```

## Créditos y licencias

- Código: [MIT](LICENSE).
- Fuente **Outfit**: SIL Open Font License (`app/src/main/assets/fonts/OFL-outfit.txt`).
- Fondos y sonidos: originales, generados para este proyecto.
- Datos: clima de [Open-Meteo](https://open-meteo.com); con el Worker opcional, películas y series de [TMDB](https://www.themoviedb.org).
  Este producto usa la API de TMDB, pero TMDB no lo respalda ni lo certifica.
- Los logos de las apps que se ven en las capturas pertenecen a sus dueños.

Hecho por Alejo, en Medellín.
