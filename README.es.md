# Alert Overlay (Android)

**Idiomas:** [Português (Brasil)](README.md) · [English](README.en.md) · **Español**

Aplicación Android nativa (Kotlin, Views + Material 3, MVVM, DataStore,
Coroutines) **universal**: muestra hasta **3 ventanas flotantes simultáneas**
(`SYSTEM_ALERT_WINDOW`) sobre otras aplicaciones, cada una con **URL propia**
(http/https) y estilo de alerta propio, definidos por el usuario. No incluye una
URL predeterminada. Incluye un **Modo Juego** genérico (compatible con cualquier
juego, sin exclusividad de título) y un **diagnóstico de captura** mediante
`MediaProjection`.

### Novedades de la versión 2.7.8
- **2.7.8 (Ocean Gaming):** nueva paleta en azul profundo con cian `#18C8FF` y violeta `#9B5CFF`; tarjetas de 22dp con borde azul, botones en píldora sin mayúsculas, barras y paneles con degradado. La Home incorpora un panel principal con título, subtítulo y la tarjeta de estado dentro, además de la sección "Controles rápidos" con la cuadrícula de acciones y accesos. Textos nuevos en los 3 idiomas. Sin cambios funcionales.

### Novedades de la versión 2.7.7
- **2.7.7 (Gaming HUD):** nuevo aspecto en toda la app — fondo casi negro `#05070D`, cian neón `#00F0FF` como color principal, verde `#39FF14` como acento, tarjetas redondeadas (20dp) con borde cian de 1dp, botones en píldora con texto en mayúsculas y espaciado de letras. La Home tiene una cabecera estilo HUD (`// ALERT OVERLAY`) y el banner de estado pasó a ser un panel HUD redondeado; el color del texto del banner cambia según el estado (verde en vivo, ámbar oculto, azul grisáceo inactivo). La pestaña Juego incorporó la cabecera `// MODO JUEGO / CONTROL DE OVERLAY`. El icono de la app pasó a cian/verde y la pantalla de inicio de sesión muestra el icono de Twitch en el botón de entrar. Sin cambios funcionales.

### Novedades de la versión 2.7.6
- **2.7.6 (Retro Arcade):** nueva identidad visual en toda la app — base oscura neutra con coral `#FF6B6B`, amarillo `#FFD23F` y azul `#38BDF8`, esquinas rectas y bordes de 2dp en tarjetas y botones. La Home se reorganizó: **banner de estado** grande arriba (cambia de color según el estado: azul en vivo, naranja oculto, gris inactivo), **cuadrícula 2×2 de acciones** (activar overlay, probar alerta, ocultar, recargar), tarjeta del último alerta y accesos a Juego y Diagnóstico. El menú lateral se mantiene, con el ítem actual resaltado de forma legible, y el icono de la app usa la nueva paleta. Sin cambios funcionales.

### Novedades de la versión 2.7.5
- **2.7.5 (menú lateral + vidrio):** la navegación pasó a un **menú lateral** que se abre desde el icono superior, con cabecera, iconos y la pestaña actual marcada; atrás cierra el menú. Las tarjetas de las cinco pestañas recibieron una superficie de **vidrio** (fondo translúcido sobre base opaca, contorno cian y esquinas de 24dp), manteniendo la paleta neón y la tipografía de 22/14/16sp. El título duplicado de la Home se eliminó (la toolbar ya muestra el nombre) y el espaciado interno sigue en 24dp. Las cinco pestañas mantienen el mismo contenido.

### Novedades de la versión 2.7.4
- **2.7.4 (rediseño Neon):** nueva identidad visual en toda la app — paleta neón (cian `#22D3EE` como primaria y magenta `#E879F9` como acento), tarjetas con esquinas de 28dp, botones en píldora, tipografía mayor (títulos 22sp, textos 16sp, etiquetas 14sp) y espaciado interno uniforme de 24dp en las cinco pestañas. La Home destaca el estado en la parte superior, el icono de la app usa la nueva paleta y se corrigieron los contrastes de `colorOnSecondary` y del botón tonal. Sin cambios funcionales.

### Novedades de la versión 2.7.3
- **2.7.3 (tema Ocean Redesign):** nueva paleta azul océano aplicada a toda la app y al icono (fondo `#061321`, superficies `#0B2035`/`#123451`, primaria `#087CCB`, acento `#20D7E8`); barras de estado/navegación con iconos claros y `bg_list_item`/`bg_preview` usando los tokens de color compartidos. Sin cambios funcionales.

### Novedades de la versión 2.7.2
- **2.7.2 (diagnóstico del directo en Twitch):** mientras la transmisión está activa, la línea de estado muestra también lo que ve la API de Twitch: `Twitch: en directo · N espectadores` o `Twitch aún no detectó el directo` (actualizado cada 15 s mediante `/helix/streams`). `RtmpsTunnel` registra en Logcat (etiqueta `RtmpsTunnel`) cuántos bytes se reenviaron cada 5 s, para confirmar que los datos salen del túnel.

