# Relevo de la fase 1

Rama de integración local `fase-1`. El [plan de implementación](superpowers/plans/2026-12-01-fase-1-sala-en-vivo.md) contiene las interfaces, el orden y los criterios de aceptación.

| Tareas | Estado | Evidencia |
| --- | --- | --- |
| 1–8 | Implementadas y revisadas | Toolchain Android, lector de Esmeralda, exportación Showdown, datos y sprites, esquema y reglas de PocketBase. Última corrección de esta serie en `2424ad8`. |
| 9 | Implementada. Corregida la llegada de guardados antiguos | `9160e7e` y `8d6fe38`. 21 pruebas del servidor en una instancia local y suite de core-gen3 correcta. El análisis automático de seguridad señalado sigue pendiente. |
| 10 | Implementada | La prueba SSE pasó en la primera ejecución. En la última agotó el plazo de 10 s. El test ahora espera 60 s y comunica la etapa si falla. Pendiente repetir la suite. |
| 11 | Implementada y probada | Las tres pruebas de componentes pasaron en la última ejecución. Fuentes y sprites empaquetados. |
| 12 | Implementada, pendiente de juego real | Las pruebas de importación y estabilidad de SRAM pasaron. ROM privada BPES de 16 MiB verificada, todavía sin abrir el juego en el móvil. |
| 13 | Implementada y probada localmente | Pasaron las cinco pruebas de la cola y la subida con WorkManager/Room y servidor simulado. |
| 14 | Implementada, pendiente de aceptación completa | Pruebas del Diario y Partida correctas. El recorrido del perfil abrió ambas pantallas de demostración en un móvil físico. Falta crear/unirse a una sala desde la app y comprobar un guardado real en otro cliente. |
| 15 | Perfil generado; macrobenchmark interrumpido | Perfiles de arranque y ejecución en `app/src/release/generated/baselineProfiles/`. Dos recorridos correctos en CPH2797, Android 17. Sin cifras de rendimiento todavía. |

## Marca de pausa · 1 de diciembre de 2026

**Retomar en la verificación de la tarea 15.** Por petición del usuario se detuvo Gradle en `:app:minifyBenchmarkReleaseWithR8`. Ya se añadieron a `app/proguard-rules.pro` las cuatro exclusiones de anotaciones Error Prone de Tink indicadas por R8. Falta verificar esa corrección. La biblioteca de instrumentación se actualizó a 1.4.1 porque la 1.3.4 solicitaba un permiso de almacenamiento obsoleto.

1. Ejecuta `./gradlew --max-workers=1 :app:testDebugUnitTest :core-gen3:test`. Última suite Android: 21 de 22 pasaron antes del ajuste de tiempo de SSE. Suite JVM registrada: 43 pasaron y una prueba con partida privada se omitió. Suite API local: 21 de 21. Si falta memoria, usa `-Pkotlin.compiler.execution.strategy=in-process` y `-Dorg.gradle.jvmargs="-Xmx1350m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8"` y ejecuta un build cada vez.
2. Con el móvil conectado y desbloqueado, ejecuta `./gradlew --max-workers=1 :benchmark:connectedBenchmarkAndroidTest`. El perfil ya está generado. Registra los valores reales en [rendimiento](perf/fase-1.md) y contrástalos con los umbrales.
3. Para el E2E, arranca PocketBase de pruebas, prepara mGBA con `bash tools/fetch-core.sh` e instala debug según el README. Pide la ROM privada al usuario si hace falta. Comprueba importación desde la app, juego y guardado, y recepción de la medalla en otro cliente en menos de cinco segundos. El servidor temporal y el reenvío USB de esta sesión se retiraron.

## Contratos para las siguientes tareas

- Los clientes crean salas mediante `POST /api/lockemon/rooms` y se unen mediante `POST /api/lockemon/join`. El servidor crea el miembro y su evento de entrada.
- Cada resumen lleva `saveIndex` de la SRAM. PocketBase responde HTTP 409 cuando recibe un índice anterior o duplicado. La cola de la tarea 13 debe retirar esa subida sin perder un guardado más reciente.
- La prueba opcional con partida real necesita `LOCKEMON_TEST_SAVE`. Las verificaciones de juego y rendimiento en dispositivo se registran cuando se ejecuten.
