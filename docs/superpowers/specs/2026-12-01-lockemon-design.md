# Lockemon: documento de diseño

Fecha: 2026-12-01. Estado: aprobado el 2026-12-01.

## 1. Qué es y por qué

Lockemon es una app Android para jugar lockes de Pokémon (Nuzlocke y variantes) en grupo con amigos. Es la versión en app de lo que hace PokeLocke en la web (pokelocke.com): una sala donde cada jugador ve en directo el progreso de los demás, con recompensas, castigos, combates y torneos entre ellos.

El grupo quiere que todo viva en el móvil: jugar, ver al resto, recibir premios y combatir, sin depender de un launcher de Windows.

Es para un grupo privado de amigos. Se instala por APK, sin Google Play, y el servidor corre en un VPS propio sin coste añadido.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Sala compartida: progreso de cada jugador leído de su partida guardada (equipo, cajas, mochila, medallas, bajas), visible en directo para el resto.
- Recompensas configurables: un único sistema de logros que dan recompensas (ruleta tras cada gimnasio, huevo o Pokémon aleatorio cada N logros, tienda con monedas).
- Edición de partidas por el admin: dar o quitar Pokémon y objetos, cambiar niveles. Llega a la partida del jugador sin que este la toque.
- Randomizer con semilla común: cada jugador parchea su propia ROM en el móvil y a todos les sale el mismo juego.
- Combates y torneos en un servidor de Showdown propio, con reglas editables, cuadro, resultados y combates en directo para mirar.
- Emulador integrado en la app y, como opción, emulador externo, avisando de lo que se pierde.

**No objetivos (por ahora)**
- iOS.
- Juegos de DS y 3DS: van después. La primera versión es GBA, empezando por Pokémon Esmeralda. La arquitectura deja sitio para otras generaciones (lector de partida, parcheador de ROM y núcleo de emulador por generación).
- Monetización de cualquier tipo (anuncios, pagos, suscripciones).
- Integración con Twitch, overlays de OBS, wiki o Pokédex.

**Antiobjetivos (si pasa esto, ha fracasado aunque funcione)**
- Que una edición del admin o una recompensa pise o corrompa la partida de alguien.
- Que la app suba, aloje o comparta ROMs. Cada jugador aporta la suya; solo viaja la semilla.
- Que el servidor necesite servicios de pago.
- Que la interfaz parezca un panel web genérico en vez del diario de entrenador elegido.

## 3. Restricciones

- **Plataforma:** Android, instalación por APK.
- **Servidor:** todo autoalojado en un VPS con Docker Compose. Hoy no hay VPS disponible, así que el mismo Compose se usa en local para desarrollar y se despliega tal cual cuando lo haya.
- **Repo:** privado en github.com/daespasa/lockemon, con la cuenta personal configurada solo en ese repo.
- **ROMs y partidas:** nunca entran al repo ni al servidor como ROM. Las partidas sí se copian al servidor como respaldo y para que el admin pueda editarlas.
- **Diseño:** «Diario de entrenador». La referencia es el prototipo `prototipos/B-Diario.dc.html` y los tokens de `DESIGN.md`. Pixelarticons (MIT) para los iconos de la interfaz, medallas pixel propias en el mapa y **sprites originales del juego** para Pokémon y objetos (sección 5.6). Las fichas de color por tipo del prototipo eran provisionales.
- **ROM base:** Pokémon Esmeralda en español (código de juego `BPES`). La sala guarda el hash de la ROM esperada y la app rechaza cualquier otra. Más adelante se admitirá la versión inglesa (`BPEE`). Por eso el lector de partida, el parcheador y las tablas de textos se escriben por versión de juego, no fijados a la española. La tabla de caracteres Gen 3 debe cubrir ñ, tildes, ¿ y ¡.
- **Fluidez como prioridad:** la app tiene que ser lo más fluida posible en Android (sección 5.5).
- **Licencias:** mGBA (MPL-2.0), LibretroDroid (Apache-2.0), PocketBase (MIT), Pokémon Showdown (MIT). Universal Pokémon Randomizer ZX es GPL-3: si se incorpora su código, la app pasa a ser GPL-3. Al ser un repo privado repartido entre amigos que tienen acceso al código, no supone un problema.

## 4. Enfoques considerados

**Dónde corre el juego**
- *Emulador integrado* (elegido como modo por defecto). La app controla la partida, así que puede leer el progreso en directo, aplicar ediciones sin riesgo y bloquear trucos. Es la parte más difícil de construir.
- *Emulador externo* (elegido como opción). Más sencillo para quien ya tiene su emulador, pero las ediciones solo se aplican con el juego cerrado y la sala no puede comprobar trucos. Se ofrece con un aviso y queda marcado en el perfil.
- La primera propuesta era elegir solo uno de los dos. El usuario prefirió ofrecer ambos.

