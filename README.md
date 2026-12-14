# Lockemon

**Juega tus lockes con tus amigos.**

Lockemon es una app Android para jugar un Nuzlocke en grupo. Cada jugador juega su partida en el móvil con el emulador integrado y la sala del grupo ve al momento sus capturas, sus muertos y sus medallas. Nadie tiene que apuntar nada: la app lee la partida guardada y la publica.

[![Licencia: GPL-3.0](https://img.shields.io/badge/licencia-GPL--3.0-3E7A34)](LICENSE)
![Android 8.0 o posterior](https://img.shields.io/badge/Android-8.0%2B-2F2A22)
![Beta 0.2.9-beta.19](https://img.shields.io/badge/beta-0.2.9--beta.19-F6E27A)

> [!IMPORTANT]
> Lockemon es un proyecto de fans sin ánimo de lucro, sin anuncios ni pagos. No incluye ni descarga ROMs: cada jugador usa su propia copia del juego. Pokémon y todos sus nombres y gráficos pertenecen a Nintendo, Game Freak y The Pokémon Company. Este proyecto no tiene relación con ellos.

## Qué incluye la versión 0.1.0

La primera versión cubre la sala en directo con **Pokémon Esmeralda en español** (código de juego `BPES`).

- **Cuentas y salas.** Registro con la bienvenida del profesor, salas privadas con código de invitación y varias salas por cuenta.
- **Emulador integrado.** Núcleo mGBA con marco de consola, menú de pausa, controles táctiles y mando físico.
- **Partida en directo.** Al guardar, la app lee la partida y sube un resumen: equipo, cajas, mochila, Guardería, medallas y muertos. En las pruebas, una captura llega al móvil de otro jugador en menos de 1,5 s.
- **Diario y Partida.** Mapa de progreso y actividad del grupo, y la ficha de cada jugador con sus sprites originales.
- **Exportar a Showdown.** El equipo se copia en formato de Pokémon Showdown.
- **Partida a salvo.** La SRAM se escribe de forma atómica. Si una partida ilegible fuese a sustituir a una legible, se conserva una copia `.sav.prev`.
- **Rendimiento medido.** Arranque en frío de 254 ms y desplazamiento del Diario sin fotogramas tardíos (P90 de `frameOverrunMs` de −6,1 ms) en un móvil de gama media. Ver [rendimiento](docs/perf/fase-1.md).

## Beta 0.2.9-beta.19

La banda sonora se ha compuesto de nuevo para las cuatro pantallas. **Brisa de abril** suena en el inicio, **Sendero del sur** en la aventura local, **Plaza del reloj** en las salas y **Última ronda** en Torneos. El audio del juego sigue teniendo prioridad al jugar.

En **Mi entrenador → Hablar con Oak** elige una pregunta para abrir el control correspondiente. **Tutorial de Oak → Recorrer la app** te guía por 16 pasos sobre las pantallas reales. En **Opciones de sonido** elige uno de cuatro temas o deja que cambie por pantalla. Puedes silenciar el juego, la música o seis grupos de efectos de forma independiente. Para regenerar los sonidos originales, consulta [Lockemon Audio](tools/lockemon-audio/SKILL.md).

Funciones en pruebas de la [beta para Android](https://lockemon.es/#beta).

| Entrada | Funciones y límites |
| --- | --- |
| Nueva aventura → Elegir ROM | GB, GBC, GBA y DS del catálogo, como archivo suelto o ZIP con una sola ROM. Modo original o random por semilla con tres perfiles. La biblioteca conserva los doce accesos recientes y tus favoritos con su variante. Se guarda en el móvil. |
| Nueva aventura → Opciones avanzadas → Diseño o Pausa → Personalizar | Mueve controles y pantalla, ajusta escala y transparencia, elige cruceta o palanca y guarda perfiles por consola y orientación. DS añade seis disposiciones. |
| Salas | Random de GBA y DS con ROM de origen verificada, semilla común o individual. Requiere servidor compatible. Las generaciones I y II siguen fuera de las salas. |
| Nueva aventura → Opciones avanzadas → Diario externo | Registro manual para generaciones I a IX. Introduce nombres separados por comas para sortear un encuentro. El sorteo no cambia la ROM. |
| Nueva aventura → 3DS y Switch | Vincula hasta 32 documentos CIA, 3DS, CCI, CXI, NSP, NSZ o XCI sin copiarlos. La compilación experimental ofrece Citra integrado para 3DS en ARM64 con OpenGL ES 3.2. La beta 19 pública sigue usando emulador externo. Los juegos comerciales de Switch requieren otra app. En 3DS puedes generar un mod en dos revisiones compatibles. |
| Salas → Torneos | Abre primero tu duelo. Recorre las rondas con las flechas y consulta las propuestas y victorias. Solo los administradores pueden arbitrar un combate nativo. |

En la biblioteca externa, **Abrir archivo** concede al destino lectura temporal del documento individual. **Abrir emulador** inicia la aplicación sin enviar el archivo. Verifica la compatibilidad con tu emulador, en especial para instalar CIA o preparar NSZ. **Desvincular** retira el acceso de Lockemon y conserva el original. Si el tipo de juego no se puede deducir, selecciona la generación al crear el diario.

El [relevo](docs/RELEVO.md) detalla las pruebas y qué ediciones siguen pendientes de validación con copias reales.

### Retos, estadísticas y mods

- En Nueva aventura → Randomlocke → Opciones avanzadas usa **Copiar reto** o **Introducir reto** para compartir perfil y semilla. Ambos jugadores necesitan la misma revisión de ROM y de la aplicación. La biblioteca registra minutos con la pantalla del emulador en primer plano, incluida la pausa.
- En el diario manual, la regla de nombres únicos incluye caja y cementerio. Los logros se calculan a partir de las capturas registradas. En torneos se ordena por copas, victorias y menos derrotas. Solo cuentan duelos confirmados con dos rivales.
- **Nueva aventura → 3DS y Switch → Encuentros de Paldea** mezcla las especies de filas compatibles en la tabla principal de Escarlata y Púrpura. Elige tu archivo ya extraído `world/data/encount/pokedata/pokedata/pokedata_array.bin`. Compara la huella de entrada y la semilla con tu grupo. Guarda la copia en otra carpeta, renómbrala a `pokedata_array.bin` y conserva la ruta relativa al empaquetarla con tu herramienta externa. El archivo suelto no se instala directamente. Solo se han probado tablas sintéticas.
- **Nueva aventura → 3DS y Switch → Random Switch** genera un mod experimental de iniciales para Espada o Escudo. Selecciona la edición, escribe una semilla y abre tu tabla original de RomFS `bin/script_event_data/add_poke.bin`. No se extrae de NSP, NSZ ni XCI. El ZIP contiene `<título>/Lockemon/romfs/bin/script_event_data/add_poke.bin`. La escena conserva sus modelos. Se han probado tablas sintéticas y falta validar en partida.
- En **Nueva aventura → 3DS y Switch** vincula un CIA base de Zafiro Alfa o Ultraluna. En **Random 3DS**, introduce la semilla y genera el mod. Se comprueba la huella SHA-256 completa y la integridad interna antes de modificar datos. Hay una revisión sin cifrar verificada por juego. No se admiten otras revisiones, actualizaciones ni DLC. Reserva espacio para la copia privada temporal y el ZIP.
- Guarda el ZIP para uso personal. Descomprime la carpeta con el identificador de título en el directorio de mods de tu emulador con soporte LayeredFS. Conserva una copia de tu partida. La generación se ha probado en JVM. Falta validar la ejecución en el emulador externo.

## Arquitectura

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/arquitectura/arquitectura-dark.png">
  <img src="docs/arquitectura/arquitectura.png" alt="Arquitectura de Lockemon: el jugador juega en la app Android (Jetpack Compose y mGBA); core-gen3 lee la SRAM, Room guarda el resumen en cola y lo sube por HTTPS a Caddy, que lo pasa a PocketBase; PocketBase lo reparte por SSE al resto del grupo. tools/assets genera los datos y sprites, y Docker despliega el servidor." width="100%">
</picture>

El diagrama es [`docs/arquitectura/arquitectura.html`](docs/arquitectura/arquitectura.html), hecho con [stack-diagram](https://github.com/caru-ini/stack-diagram).

```text
app/             App Android en Kotlin y Jetpack Compose: emulador, Diario, Partida y subida de partidas
core-gen3/       Kotlin/JVM puro: lectura de partidas de Gen 3 y exportación a Showdown
server/          PocketBase: migraciones, hooks en JavaScript y pruebas de integración
deploy/          Docker Compose con PocketBase y Caddy, igual en local que en un VPS
tools/           Paquete de datos y sprites de Esmeralda, núcleo mGBA y preparación del SDK
baselineprofile/ Generador del perfil de arranque
benchmark/       Macrobenchmarks de arranque y desplazamiento
docs/            Especificaciones, planes, relevo entre sesiones y mediciones
```

El servidor es un único binario de PocketBase con base de datos SQLite, suscripciones en tiempo real y almacenamiento de ficheros. Funciona en cualquier VPS pequeño, sin servicios de pago.

## Puesta en marcha

### Requisitos

- JDK 17 y Android SDK 35 (`bash tools/setup-android.sh` prepara el SDK).
- Docker con Docker Compose para el servidor.
- Python 3 para las pruebas del servidor y para regenerar el paquete de datos.
- Tu propia ROM de Pokémon Esmeralda en español, que nunca se sube al repositorio.

### 1. Servidor

```bash
cd deploy
cp .env.example .env            # correo y contraseña de superusuario
docker compose up -d --build
```

El panel queda en `http://localhost:8090/_/`. La [guía del servidor](deploy/README.md) explica el despliegue en un VPS y cómo exponerlo a tus amigos con Cloudflare Tunnel o Tailscale.

### 2. App

```bash
bash tools/fetch-core.sh        # descarga el núcleo mGBA con su SHA-256 fijado
./gradlew :app:installDebug     # con un móvil o emulador conectado
```

La app se conecta por defecto al servidor público, `https://api.lockemon.es`. Para desarrollar con tu servidor local, indica su dirección en **Opciones avanzadas** del registro o en OPCIONES → SERVIDOR: `http://10.0.2.2:8090` desde el emulador de Android, o `http://127.0.0.1:8090` desde un móvil por USB tras ejecutar `adb reverse tcp:8090 tcp:8090`.

### 3. Jugar

Crea una cuenta y una sala con tu ROM de Esmeralda y comparte el código con el grupo. Cada jugador que se une elige su propia copia al tocar **Jugar**.

## Pruebas

```bash
./gradlew :core-gen3:test :core-nds:test :app:testDebugUnitTest
LOCKEMON_API=http://127.0.0.1:8090 python3 -m unittest discover -s server/tests
```

Al abrir un juego de DS de 512 MiB, Lockemon comprueba la memoria disponible antes de iniciar el núcleo. Si aparece el aviso de RAM, cierra otras aplicaciones y vuelve a intentarlo. Las salidas compactas del randomizador usan una copia temporal privada durante la sesión. La partida sigue asociada a la huella de la ROM original o randomizada que elegiste.

Para comprobar los tres perfiles de ZX con un volcado original propio de GB, GBC, GBA o DS sin cifrar, usa `LOCKEMON_TEST_LOCAL_ROM=/ruta/al/juego ./gradlew :app:testDebugUnitTest --tests "*LocalRomTest" --rerun-tasks`. Cada perfil se genera tres veces y se comparan las huellas. Es una prueba local de reproducción de semillas. El arranque y el guardado requieren una prueba aparte en Android.

Las pruebas del servidor crean y borran registros: ejecútalas contra una instancia local. La prueba de `core-gen3` con una partida real se activa con `LOCKEMON_TEST_SAVE=/ruta/a/partida.sav`. El [procedimiento de rendimiento](docs/perf/fase-1.md) explica cómo medir en un móvil físico.

## Documentación

- [Especificación del producto](docs/superpowers/specs/2026-12-01-lockemon-design.md)
- [Identidad de marca](BRAND.md) y [sistema de diseño](DESIGN.md)
- [Estado del desarrollo](docs/RELEVO.md)
- [Servidor y despliegue](deploy/README.md)

## Contribuir

Las contribuciones son bienvenidas. Lee la [guía de contribución](CONTRIBUTING.md) y el [código de conducta](CODE_OF_CONDUCT.md) antes de abrir una issue o una pull request. Para avisar de un fallo de seguridad, sigue la [política de seguridad](SECURITY.md).

## Licencia y créditos

El código de Lockemon se distribuye bajo la [GNU General Public License v3.0](LICENSE).

Los datos, sprites, fuentes y bibliotecas de terceros conservan sus propias licencias. La lista completa, con sus autores, está en [`CREDITS.md`](app/src/main/assets/gamedata/CREDITS.md) y en la pantalla de créditos de la app. Entre ellos están PokeAPI, pret/pokeemerald, Pixelarticons, mGBA (MPL 2.0), LibretroDroid (GPL-3.0) y PocketBase (MIT).

### Accesibilidad y pruebas locales de Android

La beta pública 19 incluye una partida de práctica de 21 pasos. En **Mi entrenador → Tutorial de Oak → Partida demo** puedes ensayar una captura, registrar una baja y organizar un torneo sin ROM ni cuenta. Al salir se descartan los datos de práctica.

La compilación interna con `-PlockemonSwitchPreview=true` genera la **0.2.9-beta.19-switch**. Para verificar un APK experimental, antepón `LOCKEMON_PREVIEW=3ds` o `LOCKEMON_PREVIEW=switch` a `bash tools/check-android-apk.sh`. La verificación pública rechaza los núcleos experimentales.

- **Nueva aventura** permite jugar sin cuenta. Elige Clásica, Nuzlocke, Randomlocke o Personalizada. Cambiar de modalidad conserva el guardado de la misma ROM. En Nuzlocke registra las bajas en Pausa → Opciones.
- **Continuar aventura** aparece cuando hay una partida local disponible.
- **Jugar con amigos** abre las salas. Al organizar un torneo, puedes revisar las reglas y volver a editarlas antes de confirmar.
- **Mi entrenador → Tutorial de Oak** repite la guía. **Mi entrenador → Accesibilidad** permite cambiar la lectura, el contraste, el movimiento y los controles. El modo zurdo intercambia los grupos de botones y la cruceta de GB, GBA y DS y respeta las posiciones manuales.

### Pruebas de Switch y 3DS

La beta local de **Switch** incluye una prueba de consola ARM64 con [Unicorn 2.1.4](https://github.com/unicorn-engine/unicorn/tree/2.1.4) (GPLv2). En Linux x86_64 usa CMake 3.31.6, Ninja 1.11.1 y NDK r28c en `ANDROID_NDK_HOME`. Prepara los núcleos con `LOCKEMON_PREVIEW=switch bash tools/fetch-core.sh`. Ejecuta `bash tools/switch/build.sh` y `./gradlew -PlockemonSwitchPreview=true :app:assembleRelease`. Para probar el núcleo en Linux usa `bash tools/switch/build.sh --test` con `JAVA_HOME` definido.

En Nueva aventura → 3DS y Switch → Probar Switch, el NRO debe imprimir 6 y el diagnóstico indica si responde la cola gráfica de Vulkan. Para probar el selector, genera un NRO independiente con las dos órdenes de [sample.S](tools/switch/sample.S). Puedes vincular un NRO de consola de hasta 192 KiB con segmentos contiguos alineados a 4 KiB, sin ASET, y hasta 192 KiB de BSS. Solo se admiten las llamadas de salida de texto y fin de proceso, con 100 000 instrucciones, 250 ms y 1024 bytes de salida. No hay traducción de gráficos, audio, mando ni soporte de juegos comerciales en el núcleo de prueba.

La prueba de **3DS** utiliza [Citra de libretro](https://github.com/libretro/citra/tree/a0483e9abe8134ae6b290cdca7d49cb77689f05b) bajo GPL-2.0-or-later. Tras `LOCKEMON_PREVIEW=3ds bash tools/fetch-core.sh`, compila con `./gradlew -Plockemon3dsPreview=true :app:assembleRelease`. En Nueva aventura → 3DS y Switch, vincula un juego base sin cifrar y pulsa **Jugar en Lockemon**. Necesitas espacio temporal para la imagen y 256 MiB de margen. El botón ◎ cambia entre Circle Pad y cruceta. Guarda en el propio juego antes de salir. La partida se almacena en el espacio privado de la app, separada del emulador externo. Borrar los datos de Lockemon la elimina. No se aplican los mods ZIP automáticamente.
En Android 17 ARM64 con Mali-G1-Ultra MC12 se probaron el arranque de Zafiro Alfa y Ultraluna y los controles en pantalla. En Zafiro Alfa también se comprobó el teclado táctil, la pausa y la carga de una partida después de actualizar el APK. El guardado de Ultraluna y los mandos físicos quedan pendientes. [Resultados de la prueba](docs/RELEVO.md).

### Núcleo Nintendo DS

Lockemon integra **melonDS**, de Arisotura y colaboradores, y el núcleo libretro **melonDS DS**, de Jesse Talavera y colaboradores. Ambos se distribuyen bajo GPL-3.0. El núcleo Android usa melonDS DS v1.4.0, revisión f394adbacb5722ee97c1b37c8064da9a25818310, y melonDS 16f127dbb587a73371827ce79689c5d237c4b59b. [Fuentes y licencia de melonDS DS](https://github.com/JesseTG/melonds-ds/tree/f394adbacb5722ee97c1b37c8064da9a25818310), [fuentes de melonDS](https://github.com/JesseTG/melonDS/tree/16f127dbb587a73371827ce79689c5d237c4b59b).

**tools/fetch-core.sh** verifica e instala mGBA y melonDS DS para arm64-v8a y x86_64. Para compilar la fuente fijada en Linux hacen falta Android NDK r28c (ANDROID_NDK_HOME), CMake 4.2.0 y Ninja 1.13.0 de PyPI. CMake y Ninja se pueden instalar en un entorno uv aislado. La compilación usa segmentos ELF alineados a 16 KiB y sus SHA-256 se comprueban antes de instalar. Para reutilizar binarios compilados con la misma receta, apunta MELONDS_CORE_DIR a la carpeta que contiene los subdirectorios de las dos ABI.

FreeBIOS es la opción por defecto. **Opciones → BIOS NDS** permite importar los tres archivos locales para volcados cifrados. Los archivos permanecen en almacenamiento privado, excluidos de las copias del sistema.
