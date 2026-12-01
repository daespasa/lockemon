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