### Novedades de la versión 2.7.1
- **2.7.1 (cronómetro y vídeo):** el cronómetro del directo ahora guarda la hora de inicio en el controlador de la transmisión, así que sigue contando si la pantalla de la app se recrea/cierra y se reabre durante el directo. Mientras el directo está activo, la línea de estado muestra también el bitrate informado por el encoder (p. ej. `2.500 kbps`), útil para saber si el vídeo se está enviando; el Logcat (etiqueta `TwitchStreamService`) registra bitrate y fotogramas de vídeo enviados/descartados. En horizontal la captura ya no sale girada/estirada (orientación de cámara fijada en 0, como recomienda RootEncoder para `ScreenSource`).

### Novedades de la versión 2.7.0
- **2.7.0 (transmisión RTMPS rehacida):** el nuevo `RtmpsTunnel` hace que RootEncoder hable RTMP solo con `127.0.0.1` y retransmite los bytes por una conexión TLS hasta Twitch, resolviendo el error de `checkServerTrusted` causado por la configuración de red por dominio. La sonda de ingest prueba RTMPS y RTMP antes de la captura, con mensajes específicos para DNS, puerto bloqueado, TLS y caída durante el directo. 60 fps ahora usa un bitrate 50% mayor (hasta 6 Mbps), y la pestaña Sistema muestra `NSC ok` junto a la versión. Guía completa en [`PASSO_A_PASSO_TWITCH.md`](PASSO_A_PASSO_TWITCH.md).

### Novedades de la versión 2.6.9
- **2.6.9 (sonda de ingest):** antes de iniciar la captura de pantalla, la app prueba DNS, TCP y TLS de los servidores de ingest de Twitch y elige el primero que responde; si ninguno responde, la pantalla muestra el motivo (DNS, puerto bloqueado o TLS) en lugar de quedarse en “Conectando”. En Android 14+ la app ya no recrea la captura para probar otro ingest; por debajo de esa versión el fallback continúa. Se añade `TwitchIngestProbe.kt` y mensajes nuevos en PT/EN/ES.

### Novedades de la versión 2.6.8
- **2.6.8 (diagnóstico de la transmisión):** la transmisión a Twitch ahora registra pasos de diagnóstico en Logcat (preparación del codificador, inicio de la conexión, fallo/fallback de ingest, desconexión y error de autenticación) para facilitar la identificación de problemas en el dispositivo. Las reglas de ProGuard también se actualizaron para preservar RootEncoder en compilaciones release.

### Novedades de la versión 2.6.7
- **2.6.7 (más opciones de directo):** la tarjeta **Transmisión a Twitch** incorpora nuevos ajustes: fotogramas por segundo **30/60 fps** (60 fps disponible en 720p/1080p; 480p sigue en 30 fps), calidad del audio (**96/128/160 kbps**), cuenta regresiva antes de iniciar (**desactivada, 3 s, 5 s o 10 s**), opción **mantener la pantalla encendida durante la transmisión** y contador de tiempo del directo en el estado. Las preferencias se guardan en el dispositivo.

### Novedades de la versión 2.6.6
- **2.6.6 (estabilidad de la transmisión):** `WakeLock` parcial y `WifiLock` (alto rendimiento) mantenidos mientras el directo está activo y liberados al detener/fallar, para que Android no suspenda el procesador ni la red con la pantalla apagada/en segundo plano. Códecs definidos explícitamente como **H.264 + AAC** antes de `prepare`, manteniendo keyframe cada **2 s**, 30 fps, audio 44,1 kHz/128 kbps y los bitrates 480p/720p/1080p existentes.

### Novedades de la versión 2.6.5
- **2.6.5 (ingest oficial + timeout de conexión):** endpoints cambiados a los publicados por Twitch: RTMPS global `rtmps://ingest.global-contribute.live-video.net:443/app/` y fallback RTMP de São Paulo `rtmp://sae10.contribute.live-video.net:1935/app/`. Cada intento tiene timeout de **30 s** (cancelado al conectar, fallar o detener); si RootEncoder se queda en “Conectando”, la app pasa al fallback y, si es necesario, muestra error. El estado indica el protocolo en uso (`Conectando a Twitch (RTMPS/RTMP)…`). Corrección recibida en `alert-overlay-twitch-fix.zip`, con los mensajes nuevos traducidos en los 3 idiomas.

### Novedades de la versión 2.6.4
- **2.6.4 (“Parado” tras iniciar):** el `onDisconnect` de RootEncoder podía llegar durante la conexión/reintento y poner el estado en `IDLE` (“Parado.”), ocultando el error y cerrando el servicio antes del fallback. Ahora `onDisconnect` se ignora mientras la conexión está en `PREPARING` o hay un fallo/reintento en curso (`failureInProgress`/`retryingEndpoint`), por lo que el error o el cambio de ingest se muestran correctamente.