**Servidor**
- *PocketBase* (elegido): un único binario de unos 50 MB de RAM con cuentas, base de datos SQLite, suscripciones en tiempo real, almacenamiento de ficheros, panel de administración y lógica en hooks de JavaScript. Es gratis y cabe en cualquier VPS.
- *Supabase autoalojado*: completo, pero son unos diez servicios y pide 2–4 GB de RAM. Es demasiado para un grupo de amigos.
- *Backend propio en Ktor o Node*: todo a medida, pero obliga a escribir cuentas, tiempo real y almacenamiento que PocketBase ya trae.

**App**
- *Kotlin con Jetpack Compose* (elegido): lo más directo para integrar un emulador nativo y reutilizar código Java del randomizer.
- *Flutter o React Native*: descartados. Solo hay Android, y el emulador y el randomizer encajan mejor en nativo.

## 5. Arquitectura

```
Móvil (Kotlin + Compose)                       VPS (Docker Compose)
┌──────────────────────────────┐              ┌───────────────────────────┐
│ UI «Diario»                  │   HTTPS/SSE  │ Caddy (HTTPS)             │
│ Emulador: LibretroDroid+mGBA │◄────────────►│ PocketBase (+ pb_hooks)   │
│ Lector/editor de partida Gen3│              │  datos, cuentas, ficheros │
│ Parcheador ROM (randomizer)  │   WebView    │ Pokémon Showdown servidor │
│ Cliente PocketBase           │◄────────────►│ Cliente Showdown estático │
└──────────────────────────────┘              └───────────────────────────┘
```

### 5.1 App Android
- **UI:** Compose, siguiendo `DESIGN.md`. Navegación por marcapáginas: Diario, Partida, Premios, Torneos y Admin (Admin solo para admins de la sala).
- **Emulador integrado:** LibretroDroid con el núcleo mGBA para Android. Pantalla de juego con controles táctiles y soporte de mando. La SRAM de la partida vive en el almacenamiento privado de la app. Trucos desactivados.
- **Lector de partida Gen3:** analiza la SRAM de 128 KB: dos ranuras alternas, secciones con suma de comprobación, datos de Pokémon cifrados (XOR con la personalidad y el ID de entrenador, y bloques ordenados según PID % 24). Extrae equipo, cajas, mochila, medallas, dinero, ubicación, capturas y tiempo de juego.
- **Editor de partida Gen3:** aplica operaciones (dar o quitar objeto, dar Pokémon, cambiar nivel), recalcula las sumas de comprobación y escribe en la ranura activa. Antes de escribir guarda una copia de la partida.
- **Detección de bajas:** un Pokémon que estaba en el equipo y pasa a tener 0 PS, desaparece del equipo o se mueve a la caja marcada como cementerio cuenta como baja. La regla exacta se fija en el plan.
- **Parcheador de ROM:** recibe la configuración del randomizer y la semilla de la sala y genera la ROM randomizada a partir de la ROM original del jugador, sin modificar el original. Comprueba el hash de la ROM base para que todos partan de la misma versión.
- **Exportar a Showdown:** convierte el equipo leído en texto de Showdown con especie, objeto, habilidad, naturaleza, IV, EV, nivel y movimientos.

### 5.2 Cuándo se aplican las ediciones (importante)
Cuando el juego guarda, vuelca a la SRAM lo que tiene en memoria. Por eso, si una edición se escribe en la SRAM con el juego en marcha, se pierde en el siguiente guardado. Regla:
- **Integrado:** las ediciones pendientes se aplican al **arrancar el juego**, antes de cargar la partida. Si llegan mientras juegas, la app muestra «Tienes recompensas pendientes. Guarda y reinicia para recibirlas» con un botón que reinicia el juego tras guardar.
- **Externo:** la app aplica las ediciones al `.sav` solo cuando el jugador confirma que el emulador está cerrado. Después le pide que vuelva a abrir el juego.
- En ambos casos, después de aplicar una edición la app vuelve a leer la partida y confirma al servidor que se ha aplicado.

En el prototipo esto aparece como «se aplica al guardar». En la app el texto debe decir «se aplica al reiniciar el juego».

