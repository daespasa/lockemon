# Rendimiento de la fase 1

La variante de publicación usa R8 en modo completo y ProfileInstaller. El perfil se genera a partir del arranque de MainActivity y del recorrido del Diario a Partida. Para ese recorrido, las variantes de medición cargan los cuatro entrenadores y sus equipos del prototipo en las pantallas Compose de la app. Funciona sin servidor ni ROM.

## Procedimiento en un móvil físico

Conecta por USB un móvil de gama media con Android 13 o posterior, autoriza la depuración y comprueba su identificador con `adb devices`. Registra modelo, versión de Android, commit y estado térmico junto al informe. Usa el mismo móvil para comparar ejecuciones.

```bash
./gradlew :app:generateBaselineProfile
./gradlew :benchmark:connectedBenchmarkAndroidTest
```

El primer comando escribe los perfiles de ART en `app/src/`. Conserva los archivos generados al versionar el resultado. El segundo instala la variante optimizada y ejecuta los dos benchmarks. AndroidX guarda el informe JSON y las trazas en `benchmark/build/outputs/connected_android_test_additional_output/`.

| Prueba | Medida | Objetivo | Resultado en dispositivo |
|---|---|---|---|
| Cinco arranques en frío de MainActivity | Mediana de timeToInitialDisplayMs | < 1000 ms | **254 ms** (mín. 248, máx. 279) |
| Tres desplazamientos del Diario por iteración | Percentil 90 de frameOverrunMs | < 0 ms | **−6,1 ms** (P50 −8,3, P99 −2,7) |

El 1 de diciembre de 2026 el generador completó sus dos recorridos en un CPH2797 con Android 17. Los perfiles están en `app/src/release/generated/baselineProfiles/`. El 2 de diciembre de 2026 se midió en el mismo CPH2797 (Android 17) con la variante `benchmarkRelease` optimizada por R8 y `CompilationMode.Partial()`. Los dos objetivos se cumplen. El arranque mide hasta la primera pantalla de MainActivity (inicio de sesión, sin servidor). La compilación R8 de `release` y `benchmarkRelease` termina sin avisos de clases ausentes.

## Identidad GBA · 2 de diciembre de 2026

Mismo CPH2797 con Android 17, estado térmico 0, desde `8c54b90` con los arreglos de la tilde y de las barras del sistema sin confirmar. Perfiles regenerados y variante `benchmarkRelease`.

| Prueba | Objetivo | Resultado |
|---|---|---|
| Mediana de timeToInitialDisplayMs en cinco arranques en frío | < 1000 ms | **305 ms** (mín. 290, máx. 319) |
| P90 de frameOverrunMs en el Diario | < 0 ms | **−4,6 ms** (P50 −7,4, P99 −2,1) |

El arranque sube de 254 a 305 ms por la pantalla de título nueva y sigue muy por debajo del objetivo.

Bienvenida en reposo (diálogo completo con la flecha parpadeando), medida con `dumpsys gfxinfo` durante 10 s: 26 fotogramas (el parpadeo cada 400 ms). Con `benchmarkRelease`, 11 ms por fotograma y ninguno tardío. Con la variante debug, 28 ms en el hilo de la interfaz y la GPU en 5 ms: el coste de Compose sin optimizar, no de la pantalla.

## Antes del piloto · 3 de diciembre de 2026

CPH2797 con Android 17 y estado térmico 0. Rama `piloto/coherencia-visual`, sobre `924f054` con las pestañas de Ventanas Esmeralda en la actividad de medición. Variante `benchmarkRelease` optimizada con R8, `CompilationMode.Partial()` y los perfiles versionados. Las dos pruebas de instrumentación pasaron.

| Prueba | Objetivo | Resultado |
|---|---|---|
| Mediana de timeToInitialDisplayMs en cinco arranques en frío | < 1000 ms | **304,3 ms** (mín. 294,3, máx. 333,6) |
| P90 de frameOverrunMs en el Diario | < 0 ms | **−4,1 ms** (P50 −6,7, P99 −1,7) |

Se ejecutó el runner con `adb shell am instrument`. Tras guardar las trazas, se reinstaló el APK release original en el móvil.

## Regresión de Nintendo DS

La tarea `:benchmark:connectedBenchmarkAndroidTest` incluye el recorrido GBA y una sala de Blanco 2 con cuatro entrenadores y un Diario sintético. Se compara el arranque en frío con `StartupBenchmark.coldStartup`, el tiempo hasta que el catálogo DS y su Diario están dibujados con `StartupBenchmark.coldNdsDiaryStartup` y los desplazamientos con `DiarioScrollBenchmark.scrollNdsFeed`. El objetivo de 1 s se comprueba sobre la mediana de arranque en el dispositivo de referencia. Para el Diario se registra también el percentil 90 de `frameOverrunMs`.

Las variantes de medición usan `dev.lockemon.perf` (benchmark) y `dev.lockemon.profile` (generador), con proveedores privados propios. Se pueden usar junto a la instalación habitual. Las mediciones reales de NDS se recogen al final del checklist de dispositivo.
