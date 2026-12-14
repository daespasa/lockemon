# Registro de cambios

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y las versiones siguen [Semantic Versioning](https://semver.org/lang/es/).

## [0.2.9-beta.19] - 2026-12-14

- Cuatro composiciones originales con arreglos de ocho pistas, selección automática o fija y niveles ajustados para móvil. Se conservan las preferencias y los doce efectos.

## [0.2.9-beta.18] - 2026-12-14

- Recorrido guiado de 16 pasos sobre las pantallas de la app. Hablar con Oak abre el control o la pestaña correspondiente.
- Cuatro temas automáticos o fijos y doce efectos. Opciones de sonido separa juego, música y seis grupos de efectos.

## [0.2.9-beta.17] - 2026-12-14

- Nueva música de menú en estéreo, Brisa de abril, con piano, viento, cuerdas, bajo y percusión.
- Cinco efectos rediseñados para seleccionar, volver, avanzar, capturar y recibir premios.

## [0.2.9-beta.16] - 2026-12-14

- Tema original de menú y cinco efectos de navegación y práctica con Oak.
- Controles independientes en Mi entrenador. El menú se silencia al jugar y en segundo plano.

## [0.2.9-beta.15] - 2026-12-14

- Partida demo de 21 pasos con el profesor Oak, sin ROM ni cuenta.
- Práctica de capturas, bajas, guardado, Diario, premios y creación de torneos.
- Foco guiado al alternar pantalla táctil y teclado, pistas y vista previa de la letra.

## [0.2.9-beta.14] - 2026-12-13

- Inicio simplificado, continuación de partida local y tutorial opcional del profesor Oak.
- Cuatro modos de aventura, opciones avanzadas y revisión antes de crear un torneo.
- Letra ampliada o sencilla, contraste, movimiento reducido y mandos para zurdos.
- 3DS y Switch conservan los emuladores externos. Las versiones 6 a 13 fueron internas.

## [0.2.9-beta.5] - 2026-12-12

- Mezcla experimental por semilla de la tabla de encuentros principal de Paldea, con exportación para empaquetado externo.
- Validación compartida de referencias y campos de las tablas de Switch.

## [0.2.9-beta.4] - 2026-12-12

- Mod experimental de iniciales de Espada y Escudo por semilla desde la tabla original add_poke.bin.
- Reconocimiento de generación VIII en paquetes de Galar con identificador de título en el índice.

## [0.2.9-beta.3] - 2026-12-12

- Mods LayeredFS experimentales para dos revisiones de Zafiro Alfa y Ultraluna. Generación local por semilla.
- Códigos de reto y tiempo de sesión en la biblioteca.
- Logros y nombres únicos opcionales en el diario manual.
- Clasificación histórica por sala con títulos, victorias y derrotas.

## [0.2.9-beta.2] - 2026-12-12

- Juego local sin cuenta, ZIP de una ROM y biblioteca con doce recientes y favoritos.
- Editor de consola por orientación y randomizado en copias compatibles de las generaciones I a V.
- Diario manual de I a IX y vinculación de 3DS y Switch con emuladores externos de Android.
- Torneos por rondas con acceso prioritario al duelo propio.

## [0.2.4] - 2026-12-04

- Tienda por sala con ofertas que rotan cada 24 horas, misiones por medallas, reto diario de captura, rasca y gana y gachapón.
- Reglamento avanzado para configurar capturas, combate, monedas, tienda y premios.
- Randomizado de Pokémon Esmeralda con el motor ZX 4.6.1, presets editables, intercambio de archivos .rnqs y semillas compartidas o individuales.

## [0.1.0] - 2026-12-02

Primera versión: la sala en directo con Pokémon Esmeralda en español.

### Añadido

- Cuentas con registro guiado por la bienvenida del profesor, salas privadas con código de invitación y varias salas por cuenta.
- Emulador integrado con el núcleo mGBA (SHA-256 fijado), marco de consola, menú de pausa, controles táctiles y mando físico.
- Lectura de la partida guardada en cada guardado (equipo, cajas, mochila, Guardería, medallas y muertos) y subida del resumen con cola de reintentos.
- Diario con mapa de progreso y actividad del grupo en directo, y Partida con la ficha de cada jugador.
- Exportación del equipo al formato de Pokémon Showdown.
- Copia `.sav.prev` cuando una SRAM ilegible iba a sustituir a una partida legible.
- Servidor PocketBase con migraciones, reglas de acceso, límites de peticiones y despliegue con Docker Compose y Caddy.
- Identidad visual: icono de candado, rótulo en pixel art, interfaz de estilo GBA y [BRAND.md](BRAND.md).
- Perfil de arranque y macrobenchmarks: arranque en frío de 254 ms y P90 de `frameOverrunMs` de −6,1 ms en el Diario.

[0.1.0]: https://github.com/daespasa/lockemon/releases/tag/v0.1.0
