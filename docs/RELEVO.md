# Relevo de la fase 1

Rama de integración local `fase-1`. El [plan de implementación](superpowers/plans/2026-12-01-fase-1-sala-en-vivo.md) contiene las interfaces, el orden y los criterios de aceptación.

| Tareas | Estado | Evidencia |
| --- | --- | --- |
| 1–8 | Implementadas y revisadas | Toolchain Android, lector de Esmeralda, exportación Showdown, datos y sprites, esquema y reglas de PocketBase. Última corrección de esta serie en `2424ad8`. |
| 9 | Implementada y revisada | `5810ed3`…`4e20cdc` más la corrección de Codex `8d6fe38`. Exige resumen, valida antes de guardar, `addMember` compartido. Ronda final: nueva base al cambiar de partida o con `reset_baseline`, Guardería y límites de peticiones. 29 pruebas del servidor correctas. |
| 10 | Implementada y revisada | Caché recuperable si no decodifica, reconexión SSE con espera que se reinicia y lectura de 6 min (PocketBase corta a los 5 min sin mensajes), red fuera del hilo principal, renovación de sesión. |
| 11 | Implementada y revisada | Botones del sistema de diseño (44 dp, verbo y objeto), `InkIconButton`, iconos Pixelarticons. |
| 12 | Implementada, revisada y probada en móvil | Mando físico, núcleo mGBA con SHA-256 fijado, sin re-subir al abrir, SRAM estable guardada siempre. En CPH2797: el juego arranca, guarda (SRAM de 131072 bytes) y vuelve a cargar la partida al reabrirlo. |
| 13 | Implementada y revisada | 409 visible para el jugador; el trabajo reintenta si la sesión falta o caduca. |
| 14 | Implementada, revisada y aceptada en móvil | En CPH2797: registro, sala creada con la ROM BPES, unión por código, Diario en directo. Partida real subida 0,6 s después de guardar (Torchic nv 5 leído bien). Captura de Zigzagoon: guardado 00:44:20,42 → evento en el servidor 00:44:20,93 → visto por el otro jugador 0,5 s después (menos de 1,5 s en total). Falta repetir con una medalla. |
| 15 | Hecha | Arranque en frío 254 ms (objetivo < 1000) y P90 de frameOverrunMs −6,1 ms (objetivo < 0) en CPH2797 con R8. Ver [rendimiento](perf/fase-1.md). |

## Estado · 2 de diciembre de 2026

Las tareas 1–15 están implementadas y revisadas, incluida la revisión final de la rama y su ronda de arreglos. Suites: core-gen3 47 (1 omitida sin partida real), app 38, servidor 29.

Pendiente antes de dar el APK a amigos:

1. Comprobar el evento de medalla en otro cliente al ganar el primer gimnasio (la captura ya llega en menos de 1,5 s).
2. Investigar un cierre de la pantalla de juego sin error durante la prueba en móvil (el proceso siguió vivo y la app volvió al Diario). Posible causa: el giro o el modo oscuro recreaban la actividad. Desde ahora `MainActivity` declara `configChanges` y no se recrea (prueba `MainActivityTest`). Falta confirmarlo en el móvil girándolo en plena partida.
3. ~~Copia antes de sobrescribir un `.sav` legible con una SRAM ilegible.~~ Hecho en `c4edda2`/`e40e57e`: `keepReadableBackup` guarda `<nombre>.sav.prev` (`.bak` lo usa `AtomicFile`), con 4 pruebas en `SaveWatcherTest`.
4. HTTPS o firma para la variante `release` (hoy solo la debug habla HTTP con el servidor local).

## Identidad GBA y marca · 2 de diciembre de 2026

[Plan de identidad GBA](superpowers/plans/2026-12-02-identidad-gba.md): tareas 1–7 implementadas (`ebd78e3`…`31a1563`): componentes GBA, título, bienvenida del profesor, Mis salas, OPCIONES, créditos, transiciones, Diario y marco de consola. Tarea 8 a medias: recorrido en el móvil de título, bienvenida (registro nuevo, error de red con reintento e inicio de sesión), Mis salas, OPCIONES y créditos; macrobenchmark repetido (305 ms y −4,6 ms, ver [rendimiento](perf/fase-1.md)). Arreglado durante el recorrido: tilde aguda que se leía como circunflejo bajo la sombra (fuente retocada con `tools/assets/fix_emerald_acute.py`) y barra de estado blanca sobre las pantallas (la pinta `AppPage` con el color de la página visible). Falta recorrer Diario, Partida y juego con una sala y una ROM reales, y girar el móvil en plena partida para cerrar el pendiente 2.

Marca: [`BRAND.md`](../BRAND.md) v2 aprobado. Icono de candado con Pokéball (`2719911`, decisión del usuario asumiendo el riesgo en Google Play) y rótulo LOCKEMON en papel con sombra de tinta (`fae2082`). Propuestas en `diseno/marca/`. No se publica nada hasta terminar la app entera. `MainActivity` no se recrea al girar ni con el modo oscuro (`974197b`).

## Versión 0.1.0 · 2 de diciembre de 2026

Publicada en el repositorio privado: `main` incluye toda la fase 1 y la identidad GBA, con la etiqueta `v0.1.0` y su release sin APK. Licencia GPL-3.0 (obligada además por LibretroDroid) y guías en `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md` y `SECURITY.md`. Los commits van solo a nombre de daespasa, sin líneas de coautoría.

Siguiente: recorrer Diario, Partida y juego con una sala real y girar el móvil en plena partida (pendiente 2), y dar a la variante `release` un servidor con HTTPS (pendiente 4) antes de adjuntar un APK.

## Fase 2 · subproyecto 1: reglamento y final del locke · 2 de diciembre de 2026

[Diseño de la fase 2](superpowers/specs/2026-12-02-fase-2-reglamento-y-entrenador-design.md) y [plan del subproyecto 1](superpowers/plans/2026-12-02-fase-2-reglamento.md), implementado en la rama `fase-2-reglamento` (tareas 1–7). Reglamentos de serie (Ruta tranquila, Nuzlocke clásico, Alto Mando) y opciones avanzadas (vidas, nivel máximo, final) al crear la sala; vidas por jugador o de grupo, eliminación, Salón de la Fama como victoria, clasificación, historial por jugador y cierre del admin. Falta: revisión final de la rama, prueba en el móvil y los subproyectos 2–4 (editor y pendientes, premios y tienda, tarjeta de entrenador).

## Fase 2 · subproyecto 2: editor de partida y premios pendientes · 2 de diciembre de 2026

[Plan](superpowers/plans/2026-12-02-fase-2-editor.md), rama `fase-2-editor`. El admin da objetos, Pokémon y huevos desde la ficha de un jugador en el Diario («Dar recompensa»); el servidor los guarda en `pending_edits` y la app los aplica a la partida al arrancar el juego (antes de cargar la SRAM) y los confirma. Con el juego abierto, un aviso pide guardar y volver a entrar. Decisiones: los Pokémon van a la primera plaza libre de las cajas 1–13 (el juego recalcula sus estadísticas al sacarlos); «cambiar nivel» queda aplazado (el Caramelo raro lo cubre); sin partida legible las ediciones siguen pendientes. Falta: prueba en el móvil y desplegar la migración 8 en el VPS.

## Servidor público · 2 de diciembre de 2026

