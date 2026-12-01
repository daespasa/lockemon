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
| 14 | Implementada, revisada y probada en parte en móvil | En CPH2797: registro, creación de sala con la ROM BPES, código de invitación, Diario en directo (un segundo jugador por API se unió y apareció al instante). Pendiente: subida de una partida con Pokémon y evento de medalla en otro cliente (una partida sin Pokémon no se sube, por diseño). |
| 15 | Hecha | Arranque en frío 254 ms (objetivo < 1000) y P90 de frameOverrunMs −6,1 ms (objetivo < 0) en CPH2797 con R8. Ver [rendimiento](perf/fase-1.md). |

## Estado · 2 de diciembre de 2026

Las tareas 1–15 están implementadas y revisadas, incluida la revisión final de la rama y su ronda de arreglos. Suites: core-gen3 47 (1 omitida sin partida real), app 38, servidor 29.

Pendiente antes de dar el APK a amigos:

1. Jugar hasta el primer Pokémon (Ruta 101) y comprobar que la partida sube y aparece la captura en otro cliente; después, una medalla en menos de 5 s.
2. Investigar un cierre de la pantalla de juego sin error durante la prueba en móvil (el proceso siguió vivo y la app volvió al Diario).
3. Copia `.bak` antes de sobrescribir un `.sav` legible con una SRAM ilegible (riesgo residual de la revisión final).
4. HTTPS o firma para la variante `release` (hoy solo la debug habla HTTP con el servidor local).

## Contratos para las siguientes tareas

- Los clientes crean salas mediante `POST /api/lockemon/rooms` y se unen mediante `POST /api/lockemon/join`. El servidor crea el miembro y su evento de entrada.
- Cada resumen lleva `saveIndex` de la SRAM. PocketBase responde HTTP 409 cuando recibe un índice anterior o duplicado. La cola retira esa subida sin perder un guardado más reciente y guarda un aviso (`upload_conflicts`, Room v3) que la app muestra una vez: «Tu partida es más antigua que la del servidor; pide al admin que la reinicie si has reinstalado la app».
- Nueva base: el servidor acepta un `saveIndex` anterior o igual si el `trainerId`/`secretId` del resumen cambia (otra partida) o si el miembro tiene `reset_baseline = true`. Esa snapshot no genera eventos, conserva `dead_pids` y deja `reset_baseline` en `false`. `reset_baseline` (bool en `members`) solo lo cambia el superusuario; la regla `members.updateRule` lo bloquea al cliente.
- `SaveSummary.daycare` (JSON `daycare`, lista vacía por defecto): los dos Pokémon de la Guardería (`SaveBlock1 + 0x3030`, `DaycareMon` de 0x8C bytes con el `BoxPokemon` delante). El servidor los cuenta como presentes: ni baja ni captura.
- La SRAM estable se escribe siempre en el `.sav` local, aunque el parser no la entienda; solo la que se puede leer se sube. `SaveFile.parse` acepta SRAM de 0x20000 bytes o más (mGBA añade un pie de RTC de 16 bytes, 0x20010) y `withBlocks` conserva esos bytes finales.
- Sesión: `AuthRepository.restore()` renueva el token con `POST /api/collections/users/auth-refresh` y lo guarda. Un 401 (al renovar o en cualquier llamada autenticada) borra la sesión y lleva al login con «Tu sesión ha caducado. Vuelve a iniciar sesión». Sin red se sigue con el token guardado. El trabajo de subida devuelve `retry` si no hay sesión o ha caducado, así la cola sigue tras volver a entrar.
- Límites de peticiones (migración `3_rate_limits.js`, por IP; los superusuarios no cuentan): `*:auth` y `POST /api/lockemon/join`, 5 cada 10 s.
- La prueba opcional con partida real necesita `LOCKEMON_TEST_SAVE`. Las verificaciones de juego y rendimiento en dispositivo se registran cuando se ejecuten.