### Novedades de la versión 2.6.3
- **2.6.3 (conexión RTMPS):** si el ingest RTMPS (`rtmps://live-api-s.twitch.tv:443/app/`) falla al conectar, la app intenta automáticamente el ingest heredado (`rtmp://live.twitch.tv/app/`) con la misma sesión de captura; si ambos fallan, la pantalla de estado muestra los dos motivos. **Detener transmisión** y la cancelación siguen funcionando durante el reintento.

### Novedades de la versión 2.6.2
- **2.6.2 (corrección de la transmisión):** las fuentes de captura (`ScreenSource` y audio) ahora se crean en el constructor de `GenericStream`, antes de `prepareVideo`/`prepareAudio`. Antes, cambiar la fuente después de `prepare` dejaba la captura de pantalla y el audio sin inicializar (ancho/alto 0), por lo que el directo nunca subía. El envío ahora usa el ingest oficial RTMPS (`rtmps://live-api-s.twitch.tv:443/app/`), con la stream key cifrada en tránsito.

### Novedades de la versión 2.6.1
- **2.6.1:** ajustes en la seguridad.
- **2.6.0:** inicio de sesión obligatorio con la cuenta de Twitch mediante **Supabase Auth** (OAuth 2.0 + PKCE) y perfiles de usuario en Supabase. La sesión y los tokens quedan fuera del backup/exportación. Con la cuenta conectada, la app obtiene la **stream key automáticamente** desde la API Helix de Twitch (ámbito `channel:read:stream_key`), sin pegar la clave; la entrada manual sigue disponible. Configuración del backend en [`AUTH_SETUP.md`](AUTH_SETUP.md).
- **2.4.0:** transmisión propia a Twitch por RTMP en la pestaña Sistema (captura de pantalla con `MediaProjection` + codificador RootEncoder), con calidad 480p/720p/1080p y audio (micrófono, interno o ambos). La stream key queda solo en este dispositivo y no entra en el backup/exportación.
- **2.3.0:** el Modo Juego ya no tiene un interruptor maestro. Posicionamiento seguro, mostrar solo durante alertas, modo pasivo, reducir animaciones, ocultar controles y duración mínima ahora son opciones independientes; activa solo las que quieras.
- **Corrección 2.2.5:** el widget ahora usa el ancho y el alto útiles de la ventana (zoom proporcional), la franja de 34 px de los controles se quita en Modo Juego y la escala de alerta de 10% a 200% se aplica al contenido sin recorte en el tamaño normal.
- **Corrección 2.2.4:** las alertas e imágenes ahora ocupan toda la ventana (ancho y alto) en lugar de recortarse; las páginas de imagen/QR se ajustan a la ventana manteniendo la proporción.
- **Corrección 2.2.3:** las URLs de imagen (p. ej. un código QR) ahora aparecen en Modo Juego: las URLs de imagen/QR permanecen visibles automáticamente, se siguen las redirecciones a otro host (CDN) dentro de la ventana y la imagen se recarga cuando la ventana vuelve a ser visible.
- **Corrección 2.2.2:** las ventanas de contenido estático (p. ej. un código QR de donación) pueden permanecer visibles en Modo Juego aunque “Mostrar overlay solo durante alertas” esté activo. Active “Mantener visible en Modo Juego” en la pestaña Ventanas.
- **Corrección 2.2.1:** en Modo Juego la alerta ya no se acorta; prevalece la duración configurada y la duración del juego actúa como mínimo.
- **Alerta nativa para donaciones reales** (opcional, por ventana): usa la misma tarjeta que la prueba en lugar del visual del widget; el WebView sigue cargado para detectar donaciones.
- **Lectura en voz alta (TTS)** del mensaje, con volumen, límite de caracteres y lista de palabras bloqueadas.
- **Rangos por importe** (pequeño/mediano/grande) con duración, tamaño de alerta y sonido propios; un importe ilegible usa el rango pequeño.
- **Importar/exportar ajustes** en JSON, con validación antes de aplicar y sin contraseñas ni tokens.
- **Actualización obligatoria** con aviso de 2 días antes del bloqueo, notas de la release en el diálogo y verificación SHA-256 obligatoria.
- **Inicio de sesión con Twitch (Supabase Auth)**: pantalla inicial obligatoria con **Iniciar sesión con Twitch** (OAuth oficial + PKCE); perfiles en Supabase; sesión y tokens protegidos; botón **Cerrar sesión** en la tarjeta de la cuenta.
- **Stream key automática**: con la cuenta conectada, la app obtiene la clave desde la API Helix (`GET /helix/streams/key`) y rellena el campo; botón **Obtener stream key de la cuenta** y búsqueda antes de iniciar la transmisión. El ámbito `channel:read:stream_key` se solicita al iniciar sesión.
- **Transmisión propia a Twitch (RTMP)**: pestaña Sistema → tarjeta **Transmisión a Twitch**. Captura la pantalla del dispositivo (incluido el overlay) con `MediaProjection` y la envía a `rtmps://ingest.global-contribute.live-video.net:443/app/<stream key> (RTMPS/TLS; fallback `rtmp://sae10.contribute.live-video.net:1935/app/`)`, sin necesidad de la app de Twitch. Calidad 480p/720p/1080p y audio (micrófono, interno o ambos; el interno requiere Android 10+). La stream key queda en preferencias privadas y **no** entra en el backup/exportación.
- **Wrapper de Gradle 8.9** incluido en el proyecto para compilar con `./gradlew assembleDebug`.