### 5.3 Modo emulador externo
- El jugador elige una carpeta con el permiso de almacenamiento de Android (SAF) y el `.sav`.
- La app lee el `.sav` al abrirse, al volver a primer plano y con un botón «Sincronizar».
- Antes de activar el modo se muestra un aviso con lo que se pierde:
  - el progreso solo se actualiza cuando sincronizas;
  - las ediciones solo entran con el juego cerrado y, si no lo está, se pueden perder;
  - la sala no puede comprobar trucos y tu perfil se marca como «emulador externo».
- El randomizer genera la ROM parcheada y la guarda en la carpeta elegida para usarla con el emulador externo.

### 5.4 Servidor
- **PocketBase** con colecciones (orientativo; el modelo final se fija en el plan):
  - `users`: cuenta, nombre, color.
  - `rooms`: nombre, juego base y hash de ROM, reglas, configuración de recompensas y ruleta, opciones y semilla del randomizer, admins.
  - `members`: usuario en sala, modo de emulador, monedas, contadores de logros.
  - `snapshots`: última lectura de la partida de cada miembro como JSON, más el fichero `.sav` de respaldo.
  - `events`: la actividad del grupo (medalla, baja, captura, huevo, ruleta, combate).
  - `pending_edits`: operaciones sobre la partida de un miembro, con estado pendiente, aplicada o fallida.
  - `tournaments` y `matches`: reglas, inscritos, cuadro, resultados y enlace al combate.
- **Lógica en `pb_hooks`:** la ruleta y los sorteos se tiran en el servidor, no en el móvil, para que nadie haga trampa. Al llegar una snapshot nueva, el servidor compara con la anterior, genera eventos y evalúa logros y recompensas.
- **Tiempo real:** la app se suscribe a `events`, `snapshots` y `pending_edits` de su sala.
- **Showdown:** servidor propio de Pokémon Showdown. Cada torneo genera un formato propio de Gen 3 con sus reglas (nivel máximo, cláusulas, baneos), para que el servidor las haga cumplir. La app juega y muestra los combates de forma nativa (sección 5.5). El cliente web, servido por Caddy, es solo respaldo. El resultado vuelve a PocketBase; el mecanismo (plugin de Showdown o lectura de registros) lo decide quien lo construya.
- **Despliegue:** `deploy/docker-compose.yml` con Caddy, PocketBase, Showdown y el cliente de Showdown, más un `.env` de ejemplo y un README de despliegue. En local se arranca igual, usando `localhost` y la IP de la red local para el móvil.

### 5.5 Fluidez
- **Nativo de principio a fin:** Kotlin con Jetpack Compose. Nada de frameworks multiplataforma ni pantallas web dentro de la app.
- **Emulador:** el núcleo mGBA en C dibuja con OpenGL ES en su propia superficie, a 60 fps, con el audio en su propio hilo. La UI de Compose no se redibuja mientras juegas; los controles táctiles van en una capa aparte.
- **Combates de Showdown nativos:** en lugar de una WebView, la app habla el protocolo de texto de Showdown por WebSocket y dibuja el combate en Compose, tanto para jugar como para mirar. El cliente web de Showdown queda en el servidor solo como respaldo y para depurar.
- **Trabajo fuera del hilo principal:** leer y editar la partida, parchear la ROM, red y base de datos local van en corrutinas sobre `Dispatchers.Default` o `Dispatchers.IO`.
- **Arranque y desplazamiento:** perfiles de referencia (Baseline Profiles) generados con Macrobenchmark, R8 en modo completo y listas perezosas con claves estables.
- **Pantallas de alta frecuencia:** animaciones con las APIs de Compose, que van a la tasa del dispositivo (90 o 120 Hz). Se respeta la opción de reducir animaciones.
- **Caché local:** Room guarda la última snapshot de la sala y la actividad, así que la app pinta al instante y luego actualiza desde PocketBase en tiempo real.
- **Objetivo medible:** cero fotogramas perdidos al desplazar el Diario en un móvil de gama media, y arranque en frío por debajo de 1 s. Se mide con Macrobenchmark en la fase 1.

### 5.6 Datos y gráficos del juego
El grupo quiere la iconografía y la información originales: sprites de cada Pokémon y de cada objeto, y la ficha de cada Pokémon tal como es en cada juego.

