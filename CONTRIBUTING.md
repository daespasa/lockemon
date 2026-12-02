# Cómo contribuir a Lockemon

Gracias por querer mejorar Lockemon. Esta guía explica cómo proponer cambios para que lleguen rápido y sin sorpresas.

## Antes de empezar

- Lee el [código de conducta](CODE_OF_CONDUCT.md). Se aplica en issues, pull requests y cualquier otro espacio del proyecto.
- Para un fallo, abre una issue con la plantilla de errores. Indica el móvil, la versión de Android y los pasos para reproducirlo.
- Para una función nueva, abre primero una issue y comenta el enfoque. La [hoja de ruta](README.md#hoja-de-ruta) y la [especificación](docs/superpowers/specs/2026-12-01-lockemon-design.md) dicen qué entra en cada fase.
- Para un fallo de seguridad, no abras una issue pública: sigue la [política de seguridad](SECURITY.md).

## Lo que nunca entra en el repositorio

- ROMs, partidas guardadas (`.sav`) ni ningún fichero extraído de un juego.
- Credenciales, ficheros `.env` o claves de firma.
- Recursos de terceros sin su licencia y sus créditos en [`CREDITS.md`](app/src/main/assets/gamedata/CREDITS.md).

## Preparar el entorno

Sigue [Puesta en marcha](README.md#puesta-en-marcha) para levantar el servidor local y compilar la app.

## Hacer un cambio

1. Crea una rama desde `main` con un nombre descriptivo, por ejemplo `fix/subida-partida` o `feat/ruleta`.
2. Escribe primero la prueba que falla y después el código que la hace pasar.
3. Ejecuta las comprobaciones del área que toques:

   | Área | Comprobación |
   | --- | --- |
   | `core-gen3/` | `./gradlew :core-gen3:test` |
   | `app/` | `./gradlew :app:testDebugUnitTest` |
   | `server/`, `deploy/` | `python3 -m unittest discover -s server/tests` con `LOCKEMON_API` apuntando a una instancia local |
   | `tools/assets/` | Regenera el paquete y revisa los créditos |

4. Si el cambio afecta a la interfaz, prueba en un móvil físico y adjunta capturas a la pull request. La interfaz sigue [DESIGN.md](DESIGN.md) y la marca sigue [BRAND.md](BRAND.md).
5. Si el cambio puede afectar al arranque o a la fluidez, repite las mediciones del [procedimiento de rendimiento](docs/perf/fase-1.md).

## Estilo

- Kotlin con las convenciones oficiales. Comentarios y textos de la interfaz en español.
- Los textos de la app siguen el tono de [BRAND.md](BRAND.md): frases cortas, jerga de los lockes y botones con verbo y objeto.
- Objetivos táctiles de 44 dp como mínimo, y todo lo navegable debe funcionar también con mando.

## Commits y pull requests

- Mensajes en español con el formato `tipo(área): descripción`, por ejemplo `fix(app): la subida reintenta tras caducar la sesión`. Tipos habituales: `feat`, `fix`, `docs`, `perf`, `test`, `chore`.
- Una pull request por cambio. Describe qué cambia, por qué y cómo lo has comprobado.
- Las pull requests necesitan que pasen las pruebas y la revisión del mantenedor antes de fusionarse.

## Licencia de las contribuciones

Al contribuir aceptas que tu código se distribuya bajo la [GPL-3.0](LICENSE), la misma licencia del proyecto.