`https://api.lockemon.es` (PocketBase en el VPS de Contabo, detrás del Caddy común de `/opt/proxy`, certificados de Let's Encrypt) y `https://lockemon.es` con una página provisional hasta la landing (`www` redirige). DNS en Strato: A y AAAA de `lockemon.es` y `api` al VPS (77.216.176.202, 2a02:c207:2380:9557::1). La variante `release` usa `PUBLIC_SERVER = https://api.lockemon.es`. Pendiente 4 resuelto.

## Preparación del piloto · 2 de diciembre de 2026

- Servidor: el VPS (`/opt/apps/lockemon`) ya tenía los hooks y las migraciones 1–8 de la revisión anterior al piloto. `pending_edits` y `locke_history` responden en `api.lockemon.es`. Los errores `1796228115_updated_pending_edits.js` del log son anteriores a `3e24bfd` y no se repiten.
- Firma: `app/build.gradle.kts` firma el `release` si existen `LOCKEMON_STORE_FILE`, `LOCKEMON_STORE_PASSWORD`, `LOCKEMON_KEY_ALIAS` y `LOCKEMON_KEY_PASSWORD` en `~/.gradle/gradle.properties`. El almacén de claves está en `~/.keystores/lockemon-release.jks` (alias `lockemon`, SHA-256 `CC:9F:FD:61:…:6D:24:09`), fuera de Git. **Si se pierde, los jugadores no podrán actualizar la app sin desinstalarla: guarda una copia fuera del equipo.**
- `./gradlew :app:assembleRelease` genera `app/build/outputs/apk/release/app-release.apk` (11,6 MB), verificado con `apksigner`. Instalado en el CPH2797 (antes se desinstaló el debug; copia de sus datos en `~/Documentos/lockemon-copias/`). Arranca sin errores.
- Recorrido con el release (R8) contra `api.lockemon.es` en el CPH2797, manejado por adb (botones de mando con `input gamepad keyevent --duration`; los toques simulados cerca del borde inferior abren la multitarea): registro, sala PILOTO con la ROM BPES y Nuzlocke clásico, el Diario en directo, partida nueva y guardado. Una partida sin Pokémon no se sube, como está previsto. El admin dio un Torchic y una Poción desde «Dar recompensa»; los dos se aplicaron al arrancar el juego y el servidor los marcó `applied`. Snapshot recibida unos 4 s después de guardar. Cero cierres inesperados.
- Pendiente 2 cerrado: girar el móvil cuatro veces en plena partida mantiene el proceso, la actividad y el juego.
- Arreglado: el aviso «Tienes recompensas pendientes» salía siempre que se entraba al juego con regalos ya aplicados, y tapaba la parte de arriba toda la partida. La sala no se escucha durante la partida, así que ahora se cuentan las ediciones que siguen pendientes después de aplicarlas.
- Detalles vistos: la búsqueda de «Dar recompensa» distingue tildes («pocion» no encuentra Poción).
- Falta: el evento de medalla en otro cliente (pendiente 1) y repartir el APK.

## Antes del piloto · 1. Coherencia visual · 2 de diciembre de 2026

El trabajo se preparó en `piloto/coherencia-visual` y quedó integrado en `main` el 3 de diciembre. Plan: `docs/superpowers/plans/2026-12-02-coherencia-visual.md`; diseño de los proyectos 2 a 6 en `docs/superpowers/specs/2026-12-02-antes-del-piloto-design.md`, con un plan para cada uno.

- **Implementado:**
  - Ventanas por función en `ui/gba/` (`MenuWindow`, `TextBox`, `SignWindow`, `TabCard`, `InfoTag`) y pestañas `SectionTabs` y `SmallTabs`.
  - La letra de Esmeralda se usa en toda la app. Se han quitado Lexend, Pixelify Sans y los componentes del Diario de entrenador.
  - Diario, ficha del jugador, Dar recompensa (el buscador ya no distingue tildes), Partida, carga y errores con el nuevo estilo.
  - En la bienvenida, el profesor está centrado, el teclado tiene la página OTROS (cifras y signos; SELECT cambia de página) y el nombre admite 12 caracteres.
  - DESIGN.md está reescrito.
- **Pruebas:** `./gradlew :app:testDebugUnitTest` pasa entero.
- **En el móvil (CPH2797, release firmado):** revisados el Diario de PILOTO (letrero, código, mapa, menú, estado y fichas) y Partida (pestañas y Cajas con Torchic). Pendiente en el móvil: la bienvenida con un nombre de 12 caracteres, Dar recompensa y OPCIONES.
- **Sin hacer:** el macrobenchmark de `docs/perf/fase-1.md`.
- **Siguiente:** ver los proyectos 2 a 6 más abajo.

## Antes del piloto · 2 a 6 · 2 de diciembre de 2026

Estos proyectos se prepararon en `piloto/coherencia-visual` antes de integrarlos en `main`. Cada plan se ejecutó tarea a tarea con pruebas que fallaban primero; la revisión final de cada plan es una autorrevisión, no una revisión independiente. Suites al cerrar: `:app:testDebugUnitTest` y `:core-gen3:test` en verde.

- **2. Compartir el código** (`f074392`…`f5223db`). Al tocar el código se abre INVITAR, con el QR, ENVIAR (menú de compartir del sistema) y COPIAR. Los enlaces `https://lockemon.es/s/<código>` abren la app (App Links verificados en el móvil) y piden confirmación (UNIRME / AHORA NO) antes de unirse. Si no hay sesión, se espera al login. En Mis salas, ESCANEAR UN QR usa el escáner de Google Play Services. En el VPS, `deploy/caddy/lockemon.caddy` sirve `assetlinks.json` y una página `/s/*` para quien no tiene la app; está desplegado (copia en `/opt/proxy/lockemon.caddy.bak-20261202`). Arreglado en el móvil: ENVIAR cerraba la app (faltaba `FLAG_ACTIVITY_NEW_TASK`). Sin probar: escanear el QR con otro móvil.
- **3. Mapa real de Hoenn** (`238c706`…`f6cadc1`). `build_assets.py --map-data` añade `sprites/hoenn.webp` (mapa del PokéNav de pret, 248×152) y las tablas `region_sections` y `locations.section`. `HoennMap` lo dibuja a escala entera, con los ocho gimnasios (en color los que tienes) y un pin por jugador en la sección donde guardó. En los interiores se mantiene su última posición. Los jugadores sin partida no tienen pin; su ficha se abre desde ENTRENADORES. Comprobado en el móvil (pin en Villa Raíz).
- **4. Avance rápido** (`561ae9c`…`f0e6616`). Botón ⏩ junto a la pausa (en horizontal, junto a START) y R2 del mando: 1× → 2× → 4×. La velocidad se guarda en OPCIONES («VELOCIDAD JUEGO») y por encima de 1× no hay sonido. En el móvil el botón cicla y cambia la etiqueta. **Falta comprobar a mano** que el juego acelera, que guardar a 4× sube la partida y que se conserva al girar.
- **5. Ficha de tus Pokémon** (`d727e52`…`9f6ee5b`). Al tocar un Pokémon (equipo, cajas o el equipo de otro jugador) se abre una ficha de solo lectura con INFO, ESTAD. y MOVS. El paquete añade estadísticas base, potencia y precisión de Gen 3 (pret) y descripciones en español (`--summary-data`). `core-gen3/StatCalc.kt` calcula las estadísticas de los Pokémon de caja. La ejecución original de `RealStatsTest` con una partida de PILOTO comparó el equipo guardado con el cálculo. Limitaciones: atajos L/R pendientes y PP máximo mostrado según el valor base.
- **6. Notificaciones push:** aplazado por decisión del usuario. El plan `2026-12-02-notificaciones.md` queda para más adelante.

### Verificación del piloto · 3 de diciembre de 2026

- **Suites:** `:app:testDebugUnitTest` y `:core-gen3:test` ejecutadas de nuevo. 224 pruebas correctas y 2 omitidas por falta de `LOCKEMON_TEST_SAVE`. El paquete de datos pasa `python3 tools/assets/build_assets.py --check --out app/src/main/assets/gamedata`.
- **Núcleo mGBA:** la descarga `latest` de x86_64 ya difiere del SHA-256 fijado. Las dos copias locales verifican contra los hashes del repositorio.
- **Móvil (CPH2797, Android 17, release firmado):** OPCIONES abre y cambia la velocidad de juego. En Dar recompensa, «pocion» encuentra «Poción». Se cerró el formulario antes de enviar.
- **Avance rápido:** en dos intervalos de 34 s, el contador de Esmeralda se mantuvo en 0:07 a 1× y pasó de 0:07 a 0:10 a 4×. Al girar el móvil se mantuvo 4×. El guardado a 4× se confirmó en el juego y, tras volver al Diario, la última snapshot de PILOTO mostró 0:11 en Mis salas. Se devolvió la velocidad a 1×. Falta la comprobación auditiva.
- **Ficha:** abiertas las tres páginas del Torchic de caja de PILOTO. Las pestañas caben y el encabezado muestra un solo nombre. ESTAD. muestra PS 19 y los modificadores de Cauta. MOVS. muestra Arañazo (35/35 PP, potencia 40, precisión 100) y Gruñido. Queda la comparación directa con DATOS dentro del juego cuando Torchic esté en el equipo.
- **Invitaciones:** Playwright verificó la página de respaldo con un código de prueba y la asociación de `assetlinks.json`. En el CPH2797 el dominio figura como verificado. Falta escanear el QR en otro móvil.
- **Rendimiento:** la actividad de medición ya usa las pestañas de Ventanas Esmeralda. Compilan el APK optimizado y el generador de perfil. El macrobenchmark cumple ambos objetivos en el CPH2797 con los perfiles existentes. Arranque en frío de 304,3 ms y P90 de `frameOverrunMs` de −4,1 ms. [Resultados](perf/fase-1.md#antes-del-piloto--3-de-diciembre-de-2026).
- **Siguiente:** probar la bienvenida con un nombre de 12 caracteres y comprobar el evento de medalla en otro cliente. La distribución del APK sigue pendiente.

### Rutas y ficha ampliada · 3 de diciembre de 2026

- **Diario:** VER RUTAS abre el registro de las rutas 101–134, tanto para uno mismo como desde la ficha de otro entrenador. Distingue «Capturada» y «Sin registro» y permite filtrar. El mapa admite pellizco, desplazamiento y controles de zoom 1×, 2× y 3×.
- **Ficha Pokémon:** lugar de encuentro o eclosión, amistad, experiencia total y hasta el siguiente nivel, sprite del objeto, PS actuales y máximos, atajos L/R y PP máximos según el byte de Más PP. Un resumen antiguo muestra el máximo de PP como desconocido hasta el siguiente guardado.
- **Persistencia:** la migración 9 añade `members.caught_locations`. Cada snapshot conserva las ubicaciones de las capturas del entrenador en equipo, cajas y Guardería, incluidas las halladas en la primera subida. Se excluyen huevos, eclosiones, intercambios y los regalos del inicial y Castform. Liberar al Pokémon conserva su ruta. Cambiar a una partida con otro ID de entrenador inicia otro registro. El cliente también deduce las capturas visibles en la última snapshot si el servidor es anterior a la migración.
- **Límite del histórico:** «Sin registro» indica que faltan pruebas de una captura exitosa. Una captura fallida, una captura liberada antes de que se registrara o una snapshot antigua sin nivel de encuentro pueden quedar sin registro.
- **Android y datos:** 227 pruebas correctas y 2 omitidas sin `LOCKEMON_TEST_SAVE`. Las pruebas cubren el pellizco, los filtros por entrenador, L/R y los cuatro valores de Más PP. El paquete de datos pasa `build_assets.py --check`.
- **Móvil:** APK release firmado instalado en el CPH2797. En PILOTO se comprobó el zoom 3× con desplazamiento y retorno a 1×, la lista de rutas y el filtro de capturas, y los gatillos L/R en la ficha de Torchic. La ficha de caja mostró 19/19 PS y 44 puntos de experiencia hasta el siguiente nivel. El máximo de PP de esa snapshot antigua apareció como desconocido.
- **Servidor local:** 58 pruebas correctas con PocketBase aislado, incluida la persistencia tras liberar al Pokémon. La migración 9 se aplicó, se revirtió y volvió a aplicarse.
- **Siguiente:** aplicar la migración 9 y su hook junto con el APK en el entorno del piloto, con autorización de despliegue. Quedan las pruebas manuales anteriores, incluida la medalla en otro cliente.

### Cabecera del Diario y selector de recompensas · 3 de diciembre de 2026

- El Diario reúne nombre, día, código de invitación y mapa en un solo letrero. Las barras del sistema usan el fondo de la sala y los iconos se ajustan a su contraste.
- DAR RECOMPENSA abre un diálogo independiente. El buscador, la cantidad o nivel y las acciones quedan alrededor de una lista desplazable con altura limitada. Cada fila usa el sprite del objeto o de la especie, con un icono de huevo para esa categoría y un icono de mochila para objetos sin sprite.
- `:app:testDebugUnitTest` y `:app:assembleRelease` pasan. En el CPH2797 se revisaron la cabecera de PILOTO, los tres tipos de recompensa y la selección tras desplazar la lista. La búsqueda «pocion» muestra los resultados y conserva las acciones visibles con el teclado abierto. La prueba terminó en CERRAR antes de enviar.
- Siguiente en el piloto: siguen las comprobaciones manuales de bienvenida y medalla y el despliegue autorizado de la migración 9.

### Reglamento, ruleta y ficha de entrenador · 3 de diciembre de 2026

- **Reglamento:** elegir un reglamento muestra un resumen con Esmeralda, vidas, nivel, final y premio tras la medalla. Se puede editar la selección, cambiar la ROM del borrador y aceptar explícitamente. En una sala existente, Diario → Opciones → Reglamento permite consultar y, con el rol de admin, editar en cualquier momento. Solo se reinician los contadores de quienes siguen en juego si cambia la configuración de vidas. Los resultados cerrados permanecen en el historial.
- **Ruleta:** cada medalla nueva concede una tirada cuando el reglamento activa la ruleta. El servidor conserva las casillas y sus pesos al concederla y resuelve un único premio por tirada. Los efectos sobre la partida pasan a `pending_edits`. Las reglas también pueden conceder un huevo directo o desactivar el premio. El Diario abre la ruleta y muestra las tiradas disponibles.
- **Entrenador:** Mis salas → Mi ficha y Diario → Entrenadores → Ver ficha de entrenador abren las tarjetas. El titular puede personalizar avatar, banner y título. Nivel, títulos, historial y resumen anual se calculan con datos de juego. Los movimientos se contabilizan a partir de las snapshots recibidas con este hook y los historiales antiguos solo muestran los datos registrados.
- **Android y datos:** 231 pruebas correctas y 2 omitidas sin `LOCKEMON_TEST_SAVE`. Se verificaron la confirmación del reglamento, los cambios sobre una sala existente, la selección de una tirada y la personalización de la ficha. El paquete de recursos pasa `build_assets.py --check`.
- **Servidor local:** 61 pruebas correctas. Cubren permisos de admin, cambio de reglas tras empezar, preservación de vidas al editar otra regla, tirada única por medalla, reintento con el mismo premio y privacidad de la tarjeta. La migración `m010` se aplicó, se revirtió y volvió a aplicarse en una base desechable.
- **Móvil:** CPH2797 con una variante debug separada y PocketBase local. El flujo de alta de sala permaneció en borrador al elegir Alto Mando y editarlo a cuatro vidas, y creó la sala al aceptar. En un locke empezado, se guardó Huevo como premio tras la medalla. La ruleta registró un Caramelo raro pendiente y el banner Costa de Mi ficha quedó guardado. También se abrió el resumen anual. La prueba de creación usó una cabecera BPES sintética y se completó sin iniciar el emulador.
- **Despliegue:** las migraciones `9_caught_locations.js` y `m010_pilot_rewards_and_profiles.js` y sus hooks están activos en el servidor principal desde el 3 de diciembre. Las comprobaciones con una cuenta del piloto figuran en el apartado del despliegue.

### Diario compacto y pestañas de Premios y Admin · 3 de diciembre de 2026

- En el **Diario**, el retrato de arriba a la derecha abre la ficha personal en Mis salas y en todas las pestañas de sala. Mis salas pasa a la esquina superior izquierda. JUGAR y COMPARTIR aparecen juntos, con el código a la vista. La ubicación y el próximo líder ocupan toda la fila. La actividad de hoy muestra hasta tres eventos. Mapa, entrenadores y días anteriores se despliegan, y VER RUTAS sigue a mano junto al mapa.
- **Partida** abre la consulta del reglamento para todo el grupo. La pestaña **Admin** está reservada a su rol y reúne la edición de reglas, las recompensas por entrenador y el cierre con confirmación.
- En **Premios**, la rueda representa el peso de cada casilla y usa sprites de los premios. Se pueden abrir las probabilidades, recorrer las tiradas disponibles y consultar resultados anteriores. El saldo y los cambios pendientes para la partida tienen su propio espacio.
- El teclado de nombres de sala muestra números y espacios en las páginas de letras.
- El APK release firmado se instaló en el CPH2797. En PILOTO se comprobó la cabecera compacta, el desplegable y la hoja de entrenador, Mis salas, el teclado de nombres con cifras, la consulta del reglamento desde Partida, el aspecto de la rueda y las acciones de Admin.
- Pasaron 170 pruebas de Android y 64 de core-gen3. Se omitió una prueba de cada módulo porque faltaba una partida real de prueba. Se generó y verificó el APK release firmado. La medición de rendimiento sigue siendo la de la revisión anterior.
- Pasaron 61 pruebas con PocketBase aislado. El arranque del emulador de escritorio impidió completar allí el recorrido de tirada y cambio de avatar.
- La descarga de mGBA para x86_64 devolvió un SHA-256 distinto del fijado. El APK se compiló con los binarios locales de ambas arquitecturas, cuyos SHA-256 coinciden con los del repositorio.
- En el piloto quedan un guardado con medalla observado en dos clientes y la comprobación de una tirada y la edición de avatar con una cuenta del grupo.

### Mapa abierto al entrar en el Diario · 3 de diciembre de 2026

- El mapa de Hoenn aparece desplegado por defecto y se puede plegar desde su cabecera. Los recorridos de rendimiento esperan a que aparezca el mapa antes de desplazar el Diario.
- Pasaron 171 pruebas de Android, incluida la de la apertura inicial y el plegado del mapa. Una prueba que requiere una partida real quedó omitida. La revisión en dispositivo queda para el próximo APK del piloto.

## Integración del piloto en main · 3 de diciembre de 2026

- `main` reúne los proyectos 1 a 5 y los ajustes posteriores del piloto. Las notificaciones push siguen aplazadas. Los ejemplos y las pruebas de invitación usan datos ficticios.
- Pasaron 171 pruebas de Android, 64 del lector de partidas y 61 con PocketBase aislado. Se omitieron dos pruebas que requieren una partida real de prueba. También pasó la comprobación del paquete de recursos. Playwright verificó la invitación en móvil con mayúsculas, minúsculas y código incompleto, además de la respuesta de App Links en Caddy local.
- El despliegue de las migraciones 9 y 10 con sus hooks quedó completado en el servidor principal.

## Servidor principal actualizado · 3 de diciembre de 2026

- `api.lockemon.es` ejecuta los hooks y las migraciones de `5bebeb8`. PocketBase conserva la versión 0.40.6 fijada en el repositorio. La configuración de Caddy coincide con la versión de `main`.
- Las dos migraciones se ensayaron con una copia aislada de la base real. Tras verificar una copia de restauración con SHA-256 e integridad SQLite, se aplicaron en producción. Los recuentos de cuentas, salas, miembros, partidas guardadas e historial coincidieron antes y después de migrar. La copia y los hooks anteriores quedaron en `/var/backups/lockemon/` con acceso restringido.
- PocketBase quedó saludable y `/api/health` respondió HTTP 200 con TLS verificado. Las rutas nuevas de ficha y ruleta devolvieron HTTP 401 sin sesión. La URL de App Links respondió HTTP 200.
- Queda la comprobación funcional con cuentas del piloto de la medalla en dos clientes, una tirada ganada y el cambio de avatar, antes de distribuir el siguiente APK.

## Auditoría defensiva · 3 de diciembre de 2026

- Se revisaron las referencias anunciadas por GitHub, el historial y los reflogs locales, las reglas de PocketBase y el cliente Android en la revisión `2f6d94c`.
- Pasaron los 61 tests existentes de PocketBase en una instancia desechable. Se consultó OSV para las dependencias de ejecución de Android y de la imagen del servidor.
- La auditoría y las acciones priorizadas quedaron en un informe local de acceso restringido. Las correcciones quedan pendientes de revisión del informe.

## Endurecimiento del piloto · 3 de diciembre de 2026

- Se invalidó la invitación histórica con una copia SQLite de recuperación verificada. La sala y sus miembros se conservaron. La nueva invitación se consulta desde Compartir.
- La migración 11 limita el SAV al titular y conserva el resumen visible en la sala. El historial y los agregados de otro entrenador se limitan a las salas compartidas. Se añadieron límites por IP y validación de la forma y el tamaño de los resúmenes.
- PocketBase 0.43.0 y Alpine 3.24 se desplegaron tras pasar los 61 tests y un ensayo de las migraciones sobre una copia aislada de la base real. La copia de restauración final quedó validada con SHA-256 e integridad SQLite. Se conservaron los recuentos de registros y SAV.
- La API pública responde por HTTPS. El panel y la autenticación administrativa se gestionan desde el VPS o por túnel SSH. Se comprobó el acceso desde el host y la lista de IP permitidas en PocketBase. El MFA por correo queda pendiente de un SMTP operativo.
- El progreso competitivo sigue necesitando una política de verificación o aprobación. La validación de estructura protege el servicio pero el cliente sigue siendo el origen de los datos de juego. Las decisiones de acceso están en `docs/adr/2026-12-03-acceso-a-partidas.md`.

## Progreso contrastado con el SAV · 3 de diciembre de 2026

- El servidor lee la ranura más reciente válida del guardado de Esmeralda. Comprueba medallas, Salón de la Fama, identificadores del entrenador, tiempo e índice de guardado antes de publicar eventos o asignar premios. El APK actual ya adjunta el SAV.
- La migración 12 marca los registros verificados. El servidor intenta leer el SAV anterior al comparar un registro antiguo. Si faltaba o era ilegible, el siguiente guardado establece la base de comparación sin premios retroactivos.
- Pasaron 65 pruebas locales. En la copia aislada de producción los dos SAV existentes coincidieron con los resúmenes guardados. La API principal volvió a responder por HTTPS tras aplicar la migración con una copia de restauración verificada.
- Un SAV editado que siga siendo coherente puede superar el control. Las capturas, el equipo y las bajas todavía se procesan desde el resumen del cliente.

## Emulador elegido al pulsar Jugar

- En **Opciones → Emulador**, cada cuenta puede elegir el emulador interno de Lockemon o una app instalada. La elección se guarda para esa cuenta y servidor en el dispositivo. El emulador interno se usa por defecto.
- **Jugar** entrega la ROM de la sala con acceso temporal de lectura si Android detecta que la app elegida puede abrirla. **Otra app instalada** permite elegir destinos que solo anuncian un lanzador. En ese caso, el jugador abre la ROM desde el emulador externo.
- Los emuladores externos usan sus propios guardados. La sincronización de progreso y la entrega de premios siguen funcionando desde el emulador interno.
- Pasaron 240 pruebas de `:app:testDebugUnitTest` y `:core-gen3:test`. Se omitieron 2 que requieren `LOCKEMON_TEST_SAVE`. Robolectric cubrió la elección en Opciones, el lanzamiento desde Jugar y el acceso de solo lectura a la ROM. Queda probar en un móvil con un emulador externo instalado.

## Identidad de sala, mundo público y reto individual

- Al crear una partida se eligen el nombre, el emblema y la modalidad. El propietario puede editar nombre y emblema desde Admin. La modalidad queda fija y las salas previas conservan su código privado.
- **Explorar el mundo** abre el mapa de salas públicas activas. Al elegir una, se confirma la unión. Las privadas se abren con su código. El reto individual pertenece a su propietario, conserva su diario y carece de invitaciones.
- El catálogo autentica al jugador y publica solo nombre, emblema e identificador. Los datos del diario y las partidas guardadas siguen sujetos a las reglas de membresía. [Decisión de arquitectura](adr/2026-12-03-modalidades-de-sala.md).
- Se probaron 67 casos de PocketBase 0.43.0 en una instancia desechable y el ciclo de aplicar, revertir y reaplicar la migración 13 con salas sintéticas. Se conservó el código privado preexistente. Para publicar el APK, primero se debe aplicar la migración 13 y actualizar los hooks del servidor.
- Pasaron 244 pruebas de Android y core. Se omitieron 2 por falta de `LOCKEMON_TEST_SAVE`. Robolectric cubrió la elección del emblema y la modalidad, la confirmación y entrada desde el mundo y el diario individual sin invitación. Queda la revisión visual en un dispositivo.

## Piloto 0.1.1 · 3 de diciembre de 2026

- La versión 0.1.1, código 2, reúne las implementaciones del piloto, el selector de emulador y el mundo de salas con identidad, partidas públicas, privadas y retos individuales.
- El servidor principal aplica las migraciones 1 a 13 en PocketBase 0.43.0. El ensayo y el despliegue conservaron los registros, los códigos de invitación y los dos guardados existentes. Se verificaron la integridad SQLite y el SHA-256 de la copia de restauración, que queda en `/var/backups/lockemon/` con acceso restringido.
- La API principal y Android App Links responden por HTTPS. Las rutas de descubrimiento, creación y unión del mundo exigen sesión.
- El APK release firmado actualizó `dev.lockemon` en el CPH2797 sobre la instalación existente. Se verificaron la firma, los dos núcleos mGBA y el arranque. En el móvil se abrieron Mundo Locke con la sesión guardada, el selector de emulador y el asistente de partida con emblemas y las tres modalidades. El asistente se cerró antes de crear registros.
- Pasaron el ensamblado release, 244 pruebas de Android y core y 67 pruebas de PocketBase en una instancia aislada con los mismos hooks. Se omitieron 2 pruebas que requieren `LOCKEMON_TEST_SAVE`.

## Landing y beta · 3 de diciembre de 2026

Rama local `web/landing-beta`, worktree `../lockemon-landing`. [Plan](superpowers/plans/2026-12-03-landing-y-beta.md) y [diseño](superpowers/specs/2026-12-03-landing-y-beta-design.md).

- **Implementación.** Las tareas 1–9 aportan el cupo público de descarga, las condiciones de uso y la gestión de cuentas, el actualizador Android y la base Astro. Las tareas 10–12 completan la portada, el panel con plazas en vivo, las cuatro páginas legales, SEO y la configuración de publicación. La portada incluye siete capturas y dos vídeos del CPH2797, de una sala local ficticia. En el Diario se ve llegar por tiempo real un evento de captura de prueba. Los vídeos tienen pósteres, se pueden pausar y se sustituyen por imágenes con movimiento reducido.
- **Verificación web.** Compilación Astro y 17 pruebas de Playwright con la web servida por Caddy y un PocketBase desechable. Se comprobaron la descarga, el segundo intento de la misma conexión, el cierre al canjear la tercera plaza, los navegadores sin JavaScript o WebCrypto, las páginas legales, SEO y los pósteres. Revisión visual a 360, 768 y 1280 px. Lighthouse móvil sobre `npm run preview` dio 100 en rendimiento, 100 en accesibilidad y 100 en SEO. Caddy validó la configuración del sitio.
- **Servidor.** 98 pruebas en una instancia aislada. Se ejecutaron 96 con los límites de peticiones desactivados y las 2 de límites con ellos activos. En Chromium ralentizado ×4, dos de tres retos de 20 bits pasaron de 5 s. Los mismos tres retos a 18 bits tardaron entre 2,2 y 4,2 s. El valor por defecto queda en 18 bits.
- **Actualizador.** El CPH2797 instaló la versión 0.2.1 (código 4) desde la 0.2.0 firmada contra el servidor local. Fueron necesarias la confirmación de Android y la revisión del aviso de Play Protect. Los arreglos posteriores conservan las condiciones al cambiar de servidor, separan la última comprobación por servidor y conservan el aviso al volver del ajuste de instalación. Pasaron 203 pruebas de Android (1 omitida), el ensamblado release y la verificación de la firma del APK. Incluye los dos núcleos mGBA con el SHA-256 fijado. Se usaron copias locales verificadas porque la descarga `latest` de x86_64 ya difiere del hash. Falta repetir esos dos recorridos con el APK firmado que incorpore los arreglos.
- **Móvil y publicación.** El CPH2797 sigue en la 0.2.1 de prueba, con el servidor público seleccionado y sin sesión. Para probar una nueva actualización en ese móvil, prepara un release firmado con código 5 o superior. La web y la beta quedan preparadas en local. Publicar el repositorio, desplegar la migración 14 y los hooks, instalar la web y abrir las 100 plazas requiere autorización. El orden, las variables y el manifiesto están en [Landing y beta](../deploy/README.md#landing-y-beta). El cupo cuenta el canje público de la web. El APK de actualización requiere sesión.

### Revisión visual previa a publicar

La portada pasa a un cuaderno de ruta. Una ilustración pixel art original ambienta la portada y el orden de lectura parte del Diario real. La fuente Emerald queda en los titulares y controles principales, con texto corrido en una sans del sistema. Las funciones se agrupan en cuatro pestañas navegables por teclado. Sin JavaScript se leen como secciones consecutivas. Se conservan las capturas del móvil, la pausa de vídeos y la preferencia de movimiento reducido.

Verificación local con Astro, 19 pruebas de Playwright contra Caddy y PocketBase desechable y revisión visual a 360, 768 y 1280 px. Lighthouse móvil de la portada dio 100 en rendimiento, accesibilidad y SEO. Se comprobó a mano el menú móvil, el cambio de pestañas y la reproducción y pausa de ambos vídeos.

Stitch pide inicio de sesión y la conexión API configurada no tiene credenciales disponibles en esta sesión. El brief visual y las capturas para importarlo quedan en el registro local de Superpowers. Siguiente paso: conectar Stitch, revisar su propuesta contra las capturas y aplicar los ajustes que procedan. La revisión visual en Stitch queda pendiente. El repositorio se mantiene privado.

### Acabado GBA de la landing

Las capturas del Diario se montan sobre la ruta con un marco más fino y un pie unido a la imagen. Las pestañas reúnen sus capturas como láminas sobre el papel. La portada y sus controles usan Emerald también en el texto corrido. El menú móvil adopta un icono de píxeles, una ventana desplegable y el cursor del sistema de menús.

La pantalla del Diario se abre por bandas, el cursor de START parpadea de forma limitada y el cambio de pestaña, la ventana móvil y los pasos del itinerario tienen transiciones discretas. El modo de movimiento reducido conserva las imágenes quietas. Pasaron 18 pruebas de Playwright sobre la compilación estática, junto con la revisión de 320, 360, 768 y 1280 px y la comprobación manual de las animaciones y del menú. El escenario de descarga real conserva su verificación anterior en PocketBase. La vista local sigue en el puerto 4321.

### Pestañas de carpeta en la landing

La revisión No AI Slop y Design Taste Frontend cambia la botonera por carpetas inspiradas en `SectionTabs` de la app. Cada sección usa su color y un icono Pixelarticons del proyecto. La activa sube y su franja se une al contenido. En móvil se ven las capturas antes de las notas y el bloque tiene menos márgenes y separadores.

Se comprobó la selección por teclado, la unión entre franja y panel al cambiar de pestaña y la vista de 320, 360, 768 y 1280 px. La compilación estática pasó 18 pruebas de Playwright. La revisión de código visual no marcó patrones en los archivos revisados. La vista local sigue en el puerto 4321.

### Primera beta pública · 3 de diciembre de 2026

La landing está en `https://lockemon.es`, con PocketBase 0.43.0 y la migración 14 activos en `https://api.lockemon.es`. La beta se abrió con 100 plazas y dificultad de 18 bits. El repositorio de GitHub sigue privado. El usuario autorizó la publicación con Stitch aún pendiente.

El APK firmado es `0.2.2`, código 5, mayor que el del piloto y el de la compilación 0.2.1 de prueba instalada en el CPH2797. Se verificaron la firma contra Android App Links, los dos SHA-256 de mGBA, el ensamblado y la coincidencia del APK del VPS con el manifiesto.

Antes de aplicar la migración se ensayó sobre una copia SQLite de producción. Se verificaron la integridad y los recuentos de cuentas, salas, miembros y guardados en el ensayo. La copia de restauración previa al despliegue queda en `/var/backups/lockemon/landing-beta-20261203T190837Z.G24RJS`, con acceso restringido y checksums verificados. En producción se volvió a comprobar la integridad de SQLite.

Desde fuera se verificaron la portada y sus pestañas a 360 px, CSP, las cuatro páginas legales, el sitemap, App Links, el código de invitación, la redirección de `www`, la salud de la API, el manifiesto y el botón de beta operativo. Las 100 plazas estaban disponibles al terminar. El siguiente paso en el móvil es comprobar el inicio de sesión tras cambiar de servidor y el regreso desde el ajuste de instalación con la versión publicada.

### Beta 0.2.3 · Accesos de la sala

- **Implementación:** la cabecera de sala usa un icono de ventana con cursor para OPCIONES y una casa de tejado rojo con flecha para VOLVER A MIS SALAS. Los objetivos táctiles son de 44 dp y ambos botones están etiquetados para lectores de pantalla.
- **Android:** pasaron 203 pruebas, incluidas las de navegación. Una prueba necesita `LOCKEMON_TEST_SAVE` y quedó omitida. Se compiló el APK release con R8, se verificaron los dos núcleos mGBA y la firma de la 0.2.2, y en Android 16 se instaló sobre la 0.2.2 y arrancó. Falta revisar ambos iconos en una sala de un móvil físico.
- **Publicación:** [v0.2.3 en GitHub](https://github.com/daespasa/lockemon/releases/tag/v0.2.3), código 6. El APK descargado desde GitHub coincide byte a byte con el local. La beta de `lockemon.es` y el actualizador comparten el APK, verificado por SHA-256 dentro de PocketBase. El manifiesto por HTTPS devuelve 0.2.3 y la beta seguía abierta con 100 plazas. La comprobación de producción no canjeó una descarga ni usó una cuenta del piloto.
- **Copia previa:** `/var/backups/lockemon/release-0.2.2-ugiaszfe`.

## Economía, randomizado y reglamento avanzado · 4 de diciembre de 2026

Trabajo local en `beta/economia-random-reglamento` (`../lockemon-beta-funciones`).

- **Economía:** Premios incorpora tienda, hitos de 1, 4 y 8 medallas, una captura como reto diario, rasca gratis y gachapón de huevos. Las actividades diarias empiezan de nuevo a medianoche UTC. El backend resuelve, guarda un recibo por operación y aplica el saldo y la edición en la misma transacción. La migración 15 añade los recibos privados. La app aplica objetos y huevos al volver a entrar al emulador integrado.
- **Reglamento:** Admin puede editar cláusulas de captura, combate y apodos, añadir normas escritas y ajustar el saldo por captura y medalla, la tienda, el gachapón y las actividades. Las cláusulas nuevas de captura y combate son acuerdos que cumple el grupo. La sala sigue mostrando las reglas vigentes también a los jugadores.
- **Randomizado:** al crear una sala BPES revisión 0 se pueden mezclar iniciales y encuentros por separado con semilla común. Se conserva la compatibilidad con los movimientos de campo en los encuentros. Lockemon valida el SHA-1 de la ROM original, genera una copia local y cada jugador verifica el hash resultante contra el de la sala. El servidor conserva la configuración al cambiar de reglamento. [Ficha de cartucho BPES](https://gbhwdb.gekkio.fi/cartridges/AGB-BPES-0/fexcollects-1.html) · [Referencia de tablas](https://github.com/Ajarmar/universal-pokemon-randomizer-zx/blob/master/src/com/dabomstew/pkrandom/config/gen3_offsets.ini).
- **Servidor:** 100 pruebas con PocketBase desechable y el entorno de beta configurado. La prueba de canje comprueba saldo, repetición idempotente, privacidad, requisitos y ediciones pendientes. El límite de creación de salas se elevó solo en una copia de las migraciones para la suite local.
- **ROM:** la prueba JVM pasó con una copia original de Esmeralda. Verificó que la misma semilla produce los mismos bytes, dos semillas difieren y la modalidad de encuentros conserva los iniciales. La ROM de prueba quedó fuera de Git.
- **Android y core-gen3:** 204 pruebas de Android y 66 del núcleo correctas. Se omitió una prueba de cada módulo por falta de un SAV real de prueba. Compose comprobó la edición de las cláusulas y del surtido y la tirada de la ruleta con las nuevas pestañas.
- **APK local:** paquete debug firmado y verificado, con los núcleos mGBA ARM64 y x86_64 cotejados con los hashes del repo. El Android virtual arrancó la app, pero System UI dejó de responder durante el inicio de sesión.
- **Siguiente paso:** probar en un móvil la compra y su aplicación al guardado, y que dos jugadores puedan iniciar la misma sala randomizada. Preparar una versión firmada y aplicar la migración en el VPS cuando se autorice la publicación.

### Ofertas del día por sala

- **Implementación:** Premios → Tienda muestra dos artículos especiales por sala. La rotación se calcula en PocketBase y cambia a las 00:00 UTC. Los miembros comparten selección y precios de referencia y oferta. Cada jugador puede comprar una unidad de cada artículo por rotación. El catálogo fijo sigue disponible debajo y el interruptor de tienda del admin cierra ambos. Android muestra la cuenta atrás y renueva las ofertas si la pestaña sigue abierta.
- **Persistencia:** se reutilizan los recibos de la migración 15 y las ediciones pendientes de la partida. Un reintento con el mismo identificador devuelve el mismo recibo. Una oferta vencida sin compra previa se rechaza.
- **Servidor:** pasaron 101 pruebas en PocketBase desechable. Se comprobaron la selección compartida, el cargo del precio del servidor, el rechazo al intentar repetir la compra, la caducidad y el cierre de la tienda. También se verificó la transición de la rotación a medianoche con fechas fijas.
- **Android:** 205 pruebas correctas y 1 omitida por falta de un SAV real de prueba. Compose comprobó el precio rebajado y la confirmación de una oferta. El APK debug compiló y se verificó su firma.
- **Randomizado:** con iniciales activados todos los jugadores de la sala reciben las mismas tres opciones de inicial. Pueden elegir opciones distintas al jugar. La semilla y el hash de la ROM son comunes.
- **Estado:** cambios locales en la misma rama. Queda el recorrido manual y la publicación de la beta.

### Randomizado avanzado con ZX

- La configuración de sala admite presets Original, Rutas e iniciales, Entrenadores y Liga y Caos. Puede editar los ajustes de Esmeralda por categoría, importar un preset BPES de ZX 4.6.1 y exportar el ajuste como `.rnqs`.
- El motor Gen 3 de ZX 4.6.1 queda integrado en `randomizer-zx/` con su licencia y atribución. El APK genera la ROM localmente desde BPES revisión 0. La integración usa el diccionario de nombres incluido en ZX. [Código original fijado](https://github.com/Ajarmar/universal-pokemon-randomizer-zx/tree/7f00eb866ed35c8fe3963f078b6a2e0979dc2b8c).
- Las salas de semilla común conservan el hash del resultado. Para una sala de semillas individuales, se conserva la huella de los ajustes y cada semilla se deriva de la sala y del miembro. El mismo miembro recupera una ROM idéntica en otro dispositivo. Ambos modos fijan los ajustes al crear la sala y conservan la compatibilidad con las salas anteriores. El emulador integrado usa las curvas, estadísticas y movimientos de la ROM generada al leer y editar el guardado.
- Pasaron 102 pruebas de PocketBase. Se generó dos veces la misma ROM de Esmeralda con el mismo preset y la misma semilla, y se comprobó que otra semilla daba iniciales distintos. Se verificó el intercambio de presets `.rnqs`.
- Pasaron 209 pruebas de Android y 66 de core-gen3. Se omitió una prueba de cada módulo por falta de un SAV real. Compose comprobó el preset, la modificación de una regla y la elección de semillas individuales.
- Los cambios quedan en la rama local. Falta el recorrido manual en un móvil y la publicación de la beta.

## Beta 0.2.4 publicada · 4 de diciembre de 2026

- Android (`versionCode` 7) incorpora la economía de sala con ofertas cada 24 horas, misiones, reto diario, rasca y gana y gachapón. Los administradores pueden editar el reglamento avanzado. El randomizado ZX ofrece presets editables y semillas comunes o individuales.
- Publicada en [lockemon.es](https://lockemon.es/#beta) y en la [release pública v0.2.4](https://github.com/daespasa/lockemon/releases/tag/v0.2.4) desde `b4ebb1a`. El repositorio es público y la web enlaza el [archivo de fuentes de la versión](https://lockemon.es/fuentes/lockemon-0.2.4-fuentes.tar.gz).
- Migración 15 ensayada en una copia de producción y aplicada en el VPS. Copia previa en `/var/backups/lockemon/release-0.2.4.XbudlcMy`. La API pública anuncia el APK 0.2.4 con el SHA-256 `ff591e4dde4b4de994faa6fb2521c5178d47d3bca5ac6e62a8962758aaaa8251`. La landing pública se verificó contra el HTML compilado y con dos pruebas Playwright.
- La compilación de release pasó R8 y lint. Firma cotejada con 0.2.3. En Android virtual se instaló 0.2.3, se actualizó sobre ella a 0.2.4 y se comprobó el arranque. Queda probar en móvil físico la compra y su aplicación a un guardado, y la entrada de dos jugadores en una sala randomizada.

## Revisión de diseño, accesibilidad y marca · 10 de diciembre de 2026

Trabajo en la rama `feat/mejoras-diseno-web-y-app` (`99c29b3`, `901dfb3`, `322a04e`, `ec084e5`, `3d88a21`, `9dfdb01`), fusionado a `main` y desplegada la landing en Contabo.

- **Landing (`web/`):** hero centrado en el Diario en directo (`diario.mp4`), aclaración real del comportamiento de emuladores externos (sin prometer importación de guardados), retirada de sprites de personajes de la franquicia de `RouteScene.astro` y `TrailSprite.astro` y de la carpeta obsoleta `web/public/media/escenas/` (sustituidos por paisajes propios e iconos pixel art SVG en `pixels.ts`), tipografía sans legible para texto largo, rejilla equilibrada de 3 columnas para novedades 0.2.4, marco GBA real en `BetaPanel`, franja de modalidades en `#como-va`, 2 preguntas nuevas en FAQ, crédito a Randomizer ZX 4.6.1, cierre del menú móvil con `Escape` y clic exterior, objetivos táctiles ≥ 44 px y fondo de alto contraste en móvil para `.chapter-notes`.
- **App (`app/`, `DESIGN.md`):** contraste WCAG AA (`onSectionColor()`) en `TabCard`, `SectionTabs`, `SmallTabs` y `RoomAction`; indicadores `▲`/`▼` y `stateDescription` de naturaleza en `MonSummary`; unificación en `ui/gba/` (`GbaTextField`, `GbaLoadingBar`, `GbaLoadingDots`, `GbaDivider`, `RoomAction` con foco y pulsación); estados vacíos en Cajas, Muertos y Mis salas; respeto a `levelCap` en el Diario; aviso `pendingRewards` descartable e indicador `"Guardado"` en `EmulatorScreen`; vocabulario coherente («muertos», «Resumen del año», «Locke en solitario», `PauseOptions`, `PEQUEÑOS/MEDIANOS/GRANDES`); indicador de pasos 1/3–3/3 y acceso directo a `RANDOMIZADO` al crear sala; pestañas de `RewardsScreen` sin corte en 360 dp, cancelación en tienda y cuadrículas de avatar/banner en `TrainerScreen`.
- **Correcciones detectadas en el dispositivo físico (`app/`):**
  - `AppNav.kt`: `DisposableEffect(pb)` capturaba la referencia mutable y cerraba el cliente nuevo al cambiar de servidor durante el login (`DisposableEffect(activePb)` corrige el cierre prematuro). Regresión cubierta en `AppNavTest` (`loginWithDifferentServerKeepsNewClientOpenAndLoadsRooms`).
  - `TrainerScreen.kt`: añadido `.clipToBounds()` al `Canvas` de `Banner` para evitar un desbordamiento horizontal de 2–3 px en miniaturas como `Cueva` y `Sendero de ceniza`.
- **Verificación web:** compilación limpia (`astro build`, 5 páginas, sin `media/escenas`) y `playwright test` (`25 passed, 1 skipped` — `beta against PocketBase` omitida por requerir `LOCKEMON_WEB_TEST_URL`). Revisión visual en `1440×900`, `1024×768` y `360×800`.
- **Despliegue de la landing (Contabo):** sincronizado `web/dist/` sobre `/opt/apps/lockemon/web/` preservando `/opt/apps/lockemon/web/fuentes/` y `/opt/apps/lockemon/release/` (`0.2.4`). Verificado en vivo en `https://lockemon.es`: HTTP 200 en `/`, los nuevos paisajes (`/media/mirador.webp`, `/media/centro.webp`, `/media/gimnasio.webp`, `/media/cementerio.webp`, `/media/liga.webp`), `/media/diario.mp4`, todos los bundles `_astro/*.js`, `/fuentes/lockemon-0.2.4-fuentes.tar.gz`, páginas legales (`/aviso-legal/`, `/privacidad/`, `/condiciones/`, `/cookies/`), `GET /api/lockemon/beta` (100 plazas disponibles) y `GET https://api.lockemon.es/api/lockemon/app/latest` (`0.2.4`, código `7`), y HTTP 404 en `/media/escenas/ash.webp`.
- **Verificación Android:** `./gradlew :core-gen3:test :app:testDebugUnitTest :app:assembleDebug` en verde tras la última edición (`core-gen3`: 65 pasadas, 0 fallos, 2 omitidas: `EmeraldRandomizerTest.spanishBaseRomProducesReproducibleDifferentRooms` y `RealSaveTest.readsRealSaveIfProvided`; `app`: 221 pasadas, 0 fallos, 2 omitidas: `RealStatsTest.calculatedStatsMatchSavedPartyStats` y `ZxSettingsTest.advancedPresetPatchesSpanishEmeraldReproducibly`).
- **Revisión cruzada (Codex):** 2 hallazgos confirmados y corregidos (truncado del precio en confirmación de `ShopPanel` a 360 dp y rama `shop_offer` inalcanzable frente al servidor).
- **Móvil físico (ADB, `CPH2797` `3B162A00BTF00000`, `1080×2374`):**
  - Con servidor local efímero (`server/Dockerfile` + `adb reverse tcp:8090 tcp:8090`) y datos de prueba sembrados (`Los de Hoenn`, `Liga de Hoenn`): verificadas con capturas y cero errores en `logcat` (`AndroidRuntime:E`) `TitleScreen`, `WelcomeScreen`, `CredentialsWindow`, `Mis salas` (vacío y con sala), `Mundo Locke`, `TrainerScreen` (`ESTADÍSTICAS`, `EDITAR FICHA` tras `clipToBounds()`, `RESUMEN DEL AÑO`), `OptionsScreen`, `Crear sala` (`PASO 1/3`), `DiarioScreen` (estado con `levelCap`, bloque combinado de tiradas/recompensas, `HOY EN EL GRUPO`, mapa con zoom, `ENTRENADORES`, `INVITAR`), `PartidaScreen` (`EQUIPO`, `MonSummary` `INFO`/`ESTAD.`, `CAJAS` vacío, `MUERTOS`), `RewardsScreen` (4 pestañas completas, `RULETA`, `TIENDA` con `CONFIRMAR`/`CANCELAR`, `RETOS`, `JUEGOS`, `PENDIENTES`), `AdminScreen`, `GiftSheet` y `ReglamentoScreen`.
  - Limitación: `bash tools/fetch-core.sh` falló por discrepancia de suma (`SHA-256 mismatch for x86_64`), por lo que el APK debug se probó sin `jniLibs` y no se ejecutó emulación en partida ni `save_apply` con núcleo nativo.
  - Limpieza posterior: contenedor y túnel detenidos, app reinstalada limpia en el `CPH2797` sin sesión local ni apunta a `127.0.0.1:8090`.
- **Siguiente paso:** para publicar el APK Android `0.2.5` (`versionCode` 8), preparar en un equipo con el keystore de firma (`~/.keystores/lockemon-release.jks` y `~/.gradle/gradle.properties`) los núcleos mGBA actualizando y verificando las sumas de `tools/fetch-core.sh`, compilar el release firmado y subir el APK + manifiesto + fuentes a `/opt/apps/lockemon/release/` y GitHub Releases.

## Beta 0.2.5 publicada · 10 de diciembre de 2026

- **Web y marca (`408356b`, `ad0deaf`):** restaurados en `web/` los sprites animados originales (`web/public/media/escenas/`, `RouteScene.astro` y `TrailSprite.astro`) manteniendo las mejoras de accesibilidad, texto y diseño de la sesión anterior, y actualizada la landing y el enlace de fuentes a `0.2.5`. Añadido soporte nativo de modo oscuro (`color-scheme: light dark`, `darkreader-lock`, paleta y marcos GBA SVG oscuros en `@media (prefers-color-scheme: dark)`). Compilación y Playwright en verde (`26 passed, 1 skipped` — `beta against PocketBase` omitida por requerir `LOCKEMON_WEB_TEST_URL`).
- **Firma y núcleos (`app/build.gradle.kts`, `tools/fetch-core.sh`, `deploy/caddy/lockemon.caddy`):** configurado este equipo como generador de release con nuevo almacén de claves fuera de Git (`~/.keystores/lockemon-release.jks` y `~/.gradle/gradle.properties`, huella SHA-256 `BB:6C:FE:5D:6E:64:4E:32:25:77:32:DC:B3:54:91:2F:DE:52:27:AD:50:13:DD:E5:B3:B6:2C:CE:AF:E6:2D:25`; **guardar copia fuera del equipo**). Añadida esta huella junto a la de `0.2.4` (`CC:9F:...`) en `/.well-known/assetlinks.json`. Actualizados los hashes de `tools/fetch-core.sh` (mGBA nightly 2026-12-10, `arm64-v8a` y `x86_64`) e incrustados ambos `.so` en el APK.
- **Compilación y pruebas Android:** `./gradlew :core-gen3:test :app:testDebugUnitTest :app:lintVitalRelease :app:assembleRelease` en verde (`core-gen3`: 65 pasadas, 0 fallos, 2 omitidas; `app`: 221 pasadas, 0 fallos, 2 omitidas; `:app:lintVitalRelease` y R8 pasados; `:app:lintRelease` reportó 9 errores preexistentes ajenos a esta versión: `RestrictedApi` en `MainActivity.kt:34` y 6 `ProduceStateDoesNotAssignValue`). Verificada la firma con `apksigner` y probado el arranque en el `CPH2797` (`349 ms`, cero errores en `logcat`).
- **Publicación (`v0.2.5`):** Android `0.2.5` (`versionCode` 8, `12 213 436` bytes, SHA-256 `249fbedbdd108418fab96a1a3bff78b285bc27c705488fc52997366ab7a70908`) publicado en [lockemon.es](https://lockemon.es/#beta), en [la release pública v0.2.5](https://github.com/daespasa/lockemon/releases/tag/v0.2.5) y con el [archivo de fuentes 0.2.5](https://lockemon.es/fuentes/lockemon-0.2.5-fuentes.tar.gz). Copias previas en Contabo: `/var/backups/lockemon/release-0.2.5.20261210164241` y `/opt/proxy/lockemon.caddy.bak-20261210`. Comprobados en vivo HTTP 200 en `/`, `/media/escenas/*.webp`, `/_astro/*.js`, `/fuentes/lockemon-0.2.5-fuentes.tar.gz`, `/.well-known/assetlinks.json`, `/api/lockemon/beta` (`100` plazas) y `https://api.lockemon.es/api/lockemon/app/latest`.
- **Nota para jugadores de `0.2.4` y siguiente paso:** al haberse generado un keystore nuevo en este equipo, quienes tengan instalada `0.2.4` deben desinstalarla antes de instalar `0.2.5`. Queda pendiente probar en móvil físico una partida completa en sala randomizada entre dos jugadores y el ciclo completo de compra tienda + `save_apply` dentro del emulador.

## Rediseño visual del reglamento y presets de randomizado · 10 de diciembre de 2026

Trabajo en la rama `feat/ajustes-visuales-locke-randomizado` (`fe056ff` y cierre tras revisión cruzada; pendiente de fusión y despliegue).

- **App (`ReglamentoScreen.kt`, `RuleControls.kt`, `RandomizerOptions.kt`, `Rules.kt`):**
  - Sustituida la navegación plana en 8 submenús de texto por un panel visual Ventanas Esmeralda en 3 pestañas (`REGLAS` · `RANDOM` · `ECONOMÍA`) con barra fija inferior (`VOLVER` / `CREAR SALA` o `GUARDAR REGLAS`).
  - Nuevos controles táctiles (`PresetCard`, `ChipSelector`, `GbaToggleRow`, `GbaStepperRow`, `ExpandableSection`, `StatusPill`) y bloques colapsables con contador de opciones activas y visibilidad contextual (ocultando únicamente las sub-opciones dependientes cuando su opción padre está desactivada o en `Originales`, manteniendo accesibles los ajustes independientes de `Randomizer.java`).
  - Cuatro perfiles del randomizado calibrados para Esmeralda (`Original`, `Equilibrado`, `Completo`, `Caos total`) con Pokédex Nacional al inicio, evoluciones imposibles activadas, captura mínima, mejoras QoL en tarjeta dedicada y protecciones anti-softlock (`allowWonderGuard = false`, filtros de habilidades trampa/negativas en `LEAGUE` y `CHAOS`).
- **Presets del Locke (`server/pb_hooks/lib/rules.js`, `Rules.kt`, `test_api.py`):**
  - Diferencias reales entre `Ruta tranquila` (sin vidas ni tope, tienda barata con `Revivir`, ruleta sin castigos), `Nuzlocke clásico` (tope del líder, sin `Revivir` en tienda, ruleta equilibrada) y `Hardcore` (`altomando`: 5 vidas, Modo Fijo, sin objetos en combate, sin tienda ni `Revivir`). Las salas ya creadas conservan su JSON resuelto.
- **Pruebas y revisión cruzada:**
  - Android tras la última edición (`./gradlew :core-gen3:test :app:testDebugUnitTest :app:assembleDebug`): `core-gen3` 65 pasadas, 0 fallos, 2 omitidas; `app` 222 pasadas, 0 fallos, 2 omitidas (`ReglamentoScreenTest` + `ZxSettingsTest` cubren tarjetas, límites `0..100 000` y flags independientes).
  - Servidor en PocketBase efímero (`server/tests`): `test_api.py` + `test_legal.py` **83 pasadas + 2 `test_zz*` en verde** (`OK`). (`test_beta.py` alcanzó 17/18; `test_latest_returns_manifest` falló únicamente por existir ya `deploy/release/latest.json` de `0.2.5`.)
  - Revisión cruzada (`revision-cruzada --revisor codex --base main`): 4 hallazgos confirmados y atendidos — retirada la opción inerte `Modo carrera de ZX` (`isRaceMode`), subidos topes de monedas/precios a `0..100 000`, expuestos flags independientes de `Randomizer.java` fuera de `wildPokemonMod != UNCHANGED` / `staticPokemonMod != UNCHANGED` / `trainersMod != UNCHANGED`, y documentada la secuencia de despliegue frente a `rules.js`.
- **Siguiente paso:** cuando se autorice publicar, desplegar **primero** `server/pb_hooks/lib/rules.js` en Contabo antes de compilar y publicar el APK `0.2.6` (evitando desfase de presets frente a clientes nuevos), fusionar a `main` y probar en dispositivo si se desea.

## Beta 0.2.6 publicada · 10 de diciembre de 2026

- **Publicación (`v0.2.6`, `0563364` en `main`):** fusionada la rama `feat/ajustes-visuales-locke-randomizado` y subida la versión a `0.2.6` (`versionCode` 9), manteniendo exactamente el mismo certificado de firma que `0.2.5` (`bb6cfe5d6e644e32257732dcb354912fde5227ad5013dde5b3b62cceafe62d25`) para permitir la actualización directa desde `OPCIONES → VERSIÓN` sin desinstalar.
- **Contabo y GitHub:** copia previa en `/var/backups/lockemon/release-0.2.6.20261210175651`. Desplegado en orden estricto primero `server/pb_hooks/lib/rules.js` con reinicio y chequeo de salud de `lockemon-pocketbase-1`, después la landing `0.2.6` + [archivo de fuentes 0.2.6](https://lockemon.es/fuentes/lockemon-0.2.6-fuentes.tar.gz) (conservando `0.2.4` y `0.2.5`) y finalmente `lockemon.apk` + `latest.json` (`12 246 204` bytes, SHA-256 `a70f5b487b45c130198d7ff9ab7c17e93a06d57ef3189fcf7b7e2137d2f57ce9`, con `libmgba_libretro_android.so` `arm64-v8a` y `x86_64`). Publicada [la release v0.2.6 en GitHub](https://github.com/daespasa/lockemon/releases/tag/v0.2.6).
- **Verificación de compilación y en vivo:** web `npm run build && npm test` (`26 passed, 1 skipped`), Android `./gradlew :core-gen3:test :app:testDebugUnitTest :app:lintVitalRelease :app:assembleRelease` (`core-gen3`: 65 pasadas / 2 omitidas; `app`: 222 pasadas / 2 omitidas; `lintVitalRelease` y R8 en verde), y en producción HTTP 200 en `https://api.lockemon.es/api/health`, `/api/lockemon/app/latest` (`0.2.6` código 9), `https://lockemon.es/`, `/fuentes/lockemon-0.2.6-fuentes.tar.gz` y `/api/lockemon/beta` (`100` plazas).
- **Siguiente paso:** actualizar en el móvil desde `OPCIONES → VERSIÓN` y comprobar visualmente las pestañas de `Reglas`, `Random` y `Economía` al crear o editar una sala, más el juego en partida randomizada entre dos jugadores.

## Contratos para las siguientes tareas

- Reglamento (`rooms.rules`, versión 1): lo resuelve `server/pb_hooks/lib/rules.js` a partir de `{ preset, overrides }`. Reglamentos de serie `tranquila`, `clasico` (por defecto) y `altomando`. Claves: `lives {mode none|player|group, count}`, `levelCap {mode free|leader|fixed, level}`, `ending hall_of_fame|admin`, `afterBadge`, `eggEvery`, `randomMonEvery`, `noLegendaries`, `coins`, `shop`, `roulette`. Un override desconocido o fuera de rango da 400 con `rules.<campo>`.
- `POST /api/lockemon/rooms/{id}/rules` (admin, editable en cualquier momento) y `POST /api/lockemon/rooms/{id}/close` (admin; 409 si ya terminó). La opción `resetPreset` vuelve a cargar los valores de serie, y una edición parcial del mismo reglamento conserva el resto del JSON.
- `roulette_spins` guarda una tirada por miembro y medalla. `POST /api/lockemon/roulette/{id}/spin` devuelve el mismo resultado al repetir una petición del dueño. `GET /api/lockemon/trainers/{id}` está disponible para el titular y quienes comparten sala. Las fichas de compañeros omiten el nombre de sus salas privadas.
- Final del locke: gana el primero cuyo resumen trae `hallOfFame` (indicador `FLAG_SYS_GAME_CLEAR`, 0x864) con 8 medallas ya en la partida anterior. `lib/ending.js#finishRoom` guarda `rooms.result {reason, winner, ranking}`, `status = finished`, el evento `locke_end` y una fila de `locke_history` por jugador (visible para uno mismo y quien comparte sala). Eventos nuevos: `life_lost`, `eliminated`, `hall_of_fame`, `locke_end`. `members.usage` cuenta snapshots por especie en el equipo.
- El servidor rechaza un resumen con más de 6 Pokémon en el equipo.
- `pending_edits` (`room`, `member`, `op`, `status pending|applied|failed`, `source`, `reason`, `applied`): las ve el dueño del miembro y los admins (`room.admins.id ?=`; `room.admins ?=` no funciona a través de la relación). Operaciones (`op`): `give_item {item 1–376, qty 1–999}`, `remove_item`, `give_pokemon {species 1–411, level 1–100}`, `give_egg {species}`; las valida `lib/edits.js#validateOp` y las crea `createEdit(app, room, member, op, source)` (la ruleta y la tienda del subproyecto 3 la reutilizarán). `POST /api/lockemon/rooms/{id}/edits {member, op}` (admin) y `POST /api/lockemon/edits/{id}/ack {status, reason?}` (dueño; 409 si no está pendiente).
- `core-gen3`: `SaveEditor.apply(sram, edits, data)` devuelve `EditOutcome(sram, results)` o null si la partida no se lee; motivos de fallo `invalid`, `bag_full`, `not_enough`, `boxes_full`, `unknown_item`, `unknown_species`. El paquete de datos incluye `learnsets`, `moves.pp`, `species.egg_cycles` e `items.pocket` (`build_assets.py --editor-data`).

- Los clientes crean salas mediante `POST /api/lockemon/rooms` y se unen mediante `POST /api/lockemon/join`. El servidor crea el miembro y su evento de entrada.
- Cada resumen lleva `saveIndex` de la SRAM. PocketBase responde HTTP 409 cuando recibe un índice anterior o duplicado. La cola retira esa subida sin perder un guardado más reciente y guarda un aviso (`upload_conflicts`, Room v3) que la app muestra una vez: «Tu partida es más antigua que la del servidor; pide al admin que la reinicie si has reinstalado la app».
- Nueva base: el servidor acepta un `saveIndex` anterior o igual si el `trainerId`/`secretId` del resumen cambia (otra partida) o si el miembro tiene `reset_baseline = true`. Esa snapshot no genera eventos, conserva `dead_pids` y deja `reset_baseline` en `false`. `reset_baseline` (bool en `members`) solo lo cambia el superusuario; la regla `members.updateRule` lo bloquea al cliente.
- `SaveSummary.daycare` (JSON `daycare`, lista vacía por defecto): los dos Pokémon de la Guardería (`SaveBlock1 + 0x3030`, `DaycareMon` de 0x8C bytes con el `BoxPokemon` delante). El servidor los cuenta como presentes: ni baja ni captura.
- La SRAM estable se escribe siempre en el `.sav` local, aunque el parser no la entienda; solo la que se puede leer se sube. `SaveFile.parse` acepta SRAM de 0x20000 bytes o más (mGBA añade un pie de RTC de 16 bytes, 0x20010) y `withBlocks` conserva esos bytes finales.
- Sesión: `AuthRepository.restore()` renueva el token con `POST /api/collections/users/auth-refresh` y lo guarda. Un 401 (al renovar o en cualquier llamada autenticada) borra la sesión y lleva al login con «Tu sesión ha caducado. Vuelve a iniciar sesión». Sin red se sigue con el token guardado. El trabajo de subida devuelve `retry` si no hay sesión o ha caducado, así la cola sigue tras volver a entrar.
- Límites de peticiones (migración `3_rate_limits.js`, por IP; los superusuarios no cuentan): `*:auth` y `POST /api/lockemon/join`, 5 cada 10 s.
- La prueba opcional con partida real necesita `LOCKEMON_TEST_SAVE`. Las verificaciones de juego y rendimiento en dispositivo se registran cuando se ejecuten.

## Entrega 1 · Continuidad de partida y gestión de sala · 10 de diciembre de 2026

Rama local `feat/continuidad-y-gestion-sala`, basada en `main` (`5130fe3`). Implementación del servidor en `a257118` y de Android en `aa19296`. [Plan maestro](superpowers/plans/2026-12-10-roadmap-post-0.2.6.md#entrega-1--continuidad-de-partida-y-gestión-de-sala).

- **Restauración.** `GET /api/lockemon/rooms/{id}/backup` devuelve el último SAV legible del solicitante en binario, con índice y fecha en las cabeceras. En Android se ofrece al jugar sin guardado local, desde Partida y tras un HTTP 409 de subida. Verifica los sectores con `SaveFile.parse` y coteja el índice antes de guardar con `AtomicFile`. Al reemplazar un SAV legible, guarda la copia `.sav.prev`. Disponible para el emulador integrado.
- **Gestión de sala.** Admin permite dar recompensas, reiniciar la base, gestionar roles como propietario y expulsar con confirmación. Cualquier miembro puede salir desde Opciones. Si quedan jugadores, el último administrador debe nombrar a otro antes de salir. El propietario que sale cede el rol a otro administrador. Al salir el último miembro, la sala queda cerrada. La expulsión y la salida borran los eventos, las recompensas y las snapshots de esa membresía. Se conserva el historial de clasificación ya registrado y el SAV local. [Decisión técnica](adr/2026-12-10-continuidad-y-salida-de-sala.md).
- **Cuenta.** «¿OLVIDASTE LA CLAVE?» solicita el restablecimiento con el correo introducido y muestra una confirmación neutra. Android muestra un error si falla la petición. La confirmación de PocketBase no acredita la entrega del correo. El envío real depende de SMTP y queda pendiente de comprobar.
- **Pruebas.** Se reprodujeron primero los HTTP 404 de las rutas nuevas y la ausencia de la acción de recuperación en Compose. `PYTHONPATH=server/tests python3 -m unittest server/tests/test_api.py server/tests/test_legal.py` pasó **89 pruebas** contra PocketBase 0.43.0 en Docker, en loopback, con almacenamiento temporal y los hooks y migraciones montados. PocketBase aceptó las cabeceras de prueba `X-Forwarded-For` conforme a la migración existente.
- **Android.** `./gradlew :core-gen3:test :app:testDebugUnitTest :app:lintRelease :app:assembleDebug --continue`, con JDK 17. Pasaron **65** pruebas de core-gen3 y **228** de Android, con dos omisiones por módulo que requieren una ROM o un SAV real. Compose comprobó la oferta de restauración tras 409, la restauración antes de abrir el emulador, la gestión de miembros, la salida desde Opciones, la recuperación de clave y objetivos táctiles de al menos 44 dp en las confirmaciones nuevas. `assembleDebug` generó el APK. `lintRelease` informó de los **9 errores preexistentes** registrados en 0.2.5 (tres de `RestrictedApi` y seis de `ProduceStateDoesNotAssignValue`) y **37 avisos**.
- **Limpieza.** Se retiró el contenedor temporal y `./gradlew --stop` detuvo dos daemons.
### Correcciones de la revisión cruzada

- Una subida aceptada borra el conflicto del miembro y confirma la fila pendiente en la misma transacción de Room. Cancelar una restauración manual deja que el próximo HTTP 409 abra su aviso.
- Salir voluntariamente evita el error espurio de sala desaparecida si PocketBase notifica el cambio por SSE. Si falla la salida, se conserva la sala y se reanuda su seguimiento.
- La recuperación de clave conserva el botón y el foco durante la petición. El botón permanece deshabilitado hasta que responde el servidor.
- Las cuatro regresiones fallaron antes de corregirlas. La prueba de salida envía un evento SSE al recibir `POST /leave`. La prueba de recuperación simula una respuesta pendiente.
- **Verificación.** `./gradlew :core-gen3:test :app:testDebugUnitTest :app:assembleDebug` con JDK 17. Pasaron 65 pruebas de Gen 3 y 231 de Android, con dos omisiones por módulo por falta de una ROM o un SAV real. APK debug generado.
- **Cierre.** Revisión cruzada aprobada por el usuario. `main` local quedó en `8635983` mediante fast-forward. Quedan pendientes el recorrido con el emulador integrado en dispositivo real y la comprobación con TalkBack.

## Entrega 2 · Avisos push · 10 de diciembre de 2026

Rama local `feat/notificaciones-push`, desde `main` en `8635983`. Tareas 1–3 implementadas. [Plan maestro](superpowers/plans/2026-12-10-roadmap-post-0.2.6.md#entrega-2--notificaciones-push-fcm-tareas-13).

- **PocketBase.** `m016_push_tokens.js` crea tokens únicos y privados por cuenta y una cola privada de avisos. Los hooks del Diario y de recompensas encolan después de guardar. Un cron consume la cola cada minuto y limita cada llamada al puente a 2 s. Así, ni una caída del puente ni varios eventos en una misma snapshot hacen que escribir el guardado espere a FCM. Se resuelven los destinatarios al enviar. Se avisa a los dispositivos de los compañeros, y una recompensa solo llega a su destinatario. Al cerrar un locke se excluye al iniciador del cierre aunque otro jugador lidere la clasificación. El envío es de mejor esfuerzo. Los avisos vencidos o fallidos se descartan.
- **Puente FCM.** Servicio Python con OAuth reutilizable, limpieza de tokens `UNREGISTERED` y dependencias fijadas con hashes. Compose ofrece el perfil opcional `push`, sin puertos publicados, con el archivo de cuenta de servicio montado en solo lectura. [Configuración del puente](../deploy/README.md#avisos-fcm).
- **Android.** Canal `room_activity`, permiso desde Android 13 al entrar en una sala, ajuste AVISOS, sincronización del token al iniciar sesión y al renovarlo, y apertura directa de la sala desde el extra `room`. Desactivar avisos o cerrar sesión retira el dispositivo de PocketBase. Si la baja falla, Android intenta invalidar el token en Firebase. Si ambos servicios son inaccesibles, la retirada inmediata queda sin confirmar. El plugin de Google Services se aplica solo al existir `app/google-services.json`.
- **Servidor verificado.** `python3 -m unittest server/push/test_app.py` pasó **5 pruebas** en un entorno aislado con Python 3.12 y `uv`. La imagen del puente compiló. Las dos configuraciones de Compose se validaron con un entorno vacío de prueba. `PYTHONPATH=server/tests python3 -m unittest server/tests/test_api.py server/tests/test_legal.py` pasó **92 pruebas** contra PocketBase efímero en Docker con un puente simulado. Se probó primero la subida con el puente ausente. La migración 16 se aplicó, se revirtió y volvió a aplicarse.
- **Android verificado.** `./gradlew :core-gen3:test :app:testDebugUnitTest :app:lintRelease :app:assembleDebug --continue`, con JDK 17 y sin `app/google-services.json`. Pasaron **65 pruebas de Gen 3 y 235 de Android**, con dos omisiones por módulo por falta de una ROM o un SAV real. Compose comprobó el registro y la baja al cambiar AVISOS o cerrar sesión y la apertura de sala desde el extra. Se generó el APK debug. `lintRelease` informó de los **9 errores preexistentes** y 41 avisos.
- **Limpieza.** Se retiraron los contenedores y la red de pruebas. `./gradlew --stop` detuvo el daemon.
- **Tarea 4 bloqueada.** Pendientes `app/google-services.json` y `fcm-service-account.json`, que debe proporcionar el usuario. La activación en el VPS y la entrega real en un dispositivo se verificarán entonces, previa autorización.
- **Siguiente paso.** Revisión cruzada de las tareas 1–3 antes de fusionar o empezar la Entrega 3.

### Correcciones de la revisión de la Entrega 2

- El puente envía mensajes de datos agrupados por destinatario. Android publica el aviso solo si AVISOS está activado y el destinatario coincide con la sesión local. Así, un aviso en tránsito se descarta después de cerrar sesión, cambiar de cuenta o desactivar AVISOS.
- Al detectar una sesión caducada, se programa la invalidación del token de Firebase. El trabajador reintenta con red disponible. Si falla el registro desde la interfaz, se programa esa misma sincronización aunque el token del móvil no haya cambiado.
- Pasaron **92 pruebas** de PocketBase en Docker y **5** del puente en un entorno `uv` con Python 3.12. Con JDK 17, `./gradlew :core-gen3:test :app:testDebugUnitTest :app:assembleDebug` pasó con **65** pruebas de Gen 3 y **238** de Android, con dos omisiones por módulo. Las pruebas nuevas cubren avisos tardíos, sesión caducada y reintento tras un HTTP 503.
- **Móvil conectado.** Una variante temporal con otro identificador de aplicación se instaló y arrancó. Android entregó un intent simulado con `room` a la actividad abierta. Se retiró la variante y se conservó la instalación habitual. La prueba de recepción por FCM sigue pendiente de la tarea 4.
- **Siguiente paso.** Validar el cierre de la Entrega 2 antes de fusionar o empezar la Entrega 3.

- **FCM real en el móvil.** Se instaló una variante de prueba con identificador independiente, conectada por ADB a PocketBase y al puente local. Android concedió el permiso, PocketBase registró un dispositivo y el cron procesó una medalla sintética. El aviso apareció en el canal `room_activity` con la app en segundo plano. Al tocarlo se abrió «Sala FCM local». La prueba utilizó Firebase real y cuentas sintéticas. La activación en Contabo queda pendiente.

## Entrega 3 · Reacciones rápidas en el Diario

Rama `feat/diario-reacciones`, desde `main` local en `129a335` tras la prueba real de FCM.

- `m017_event_reactions.js` permite reacciones en capturas, bajas y medallas. PocketBase comprueba la pertenencia a la sala para leer y cambiar reacciones. La API recibe el estado deseado (`active`) y aplica el cambio en una transacción. Repetir la petición conserva el mismo resultado. Límite de 40 peticiones por IP cada 10 segundos.
- El Diario y su historial muestran Respeto, Ánimo, Fuego y Sorpresa. Las reacciones propias se actualizan al confirmar el servidor y las del grupo llegan por SSE. Los controles usan Ventanas Esmeralda, tienen objetivos táctiles de al menos 44 dp y anuncian el contador y la selección. Los servidores anteriores a la migración conservan el Diario operativo.
- Pasaron **93 pruebas** de API y legal en PocketBase efímero. `m017` se aplicó, se revirtió y volvió a aplicarse. La prueba de Compose falló antes de implementar los controles y luego comprobó alta, baja y actualización del contador por SSE.
- Con JDK 17, `./gradlew :core-gen3:test :app:testDebugUnitTest :app:lintRelease :app:assembleDebug --continue` generó el APK debug. Pasaron **65 pruebas** de Gen 3 y **239 de Android**, con dos omisiones por módulo. `lintRelease` sigue fallando con los **9 errores preexistentes** y 41 avisos.
- **Siguiente paso.** Revisión cruzada de la Entrega 3 antes de fusionarla. La prueba del Diario en dispositivo físico y los despliegues en Contabo quedan pendientes.

## Entrega 4 · Torneos con Showdown propio

Rama `feat/torneos-showdown` basada en la Entrega 3 sin fusionarla en `main`.

- Showdown arrancó en Contabo como proyecto Compose independiente bajo `/opt/apps/lockemon-showdown`. La revisión de Showdown está fijada y el servicio escucha en `127.0.0.1:18080`. Se verificó el contenedor saludable, el saludo WebSocket y una simulación Gen 3 con movimientos de ambos jugadores y un ganador forzado de prueba. La API de Lockemon siguió respondiendo.
- La migración `m018_tournaments.js` se aplicó, se revirtió y volvió a aplicarse en PocketBase efímero. Tres pruebas del cuadro inicial pasaron con `node --test server/tests/tournament_bracket.test.cjs`.
- Pendientes el flujo de torneo en PocketBase, la integración autenticada de resultados, la interfaz y el cliente de combate en Android, y el acceso WebSocket público por Caddy.

### Torneos · implementación y verificación global

- Android incorpora la pestaña Torneos con creación, inscripción, sorteo, cuadro, copia del equipo y combate o espectador nativos. Los duelos de Gen 3 muestran los sprites, el historial y los controles de movimiento y cambio. Cuando el duelo termina, PocketBase hace avanzar al ganador, registra el evento y abona la recompensa dentro de una transacción.
- El motor privado reproduce los turnos de forma determinista. Android consulta el estado y envía acciones por la API HTTPS existente. PocketBase filtra los datos de cada jugador, guarda la revisión del combate y evita ejecutar el simulador mientras mantiene el bloqueo de escritura. Showdown queda en loopback y el motor de torneos queda en la red Docker interna.
- La revisión cruzada detectó siete hallazgos. Se documentó la red interna, se añadió resolución explícita para el admin, se exige un límite fijo al crear el formato correspondiente, se valida cada equipo al enviarlo, se sacó la simulación de la transacción, se descartaron respuestas obsoletas de la interfaz y se ordenó el listado por fecha.
- En Docker local pasaron **96 pruebas** de PocketBase API y legal con Showdown real y el puente push simulado. En Contabo, contra PocketBase efímero, pasaron el cuadro de tres jugadores y el torneo resuelto por el motor. Se verificaron también la ida y vuelta de `m018`, el envío de un equipo inválido y el rechazo de acciones de un turno anterior.
- En producción se aplicó `m018` y se cargaron los hooks de torneos. La API devolvió HTTP 200 en salud y HTTP 401 en la ruta de torneos sin sesión. La red del simulador es interna. El APK público permanece en su versión anterior.
- Con JDK 17 pasaron **65 pruebas** de Gen 3 y **241 de Android**, con dos omisiones por módulo. Se generó el APK debug. `lintRelease` conserva los 9 errores preexistentes y 41 avisos.
- En el móvil físico, una variante temporal abrió Torneos, envió el equipo y ejecutó Thunderbolt. El rival sintético respondió por la API. El móvil mostró el resultado y el ganador del cuadro. PocketBase confirmó el torneo y abonó 150 pokédólares. Se retiraron la variante, las instancias temporales y los daemons de Gradle.

## Entrega 5 · Pokémon GBA

Rama `feat/gen3-mas-juegos` basada en la entrega de Torneos. La prioridad siguiente es
Nintendo DS, después de la prueba real de GBA. Boundless Black 2 será la única ROM hack admitida.

- El importador admite Rubí, Zafiro, Esmeralda, Rojo Fuego y Verde Hoja. El catálogo incluye 48 revisiones oficiales de cartucho que se contrastan por código y SHA-1. Las salas antiguas conservan el identificador `emerald-es`. Las demás usan el código GBA y requieren la migración `m019_gen3_games.js`.
- Core y PocketBase distinguen los tres formatos de SRAM. Las pruebas sintéticas cubren checksums, copia alterna, lectura de medallas, escritura de recompensas, validación del progreso contra el SAV, subida y restauración en los tres perfiles. Pasaron 97 pruebas de la API y legal en Docker y la migración se aplicó, se revirtió y volvió a aplicarse.
- Los mapas y el catálogo de rutas de Esmeralda solo se muestran en sus salas. Quedan pendientes los mapas y nombres de lugares específicos de las otras ediciones. El randomizador integrado sigue ligado a Esmeralda en español.
- Falta el recorrido con cartuchos reales en Android, desde importar y arrancar hasta guardar, cerrar, reabrir y restaurar la partida. La rama sigue en local.
- Con JDK 17 pasaron 68 pruebas de Gen 3 y 242 de Android, con dos omisiones por módulo. Se generó el APK debug. La ejecución de `lintRelease` conserva los 9 errores preexistentes y 41 avisos. Se retiraron los contenedores temporales y se detuvo Gradle.
- La revisión cruzada conservó la reimportación segura por hash en las salas antiguas, ocultó las rutas de Esmeralda fuera de ese juego, corrigió el origen de los regalos y requiere un cliente compatible al unirse a una sala nueva. Las sumas de control validan los sectores según el perfil registrado de la sala. El relleno a cero impide usarlas como identificador de edición.

## Beta 0.2.7 publicada

- El código de continuidad, avisos push, reacciones, torneos y GBA quedó integrado en `main`. El APK y las fuentes de la [release 0.2.7](https://github.com/daespasa/lockemon/releases/tag/v0.2.7) proceden de `4189c33`. Código de versión 10.
- En Contabo quedaron activas las migraciones 16 a 19 y los hooks de la misma revisión. PocketBase y el puente push respondieron a sus comprobaciones de salud. La cuenta de Firebase se provisionó fuera de Git y FCM HTTP v1 devolvió HTTP 200 al validar un mensaje desde el VPS sin entregarlo. Showdown conserva su red privada. Respaldo de servidor `/var/backups/lockemon/server-0.2.7-20261210233934`.
- Verificación de Android con JDK 17. Pasaron 68 pruebas de Gen 3 y 242 de Android, con dos omisiones por módulo. `lintVitalRelease` y `assembleRelease` pasaron con Firebase y ambos núcleos mGBA. Se comprobó que la firma coincide con la de 0.2.6. La web pasó 26 pruebas y omitió una.
- El APK de GitHub coincide byte a byte con el local y el de Contabo coincide por SHA-256. El manifiesto de actualización devolvió `0.2.7`, código 10 y SHA-256 `73119f70b18eb9572396b77cad5bbb870c6cbaa57d0fabb22bfc9f0434156c7d`. La landing, las páginas legales, App Links, las fuentes y la consulta de cupo respondieron por HTTPS. Respaldo del APK anterior `/var/backups/lockemon/release-pre-0.2.7-20261210234201`.
- Queda probar el APK público en móvil con cartuchos reales de las tres familias GBA y completar el recorrido de notificaciones en producción. Nintendo DS sigue después de la prueba real de GBA.

## Correcciones tras la revisión de la 0.2.7

- En Contabo, el parche `b6bd53b` carga el reglamento guardado al crear un torneo con límite fijo y al abonar una victoria. El puente avisa de los regalos directos del admin y descarta las compras u otras recompensas de juego que estaban en cola. Los dos hooks desplegados coinciden por SHA-256 con los del repositorio. La API respondió 200 en salud y 401 al consultar la creación de torneos sin sesión.
- En la rama `fix/revision-0.2.7`, Android renueva el token de Firebase si está ligado a otra cuenta y conserva privadas las filas de tokens. Al volver a la app se recalcula el permiso de avisos y Opciones ofrece solicitarlo al reactivar AVISOS. Los torneos ocultan el envío y la copia si el equipo exportado está vacío y muestran la espera tras enviar el equipo.
- La landing describe las cinco ediciones de GBA, los torneos, los avisos, las reacciones y la restauración. El APK y la web públicos siguen siendo los de la 0.2.7. El tag `v0.2.7` ya está disponible en local.
- Queda pendiente publicar el próximo APK y probar en Android los guardados y recompensas con ROMs reales de Rubí/Zafiro y Rojo Fuego/Verde Hoja, además de recibir un aviso real desde el puente de producción. Nintendo DS sigue detrás de esas pruebas.
- La verificación aislada pasó 99 pruebas de servidor con el motor Showdown y un puente push simulado. Las pruebas nuevas cubren el límite de nivel, el abono personalizado sin duplicados, los regalos del admin y las compras que ya estaban en cola. `lintRelease` conserva los 9 errores preexistentes.
- La revisión de los cambios de Android y web añadió acceso explícito a los ajustes de notificaciones y actualizó las instrucciones de compatibilidad. Con JDK 17 pasaron 246 pruebas de Android y 68 de Gen 3, con dos omisiones por módulo. Se generó el APK debug. La landing compiló y pasó 26 pruebas en Chromium, con una omisión para el caso de beta que necesita PocketBase. Se retiraron los contenedores temporales y se detuvo Gradle.

## Beta 0.2.8 publicada · 11 de diciembre de 2026

- Fusionada `fix/revision-0.2.7` en `main` (`c2a036c`, etiqueta `v0.2.8`), `versionCode` 11, con los parches de avisos push (rotación de token al cambiar de cuenta, refresco de permiso en `ON_RESUME`, reactivación desde Opciones y acceso a Ajustes de Android), los bordes de Torneos y la web actualizada con las cinco ediciones GBA y funciones publicadas.
- Verificación previa al empaquetado: `web/` (`npm run build` 5 páginas + Playwright `26 passed, 1 skipped` — `beta against PocketBase`), Android con Temurin 17 (`:core-gen3:test` 68 pasadas / 2 omitidas, `:app:testDebugUnitTest` 246 pasadas / 2 omitidas, `:app:lintVitalRelease` y `:app:assembleRelease`), núcleos mGBA `arm64-v8a` y `x86_64` cotejados con `tools/fetch-core.sh` e incluidos en el APK, firma verificada con `apksigner` (`bb6cfe5d6e644e32257732dcb354912fde5227ad5013dde5b3b62cceafe62d25`, igual que `0.2.5`–`0.2.7`). Tamaño del APK: `12 383 813` bytes; SHA-256: `0589ebd7b49a40a9ee5d6d553d10a793b3faedeb9af320babf4a999def833d33`.
- Publicada la [release v0.2.8 en GitHub](https://github.com/daespasa/lockemon/releases/tag/v0.2.8) (`lockemon.apk`, `12 383 813` bytes) y desplegada en Contabo (respaldo previo en `/var/backups/lockemon/release-0.2.8.20261211000636`), conservando intactos `tournaments.js` y `push.js` ya desplegados y todos los archivos de fuentes anteriores en `/opt/apps/lockemon/web/fuentes/`.
- Comprobado en vivo por HTTPS: `https://api.lockemon.es/api/health` (200), `/api/lockemon/app/latest` (`0.2.8`, código `11`, SHA-256 coincidente), `https://lockemon.es/` (200 con textos `0.2.8`, `Cinco ediciones de GBA` y `Torneos con Showdown`), `/fuentes/lockemon-0.2.8-fuentes.tar.gz` (200) y `/api/lockemon/beta` (`100` plazas).
- Queda por comprobar manualmente en móvil físico el APK `0.2.8` con cartuchos reales de Rubí/Zafiro y Rojo Fuego/Verde Hoja (importación, guardado, cierre/reapertura, recompensa y restauración) más una notificación push real en producción. Nintendo DS sigue después de validar GBA en dispositivo.

## Nintendo DS · Spike NDS-0 · 11 de diciembre de 2026

- `spike/melonds-android` parte de `main` en `914e7d6`. Resultado inicial de FreeBIOS frente a áreas seguras cifradas documentado y resuelto mediante **Go condicionado (Opción A)**: `melonDS DS` con FreeBIOS (`melonds_sysfile_mode=builtin`, `melonds_boot_mode=direct`) para volcados descifrados (*No-Intro Decrypted* y Boundless Black 2), más soporte opcional en el dispositivo (`OPCIONES → BIOS NDS`, `melonds_sysfile_mode=native`) si el usuario aporta sus propias BIOS locales para un volcado cifrado.
- `LibretroDroid 0.13.2` arrancó el programa sintético compatible en el móvil CPH2797 con Android 17. Se verificaron ambas pantallas, el toque inferior y la restauración de un patrón de SRAM de 524 288 bytes, idéntico tras reabrir (~60 fps en carga sintética; APK universal debug +12 452 021 bytes con ambas ABI). La escritura real desde cartucho comercial, carga 3D, audio continuo, rotación y fijación de fuentes GPLv3 quedan incorporadas en `NDS-3`.
- La decisión, las fuentes oficiales, las huellas SHA-256, la configuración y los límites de la prueba quedan en el [ADR de melonDS](adr/2026-12-11-nucleo-nds-melonds.md) y en el [plan NDS](superpowers/plans/2026-12-11-nintendo-ds.md). **NDS-1 queda desbloqueada.** No se modificaron migraciones de PocketBase.

## Nintendo DS · NDS-1 · Abstracción de plataforma y límites

- Implementada en `feat/nds-plataforma-y-servidor` (`f15a821`), desde `main` en `a3fa080`. `m020_nds_games.js` conserva los códigos GBA y añade las familias Gen 4, Gen 5 y `boundless-b2`. El esquema admite hasta 1 MiB de guardado, 24 cajas y 16 medallas. El límite de medalla en `roulette_spins` sube también a 16 para que una recompensa tras la octava medalla de HGSS pueda registrarse. Los perfiles aplican los límites de cada familia y dejan el verificador de NDS pendiente de su lector. Los límites de objetos de Gen 4 y Gen 5 siguen los índices publicados. [Índices Gen 4](https://bulbapedia.bulbagarden.net/wiki/List_of_items_by_index_number_in_Generation_IV), [índices Gen 5](https://bulbapedia.bulbagarden.net/wiki/List_of_items_by_index_number_in_Generation_V).
- Android envía `gen3: true` y `nds: true` al unirse por código o por Mundo. El servidor conserva el contrato de acceso GBA, y devuelve 409 con el mensaje de actualización a clientes sin soporte NDS. La descarga de respaldo aplica límites según plataforma. El servidor rechaza guardados NDS mientras carezca de un lector que verifique sus bytes.
- TDD con datos sintéticos. Las regresiones de API y de los indicadores de compatibilidad Android fallaron antes de implementar el cambio. PocketBase 0.43.0 en Docker, con motor Showdown y push simulado, pasó las 102 pruebas de `python3 -m unittest test_api test_legal` desde `server/tests`. La prueba `migrate down 1` / `migrate up` verificó el bloqueo con una sala NDS presente, la restauración de los límites anteriores y un respaldo GBA idéntico tras el ciclo.
- Con JDK 17, sin configuración Firebase, pasaron `:core-gen3:test` (68 pasadas, 2 omitidas), `:app:testDebugUnitTest` (247 pasadas, 2 omitidas) y `:app:assembleDebug`.
- `:app:lintRelease` sigue fallando con nueve errores. La comparación de informes confirmó los mismos identificadores, mensajes y archivos que en `main` (`a3fa080`).
- Siguiente paso: revisión cruzada de NDS-1. Tras la aprobación, NDS-2 incorpora el lector y verificador Gen 4.

### Correcciones de la revisión cruzada de NDS-1

- El esquema, el perfil del servidor y Android reconocen la región `O`, incluidos `IRBO`, `IRAO`, `IREO` e `IRDO`. Android crea salas NDS mediante `POST /api/lockemon/rooms/nds`. La ruta de creación Gen 3 sigue disponible.
- El Salón de la Fama exige al menos ocho medallas en ambos resúmenes verificados. En HGSS, el máximo sigue siendo 16 y se usa para los avisos push. Las pruebas cubren el umbral de Johto, el aviso `(9/16)` de HGSS y `(8/8)` en GBA. El lector de guardados NDS sigue pendiente.
- En Docker pasaron las 103 pruebas de `python3 -m unittest test_api test_legal`, con Showdown y un puente push simulado, y `node --test server/tests/save_progress.test.js`. La ida y vuelta de `m020` comprobó el bloqueo de la reversión con una sala `IREO`, la restauración de los límites anteriores y la conservación de la sala GBA y el registro de su respaldo.
- Con JDK 17, la nueva prueba de Android reprodujo la clasificación errónea de `IREO` como GBA. Con la corrección pasaron `:core-gen3:test` (68 pasadas, 2 omitidas), `:app:testDebugUnitTest` (248 pasadas, 2 omitidas) y `:app:assembleDebug`. Se retiraron los contenedores y el worktree de pruebas y se detuvo Gradle. Falta la aprobación del cierre de NDS-1 antes de continuar con NDS-2.

## Nintendo DS · NDS-2 · Lectura, edición y verificación Gen 4

- NDS-1 quedó aprobada y fusionada en local en `main` (`ddae5ba`). NDS-2 está implementada en `feat/nds-core-gen4` (`01ee3af`), pendiente de revisión cruzada.
- El módulo JVM `:core-nds` lee guardados de 512 KiB de Diamante/Perla, Platino y HeartGold/SoulSilver. Reusa las operaciones de edición y las curvas de experiencia de Gen 3. Lee Gen 4 con su propio códec PK4, tabla de caracteres, equipo, cajas, mochila y guardería. Edita objetos, Pokémon y huevos con respaldo y reserva la última caja. Incluye exportación Showdown y procedencia de los datos en [core-nds/README.md](../core-nds/README.md).
- General y Storage llevan CRC16. En Sinnoh, los bloques pueden estar en mitades distintas si comparten el contador global. En HGSS, ambos deben pertenecer a la misma mitad y compartir el contador del pie de 16 bytes. El servidor aplica las mismas reglas y verifica identificadores del entrenador, tiempo, índice, medallas y Salón de la Fama. Gen 5 conserva el perfil sin lector. [Formato de Platino](https://github.com/pret/pokeplatinum/blob/main/src/savedata.c), [formato de HeartGold](https://github.com/pret/pokeheartgold/blob/master/src/save.c).
- TDD con entradas sintéticas. PocketBase 0.43.0 en Docker, con Showdown y push simulado, pasó las 104 pruebas de `python3 -m unittest test_api test_legal`, incluidas subida corrupta, datos declarados inconsistentes, Liga de Johto con 8 y 16 medallas y restauración de 512 KiB. JDK 17 ejecutó `:core-gen3:test` (68 pasadas, 2 omitidas), `:core-nds:test` (7 pasadas, 1 optativa omitida), `:app:testDebugUnitTest` (248 pasadas, 2 omitidas) y `:app:assembleDebug`.
- El guardado real optativo `LOCKEMON_TEST_NDS_GEN4_SAVE` quedó sin ejecutar. Se retiraron los contenedores, la red de pruebas y el worktree temporal y se detuvo Gradle. NDS-3 queda pendiente de la aprobación de NDS-2.

### Correcciones de la revisión cruzada de NDS-2

- `NdsSaveEditor.apply` comparte `EditOutcome` y `EditResult` con GBA. Las operaciones se aplican de forma independiente y un lote sin éxitos conserva la SRAM original y su índice. Retirar un objeto ausente o sin cantidad suficiente devuelve `not_enough` aunque el bolsillo esté lleno.
- Los Pokémon regalados usan el origen 3002 y quedan fuera del historial de capturas por ruta. Se corrigieron las capacidades físicas de los bolsillos, la compactación al borrar una entrada y el orden por identificador al añadir MT/MO o bayas. Los fixtures HGSS escriben exclusivamente los 16 bytes del pie. [Bolsillos de Platino](https://github.com/pret/pokeplatinum/blob/main/include/bag.h), [capacidades de HGSS](https://github.com/pret/pokeheartgold/blob/master/include/constants/items.h).
- Con JDK 17 pasaron `:core-nds:test` (9 pasadas, 1 optativa omitida), `:core-gen3:test` (68 pasadas, 2 omitidas) y `:app:testDebugUnitTest` (248 pasadas, 2 omitidas). PocketBase en Docker pasó las 104 pruebas de `test_api` y `test_legal`, con Showdown y un puente push simulado. Se retiró el entorno temporal y se detuvo Gradle. Pendiente de aprobación antes de fusionar NDS-2.

## Nintendo DS · NDS-3 · Emulador integrado y controles

- NDS-2 se cerró en `93b10cb` y quedó fusionada en `main` local. El plan conserva la entrega posterior a NDS-6 de asistencia en combate y rutas. NDS-3 queda en `feat/nds-melonds-y-controles`, pendiente de revisión cruzada.
- Android reconoce los encabezados de Diamante/Perla, Platino y HeartGold/SoulSilver, abre el emulador integrado y mantiene la identidad del archivo por SHA-1 de sala. Catálogo con hashes de volcados comerciales y pantallas de datos Gen 4 quedan en NDS-4. Las copias de 512 KiB se procesan fuera del hilo GL y admiten verificación, edición pendiente y restauración con el lector Gen 4.
- Consola con dos pantallas, botones de 44 dp y toque directo en la inferior. LibretroDroid 0.13.2 recibe el rango de 0 a 1 y hace internamente la conversión al rango con signo. FreeBIOS queda por defecto. Opciones valida los tamaños de las tres BIOS opcionales, las instala de forma atómica en almacenamiento privado sin copia de sistema y permite eliminarlas.
- El ZIP oficial de melonDS DS v1.4.0 para Android solo ofrece ARM64 con segmentos de 4 KiB. La receta versionada descarga el código en `f394adbacb5722ee97c1b37c8064da9a25818310` y fija la revisión de melonDS en `16f127dbb587a73371827ce79689c5d237c4b59b`. Dos compilaciones independientes produjeron archivos idénticos tras eliminar metadatos de compilación. `fetch-core.sh` comprobó SHA-256, ABI y segmentos de 16 KiB, y el APK debug limpio de 36 915 558 bytes incluyó ambos núcleos en ambas ABI y pasó `zipalign -c -P 16 4`. [Publicación oficial](https://github.com/JesseTG/melonds-ds/releases/tag/v1.4.0).
- Con JDK 17 pasaron `:core-gen3:test` (68 pasadas, 2 omitidas), `:core-nds:test` (9 pasadas, 1 optativa omitida), `:app:testDebugUnitTest` (252 pasadas, 2 omitidas) y `:app:assembleDebug`. `:app:lintDebug` sigue fallando con los mismos nueve errores de `main`, verificados comparando archivo, regla y mensaje en los dos informes.
- En el móvil físico ARM64 se probó Platino en la variante aislada `dev.lockemon.ndsprobe`. Se verificó el arranque en frío con FreeBIOS, el toque de la Poké Ball y del teclado, la escena 3D de la habitación, el cambio a horizontal y el guardado dentro del juego. La variante persistió 524 288 bytes y al reabrir Platino mostró «Continuar». Android abrió y arrancó el flujo AAudio. Quedan pendientes la escucha y medida sostenida de audio, la ejecución física x86_64 y el arranque con BIOS nativas.
- Se retiró la variante aislada del móvil, se conservó instalada la app de producción, se limpiaron los worktrees temporales y se detuvo Gradle. Siguiente paso: revisión cruzada de NDS-3.

### Correcciones de la revisión cruzada de NDS-3

- Los controles de Nintendo DS usan un solo manejador de gestos. Mantienen pulsaciones simultáneas, actualizan la cruceta de ocho direcciones al arrastrar y respetan la preferencia de vibración. La pantalla inferior recibe el toque directo, incluido un dedo adicional si el primero cayó fuera del área táctil. El control de velocidad muestra el multiplicador actual y lo anuncia en su descripción accesible.
- El diálogo de BIOS indica por separado qué archivos válidos están instalados. Si se rechaza una importación por tamaño, muestra los tamaños admitidos en KiB.
- Las regresiones automatizadas cubren el arrastre por la cruceta en vertical y horizontal, la exclusión de la pantalla táctil y el estado de cada archivo de BIOS. Queda pendiente comprobar los gestos modificados en el móvil.
- Con JDK 17, el comando `./gradlew :core-gen3:test :core-nds:test :app:testDebugUnitTest :app:assembleDebug` terminó correctamente. Pasaron 68 pruebas de Gen 3, 9 de NDS y 253 de Android, con 5 omisiones en total. En el primer intento, `AppNavTest.recreatingKeepsRoomsAndGame` falló con `CalledFromWrongThreadException`. La repetición completa pasó sin cambios de código. Se detuvo Gradle y se retiró el worktree temporal.
- La rama queda pendiente del cierre de la revisión cruzada antes de fusionar NDS-3.
- Antigravity revisó NDS-3 en dos partes. Tras corregir los cuatro hallazgos del informe, la revisión de seguimiento de ese diff no encontró errores reproducibles. En ventanas muy compactas se conserva la geometría y se reduce toda la consola, incluidos los objetivos táctiles, que pueden bajar de 44 dp. Las pulsaciones de accesibilidad se liberan al cerrar la consola y una importación fallida limpia su escritura atómica. Se descartan las subidas automáticas de guardados NDS previos al primer Pokémon, igual que en GBA, sin afectar al guardado local.
- Con JDK 17 se repitió la verificación completa tras el informe. Pasaron `./gradlew :core-gen3:test :core-nds:test :app:testDebugUnitTest :app:assembleDebug` (68, 9 y 255 pruebas pasadas respectivamente, con 5 omisiones en total). Se detuvo Gradle y se retiró el worktree temporal. Quedan pendientes la prueba en móvil de los gestos modificados y la autorización para fusionar en local y abrir NDS-4.
- Comprobación física de los gestos en ARM64. Una variante temporal `dev.lockemon.ndsgesture` compilada con JDK 17 ejecutó `adb shell am instrument -w dev.lockemon.ndsgesture/dev.lockemon.game.NdsGestureInstrumentation` y devolvió `PASS`. La instrumentación verificó el arrastre de izquierda a diagonal, A simultánea con la cruceta, la liberación de las tres teclas y la recepción del toque en el `AndroidView` inferior sin generar teclas. La prueba usó una vista de prueba en lugar del núcleo y no abrió una ROM. Complementa la prueba previa en Platino. Se retiró exclusivamente la variante de prueba y se detuvo Gradle.

## Nintendo DS · NDS-4 · Salas y torneos Gen 4

- NDS-3 se integró en `main` local en `a4ee1c6`. Android puede crear salas de Diamante, Perla, Platino, Oro HeartGold y Plata SoulSilver, eligiendo plataforma antes de importar. El catálogo incluye 47 hashes descifrados y 32 cifrados. Los cifrados necesitan los tres archivos locales de BIOS. Las salas ya creadas pueden recuperar el mismo SHA-1 aunque su revisión falte en el catálogo.
- El Diario y Partida usan datos Gen 4 por sala, incluidos tipos, rutas, medallas, las 18 cajas y los ocho bolsillos. La última caja se reserva para cementerio. La tienda, ruleta y los avisos push usan los identificadores de objeto y especie de la plataforma. Los duelos de Gen 4 se ejecutan en `gen4customgame`. Se mantienen los tres formatos de torneo.
- Los topes de Sinnoh corresponden al equipo inicial de cada líder. Kanto no tiene un orden fijo. Se muestra un tope orientativo basado en los equipos del recorrido de referencia. [Sinnoh](https://dexvoyage.com/bosses/diamond-pearl-platinum/) · [Johto y Kanto](https://www.serebii.net/heartgoldsoulsilver/gym.shtml).
- `python3 tools/assets/build_assets.py --gen4` y `--check` pasaron. El APK universal debug con los dos núcleos ocupa unos 38,14 MB, aproximadamente 1,22 MB más que el APK medido en NDS-3. La suite PocketBase efímera con Showdown y puente push simulado pasó las 106 pruebas de `test_api` y `test_legal`.
- Antigravity revisó Android, los datos y el servidor. Se corrigió la cobertura del Mundo Distorsión en el catálogo de mapas y la creación accidental de una base vacía, y se hicieron explícitas las generaciones del simulador. Los casos del filtro GBA quedaron cubiertos por pruebas. Los códigos de origen altos de Gen 4 se siguen excluyendo del historial de rutas, incluidos los regalos con origen 3002.
- La prueba con cartuchos y guardados reales queda para el checklist final del móvil, tal como indicó el usuario.
- La verificación final con JDK 17 pasó `:core-gen3:test` (68), `:core-nds:test` (9), `:app:testDebugUnitTest` (260) y `:app:assembleDebug` (5 pruebas optativas omitidas en total). El APK incluyó mGBA y melonDS en ARM64 y x86_64. Las últimas correcciones menores de Antigravity sobre el generador conservaron la base SQLite byte a byte. Se detuvo Gradle y se retiró el entorno Docker y el worktree de pruebas.

## Nintendo DS · NDS-5 · Teselia y Boundless Black 2

- Negro, Blanco, Negro 2 y Blanco 2 se importan por catálogo No-Intro. Para Boundless Black 2 se aceptan siete SHA-256 publicados por el autor, de 1.0 a 1.0.10. La sala registra `boundless-b2` y exige el mismo SHA-1 a los compañeros. [Sitio oficial del parche](https://magickappy.github.io/boundless-black-2/download/).
- Kotlin y PocketBase verifican los espejos de CRC16 de las dos ranuras de 512 KiB, el contador, los datos de entrenador, medallas y Salón de la Fama. El editor conserva la ranura de respaldo y la caja 24. El selector usa las bases de datos de cada generación, incluidas especies hasta 649, objetos hasta 638 y rutas de captura de Teselia. El Diario resuelve el mapa actual desde cabeceras conocidas de B2W2. Para BW conserva el historial de rutas y omite el mapa actual si no hay una etiqueta cierta.
- Showdown usa `gen5customgame`, responde a la vista previa con el orden original del equipo y liquida el resultado en el servidor. Las pruebas API completan un duelo para BW, B2W2 y Boundless Black 2. El primer intento reprodujo el bloqueo por no contestar la vista previa. El ciclo completo pasó con la corrección.
- Antigravity revisó el núcleo, Android, los datos y el servidor. Se corrigieron los topes de tamaño, Victini en el sorteo sin legendarios, el filtrado de rutas, las formas de Showdown y la generación de datos. Se mantuvo la caja 24 reservada y se comprobó que BW y B2W2 comparten el offset de `SecondsToFame`. La revisión de seguimiento no encontró fallos reproducibles.
- Con JDK 17 pasaron `:core-gen3:test` (68), `:core-nds:test` (13), `:app:testDebugUnitTest` (262) y `:app:assembleDebug` (6 omisiones en total). El APK debug universal ocupa 38 722 261 bytes. `build_assets.py --check` pasó y PocketBase en Docker, con Showdown y puente push simulado, pasó las 108 pruebas de `test_api` y `test_legal`. Se detuvo Gradle y se retiraron los contenedores y worktrees de prueba.
- La prueba opcional `LOCKEMON_TEST_NDS_B2_SAVE` quedó sin ejecutar. El APK reconoce las versiones aprobadas de Boundless Black 2 y las trata como B2W2. El alcance del lector y del servidor sigue siendo el formato estándar con especies hasta 649. Falta probar en móvil los guardados y datos ampliados del hack antes de anunciar compatibilidad integral.

## Nintendo DS · NDS-6 · Verificación previa a beta

- Con JDK 17 pasaron `:core-gen3:test` (68), `:core-nds:test` (13), `:app:testDebugUnitTest` (262), `:app:lintVitalRelease` y `:app:assembleRelease`. Los 6 casos optativos quedaron omitidos. La build aislada usó un directorio de Gradle sin propiedades de firma y sin Firebase. El APK release sin firma ocupa 25 945 979 bytes.
- `tools/check-android-apk.sh APK --unsigned` comprobó los recursos de ambos núcleos JVM, 4 bibliotecas ELF64 sin compresión, los hashes fijados de mGBA y melonDS para ARM64 y x86_64, y la alineación de 16 KiB. Las pruebas negativas rechazaron un paquete sin un núcleo y un APK sin firma al solicitar comprobación de firma.
- El benchmark incluye arranque del Diario de Teselia con catálogo y desplazamiento de su actividad. Compilaron `:app:compileBenchmarkReleaseKotlin` y `:benchmark:compileBenchmarkKotlin`. Los manifiestos de `dev.lockemon.perf` y `dev.lockemon.profile` usan permisos y proveedores distintos de la instalación habitual. Las mediciones reales se harán en el móvil al final.
- La suite de servidor del mismo código pasó las 108 pruebas en NDS-5 con Showdown y push simulado. La landing actual pasó `npm --prefix web run build` y Playwright (26 pasadas, 1 optativa omitida). La copy de la beta DS se reserva para publicar esa beta.
- Antigravity revisó la separación de variantes, los recursos de R8 y la comprobación del APK. Se amplió el aislamiento y se verificaron los manifiestos y bibliotecas. El seguimiento no encontró fallos reproducibles. Quedan la firma de producción, la prueba física conjunta de GBA y NDS, los benchmarks en dispositivo y el push real. Se detuvo Gradle y se retiró el worktree de pruebas.

## Asistente de combate y rutas

- Desde PAUSA → ASISTENTE se puede consultar la tabla de tipos de Gen III–V en ataque y defensa, elegir dos tipos defensivos y buscar una especie por nombre o número. La ficha en vivo de Esmeralda inglesa, identificada por el SHA-1 oficial `f3ae088181bf583e55daf962a92bb46f4f1d07b7`, muestra rivales activos, tipos y estadísticas base. El interruptor de valores añade PS y estadísticas sin modificadores temporales. Las lecturas se hacen en el hilo del núcleo y no se escriben en disco ni se envían a la sala.
- La ficha de ruta distingue el mapa en vivo del último mapa guardado y consulta el historial de capturas en las salas con esa regla. Los encuentros requieren activar la opción de spoilers. Hay 1 032 combinaciones de edición, zona y método repartidas entre Rubí, Zafiro, Esmeralda, Platino, Negro, Blanco, Negro 2 y Blanco 2. Para Negro 2 y Blanco 2 el catálogo contiene las rutas numeradas disponibles. Para las demás ediciones se mantienen las fichas manuales y los datos del último guardado cuando el mapa se puede resolver. Los encuentros normales se ocultan en las variantes aleatorizadas y en Boundless Black 2.
- Falta la validación en el móvil. Probar Esmeralda inglesa en combate salvaje, cambio de rival, salida de combate y cambio de mapa. Incluir pausa y reanudación, rotación, espacio de los controles y ficha de ruta con spoilers desactivados y activados. Hacerlo junto con el checklist de NDS-6, incluyendo la prueba de Boundless Black 2. La firma de producción, la publicación y el push real quedan pendientes.
- Antigravity revisó la integración y los controles. Se corrigieron la recuperación del muestreo tras cancelar el hilo GL, el mapa durante la pausa, la asociación de especies con formas, la búsqueda de zonas y la semántica de los selectores. Se añadió una regresión para Treecko con ID interno 277 y otra para Basculin en la Ruta 19 de Negro 2. Los seguimientos del parche completo y del ajuste de pausa no encontraron regresiones reproducibles.
- La verificación final con JDK 17 pasó `:core-gen3:test` (68), `:core-nds:test` (13), `:app:testDebugUnitTest` (270), `:app:lintVitalRelease`, `:app:assembleDebug` y `:app:assembleRelease`. Los 6 casos optativos quedaron omitidos. `tools/check-android-apk.sh` pasó en debug (38 882 604 bytes) y release sin firma (25 988 295 bytes), con los dos núcleos para ARM64 y x86_64 y alineación de 16 KiB. Regenerar el catálogo dejó el TSV idéntico. Se detuvo Gradle y se retiró el worktree de pruebas.

## Comprobación física de la integración local

- En el CPH2797 (Android 17, ARM64) se instaló por ADB la variante temporal `dev.lockemon.finalprobe`, compilada desde `373f685` con JDK 17. El mismo importador y el mismo emulador de la app abrieron los archivos mediante el selector de Android. Se mantuvieron separados el almacenamiento, los guardados y la app instalada de producción.
- Platino arrancó con FreeBIOS, mostró las dos pantallas y la escena 3D de la habitación. La Poké Ball y el selector táctil respondieron a toques en la pantalla inferior. Android pasó a horizontal y el emulador volvió a mostrar su interfaz. Esmeralda en español arrancó con mGBA. En el asistente se consultó la tabla en modo Defensa y se comprobó que la Ruta 101 muestra Poochyena (niveles 2–3) al activar el interruptor de encuentros.
- En Platino se esperó la confirmación de guardado y se verificó un archivo local de 524 288 bytes. Tras cerrar el proceso, el menú ofreció «Continuar» y recuperó la habitación guardada. Un intento anterior se había interrumpido mientras seguía mostrando «Guardando muchos datos» y volvió a la introducción. Plata SoulSilver también arrancó con FreeBIOS y «Toca para empezar» respondió en la pantalla inferior.
- La copia disponible de Pokémon Blanco quedó fuera del catálogo. No se encontró una copia identificada como Boundless Black 2 ni Esmeralda en inglés en las carpetas públicas comprobadas. Quedan pendientes Gen 5 con un volcado admitido, la ficha de combate en vivo, el recorrido multijugador con duelo y restauración en la nube, el rendimiento instrumentado, el audio sostenido y el push real.
- Se desinstaló la variante de pruebas, se restauró la orientación anterior, se comprobó que seguía instalada la app de producción y se detuvo Gradle. Se retiraron el worktree y las capturas temporales.

## Beta pública 0.2.9-beta.1

- APK `dev.lockemon` con código 12, firmado con el mismo certificado que 0.2.8. Compilado desde `7b9d088` y publicado como versión preliminar en [GitHub](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.1) y en [lockemon.es](https://lockemon.es/#beta). Tamaño 26 003 111 bytes, SHA-256 `6bd553e4c50314d1563a73a6113598777c25968de188e6f7a6e10f4f5bcd3a93`. El APK de GitHub, el archivo de Contabo y el manifiesto público coinciden. El [tarball de fuentes](https://lockemon.es/fuentes/lockemon-0.2.9-beta.1-fuentes.tar.gz) coincide con el generado desde la etiqueta.
- Contabo aplicó `m020_nds_games.js` una vez. PocketBase y el puente push respondieron a sus comprobaciones de salud. La ruta de salas NDS y la de GBA devolvieron 401 sin sesión. El motor privado inició simulaciones Gen 3, 4 y 5. El respaldo previo quedó en `/var/backups/lockemon/beta-0.2.9-beta.1.pFQhHm`. Se retiró el directorio remoto de preparación.
- Con JDK 17 pasaron 351 pruebas, lint de release y el APK firmado. Las 108 pruebas de servidor pasaron en Docker y se retiraron los contenedores de prueba. Playwright pasó 26 pruebas en local y las 24 de landing y páginas legales en producción. La prueba de consumo de cupo se reservó al entorno desechable y la beta seguía con 100 plazas cuando se comprobó. Antigravity revisó la preparación y se confirmó el paso de la generación al simulador con pruebas y en producción. Se detuvo Gradle.
- El grupo probará las ediciones pendientes de GBA y NDS, Boundless Black 2, el asistente en vivo de Esmeralda inglesa, la restauración de nube, el duelo y la recepción de push. La landing presenta DS como soporte en pruebas.

## 12 de diciembre de 2026 · Editor y generaciones en desarrollo

Rama local `feat/editor-emulador-y-generaciones` desde `b00670d`. La beta pública sigue sin cambios. No se han publicado artefactos, modificado producción ni enviado avisos. El APK debug usa el mismo identificador que la beta y otra firma. Usar un dispositivo de pruebas o AVD sin la beta, para conservar sus partidas.

### Alcance implementado

- [Editor y salas](superpowers/specs/2026-12-12-editor-y-generaciones.md). Desde Pausa → Personalizar o el menú de juego local. Cuatro perfiles por consola y orientación. Arrastre, tamaño, opacidad, ocultación, rejilla, temas, inversión de lados, palanca, mando, historial, importación y exportación. Seis disposiciones nativas de DS con lápiz asociado. Las dos pantallas comparten una superficie. Siguen pendientes las posiciones independientes de cada pantalla y los fondos de galería.
- [Juego local](superpowers/specs/2026-12-12-juego-local.md). Acceso sin cuenta. GB y GBC del catálogo con mGBA, validación de SRAM y copia anterior. GBA y DS reutilizan los núcleos y lectores existentes. Doce partidas recientes y tres perfiles de ZX 4.6.1 con semilla. El historial conserva las ROM fuera de la lista, pues también se usan en salas.
- En salas de GBA y DS, receta v3 vinculada a un original del catálogo. La comprobación de capacidad `zxSources` requiere los hooks nuevos de PocketBase. Las recetas anteriores de Esmeralda se conservan. Se comprueba la huella al reutilizar copias individuales. El ensayo sintético de 16 MiB para tres aperturas pasó de tres ejecuciones a una. No mide duración ni consumo de memoria en una ROM real.
- [Diario externo](superpowers/specs/2026-12-12-diario-externo.md). Función manual de I a IX con equipo, caja, bajas, zonas, hitos y sorteo entre candidatos. No hay emulación ni randomizador de ROM de 3DS o Switch. I y II no tienen salas, duelos ni sincronización. Ver [decisión de separación de datos](adr/2026-12-12-partidas-locales.md).
- Landing y README actualizados. La sección de desarrollo de la web distingue las funciones en pruebas de la descarga pública.

### Revisión y comprobaciones

Claude revisó especificación, editor, juego local, perfiles, caché, guardados, diario, integración ZX y lint con `revision-cruzada`. Las revisiones fueron estáticas. Se corrigieron, entre otros, el arrastre interceptado por el fondo, la pérdida de borradores al girar, la interacción con mando y palanca, el guardado parcial, la caché v2 y v3, la estabilidad del sorteo y la recuperación de deshacer. Las pruebas las ejecutó Codex. Sin aceptación manual de la entrega completa.

- En un AVD Android 10 x86_64 de 320 × 640 con emulación por software, se abrió Juego local desde el título y se verificó con UI Automator que la opción Invertidas de DS persistía tras guardar y reabrir el editor. Era una compilación intermedia. Las pruebas posteriores de arrastre y diario se ejecutaron con Compose y Robolectric. Sin ROM, BIOS ni partidas privadas en Git.
- `node --test server/tests/*.test.*` pasó 8 pruebas, incluida la paridad de catálogos. En PocketBase local aislado con Showdown y un doble del servicio de avisos pasaron 109 pruebas de API y legal. No se ha comprobado el envío real de avisos.
- `npm --prefix web run build` generó cinco páginas. En Playwright pasaron 27 pruebas con un proxy y PocketBase locales y un APK simulado para el flujo de descarga. Sin publicación.
- `./gradlew --offline :core-gen3:test :core-nds:test :app:testDebugUnitTest :app:assembleDebug` correcto. De 387 pruebas pasaron 380, sin fallos y con siete omitidas por falta de archivos privados. Pasaron 68 de 70 en core-gen3, 13 de 15 en core-nds y 299 de 302 en app. La prueba opcional `LocalRomTest` comprueba tres perfiles, repetición de semilla, cambio de semilla e integridad del original.
- `./gradlew --offline :app:lintRelease :app:assembleRelease` con Gradle aislado y R8 correcto. Lint dio cero errores y dos avisos sobre mipmap-anydpi-v26 y catálogo de versiones. `tools/check-android-apk.sh` pasó en debug con firma de desarrollo y en release con `--unsigned`, con núcleos ARM64 y x86_64, catálogos y cinco configuraciones ZX. El APK de desarrollo ocupa 39 867 510 bytes.

### Siguiente verificación

Ejecutar `LocalRomTest` con cada volcado propio compatible como indica el README y, con el mismo juego, confirmar en Android arranque, controles, pausa, guardado y reapertura de original y random. Para DS comprobar además lápiz y audio en todas las distribuciones y consumo de memoria con ROM de 512 MiB. Antes de publicar, probar una sala de dos móviles en servidor de pruebas, con semilla común e individual, restauración, eventos y duelo. Falta integrar los lectores de equipo y cajas de I y II con servidor y validar por separado los núcleos, formatos y motores de aleatorización de VI a IX. No se dispone de esos núcleos ni de los volcados de prueba en esta sesión.

## 12 de diciembre de 2026 · Comprobación con Negra 2 española

Prueba local, sin publicación. [Arranque NDS](superpowers/specs/2026-12-12-arranque-nds.md), [ZIP](superpowers/specs/2026-12-12-zip-local.md) y [geometría E4](superpowers/specs/2026-12-12-editor-y-generaciones.md). No se versionaron ROM ni guardados. Se retiraron las copias de los juegos y los guardados generados del AVD de pruebas.

- `LOCKEMON_TEST_LOCAL_ROM=… ./gradlew --offline :app:testDebugUnitTest --tests '*LocalRomTest' --rerun` pasó en 109,685 s de prueba con la ROM de 512 MiB de Negra 2 (IRES). Nueve generaciones de salida, tres por perfil. La misma semilla produjo la misma huella y otra semilla una distinta. Original intacto.
- En Android 10 x86_64 con KVM y 4 GiB, la salida Equilibrado de 288 431 164 bytes fallaba con señal 11 al cargar la ROM compacta. El APK corregido arrancó esa misma variante con una copia privada temporal de tamaño completo. Se vio el título, se detectó SRAM de 524 288 bytes y se probó pausa, reanudación y salida. Al salir no quedaba la copia temporal y la huella de ZX no cambió. Falta jugar y guardar en esta variante.
- Con la ROM original importada desde el ZIP se inició partida, se escribió el nombre con lápiz en la disposición invertida, se guardó en Ciudad Engobe y se recuperó la misma partida después de detener el proceso e instalar el APK actualizado. La superficie invertida de 284 × 426 ya no tapa los controles en 320 × 640. Sin aceptación en dispositivo físico.
- En el AVD de 2 GiB Android mató la versión inicial por falta de memoria. El pico muestreado del original en 4 GiB fue de 1 896 168 KiB RSS. El aviso nuevo permitió volver al menú con 770 199 552 bytes disponibles y 226 492 416 reservados. El original arrancó con 2 757 292 032 disponibles y la misma reserva. La comprobación estima el margen necesario, no reduce el pico nativo.
- Claude revisó estáticamente el arranque, la importación ZIP y la geometría. Corregidos el abandono de temporales tras una muerte del proceso, el rechazo explícito de métodos ZIP no admitidos y el centrado al cambiar de modo o escala. La comprobación de vida de la copia durante la sesión fue manual. `./gradlew --offline :core-gen3:test :core-nds:test :app:testDebugUnitTest :app:assembleDebug :app:lintRelease` pasó con 387 pruebas correctas de 394 y siete opcionales omitidas en esa ejecución. Lint dio cero errores y dos avisos. `tools/check-android-apk.sh` pasó con el APK debug de 39 874 685 bytes. No se recompiló release tras estos cambios.
- `npm --prefix web run build` generó cinco páginas y Playwright pasó 27 pruebas con el servidor local de pruebas. Se verificó el ancho de la hoja de ruta a 360, 1024 y 1440 px. La vista estática de Astro sin proxy devuelve 404 en el endpoint de beta, cubierto con PocketBase en la prueba integrada.

La revisión española de SoulSilver disponible no coincide con la huella del catálogo, ni en el ZIP ni suelta. Permanece excluida. Faltan 3DS y Switch. El siguiente paso es probar el guardado y la restauración de la variante Equilibrado y las salas multijugador, y medir el consumo al encadenar sesiones largas de DS.

## 12 de diciembre · Biblioteca de 3DS y Switch y cuadro de torneos

[Especificación](superpowers/specs/2026-12-12-consolas-y-torneos.md) y [decisión sobre documentos externos](adr/2026-12-12-biblioteca-externa.md). En Juego local → 3DS y Switch se vinculan hasta 32 documentos mediante el selector del sistema. Se conserva solo lectura. El jugador elige una app instalada por plataforma. Si no recibe documentos, se inicia sin adjuntos. La generación se puede elegir en el diario si la cabecera no identifica la edición. El sorteo manual sigue separado del randomizado ZX de I a V. No se ha incorporado ningún núcleo de 3DS o Switch ni se han obtenido claves.

- La prueba opcional con LOCKEMON_TEST_CONSOLES apuntando a una carpeta de muestras leyó tres CIA de juegos de VI y VII y una actualización, dos NSP de DLC y dos NSZ. Uno de los NSZ era una actualización. El otro quedó como paquete sin clasificar. No se interpreta el contenido de los tickets.
- En Android 10 x86_64, dos documentos sintéticos enlazados con el selector de Android llegaron a una aplicación de prueba independiente. El receptor leyó NCSD y HEAD y obtuvo permiso de escritura denegado en ambos. Se comprobó también abrir la aplicación Archivos sin adjuntar el documento, volver al diario y desvincular las dos entradas. Estos ensayos no prueban la ejecución de juegos.
- Torneos ordena primero los duelos propios. Permite recorrer el cuadro de eliminatorias, ver inscripciones, pases directos, resultados propuestos, victorias y campeón. Se conserva el arbitraje con confirmación. Se inspeccionó la presentación de las tarjetas con una actividad temporal y datos simulados a 320 × 640 y 390 × 844. La actividad no forma parte del APK. No se jugó un torneo multijugador de extremo a extremo.
- Revisión estática de Claude de las dos entregas. Cinco observaciones menores atendidas. Se evita asignar generaciones sin identificar, se distingue un paquete mixto de una actualización, se prueban CIA y CXI sintéticos, se conserva el motivo del rechazo del servidor y se registra el relevo. Los tests los ejecutó Codex.
- Servidor local aislado con PocketBase y motor de torneos, 109 pruebas correctas de test_api y test_legal. Tres pruebas del cuadro con node --test server/tests/tournament_bracket.test.cjs. npm --prefix web run build generó cinco páginas y Playwright pasó 27 pruebas con el proxy local de beta. La hoja de ruta cabe a 360, 1024 y 1440 px. No hubo publicación.
- La ejecución final de `./gradlew --offline --max-workers=3 :core-gen3:test :core-nds:test :app:testDebugUnitTest :app:assembleDebug :app:lintRelease` terminó correctamente. De 405 pruebas pasaron 398 y se omitieron siete opcionales. Lint dio cero errores y dos avisos previos. `bash tools/check-android-apk.sh app/build/outputs/apk/debug/app-debug.apk` validó el APK debug de 39 903 155 bytes. Se repitió la entrega de las dos imágenes sintéticas con ese APK y se comprobó el aviso al retirar una antes de abrirla. Sin compilación release ni despliegue.

Siguiente comprobación en un Android físico con emuladores compatibles instalados. Vincular un juego propio de cada plataforma, comprobar si abre directamente o necesita preparación externa, guardar y reanudar en el destino. Después, jugar un torneo con tres participantes y comprobar el pase directo, el avance de ronda y la final desde dos cuentas.

## 12 de diciembre · Beta pública 0.2.9-beta.2

Publicada la [versión preliminar en GitHub](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.2) y en [lockemon.es](https://lockemon.es/#beta). Etiqueta v0.2.9-beta.2 sobre b970c23, código 13. Se mantiene la versión estable 0.2.8 en GitHub. No se modificó main.

- El APK firmado de 26 292 845 bytes tiene SHA-256 `e7b845b59aa850f3f2c1493674fd4bff9c9cd5e06a5c9ea6986f79275290b178`. Las [fuentes](https://lockemon.es/fuentes/lockemon-0.2.9-beta.2-fuentes.tar.gz) tienen SHA-256 `829b70a08163b2fa81014ab0a3d0a47eaa3de19e4af89627b54982b0fd3cfa99`. Se descargaron ambos de GitHub y se compararon con cmp. Coinciden con Contabo, el manifiesto público y el archivo de fuentes servido por HTTPS.
- El editor, juego local, perfiles random, torneos por rondas y biblioteca externa de las entregas anteriores pasan a beta. Las favoritas se conservan al rotar las doce recientes. Claude detectó dos fallos menores. Corregidos con pruebas que cubren desmarcar una favorita antigua sin perder el acceso inmediato a la variante y descartar marcas de archivos ausentes. La siguiente apertura de un juego vuelve a aplicar el límite de recientes.
- Gradle offline con :core-gen3:test, :core-nds:test, :app:testDebugUnitTest, :app:lintRelease y :app:assembleRelease terminó correctamente. Pasaron 398 de 406 pruebas y se omitieron ocho opcionales. Se repitió ConsoleDocumentTest por separado con los ocho documentos de Descargas y pasaron los cinco casos, incluido el opcional de cabeceras. Quedan siete opcionales sin ejecutar. Lint dio cero errores y dos avisos. tools/check-android-apk.sh y apksigner pasaron. En un AVD Android 10 x86_64 se instaló la beta 1 de producción y se actualizó con adb install -r al APK firmado nuevo. Se abrió Juego local y la biblioteca de 3DS y Switch. No se validó una partida existente en esta actualización.
- Respaldo del sitio, release y hooks previos en Contabo en `/var/backups/lockemon/beta-0.2.9-beta.2.TkGJvnBr/before`. Se verificaron los hashes previos y posteriores, se actualizaron cinco hooks y se reinició solo PocketBase. Sin migraciones. Salud HTTP 200 y creación sin sesión en gen3 y nds HTTP 401. Se usó tools/web/deploy.sh con Python 3.12 y los artefactos preparados fuera de Git. No reutilizar la copia antigua de deploy/release del árbol local.
- Astro generó cinco páginas. Playwright pasó 27 pruebas locales y 24 de landing y legales en producción. No se canjearon plazas de producción. Tras las pruebas seguidas se observó un 429 temporal en la consulta del cupo. Tras la ventana de un minuto respondió HTTP 200 con 99 de 100 plazas disponibles.

Siguiente entrega. Verificar en un Android ARM64 la viabilidad del núcleo Azahar y probar la apertura real en emuladores externos. El índice de Libretro ofrece Azahar en ARM64, no se localizó en Android x86_64 y el acceso directo a la descarga agotó el tiempo de espera. Esta beta no incluye núcleo ni randomizado de ROM para 3DS y Switch. Usar código superior a 13 y verificar firma y actualización antes de publicar la siguiente.

## 12 de diciembre de 2026 · Beta 0.2.9-beta.3

- [Especificación](superpowers/specs/2026-12-12-beta-3.md) y [versión publicada](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.3) desde `2985585` en la rama `feat/editor-emulador-y-generaciones`. La versión estable sigue en 0.2.8. Se publicaron web y release, sin modificar PocketBase. Respaldo verificado de la beta 2 en Contabo en `/var/backups/lockemon/beta-0.2.9-beta.3.z4FYNCj7`.
- El APK firmado de 26 412 245 bytes, código 14, conserva el certificado del código 13. SHA-256 `df1b6cb3cb2c36f018420d902428a679920d0e741246ba70096bca4ffa1c8932`. Las [fuentes](https://lockemon.es/fuentes/lockemon-0.2.9-beta.3-fuentes.tar.gz) tienen SHA-256 `80a702e143c1702e4f0e4de13c807e867818ad33f6e2cbe0bbd6a8e5322fb85b`. Se compararon las descargas de GitHub, los archivos del servidor, las fuentes por HTTPS y el manifiesto público. Salud de API 200.
- La biblioteca guarda minutos y los retos locales I–V comparten perfil y semilla. Diario manual con logros y nombres únicos opcionales. Clasificación de torneos por sala con títulos y duelos confirmados. La revisión cruzada de Claude motivó correcciones de logros, nombres, limpieza de temporales y exportación. La prueba de datos poco compresibles detectó un desbordamiento de LZ11, corregido en `9b23a62` y cubierto también en bloques incompletos.
- Gradle offline con `:core-gen3:test :core-nds:test :app:testDebugUnitTest :app:lintRelease :app:assembleRelease` pasó 408 de 418 pruebas, diez opcionales omitidas. Lint dio cero errores y tres avisos. Pasó `bash tools/check-android-apk.sh app/build/outputs/apk/release/app-release.apk`.
- Se ejecutaron aparte las tres pruebas de ThreeDsModTest en JVM con dos CIA base propios antes del ajuste de capacidad LZ11. Zafiro Alfa y Ultraluna producen ZIP reproducibles por semilla y diferentes entre semillas 47 y 48. En Android 10 x86_64 se comprobó la actualización del APK firmado 13 a 14, la persistencia del vínculo, la exportación de Zafiro Alfa por el selector de Android y la rotación tras guardar. Con semilla 929508073 se obtuvieron dos ZIP iguales de 7 563 150 bytes, 11 entradas y CRC correctos, incluida la prueba del APK publicado. Se retiraron las copias temporales del dispositivo.
- Playwright pasó 27 pruebas locales con PocketBase aislado y 24 de portada y legales en producción. Tras varias visitas seguidas, el contador devolvió 429. Pasado el límite de un minuto volvió a 99 de 100 plazas y las capturas a 1440×900, 1024×768 y 360×800 salieron sin errores de red, consola ni desbordamiento horizontal. No se canjearon plazas en producción.

Siguiente paso. Probar en Android ARM64 la instalación en el emulador externo, los iniciales y encuentros de ambos mods y la reapertura del guardado. Falta validar Ultraluna en Android. Sin dispositivo ARM64 conectado y con la descarga del núcleo Azahar agotando el tiempo de espera, sigue pendiente la emulación integrada. Switch depende del emulador externo y del diario manual. No hay random del juego de Switch.

## 12 de diciembre de 2026 · Beta 0.2.9-beta.4

- [Versión publicada](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.4) desde `ed389fa`. Código 15, 26 428 625 bytes, SHA-256 `20d1f987ac68bc67352043f90c9cc3c81cf23c81205cec2e192f2576c667ca5f`. Fuentes SHA-256 `93fced4fc082fb1ea875b5a6c1a1ca6555acb7a931ce5688a817b0a576e25f7f`. Comprobadas descargas de GitHub, web, hash del servidor y manifiesto HTTPS. Respaldo de la beta 3 en Contabo en `/var/backups/lockemon/beta-0.2.9-beta.4.wnyNHuDl`.
- [Especificación](superpowers/specs/2026-12-12-beta-4.md) y [decisión](adr/2026-12-12-iniciales-galar.md). Revisión Claude con dos hallazgos confirmados y corregidos, selección de Escudo y accesos en fichas ajenas. La [Pokédex base](https://pokemondb.net/pokedex/game/sword-shield) confirma a Krabby. Se excluyó Fomantis. La prueba opcional con los ocho contenedores locales distingue dos DLC, una actualización y el paquete base sin edición en Switch, tres juegos y una actualización en 3DS.
- Gradle offline con las dos suites de core, la de app, lintRelease y assembleRelease pasó 410 de 420 pruebas, 10 opcionales omitidas. Lint dio cero errores y tres avisos. Pasó check-android-apk.sh. Android 10 x86_64 actualizado del código 14 al 15 conservó el vínculo. Con tabla sintética independiente, Escudo y semilla 166967745, el ZIP pasó CRC y solo cambió las especies en los tres registros previstos. Falta validar la tabla real y la partida. Playwright pasó 27 pruebas locales y 24 públicas. Capturas a 1440, 1024 y 360 px sin errores ni desbordamiento.
- En el mismo Android, con la beta 3 y semilla 391004158, Ultraluna produjo 444 835 422 bytes y ocho entradas verificadas por CRC y título. El prototipo separado con Citra y Zafiro Alfa alcanzó la inicialización de gráficos pero falló el enlace de shaders GLSL ES 3.20 en SwiftShader y GPU del host, ambas con GLES 3.0 en el invitado. El núcleo x86_64 además tiene segmentos alineados a 4 KiB. No se distribuye. Siguiente paso para 3DS en dispositivo ARM64 con GLES 3.2, verificar renderizado, entrada y guardado antes de integrar un núcleo.

## 12 de diciembre de 2026 · Beta 0.2.9-beta.5

- [Publicación](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.5) desde `ed8eb8a`, [especificación](superpowers/specs/2026-12-12-beta-5.md) y [decisión](adr/2026-12-12-encuentros-paldea.md). APK código 16 de 26 428 629 bytes, SHA-256 `6f3ffc3bd619b5c00d242bbfe8c85f2fbf77352e1272e09294b5632581c3fd9b`. [Fuentes](https://lockemon.es/fuentes/lockemon-0.2.9-beta.5-fuentes.tar.gz) SHA-256 `3e7a76b38b1b2b3ebc2546efc1510b9059bb0d5fcd00a2a2bdd8d93a3e21c5b6`. GitHub, web y API de actualización verificados con los mismos archivos. Salud de API 200. Copia de web y release de beta 4 en Contabo en `/var/backups/lockemon/beta-0.2.9-beta.5.X41qAsSB`. Sin cambios de servidor de salas ni canjes de producción.
- Tres observaciones de Claude atendidas en `ed8eb8a`. Se propone nombre distinto con semilla y se exige destino vacío y legible. El riesgo de dos URI para el mismo archivo era preventivo, sin sobrescritura observada. La huella corta permite comparar entradas sin garantizar que sean originales. La segunda tabla de prueba distingue exclusivas, formas, sexo, terreno, historia, grupos y niveles atípicos.
- `./gradlew --offline --max-workers=2 :core-gen3:test :core-nds:test :app:testDebugUnitTest :app:lintRelease :app:assembleRelease` pasó 414 de 424 con diez opcionales omitidas. Lint dio cero errores y tres avisos. Pasó `bash tools/check-android-apk.sh app/build/outputs/apk/release/app-release.apk`. Android 10 x86_64, actualización del código 15 al 16, tabla sintética de Paldea de 544 bytes, semilla 2045936621, original intacto y cuatro cambios de especie en las posiciones previstas. ZIP de Espada con CRC y ruta correctos, semilla 1514782328. Playwright pasó 27 pruebas locales y 24 de producción. Capturas de la web pública a 1440, 1024 y 360 px sin errores ni desbordamiento.
- Pendiente validar tablas extraídas reales de Galar y Paldea y la ejecución de los mods en partida. La exportación de Paldea necesita empaquetado externo. Azahar se pudo descargar para ARM64, sin dispositivo ARM64 conectado para probarlo. El núcleo alternativo Citra 2018 solicita OpenGL de escritorio 3.3. No se ha incorporado ningún núcleo nuevo. Siguiente paso en Android ARM64 con GLES 3.2, verificar renderizado, entrada y persistencia de Zafiro Alfa con un núcleo compatible en una compilación aislada. Para Switch faltan motor integrado y pruebas reales.

## 13 de diciembre de 2026 · Portada, guías y SEO

- [Especificación](superpowers/specs/2026-12-13-landing-seo.md). Publicados `8a46dfe` y `709f607` en [Lockemon](https://lockemon.es/), con [compatibilidad](https://lockemon.es/compatibilidad/), [randomizador](https://lockemon.es/randomizador/), límites de 3DS y Switch, versión visible, instalación, metadatos y tarjeta social. Copia anterior en Contabo en `/var/backups/lockemon/landing-seo.uTBdVhzl/web`. Solo se sincronizó web/dist. APK y fuentes mantienen los SHA-256 de beta 5, API de actualización código 16 y salud 200.
- `npm --prefix web run build` generó siete páginas. Playwright pasó 31 pruebas locales con PocketBase desechable y 28 públicas sin canjear plazas. Los siete HTML, sitemap, robots e imagen social coinciden por HTTPS con dist. Comprobados redirecciones, 404, fuentes y MIME. Sin desbordamientos en portada y guías a 320, 360, 720, 920, 1024 y 1440 px. Axe sin infracciones automáticas WCAG 2.0 y 2.1 A/AA en las siete páginas en claro y oscuro a 360 y 1440 px.
- Lighthouse 13.6.0 en producción, una medición móvil por página. Portada y ambas guías obtuvieron 100 en rendimiento, accesibilidad, buenas prácticas y SEO. La portada anterior daba 97 en accesibilidad y 100 en las demás. LCP de portada de 1,6 a 1,1 s en estas muestras, CLS 0. No se comprobó el índice de Google. Siguiente paso con Search Console, comprobar rastreo del sitemap y las dos guías.
- Revisión estática independiente de Claude sobre `8a46dfe`, un hallazgo menor sobre el mensaje permanente de consulta de plazas. Corregido en `709f607` con prueba de regresión ante HTTP 429 superada en local y producción con respuesta simulada.

## 13 de diciembre de 2026 · 3DS integrada experimental

- [Especificación](superpowers/specs/2026-12-13-3ds-integrada.md) y [decisión](adr/2026-12-13-citra-android.md). Actividad privada en el proceso `:citra`, núcleo ARM64 de libretro a0483e9, GLES 3.2, CXI temporal, datos de Citra en `no_backup/3ds`. Pantallas apiladas, panel táctil, Circle Pad y cruceta, mando y pausa. Switch conserva el flujo externo. El ZIP de Random 3DS sigue siendo una exportación separada.
- La revisión estática de Claude detectó cuatro problemas. Se amplió la gestión de cambios de configuración por mandos y tamaño de pantalla, se serializó la sesión completa hasta cerrar el núcleo y borrar la imagen, se pasaron sonido y vibración desde la biblioteca y se añadió la comprobación SHA-256 del primer contenido CIA. Se verificaron ambos TMD reales y la copia completa de Zafiro Alfa y Ultraluna con `LOCKEMON_TEST_3DS_IMAGES`. Se usó el binario ARM64 local que pasó `bash tools/fetch-core.sh`. El intento de nueva descarga desde buildbot.libretro.com agotó el tiempo de conexión.
- En Android 10 x86_64 con GLES 3.0 la app ofrece el emulador externo. En una copia de pruebas fuera de Git se habilitó el núcleo x86_64 de 4 KiB exclusivamente para diagnóstico. Desde la ficha se inició la actividad interna, se verificaron 1 892 798 464 bytes y el cargador de Citra reconoció el programa 000400000011C500. Falló la compilación de shaders y el proceso de prueba abortó antes del primer fotograma. La primera prueba dejó el temporal. Se añadió recuperación desde la biblioteca y se repitió el fallo. Se comprobó el aviso, el directorio temporal vacío y la conservación del CIA y los directorios nand y sdmc. El núcleo de diagnóstico queda fuera del APK.
- `./gradlew --offline --max-workers=1 -Plockemon3dsPreview=true :app:lintRelease :app:assembleRelease :app:testDebugUnitTest` pasó 341 pruebas de 347, seis opcionales omitidas. Las ocho nuevas de 3DS pasaron. Una ejecución anterior se interrumpió al agotar el tiempo en AppNavTest con pruebas concurrentes. Pasó en serie sin modificar el test. Lint final dio cero errores y tres avisos previos.
- APK local firmado 0.2.9-beta.6-3ds, código 17, 57 958 908 bytes, SHA-256 `7d7c93617ffd78cd9a1706fc3184109520e0ed89ac1d807be415437474b996d5`. Pasó `bash tools/check-android-apk.sh app/build/outputs/apk/release/app-release.apk`. Certificado igual al de beta 5. Android 10 x86_64 aceptó la actualización del código 16 al 17, mostró el requisito de GLES y bloqueó el lanzamiento externo de ThreeDsActivity. No se publicó la prueba ni se cambió la web o la API. Reservar código 18 o superior para actualizar estos dispositivos.
- Falta Android ARM64 con GLES 3.2 para comprobar primer fotograma, controles, pausa, audio y persistencia de Zafiro Alfa tras reabrir. No se da por aceptada la jugabilidad. Antes de publicar, completar esa prueba, preparar fuentes correspondientes y actualizar la información de la web.

## 13 de diciembre de 2026 · Validación de 3DS en móvil físico

- [Especificación de prueba](superpowers/specs/2026-12-13-3ds-movil.md). Android 17 ARM64, OpenGL ES 3.2 Mali-G1-Ultra MC12, páginas de 4 KiB. Actualización desde beta 1 a beta 6 sin desinstalar. Se abrió la actividad interna desde Juego local con las dos copias CIA de prueba, sin emulador externo.
- Zafiro Alfa, programa `000400000011C500`, selección de idioma con la cruceta y A, teclado táctil, menú X, movimiento con Circle Pad, guardado en el camión de Villa Raíz y vuelta al mismo punto por Continuar después de cerrar el juego. Pausa y reanudación alternaron AAudio entre detenido y activo. Ultraluna, programa `00040000001B5100`, idioma español y vídeo introductorio con entrada de botones. No se verificó un guardado de Ultraluna. Android informó de reproducción estéreo a 48 kHz. Sin comprobación auditiva ni mando físico.
- En la beta 6, Citra intentaba abrir shaders precompilados con `ab+` y el VFS exigía un archivo existente. El cambio prepara un .bin convencional por ID sin truncar los anteriores. La revisión de Claude no encontró fallos y pidió verificar ruta, primer arranque y reapertura en dispositivo. El código de Citra a0483e9 en `gl_shader_disk_cache.cpp` escribe la cabecera cuando el archivo existe y está vacío.
- La beta 7, código 18, seguía fallando. Al no leer la versión del archivo transferible, Citra invalidaba también el precompilado. La beta 8 de prueba mantiene el fichero que requiere el constructor y desactiva la reutilización en disco con `citra_use_hw_shader_cache=disabled`. Conserva la aceleración gráfica. Claude revisó el cambio final y se excluyeron los temporales de Kotlin. Con el código 19 el registro del proceso mostró dos arranques de cada programa sin los errores de caché. Se reabrió la partida de Zafiro Alfa de la beta 6 tras ambas actualizaciones. SurfaceFlinger registró unas 60 presentaciones por segundo en una muestra de 63 fotogramas en el camión, sin medir velocidad sostenida del juego.
- `./gradlew --offline --max-workers=1 -Plockemon3dsPreview=true :app:lintRelease :app:assembleRelease :app:testDebugUnitTest` pasó en las dos compilaciones. En la final pasaron 342 de 348, seis opcionales omitidas, incluidas las nueve pruebas de 3DS entre las superadas. Lint dio cero errores y tres avisos previos. `bash tools/check-android-apk.sh app/build/outputs/apk/release/app-release.apk` pasó. APK experimental firmado 0.2.9-beta.8-3ds código 19, 57 958 908 bytes, SHA-256 `3341db90d3ca81fb304affce6550946a2347173beec11371bb76b77231c462ef`. Certificado igual al de beta 6. Instalado mediante `adb install -r` y verificado en Android.
- La beta pública sigue en código 16. Para actualizar estos dispositivos usar código 20 o superior. Siguiente paso antes de ampliar la distribución, comprobar persistencia en Ultraluna, audio audible y otro móvil con GPU Adreno, preparar fuentes y actualizar la web al publicar.

## Switch · laboratorio ARM64 del 13 de diciembre de 2026

[Especificación](superpowers/specs/2026-12-13-switch-integrada.md) y
[decisión de aislamiento](adr/2026-12-13-switch-nro.md). Beta 9 local, código 20, en
`feat/editor-emulador-y-generaciones`. Compilación con `bash tools/switch/build.sh`
y `-PlockemonSwitchPreview=true`. La beta 5 pública sigue intacta.

El cargador NRO de consola usa Unicorn 2.1.4 con memoria e instrucciones acotadas.
Solo implementa OutputDebugString y ExitProcess. Los NSZ locales de Espada (juego y
actualización) tienen NCZ comprimido sin cabecera NCA en claro. Se inspeccionaron los
contenedores, sin abrir tickets ni importar claves. No se arrancó Espada.

Dos revisiones estáticas de Claude dieron seis hallazgos. Se sustituyó Messenger por
Binder acotado sin hilos propios, se restringió NRO a la beta y a la ABI primaria ARM64,
se corrigió el salto a cero y se separó la prueba de Vulkan de la ejecución de CPU.
El límite de la espera de la señal es un segundo. La limpieza del controlador aún puede
esperar si la GPU deja de responder.

En CPH2797 con Android 17, instalación firmada mediante `adb install -r` sobre la
beta anterior. La prueba integrada imprimió 6 y la cola gráfica de Vulkan 1.3 respondió
en el proceso de Lockemon. El NRO compilado desde `tools/switch/sample.S` y vinculado
desde Descargas imprimió «Hola desde ARM64» antes y después de actualizar. Los dos
documentos 3DS seguían en la lista. No se repitió una sesión de juego 3DS.

`bash tools/switch/build.sh --test` pasó siete comprobaciones. El APK pasó
`bash tools/check-android-apk.sh`, se compararon las dos bibliotecas nuevas con
la compilación y se verificó la alineación ELF a 16 KiB mediante `readelf -lW`.
SHA-256 local `405bb012ca2973431ee7002a3a7427e5d67d4d0c3a5637f13dbab615e817c7fa`.

Siguiente entrega: probar una aplicación homebrew gráfica con servicios de Horizon
y transporte de imágenes al renderizador anfitrión. Faltan también entrada, audio
y guardado para juegos de Switch. Antes de publicar, resolver licencias y fuentes
del núcleo y verificar un título compatible en dispositivo. El laboratorio sigue local.

Verificación final con `./gradlew --offline -PlockemonSwitchPreview=true :app:assembleRelease :app:testDebugUnitTest :app:lintRelease` y muestras locales de 3DS.
Compilación correcta, 345 pruebas superadas, seis omitidas y cero fallos. Lint indicó
cero errores y tres avisos previos. La prueba de Binder fue manual en el dispositivo.

## Beta 10 · Inicio del 13 de diciembre de 2026

[Especificación](superpowers/specs/2026-12-13-beta10-inicio.md). Inicio sin cuenta,
Continuar según archivo disponible, acceso a salas y Mi entrenador. Cuatro hallazgos
únicos de revisión corregidos (invitaciones y diálogos, retorno, etiqueta antigua,
foco y estado de interruptores). Se desplazó la prueba de administración hasta el
miembro de la lista. Compilación experimental con Switch, lint y pruebas locales
correctas, 345 superadas de 352. APK firmado instalado sobre beta 9 en CPH2797.
Verificados inicio vacío, acceso local, Mi entrenador y regreso.

## Beta 11 · Guía de Oak

[Especificación](superpowers/specs/2026-12-13-beta11-oak.md). Tutorial opcional y
repetible con cuatro recorridos. Cinco observaciones únicas atendidas en revisión
cruzada, incluidas dos correcciones de texto, foco, retorno y pruebas de la apertura
de cada teclado aunque exista una sala anterior. En Android 10 virtual de 320 × 640
se recorrió la guía local con texto de sistema al 200 %. La prueba de reintento de
notificaciones superó una vez el tiempo límite y se repitió sin relajar la aserción.

## Beta 12 · Aventuras y torneos

[Especificación](superpowers/specs/2026-12-13-beta12-aventuras.md). Elección de
modalidad local, perfiles y semilla bajo demanda, Nuzlocke manual con bajas en
Pausa → Opciones. La misma ROM mantiene su guardado. El torneo se revisa antes de
enviarlo. En el CPH2797 se recorrieron Clásica, Randomlocke y Personalizada.
La revisión de Claude señaló el foco, textos antiguos, pérdida del despliegue avanzado
y contadores huérfanos. Se corrigieron y se añadió cobertura. El texto web distinguirá
el recorrido de la beta pública en la próxima entrega. No se creó un torneo real.

## Beta 13 · Accesibilidad y ayuda de Oak

[Especificación](superpowers/specs/2026-12-13-beta13-accesibilidad.md).
Mi entrenador → Accesibilidad reúne letra ampliada y sencilla, contraste,
reducción de movimiento, modo zurdo y tamaño de botones. La ayuda de Oak explica
archivos, semillas, BIOS, consolas y torneos. La lateralidad desplaza la cruceta
y el grupo de acciones predeterminados en GB, GBA y DS. Las posiciones manuales
siguen teniendo prioridad. El vídeo y las coordenadas del lápiz se conservan.

Se atendieron los cuatro hallazgos de la revisión de Claude sobre la beta 13.
Se mantienen el orden de los botones y los gatillos, el tema y el estado de
la ayuda, el foco de ida y vuelta y la ayuda de consola al elegir emulador.
El segundo pase externo sobre los ajustes se quedó sin cuota. En un Android 10
virtual de 320 × 640 se activaron las cinco opciones, se cambió el tamaño de los
botones y se volvió a Mi entrenador con la letra del sistema al 200 %. Al observar
que las leyendas seguían en Esmeralda se extendió la preferencia a la tipografía
de Material y se añadió una prueba. Lint detectó una sangría errónea en la ficha
de consola y se movió la ayuda fuera de la tarjeta de metadatos.

Las betas 11 y 12 pasaron 348 de 355 y 350 de 357 pruebas respectivamente,
con siete omitidas por versión. En la web local, `npm run build` generó siete
páginas y `npm test -- --workers=1` pasó 30 pruebas con una omitida de integración.
La portada se comprobó en Chromium a 360, 1024 y 1440 px. La web distingue estas
pruebas locales de la beta 5 pública. No hay despliegue. Antes de redistribuir
los núcleos experimentales sigue pendiente la revisión de licencias y fuentes
del [ADR de Switch](adr/2026-12-13-switch-nro.md).

Verificación final de la beta 13 con `-PlockemonSwitchPreview=true` y las tareas
`:app:assembleRelease :app:testDebugUnitTest :app:lintRelease`. Compilación correcta,
356 de 362 pruebas superadas, seis omitidas y cero errores de lint con tres avisos
previos. `tools/check-android-apk.sh` pasó en las cuatro versiones. Se verificó
la continuidad de firma con la beta 9. Los cuatro APK quedan fuera del repositorio.
La instalación con `adb install -r` en el CPH2797 confirmó la versión 0.2.9-beta.13-ux.
Se comprobó la letra sencilla también en la leyenda de tamaño de botones,
se restauró el ajuste original, se observó el foco de regreso en Accesibilidad
y se abrió Tutorial de Oak.

Siguiente comprobación manual pendiente de aceptación. Recorrer la guía con
TalkBack y mando físico, comprobar una partida DS con lápiz en modo zurdo
y completar un torneo de prueba con dos clientes.

### Segunda revisión de la beta 13

Antigravity con Gemini 4 Neon High revisó los nueve archivos Android modificados
entre `e5770c6` y `963fa9a` junto con su contexto. Neon Medium revisó el diff
por separado. Ambos pases estáticos terminaron sin hallazgos nuevos. Se cubrieron
el foco, la ayuda de Oak, la tipografía, la geometría zurda y las preferencias.
Siguen pendientes las comprobaciones manuales indicadas arriba.

## 13 de diciembre de 2026 · Beta pública 0.2.9-beta.14

[Especificación](superpowers/specs/2026-12-13-beta14-publica.md) y
[publicación preliminar](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.14)
desde `9507c68`. La estable sigue en 0.2.8. [Web](https://lockemon.es/#beta)
y API de actualización en código 25. APK de 26 468 836 bytes con SHA-256
`f24632a351f90217abf1b5db291f16b2ef63e41b54a84e3617528722afb31b87`.
[Fuentes](https://lockemon.es/fuentes/lockemon-0.2.9-beta.14-fuentes.tar.gz)
con SHA-256 `594d59ed5c33054e122e881026934c8a69d2a8170098a5edacb5612cc749cbd9`.
Se compararon los ficheros de GitHub, los del servidor y el manifiesto público.
Copia verificada de release y web anteriores en Contabo en
`/var/backups/lockemon/beta-0.2.9-beta.14.QmMkQFlz`. Sin cambios de PocketBase.

- Gradle sin flags de prueba, assembleRelease, testDebugUnitTest, lintRelease
  y tests de core-gen3 y core-nds. 437 superadas de 447, diez omitidas,
  cero errores y tres avisos de lint. Firma coincidente con betas 5 y 13.
  El verificador público rechazó la 13 experimental y aceptó la 14. Manifiesto
  con servicio de Switch y actividad 3DS desactivados, sin sus binarios.
- En Android virtual 10 se instaló sobre la beta 5 de GitHub y sobre la
  13 experimental en sesiones separadas. Se conservó la fecha de instalación
  y se abrió el inicio con Oak. No se verificaron guardados reales en este paso.
  Se mantuvo la 13 en el teléfono para conservar el acceso a la prueba 3DS.
- Neon High confirmó dos problemas, ambos corregidos. Un perfil desconocido
  al descargar núcleos ahora sale con código 2. Se reservan los códigos 26 y 27
  para compilaciones internas de 3DS y Switch. Próxima pública con código ≥28.
- Web con siete páginas y 30 pruebas Playwright superadas, una de integración
  omitida. Sin desbordamiento en 360, 1024 y 1440 px. Chromium en producción
  confirmó versión estructurada, descripción SEO, botón habilitado y acceso a
  Randomlocke. Salud 200. No se canjeó ninguna plaza. Siguiente paso manual
  con TalkBack y mando físico, lápiz de DS en modo zurdo y torneo con dos clientes.

## 14 de diciembre · Partida demo de Oak

[Especificación](superpowers/specs/2026-12-14-demo-oak.md). Beta interna
0.2.9-beta.15-oak, código 28, con los núcleos de prueba. Se mantiene la beta 14
pública. Reservar un código superior a 28 para la siguiente versión pública.

Mi entrenador → Tutorial de Oak → Partida demo. En una instalación sin partidas
también se entra desde Guíame. Sustituye Conocer Lockemon y conserva los tres
atajos. Son 21 pasos de práctica con datos ficticios. El perfil de la demo
relaciona dos semillas con dos encuentros de ejemplo. No ejecuta la ROM ni el
randomizador real. Se usan las pestañas de sala, el formulario de torneos y una
previsualización aislada de las opciones de lectura. Solo las acciones finales
pueden abrir los recorridos reales. Salir descarta el ensayo.

Neon señaló el foco al editar, el desplazamiento del mensaje, la semántica y
el contador de pasos, las pistas en elecciones libres y la cobertura al restaurar.
Se ajustaron los cinco grupos. Se descartó la hipótesis posterior de alternar
una misma fila entre práctica y sala. AppNav omite el parámetro y DemoTabs
siempre recibe un destino. El modificador compartido solo fija el ancho.
En Android se detectó además la pérdida del foco al cambiar de tamaño de texto
o volver al teclado tras desplazar el mensaje. Se reconstruye el grupo cuando
cambia la disposición de pestañas y se recupera el objetivo al volver al teclado.

En Android 10 virtual (320 × 640) se completaron los 21 pasos combinando toques,
desplazamiento, teclado y escala de letra del sistema al 200 %. Al volver de la
entrada táctil, la primera pulsación de Intro activa el foco y la segunda abre
Torneos. Tras crear el torneo ficticio y probar otra letra, Nueva aventura abrió
el selector local. No se inició un juego real. El teléfono dejó de aparecer en
ADB antes de la instalación. Pendientes la prueba con TalkBack y mando físico
y comprobar el recorrido en el CPH2797. La web y la publicación no se han tocado.

Gradle con `-PlockemonSwitchPreview=true`, `:app:assembleRelease`,
`:app:testDebugUnitTest`, `:app:lintRelease`, `:core-gen3:test` y `:core-nds:test`.
441 pruebas superadas y diez omitidas, ocho pruebas de Oak incluidas. Lint sin
errores y con cuatro avisos. Firma verificada contra la beta 13 y comprobación
con `LOCKEMON_PREVIEW=switch bash tools/check-android-apk.sh`. SHA-256 del APK
`202a80fea215cde5a8861243bd113e958c8181f951ca65c36c248997d3f2e4f5`.

## 14 de diciembre · Beta pública 0.2.9-beta.15

[Versión preliminar](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.15)
desde `d98b547` con código 29 y la demo de Oak, sin núcleos experimentales.
Estable 0.2.8. Código 30 reservado a 3DS y 31 a Switch. Usar al menos 32 en
la siguiente pública. APK de 26 485 220 bytes con SHA-256
`891207da6cfb58ff8de46c9d7b5c1695091506b375d85988964bd035420f52a1`.
[Fuentes](https://lockemon.es/fuentes/lockemon-0.2.9-beta.15-fuentes.tar.gz)
con SHA-256 `9e92c5d0b6d0958994ab689e4f0b362b18b286c3e1b347ecdec4ca77675605f7`.
Copia verificada de web y release de la beta 14 en Contabo en
`/var/backups/lockemon/beta-0.2.9-beta.15.fu8zPHwm`.

- Tras interrupciones de Gradle y un fallo de la prueba de recientes, se esperó
  a la carga asíncrona en la prueba, sin cambiar aserciones. Neon revisó la
  publicación y ese cambio sin hallazgos. Gradle con un trabajador para
  assembleRelease, testDebugUnitTest, lintRelease y tests de core-gen3 y core-nds.
  441 superadas de 451. Lint sin errores y cuatro avisos. Firma contrastada
  con beta 14 y beta interna de Oak, comprobación pública del APK correcta.
- En Android virtual 10 ADB perdió la conexión durante la actualización de la
  beta 14. Tras reconectar se verificaron la fecha inicial, versión, SHA-256
  del APK instalado y arranque de la demo hasta la elección de compañero.
- Siete páginas, 30 pruebas web superadas y una omitida. Sin desbordamiento en
  360, 1024 y 1440 px. Chromium en producción verificó la guía, el SEO, la
  versión estructurada y el botón habilitado. Salud 200, manifiesto y hashes
  de los archivos verificados en GitHub y servidor. Sin canjear plazas.
  Pendiente la prueba en móvil físico con TalkBack y mando.

## 14 de diciembre · Beta pública 0.2.9-beta.16

[Publicación](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.16)
de 2ac6ac7, código 32. Se conserva la estable v0.2.8.
APK SHA-256 `c26f4987a06299a2511a7201c399951969e8c796d6853273b78cd26035b929e5`.

- [Especificación](superpowers/specs/2026-12-14-beta16-audio.md) y
  [skill reproducible](../tools/lockemon-audio/SKILL.md). Síntesis local,
  seis OGG idénticos al regenerar. MediaPlayer y SoundPool de Android.
  Mi entrenador conserva música y efectos por separado al silenciar.
- Dos revisiones con Neon. Se corrigieron la interferencia de los clics
  con isMusicActive, la preparación del reproductor y el foco. Se verificaron
  los seis binarios en Git, fuentes y APK. El menú libera el audio al pausar
  y vuelve a iniciar el tema al regresar. Tras perder el foco permanentemente
  se espera a la siguiente sesión de menú o reactivación manual.
- Gradle assembleRelease, testDebugUnitTest, lintRelease y tests de ambos
  núcleos correctos. 445 superadas, 10 omitidas y cuatro avisos de lint.
  AppNotIdleException al restaurar la sala en el primer intento, sin causa
  confirmada. Pasó en aislamiento y en la suite final.
- Android 10 virtual. Actualización desde beta 15 con silencio conservado,
  firma y fecha inicial intactas. dumpsys audio confirmó ambos interruptores,
  reproducción en la demo, salida a inicio sin reproductores y regreso con música.
  Pendiente escuchar la mezcla en altavoz y auriculares físicos, probar una
  llamada y la vuelta desde una ROM real.
- Web y SEO actualizados. Playwright pasó 30 pruebas y omitió una. Sin
  desbordamiento en 360, 1024 y 1440 px. Chromium en producción comprobó
  versión, novedades y botón habilitado. Salud 200. Manifiesto y sumas
  verificados en producción y descargas de GitHub, sin consumir plaza.

## 14 de diciembre · Beta pública 0.2.9-beta.17

[Publicada](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.17)
desde be050bc, código 35, estable v0.2.8 sin cambios. APK SHA-256
`a1e6b5c6938037bf303d3780cfa33e108109ed353fad14c3f28e726991966514`.

- [Especificación](superpowers/specs/2026-12-14-beta17-sonido.md). Brisa de abril
  y cinco efectos originales. Referencia estadística local, sin importar audio
  ni partituras. Skill instalada y regeneración idéntica. check.py y dos
  vueltas en FFmpeg correctas. Neon revisó el cambio. Se admite un redondeo
  de una muestra en la duración.
- Gradle assembleRelease, testDebugUnitTest, lintRelease y pruebas de ambos
  núcleos correctos. 445 superadas, 10 omitidas y 4 avisos de lint.
  Android 10 virtual actualizado desde beta 16, firma y SHA verificados.
  dumpsys audio confirmó música y efectos en la demo, silencio en segundo
  plano y reanudación. Pendiente escuchar dos vueltas en un móvil físico
  y comparar volumen de los efectos con altavoz y auriculares.
- Playwright pasó 30 pruebas y omitió una. Sin desbordamiento en 360, 1024
  y 1440 px. Chromium en producción verificó novedades, versión estructurada
  y botón activo. Salud 200, manifiesto, fuentes y APK verificados en servidor
  y GitHub sin consumir plaza de beta.

## 14 de diciembre · Beta pública 0.2.9-beta.18

[Publicación](https://github.com/daespasa/lockemon/releases/tag/v0.2.9-beta.18)
de 2503ec1, código 38. Estable v0.2.8 sin cambios. APK SHA-256
`a55423489d646aca087a8392053de3ac47fc2e7dfda733669e0677712c92971d`.

- [Especificación](superpowers/specs/2026-12-14-beta18-guia.md). Recorrido de
  16 pasos sobre controles reales. Mi entrenador → Hablar con Oak reúne
  21 preguntas y conserva la práctica aparte. Cuatro temas automáticos
  o fijos y doce efectos repartidos en seis grupos. Skill local actualizada.
- Revisión con Neon. Corregidos los requisitos de sonido, el foco al salir,
  el destino al crear sala, los anuncios de interruptores y la gestión de
  interrupciones entre temas. Pruebas de Compose para destino de sala,
  navegación, foco, persistencia y controles del mezclador.
- Gradle assembleRelease, testDebugUnitTest, lintRelease y pruebas de ambos
  módulos correctos. 453 superadas, 10 omitidas y cuatro avisos de lint.
  Los 16 OGG pasaron check.py y coinciden con el APK. Android virtual 10
  de 320 × 640 actualizado desde beta 17, firma y SHA verificados. Completados
  los 16 pasos y salto desde preguntas a Randomlocke. dumpsys audio confirmó
  efectos, cambio de tema y silencio en segundo plano.
- Web y SEO actualizados. Playwright pasó 30 pruebas y omitió una. Sin
  desbordamiento en 360, 1024 y 1440 px. Chromium en producción verificó
  noticias, versión estructurada y descarga habilitada. Salud 200, sumas
  de GitHub y servidor verificadas. Siguiente prueba en móvil físico
  con TalkBack, mando y auriculares, incluida interrupción por llamada.

## Composición musical local · 14 de diciembre de 2026

AGENTS.md enlaza crear-musica con lockemon-audio. La copia local instalada de la segunda coincide con tools/lockemon-audio. Las dos pasaron quick_validate.py. Se ejecutó el ejemplo de la skill con una partitura temporal de 64 negras a 120 BPM. El verificador aceptó los 16 recursos, incluida la maqueta de menu_plaza de 32 segundos en Vorbis estéreo a 32 kHz. No se modificaron los sonidos de la app ni se probó Android. Para una composición definitiva, conservar la partitura y escuchar dos vueltas antes de integrarla.
