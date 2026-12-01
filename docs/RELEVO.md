# Relevo de la fase 1

Rama de integración local `fase-1`. El [plan de implementación](superpowers/plans/2026-12-01-fase-1-sala-en-vivo.md) contiene las interfaces, el orden y los criterios de aceptación.

| Tareas | Estado | Evidencia |
| --- | --- | --- |
| 1–8 | Implementadas y revisadas | Toolchain Android, lector de Esmeralda, exportación Showdown, datos y sprites, esquema y reglas de PocketBase. Última corrección de esta serie en `2424ad8`. |
| 9 | Implementada. Corregida la llegada de guardados antiguos | `9160e7e` y `8d6fe38`. 21 pruebas del servidor en una instancia local y suite de core-gen3 correcta. El análisis automático de seguridad señalado sigue pendiente. |
| 10 | En desarrollo | Cliente PocketBase, cuentas, salas y caché Android. |
| 11–15 | Pendientes | Diseño Compose, emulador, cola sin conexión, pantallas y rendimiento. |

## Contratos para las siguientes tareas

- Los clientes crean salas mediante `POST /api/lockemon/rooms` y se unen mediante `POST /api/lockemon/join`. El servidor crea el miembro y su evento de entrada.
- Cada resumen lleva `saveIndex` de la SRAM. PocketBase responde HTTP 409 cuando recibe un índice anterior o duplicado. La cola de la tarea 13 debe retirar esa subida sin perder un guardado más reciente.
- La prueba opcional con partida real necesita `LOCKEMON_TEST_SAVE`. Las verificaciones de juego y rendimiento en dispositivo se registran cuando se ejecuten.