- **Paquete:** `gg.alertoverlay.app` (versión 2.7.8 / versionCode 38; paquete
  nuevo, instálalo como app nueva — no actualiza sobre el antiguo
  `gg.livepix.overlay`)
- **minSdk:** 26 (Android 8) · **targetSdk / compileSdk:** 34 / 35
- **URL:** la define el usuario en cada ventana (pestaña **Ventanas**); la app no
  trae ninguna URL predeterminada
- **Descargar el APK listo (no hace falta compilar):**
  [GitHub Releases — AlertOverlay-debug.apk](https://github.com/virusonline90-pixel/alert-overlay/releases/latest)
  (build local: `AlertOverlay-debug.apk`; SHA-256 `fec1b526f9c32fc7e028d36f78cf1f1525f739a423915631f15f28a5329e472a`)

> Lee también [`LIMITACOES.md`](LIMITACOES.md) y
> [`RELATORIO_TESTES.md`](RELATORIO_TESTES.md) (por ahora en portugués). En
> resumen: el APK se compiló y se verificó estructuralmente en este entorno, pero
> **no fue posible ejecutarlo en un dispositivo físico** durante el desarrollo.
> La compatibilidad con la app oficial de Twitch **no está comprobada** y depende
> de una prueba de transmisión realizada por ti (guía abajo).

---

## 1. Funciones implementadas

### Varias ventanas y URL propia
- Hasta **3 ventanas simultáneas** (cada una es un WebView propio), con **URL,
  nombre, tamaño, posición, opacidad, borde y estilo de alerta independientes**
  (guardados por ventana en DataStore).
- En la pestaña **Ventanas**: chips para seleccionar la ventana activa, botones
  **Añadir ventana** / **Eliminar ventana** y campo **URL de la ventana
  (http/https)** con **Aplicar URL y recargar**. La URL se valida (`http://` o
  `https://` con host); al cambiarla, la ventana recarga la nueva página.
- Cada ventana tiene su propia barra de controles compacta (arrastrar, recargar,
  cerrar) y se puede cerrar individualmente; cerrar la última detiene el
  servicio. La notificación y la pantalla Inicio muestran el estado consolidado.
- La alerta nativa de prueba se muestra en la **ventana seleccionada** en la
  pestaña Ventanas.
- HTTP en texto claro está habilitado (`usesCleartextTraffic=true`) para aceptar
  URLs http:// elegidas por el usuario; se sigue recomendando HTTPS.

### Widget (WebView transparente)
- **Importante:** la plantilla oficial del widget LivePix (tipo `notification`)
  solo dibuja la tarjeta cuando llega una alerta. Entre alertas la ventana queda
  transparente/vacía; es el comportamiento normal del widget, no un fallo. Usa
  **Probar alerta** para confirmar que la ventana funciona.
- La tarjeta del widget LivePix mide **600×130 CSS px**. Por eso la ventana nace
  en **600×172 dp** (cabe la tarjeta completa en horizontal). `dom_observer.js`
  solo aplica ajustes específicos de LivePix (`#app` y `fit` del contenedor
  `.livepix--widget--animation-container`) cuando el host es `livepix.gg`; en las
  demás URLs el script solo intenta dejar el fondo transparente y observar
  alertas.
- Al conectar, aparece durante 8 s el aviso "Conectado — esperando alertas".
- Sin barra de direcciones, pestañas, zoom ni controles de navegador; fondo
  transparente; JavaScript/DOM storage habilitados; audio liberado sin gesto del
  usuario (`mediaPlaybackRequiresUserGesture = false`); `allowFileAccess = false`.
- Navegación restringida al host de la URL configurada y sus subdominios
  (ignorando `www.`); cualquier otro enlace se bloquea dentro del overlay y se
  abre en el navegador externo. El bridge JS solo recibe eventos de páginas
  dentro del dominio configurado.
- Los errores SSL **no** se ignoran (el handler cancela la conexión).
- Tratamiento de errores de carga (red/HTTP/SSL/renderizador) con mensaje en la
  ventana y **reconexión automática con backoff** (2 s, 4 s, 8 s, 16 s, 32 s,
  60 s) y cuenta regresiva en la notificación y en la pantalla de inicio.
- Inyección de script (best-effort) en `assets/dom_observer.js`:
  1. intenta dejar transparente el fondo del documento;
  2. observa inserciones en el DOM para **detectar** alertas mostradas por el
     widget y alimentar la cola/historial de la app. No falsifica ni sustituye
     alertas reales.
- No se recogen datos personales; el historial de alertas y las capturas quedan
  solo en el almacenamiento privado de la app (`filesDir`).

### Ventana flotante (`WindowManager`)
- `TYPE_APPLICATION_OVERLAY` con:
  - `FLAG_NOT_FOCUSABLE` — nunca roba el foco/teclado del juego;
  - `FLAG_NOT_TOUCH_MODAL` — los toques fuera de la ventana van a la capa
    inferior;
  - `FLAG_HARDWARE_ACCELERATED`.
- Personalización: ancho, alto, opacidad, esquinas redondeadas, borde, margen,
  bloqueo de posición, mostrar/ocultar controles, mostrar/ocultar ventana y
  cerrar overlay.
- La ventana es **interactiva por defecto** (arrastrar, botones y el asa de
  redimensionar funcionan). Arrastra desde la barra superior; redimensiona con el
  asa de la esquina inferior derecha (respeta tamaño mínimo/máximo y márgenes).
  La posición y el tamaño se guardan automáticamente (DataStore) y se restauran
  al reabrir.
- Posicionamiento por coordenadas (X/Y en píxeles) y restauración de la posición
  predeterminada.

### Alertas
- Cola FIFO con límite configurable, botón **vaciar cola**, historial persistente
  (máx. 100 por defecto) con botón **borrar historial**.
- Botón **Probar alerta**: muestra una tarjeta nativa de prueba dentro del
  overlay (marcada como "ALERTA DE PRUEBA"; **no** es una alerta real de LivePix).
- Estilo configurable **por ventana** (fuente, **tamaño propio del mensaje**,
  colores, fondo, opacidad, relleno, espaciado, esquinas, mostrar
  nombre/importe/mensaje, tiempo de visualización, animación de entrada/salida,
  sonido y volumen) aplicado a las **alertas nativas de prueba/vista previa** y a
  la escala de la alerta real de esa ventana. La pestaña Alertas siempre edita la
  ventana seleccionada en la pestaña Ventanas.
- El control **"Tamaño de la alerta"** (pestaña Alertas, **10%–200%**) escala la
  tarjeta completa (textos, espaciados, relleno, esquinas) sin cambiar el tamaño
  de la ventana ni la barra de controles. En la tarjeta nativa de
  prueba/vista previa la escala es exacta; en las alertas reales la app mide el
  WebView con un ancho mínimo de 600 CSS px (la tarjeta nativa del widget), lo
  centra y escala el propio WebView (zoom visual estilo navegador), que captura
  todo lo que dibuja el widget, incluido el contenido en iframe. Al 100% la
  alerta ocupa el ancho de la ventana sin cortarse en los lados, incluso en
  ventanas menores de 600 dp; por debajo de 100% quedan márgenes transparentes a
  los lados. Por encima de 100% la alerta puede superar los límites de la ventana
  y cortarse; redimensiona la ventana si quieres verla más grande.
- El control **"Tamaño del mensaje"** (pestaña Alertas, **10%–200%**) cambia solo
  el texto del mensaje, sin modificar el tamaño de la ventana ni el
  nombre/importe. En alertas de prueba actúa sobre la tarjeta nativa; en alertas
  reales inyecta CSS en el widget (best-effort) para reducir/ampliar el texto del
  mensaje. La apariencia y el audio de las alertas **reales** los define el propio
  widget de LivePix — la app no puede reestilizar su contenido interno (ver
  `LIMITACOES.md`).

### Modo Juego (genérico, para cualquier juego)
- El Modo Juego es una configuración global (no altera tamaños/posiciones/estilos
  individuales de las ventanas): cuando está activo, todas las ventanas usan
  posicionamiento por esquina segura, modo pasivo, reducción de animaciones y la
  duración de alerta del juego. La pestaña **Ventanas** sigue editando la ventana
  seleccionada.
- Funciona con cualquier juego: no hay detección de paquete, presets ni
  referencias exclusivas de un título concreto. El usuario configura la esquina
  preferida y qué regiones genéricas de controles (minimapa/esquina superior
  izquierda, botones de acción/inferior derecha, joystick/inferior izquierda,
  franja superior) deben evitarse.
- "Mostrar overlay solo durante alertas": la ventana se colapsa (1×1 px,
  invisible, no tocable, el WebView sigue cargado) y aparece solo cuando hay una
  alerta.
- Modo pasivo (`FLAG_NOT_TOUCHABLE`) en el juego: los toques atraviesan la
  ventana y van al juego; en ese estado los controles quedan ocultos y el control
  se hace desde la app o la notificación.
- Posicionamiento seguro: la app prueba la esquina preferida y, si choca con una
  región prohibida activa, elige la siguiente esquina libre (`SafeAreaManager`).
- Duración propia de las alertas en el juego y opción de reducir animaciones para
  ahorrar CPU/GPU.

### Actualización obligatoria interna
- Al abrir (o al volver a la app después de 1 h), la app consulta la última
  release pública en GitHub (`releases/latest`) por HTTPS. Si hay una versión más
  nueva que la instalada, muestra un diálogo **no cancelable** de actualización
  obligatoria, que bloquea el uso de la app.
- El APK se **descarga dentro de la propia app** (con barra de progreso y
  verificación SHA-256 cuando la release informa el digest) y se guarda en la
  caché privada. La app nunca abre GitHub ni el navegador para actualizar.
- Si Android todavía no permite "instalar apps desconocidas" para Alert Overlay,
  el diálogo lo explica y ofrece el atajo de permiso; al volver, el instalador
  del sistema se abre automáticamente. La confirmación final se hace en la
  pantalla estándar de Android (una acción exigida por el sistema).
- Sin internet o si la API falla, la app abre normalmente y lo intenta de nuevo
  más tarde; la comprobación no interfiere con el uso sin conexión.

### Diagnóstico de captura y Twitch
- `CaptureDiagnosticService` (FGS `mediaProjection`, consentimiento explícito
  mediante `createScreenCaptureIntent` en cada prueba):
  1. oculta el overlay y captura el fotograma A;
  2. muestra el overlay y captura el fotograma B;
  3. compara los píxeles dentro del área del overlay frente a fuera de ella.
- El resultado se guarda en `filesDir/captures/` (PNG + informe `.txt`) y se
  muestra en la pantalla **Sistema**, con un botón para copiar el informe.
- La prueba responde **solo** si la proyección de pantalla del propio Android
  incluye la ventana `SYSTEM_ALERT_WINDOW`. **No** accede ni evalúa la app de
  Twitch.
- **Transmisión RTMP (`TwitchStreamService`)**: FGS `mediaProjection|microphone`,
  codificador `GenericStream` (RootEncoder) + `ScreenSource` + `MixAudioSource`.
  Usa la stream key introducida por el usuario y muestra el estado (preparando,
  en vivo, error) en la pantalla Sistema y en la notificación. La captura requiere
  consentimiento de Android por sesión; las apps con `FLAG_SECURE`/DRM se ven en
  negro.

### Idiomas de la interfaz
- Interfaz disponible en **Portugués (Brasil)** (predeterminado), **English** y
  **Español**, con la opción **Seguir el sistema** en **Sistema → Idioma de la
  app**. La elección se guarda y se aplica al momento (la Activity se recrea),
  sin reiniciar la app.
- Todos los textos visibles de la app salen de recursos Android (`res/values`,
  `res/values-en`, `res/values-es`): pestañas, pantallas, botones, avisos, toasts,
  diálogos, estados de la notificación, errores de carga/SSL/red del widget,
  informe y veredictos del diagnóstico de captura y el diálogo de actualización
  obligatoria.
- La barra de navegación inferior, los nombres predeterminados de las ventanas
  ("Janela 1" / "Window 1" / "Ventana 1") y las etiquetas de las áreas del Modo
  Juego también se traducen; los nombres personalizados de ventanas se conservan.
  La traducción se aplica a la interfaz de la app, no al contenido cargado de
  cada sitio/URL. `locales_config.xml` declara pt-BR, en y es para el selector de
  idioma por app de Android 13+.

### Interfaz
- Tema oscuro con detalles morado/azul, Material 3, esquinas redondeadas,
  navegación inferior con 5 pantallas: **Inicio**, **Ventanas**, **Alertas**,
  **Juego**, **Sistema**.
- Barra de la ventana: arrastrar `⠿`, **modo mover `✥`** (botón pequeño que
  activa una capa de arrastre en toda la ventana para reposicionarla desde
  cualquier punto), recargar `⟳` y cerrar `✕`.
- Pantalla Inicio: estado del overlay, estado del widget/conexión, modo activo
  (Normal/Juego) y pasivo, activar/desactivar, mostrar/ocultar, recargar, probar
  alerta y atajo al Modo Juego.
- Pantalla Sistema: permisos (superposición, notificaciones, optimización de
  batería), inicio automático al encender, diagnóstico de captura, estado de
  Twitch instalado, información de la app y consejos para ahorrar recursos.

---

## 2. Arquitectura

```
app/src/main/java/gg/alertoverlay/app/
  AlertOverlayApp.kt            Application (inicializa DataStore/AlertCenter)
  MainActivity.kt               Activity única + BottomNavigationView
  BootReceiver.kt               Inicio automático opcional (BOOT_COMPLETED)
  storage/
    AppSettings.kt              Modelos + JSON manual (org.json); ventanas, URL y estilos por ventana
    SettingsRepository.kt       DataStore Preferences (documento JSON versionado)
  overlay/
    OverlayController.kt        StateFlow de estado + OverlayCommands (Intents)
    OverlayService.kt           FGS specialUse; orquesta hasta 3 ventanas, URLs, cola, notificación
    OverlayWindowManager.kt     WindowManager por ventana, flags, layout, arrastrar/redimensionar
  web/
    WidgetWebView.kt            WebView transparente por ventana, URL configurable + backoff de reconexión
    WidgetWebClient.kt          Restricción al host configurado, errores, inyección de script
    AlertJsBridge.kt            @JavascriptInterface -> AlertEvent (sanitizado)
  alerts/
    AlertEvent.kt / AlertCenter.kt  Modelo, historial persistente, cola, presenter
    AlertPresenter.kt           Visualización secuencial, animaciones, mostrar/ocultar en Modo Juego
    AlertCardFactory.kt         Tarjeta nativa (prueba/vista previa)
    AlertSound.kt               Sonido corto de prueba (SoundPool + res/raw/alert_preview.wav)
  gaming/
    SafeAreaManager.kt          Esquina segura / regiones prohibidas genéricas
  capture/
    CaptureDiagnosticService.kt FGS mediaProjection + ImageReader + VirtualDisplay
    CaptureAnalyzer.kt          Diff de fotogramas por región
    CaptureReport.kt            Informe/veredicto
  ui/
    MainViewModel.kt            MVVM (StateFlows derivados de DataStore/Controlador)
    HomeFragment.kt / WindowSettingsFragment.kt / AlertSettingsFragment.kt
    GamingModeFragment.kt / SystemFragment.kt / AlertHistoryAdapter.kt
  util/
    Ui.kt (dp/px, tamaño de pantalla) / Permissions.kt / WindowGeometry.kt (clamp en pantalla)
    Localization.kt             idioma guardado (AppCompat), contexto localizado y nombres predeterminados de ventana
app/src/main/assets/dom_observer.js
app/src/main/res/              layouts, tema Material 3, iconos vectoriales, menú
app/src/main/res/values*/       strings.xml en pt (predeterminado), en y es; locales_config.xml (pt-BR, en, es)
```

- Kotlin + AndroidX + Material 3 + ConstraintLayout + RecyclerView +
  Lifecycle/ViewModel + DataStore Preferences + Coroutines. Sin bibliotecas
  innecesarias.
- Permisos: `INTERNET`, `ACCESS_NETWORK_STATE`, `SYSTEM_ALERT_WINDOW`,
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`,
  `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `POST_NOTIFICATIONS`,
  `RECEIVE_BOOT_COMPLETED`. No usa root, ADB, accesibilidad, ubicación, cámara,
  micrófono ni contactos.

---

## 3. Cómo compilar

> El wrapper de Gradle 8.9 ya está incluido (`gradlew`, `gradlew.bat` y `gradle/wrapper/`).

### Opción A — Android Studio (recomendado)
1. Abre la carpeta `LivePixOverlay` en Android Studio (Ladybug/2024.2+; AGP
   8.7.3, Kotlin 2.0.21, Gradle 8.9 mediante wrapper).
2. Acepta la descarga del Android SDK 35 / build-tools.
3. `Build > Build Bundle(s)/APK(s) > Build APK(s)` o `./gradlew assembleDebug`
   (en Windows `gradlew.bat assembleDebug`).
4. El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.

### Opción B — Script manual en Termux (así se generó el APK entregado)
El entorno de desarrollo era un Infinix X6531 (Android 14, arm64) con Termux,
sin Android SDK x86_64. El script usa las herramientas nativas de Termux:

```bash
pkg install openjdk-17 gradle kotlin aapt2 d8 apksigner zip unzip python
mkdir -p ~/sdk && cd ~/sdk
curl -L -o platform-35.zip https://dl.google.com/android/repository/platform-35_r02.zip
unzip -q platform-35.zip -d .
cd ~/LivePixOverlay
./scripts/build-apk.sh            # genera AlertOverlay-debug.apk
# Variables opcionales: ANDROID_JAR=... KOTLIN_LIB=...
```
El script: resuelve las dependencias Android mediante Gradle (`tools/deps`,
proyecto auxiliar que descarga AARs/JARs de Google Maven/Maven Central), compila
recursos con `aapt2` (incluidos los recursos de las AARs), compila `R.java` y el
código Kotlin, genera el DEX con `d8`, empaqueta y firma con `apksigner` usando su
propio keystore de debug (`debug.keystore`, contraseña `android`, alias
`androiddebugkey`).

Para que el inicio de sesión y la stream key automática funcionen, configura el
backend Supabase y la app de Twitch Developer según [`AUTH_SETUP.md`](AUTH_SETUP.md)
y define `SUPABASE_URL`, `SUPABASE_ANON_KEY` y `TWITCH_CLIENT_ID` antes de compilar
(el script genera `BuildConfig.java` con esos valores). Sin ellas el APK compila,
pero abre la pantalla de "servidor no configurado" y no obtiene la stream key.

---

## 4. Instalación y primer uso

1. Copia el APK al dispositivo e instálalo (permite "instalar apps desconocidas"
   para el gestor de archivos). Requiere Android 8.0+.
2. Abre **Alert Overlay** (instálalo como app nueva; el paquete cambió a
   `gg.alertoverlay.app`). En la pantalla inicial, toca **Iniciar sesión con
   Twitch** y autoriza en la página oficial de Twitch; la app solo se abre tras
   validar la sesión (consulta [`AUTH_SETUP.md`](AUTH_SETUP.md)).
3. Pestaña **Sistema** → **Conceder superposición** (Android abre "Mostrar sobre
   otras apps" → permite). Concede también notificaciones (Android 13+).
   Opcional: desactiva la optimización de batería para la app y activa "Iniciar
   overlay al encender el dispositivo".
4. Pestaña **Inicio** → **Activar overlay**. Aparece la notificación persistente
   "Alert Overlay — Activo"; la ventana flotante carga la URL que definiste en la
   pestaña **Ventanas**. Sin URL definida, muestra el aviso para configurar la
   dirección.
5. Pestaña **Ventanas**: elige la ventana en los chips, edita la **URL**
   (cualquier http/https), añade hasta 3 ventanas y ajusta el tamaño/posición/
   apariencia de cada una. Toca **Probar alerta** en la pestaña **Inicio** o
   **Alertas** para confirmar que la ventana seleccionada y la tarjeta de prueba
   aparecen.
6. Para jugar: pestaña **Juego** → activa **Modo Juego**, elige la esquina
   preferida y las regiones de controles que quieras evitar. Funciona con
   cualquier juego. Inicia el juego y, si vas a transmitir, la transmisión en la
   app oficial de Twitch.

---

## 5. Transmisión a Twitch

Alert Overlay transmite la pantalla a Twitch por RTMP por sí mismo, sin depender de
la app oficial de Twitch.

1. Inicia sesión con tu cuenta de Twitch en la pantalla inicial de la app (obligatorio).
2. Abre **Sistema** → tarjeta **Transmisión a Twitch**.
3. La **stream key** se obtiene automáticamente de la cuenta conectada (API Helix de
   Twitch, ámbito `channel:read:stream_key`) y se rellena en el campo; el botón
   **Obtener stream key de la cuenta** repite la búsqueda cuando quieras. Si el campo
   está vacío al tocar **Iniciar transmisión**, la app busca la clave antes de
   conectar.
   * Alternativa manual: pega la stream key (Twitch → Panel del creador →
     Configuración → Transmisión). En ambos casos queda guardada solo en este
     dispositivo (preferencias privadas) y no entra en el backup/exportación.
4. Elige la **calidad** (480p/720p/1080p) y el **audio** (micrófono, interno o
   ambos). El audio interno/mixto requiere Android 10+; en versiones anteriores la
   app avisa y usa el micrófono.
5. Toca **Iniciar transmisión**, acepta la captura de pantalla de Android y el
   permiso de micrófono. El botón pasa a **Detener transmisión** y la notificación
   muestra el estado.
6. Abre tu directo en otro dispositivo para comprobarlo.

Limitaciones: el token de Twitch dura unas 4 h; si expira, cierra sesión y vuelve a
entrar para obtener una nueva stream key (la clave ya guardada sigue funcionando).
El ámbito `channel:read:stream_key` debe autorizarse al iniciar sesión. Las
apps/juegos con `FLAG_SECURE` o DRM se ven en negro en la transmisión; Android pide
consentimiento de captura en cada sesión; el micrófono es obligatorio cuando el
audio está activado. El diagnóstico de captura sigue disponible para comprobar si el
overlay entra en la proyección del sistema.

## 6. Pruebas realizadas

Consulta [`RELATORIO_TESTES.md`](RELATORIO_TESTES.md) (en portugués). En resumen:
- Compilación completa validada (aapt2 compile/link, javac, kotlinc, d8,
  apksigner).
- `aapt2 dump badging` y `apksigner verify` ejecutados sobre el APK final.
- Las pruebas en dispositivo (apertura, widget, Modo Juego, transmisión en
  Twitch) **no pudieron ejecutarse** en este entorno y se describen como guía de
  validación manual en el informe.

## 7. Código abierto y contribución
- Licencia **MIT** (ver [`LICENSE`](LICENSE)) — usa, modifica, distribuye y
  contribuye libremente, manteniendo el aviso de copyright.
- Guía de contribución en [`CONTRIBUTING.md`](CONTRIBUTING.md).
- El workflow `.github/workflows/android.yml` compila el APK de debug en GitHub
  Actions en cada push/PR a `main`.
- Para publicar en GitHub:
  ```bash
  git init -b main
  git add .
  git commit -m "Initial commit: Alert Overlay"
  git remote add origin https://github.com/TU_USUARIO/alert-overlay.git
  git push -u origin main
  ```
- **Nunca** subas `debug.keystore`, `*.jks`, `*.apk`, `local.properties`,
  `build/` ni `tools/deps/out/` — `.gitignore` ya los excluye. Para las
  releases, genera tu propio keystore y guárdalo fuera del repositorio.

## 8. Privacidad y seguridad

- Se aplicaron ajustes en la seguridad a la app y al backend; no se divulgan detalles.
- Sin recolección de datos, sin analytics, sin root/ADB/accesibilidad.
- El historial de alertas y las capturas de diagnóstico quedan en el `filesDir` de la app.
- **Cuenta:** el inicio de sesión usa Supabase Auth con el proveedor Twitch; la contraseña nunca pasa por la app. La sesión y los tokens quedan fuera del backup/exportación y se borran al cerrar sesión.
- **Stream key:** no entra en el backup/exportación ni en logs.
- **Importar/exportar:** el JSON de ajustes no incluye contraseñas, sesión, tokens ni stream key.
