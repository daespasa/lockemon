# Trabajar en Lockemon

Lockemon es una app Android nativa para jugar un Nuzlocke en grupo. La primera fase admite Pokémon Esmeralda en español (BPES).

## Al abrir una sesión

1. Ejecuta `git status -sb`, `git worktree list` y `git log -3 --oneline`. Trabaja en el worktree de la rama del ticket y conserva los cambios que ya encuentres.
2. Lee el [relevo de fase 1](docs/RELEVO.md). Abre la sección de la tarea activa en el [plan](docs/superpowers/plans/2026-12-01-fase-1-sala-en-vivo.md) y consulta la [especificación](docs/superpowers/specs/2026-12-01-lockemon-design.md) para resolver dudas de producto.
3. Si está instalado, ejecuta `cerebro context`. El historial de Superpowers en `.superpowers/sdd/` es local. Las decisiones necesarias en otra máquina deben quedar en el relevo versionado.

## Dónde intervenir y cómo verificar

| Área | Contrato y comprobación |
| --- | --- |
| `core-gen3/` | Kotlin/JVM puro para leer partidas y exportar equipos. Ejecuta `./gradlew :core-gen3:test`. La prueba con una partida real depende de `LOCKEMON_TEST_SAVE`. |
| `app/` | Android y Compose. Ejecuta `./gradlew :app:testDebugUnitTest`. Para la interfaz sigue [DESIGN.md](DESIGN.md) y [Diario de entrenador](prototipos/B-Diario.dc.html). Registra por separado las comprobaciones en dispositivo que pide el plan. |
| `server/`, `deploy/` | PocketBase, migraciones y hooks. Las pruebas crean y borran registros. Usa una instancia local de pruebas y ejecuta `python3 -m unittest discover -s server/tests` con `LOCKEMON_API` apuntando a ella. Consulta [deploy/README.md](deploy/README.md). |
| `tools/assets/` | Genera el paquete de datos de Esmeralda. Mantén los créditos junto a los recursos. |

Mantén las ROM, partidas privadas y credenciales fuera de Git. La publicación, el despliegue y los avisos externos requieren autorización específica.

Para instalar el APK de juego, ejecuta primero `bash tools/fetch-core.sh` y sigue [Probar la app en local](README.md#probar-la-app-en-local). Los módulos `baselineprofile/` y `benchmark/` se ejecutan según [el procedimiento de rendimiento](docs/perf/fase-1.md).

## Música y efectos

Para componer o rehacer música de Lockemon usa `$crear-musica` junto con [`$lockemon-audio`](tools/lockemon-audio/SKILL.md). La primera prepara la partitura y las maquetas. La segunda define los recursos Android y comprueba la mezcla. Para regenerar los sonidos existentes basta con la segunda. Prueba las propuestas fuera de `res/raw`.

## Al cerrar una tarea

Actualiza [docs/RELEVO.md](docs/RELEVO.md) con el resultado, las pruebas ejecutadas, cualquier limitación y la siguiente acción concreta. Distingue implementación, revisión y pruebas manuales. Si el trabajo queda a medias, identifica lo que falta. Si usas Superpowers o Segundo Cerebro, enlaza o resume este mismo estado en su registro local.