- **Datos por juego:** de PokeAPI (pokeapi.co): especies, estadísticas, tipos, habilidades, movimientos aprendibles, objetos y localizaciones, filtrados por grupo de versiones (Esmeralda primero; Rojo Fuego y Verde Hoja después). Nombres y textos en español cuando PokeAPI los tenga.
- **Efecto en combate en español:** de WikiDex (CC BY-SA 3.0). Cada ficha enlaza a su página de origen.
- **Sprites de Pokémon:** los de la propia generación (Esmeralda: frontal, trasero, variocolor e icono de caja) desde PokeAPI/sprites. Los de Showdown para el cliente de combate.
- **Iconos de objetos:** los sprites de objetos de PokeAPI/sprites.
- **Retratos de entrenador:** los de Showdown, como foto de perfil.
- **Todo dentro de la app, sin descargas en uso:** un script del repo (`tools/assets/`) descarga y procesa los datos y sprites de las versiones soportadas y los empaqueta en el APK (base de datos SQLite de solo lectura y sprites en WebP sin pérdida, escalados con vecino más cercano para que el píxel se vea nítido). Así la app no depende de servicios externos y pinta al instante. Una generación de sprites ocupa pocos MB.
- **Pantalla de créditos:** en Ajustes, con PokeAPI, PokeAPI/sprites, WikiDex (con su licencia), Pokémon Showdown/Smogon y Pixelarticons. Si se usa, también Universal Pokémon Randomizer.
- **Propiedad intelectual (decisión del 2026-12-02):** la app se publicará al público cuando esté completa. Se mantienen los sprites y datos de la comunidad dentro del APK, como hace PokeLocke, asumiendo el riesgo de una retirada. Condiciones: crédito visible a cada fuente (pantalla de créditos y repositorio), aviso de que Pokémon y sus gráficos pertenecen a Nintendo, Game Freak y The Pokémon Company, y declaración de que el proyecto es un fan-made sin ánimo de lucro: sin anuncios, sin pagos y sin venta. La app nunca incluye ni descarga ROMs.

## 6. Fases

Cada fase se puede usar por sí sola.

1. **Base y sala en vivo (integrado):**
   - cuentas, crear o unirse a una sala;
   - cargar tu ROM y jugar con el emulador integrado;
   - lectura de la partida al guardar y subida de la snapshot;
   - paquete de datos y sprites de Esmeralda (sección 5.6) y pantalla de créditos;
   - Diario con mapa y actividad, Partida con equipo, cajas, mochila y bajas, con sprites originales;
   - exportar a Showdown;
   - Compose local.
2. **Recompensas y edición:** logros, ruleta en servidor, huevos y Pokémon aleatorio, monedas, editor de partida, pendientes y aplicación al reiniciar, panel de admin.
3. **Emulador externo:** SAF, sincronización, avisos y marca en el perfil.
4. **Randomizer:** opciones y semilla en la sala, parcheo local, comprobación del hash.
5. **Combates y torneos:** Showdown propio, formatos por torneo, inscripción, cuadro, cliente de combate nativo para jugar y mirar en directo, y resultados.

## 7. Decisiones tomadas por mí (para revisar)

- Los combates de Showdown se juegan y se miran con un cliente nativo en lugar de una WebView, por fluidez. Es más trabajo en la fase 5.
- La sala de la primera versión es solo de Pokémon Esmeralda. Rojo Fuego y Verde Hoja comparten formato de partida y se añaden después con poco coste.
- El tope de nivel es el nivel del as del próximo líder (15, 19, 24, 29, 31, 33, 42, 46), configurable por sala.
- Las cuentas son con correo y contraseña de PocketBase; no hay inicio de sesión con Google.
- Las partidas se suben al servidor como respaldo en cada guardado, con historial de las últimas 10.
- Un usuario puede estar en varias salas. Quien crea la sala es su admin y puede nombrar a otros admins.
- Monedas y tienda: se ganan por logros (medalla, victoria en duelo o torneo, tramo sin bajas). El admin define el catálogo y los precios. Por defecto la tienda trae Poción, Caramelo raro, Revivir y huevo misterioso.
- Mientras no haya VPS, el servidor corre en el ordenador de desarrollo. El móvil se conecta por la red local. Para probar con amigos fuera de casa se puede usar un túnel gratuito (Cloudflare Tunnel o Tailscale) sin cambiar nada del Compose.

## 8. Lo que queda a quien lo construya

- Usar el núcleo de Universal Pokémon Randomizer ZX directamente o escribir un randomizer Gen 3 propio con las opciones del prototipo. Antes hay que probar si su código Java depende de AWT o Swing y no funciona en Android.
- Cómo devuelve Showdown los resultados a PocketBase.
- Esquema exacto de colecciones y reglas de acceso de PocketBase.
- Cómo detectar el momento de guardado en el emulador integrado: comparar la SRAM periódicamente o engancharse a la escritura.
- Mapeado de controles táctiles y de mandos.
