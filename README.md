# Lockemon

App Android para jugar lockes de Pokémon con amigos: sala compartida con el progreso de cada jugador, combates y torneos en Showdown, recompensas configurables (ruleta, huevos), randomizer con semilla común y edición de partidas guardadas por el admin.

Primera fase: juegos de GBA. Después, DS y 3DS.

## Estado

La fase 1 está en desarrollo. Consulta el [relevo de implementación](docs/RELEVO.md) y la [guía del repositorio](AGENTS.md). El prototipo elegido es [Diario de entrenador](prototipos/B-Diario.dc.html).

Repo privado. Nunca se suben ROMs ni partidas (`.gitignore`).

## Probar la app en local

1. Arranca PocketBase siguiendo la [guía del servidor](deploy/README.md).
2. Ejecuta `bash tools/fetch-core.sh` para incorporar mGBA al APK y `./gradlew :app:assembleDebug` para compilar. Con un dispositivo conectado, `./gradlew :app:installDebug` instala la app.
3. En la pantalla de cuenta indica la dirección de PocketBase. Desde el emulador Android, usa `http://10.0.2.2:8090`. Desde un móvil conectado por USB puedes ejecutar `adb reverse tcp:8090 tcp:8090` y usar `http://127.0.0.1:8090` en la compilación debug.
4. Crea una cuenta. Para crear una sala, elige tu ROM de Esmeralda en español. Comparte el código con el grupo. Cada jugador que se una selecciona su copia local al tocar **Jugar**. El servidor recibe el resumen y las copias de la partida guardada.

Las pruebas locales se ejecutan con `./gradlew :core-gen3:test :app:testDebugUnitTest`. El [procedimiento de rendimiento](docs/perf/fase-1.md) cubre los perfiles y las mediciones en dispositivo físico.
