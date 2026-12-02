# Coherencia visual: Ventanas Esmeralda en toda la app

Proyecto 1 de 6 antes del piloto (2 de diciembre de 2026). Los otros cinco (compartir el código, mapa real de Hoenn, avance rápido, ficha de cualquier Pokémon y notificaciones push) tienen su propio diseño.

## Por qué

El usuario quiere que la app «recuerde a Pokémon» y la ve «arreu», desordenada. La causa es que conviven dos estilos. El título, la bienvenida, Mis salas, el reglamento, OPCIONES y los créditos ya usan el estilo GBA: ventanas de Esmeralda, letra del juego y cursor ▶. En cambio, el Diario, Partida, la ficha del jugador y «Dar recompensa» siguen con el estilo anterior, «Diario de entrenador»: papel claro, letra Lexend, `InkButton` blanco con sombra y marcapáginas. De ahí salen las quejas concretas: los botones «Abrir mis salas» y «Exportar a Showdown» no tienen la letra del juego, «Partida sin empezar» y el buscador de objetos van en Lexend, y la barra de pestañas es sosa.

Todo esto tiene que estar antes del piloto con amigos.

## Objetivos

- Un único sistema visual en toda la app: Ventanas Esmeralda, con la letra del juego (`emerald_pixel_vector.ttf`) en todos los textos.
- Varios tipos de ventana, cada uno con una función fija, para que la pantalla no sea una ventana azul repetida.
- Una barra de pestañas con personalidad: pestañas de colores con iconos de objetos del juego.
- Arreglos de la bienvenida: el profesor centrado, un teclado con números y símbolos, y un nombre de entrenador de hasta 12 caracteres.
- `DESIGN.md` reescrito con este sistema, sustituyendo al de «Diario de entrenador».

## No objetivos

- El mapa real de Hoenn (proyecto 3). Aquí el mapa actual solo se mete en su ventana de letrero; su dibujo no cambia.
- El botón de compartir y el QR del código (proyecto 2). La etiqueta del código queda preparada (un toque copia el código, como hoy), pero compartir llega en el proyecto 2.
- Pantallas nuevas o cambios de datos y servidor, salvo el límite del nombre (abajo).
- El emulador y su marco de consola, que ya son GBA.

## Antiobjetivos

- Que la app se vuelva menos legible o más lenta. Los objetivos táctiles siguen en 44 dp como mínimo, el contraste no baja del actual y la fluidez es prioritaria (spec general, 5.5).
- Que quede alguna pantalla con el estilo viejo. Una mezcla a medias es justo lo que se quiere quitar.
- Imitar el juego hasta hacerlo incómodo: los menús con cursor siguen respondiendo al dedo con un toque, no hace falta mover el cursor.

## Enfoques considerados

1. **Migrar sobre los componentes GBA existentes (elegido).** Se añaden los tipos de ventana nuevos junto a `GbaWindow` y se pasan las pantallas una a una. Aprovecha lo que ya está probado (`GbaWindow`, `DialogBox`, `ChoiceMenu`, `GbaKeyboard`, la letra y las transiciones).
2. **Mantener los dos estilos con un interruptor.** Descartado: perpetúa la mezcla que se quiere quitar.
3. **Rehacer la interfaz desde cero.** Descartado: tira pantallas que funcionan y tienen pruebas, sin ganar nada.

Dirección visual elegida por el usuario sobre prototipos, en `.superpowers/brainstorm/`, que es local:
- Estilo A, Ventanas Esmeralda, frente a A2 PokéNav, B1 y B2 (mezclas con el Diario).
- Dentro de A, **ventanas por función**, frente a «mismo marco con color por sección».
- Barra **T3, pestañas de colores**, frente a T1 Bolsillos de la Mochila y T2 Botonera del PokéNav.

## El sistema

Fondo de las pantallas de sala: cielo turquesa `GbaMenuSky` (#58A8B8), como Mis salas y OPCIONES. Letra: la del juego, con sombra (`GbaInk` #383838 sobre `GbaShadow` #B8B8C0), en todos los textos; Lexend deja de usarse.

### Tipos de ventana

| Tipo | Aspecto | Función |
|---|---|---|
| **Menú** | Marco elegido en OPCIONES → MARCO (hoy los tipos `EMERALD` azul, `CLASSIC` y `PAPER`) | Acciones. Opciones con cursor ▶: Jugar, Mis salas, Exportar a Showdown, Dar recompensa, Enviar… El cursor marca la opción enfocada (mando o teclado); con el dedo basta un toque. |
| **Caja de texto** | Blanca con borde verde azulado y ▼ rojo, como la de diálogo del juego en la partida | Avisos y estados: «Aún no has guardado.», «Próximo líder: nv 15», errores, «Enviado. Le llegará al reiniciar su juego.» |
| **Letrero** | Madera: borde marrón #6A4A28 / #E8D8A8 / #9A7848 sobre crema #F8F0D8 (el actual `FrameStyle.PAPER`) | Información fija: el mapa y el cartel de la sala (nombre, día, reglamento). |
| **Ficha con pestaña** | Borde de tinta de 2 px, radio pequeño, sombra dura, cabecera de color con el título | Listas: Hoy en el grupo, Días anteriores, Entrenadores, Equipo, Cajas, Mochila, Bajas, resultados del buscador. El color de la cabecera es el de la sección (tabla de pestañas). |
| **Etiqueta** | Cápsula amarilla #F8D030 con borde y sombra de tinta | Datos sueltos: el código de sala, el nivel o las medallas cuando van sueltas. |

El MARCO de OPCIONES solo cambia las ventanas de menú, como en Esmeralda. Los demás tipos son fijos.

Colores de referencia de la caja de texto en el prototipo: borde #285850, anillos #58C8B0 y #C8F0E8, sombra #204840. Hay que ajustarlos a la caja real del juego mirando una captura del emulador.

### Pestañas

Pestañas de carpeta pegadas al borde inferior, una por sección, cada una con su color, un icono de objeto del juego y el nombre:

| Sección | Color | Icono (sprite de objeto) |
|---|---|---|
| Diario | verde #48A040 | `town-map` |
| Partida | rojo #D85838 | `poke-ball` |
| Premios (fase 2) | dorado #D8A820 | `coin-case` |
| Admin (fase 2) | gris azulado #7880A0 | `card-key` |

La pestaña activa sube y conserva el color pleno; las inactivas se ven algo apagadas. Una franja del color activo recorre la parte de arriba de la barra. Hoy solo existen Diario y Partida; las demás se añaden cuando lleguen sus pantallas, con este mismo patrón.

### Componentes que desaparecen

`InkButton`, `InkIconButton`, `Bookmarks`, `IndexTabs`, `Line`, `StickyNote`, `InkSwitch` y los tokens de color de `ui/theme/Tokens.kt` que solo usen ellos. Sus usos pasan a los tipos de arriba:
- `InkButton` pasa a una opción de menú.
- `IndexTabs` (Equipo / Cajas / Mochila / Bajas en Partida) pasa a pestañas pequeñas de ficha, con ◀ ▶ si no caben.
- `StickyNote` (lo pendiente de aplicar) pasa a una caja de texto.
- `InkSwitch` pasa al estilo de opción de OPCIONES.

`PlayerPin` y `MedalBadge` se quedan, porque son del mapa.

## Pantalla a pantalla

- **Diario:**
  - Arriba, el cartel de la sala (letrero) y la etiqueta del código.
  - Debajo, el mapa dentro de un letrero.
  - Luego, en fila, el menú (Jugar, Mis salas y Opciones, si hoy es el icono de ajustes) y una caja de texto con el estado.
  - Después, las fichas de Hoy en el grupo, Días anteriores y Entrenadores.
  - El resultado del locke va en una caja de texto destacada.
- **Acciones sueltas de toda la app:**
  - El icono de ajustes de la cabecera pasa a la opción OPCIONES del menú.
  - Las acciones de admin («Cerrar el locke» y las demás que haya) pasan a opciones del mismo menú, visibles solo para el admin.
  - Los mensajes de error y aviso que hoy salen en barra o texto suelto se muestran en caja de texto.
- **Ficha del jugador** (hoja inferior al tocar un pin): una ventana de menú como hoja, con su nombre, las medallas, la ficha Equipo, la ficha Bajas y la opción «Dar recompensa».
- **Dar recompensa:**
  - OBJETO / POKÉMON / HUEVO como pestañas pequeñas de ficha.
  - El buscador con la letra del juego; puede ser un campo de texto normal con la letra del juego, no hace falta el teclado GBA.
  - Los resultados en una ficha y la cantidad o el nivel con ◀ ▶.
  - Enviar y Cerrar como opciones de menú.
- **Partida:** pestañas pequeñas Equipo / Cajas / Mochila / Bajas, contenido en fichas, «Exportar a Showdown» como opción de menú y los estados vacíos en caja de texto («Aún no has guardado.»).
- **Mis salas, reglamento, OPCIONES y créditos:** ya son GBA. Se revisan para que usen los mismos tipos de ventana; el resto se queda.
- **Bienvenida:**
  - El foco del profesor se centra en vertical en el hueco sobre el diálogo (hoy `BiasAlignment(0f, 0.6f)`, que lo deja bajo).
  - **Teclado:** tercera página «OTROS» con 0–9 y símbolos (`! ? ¿ ¡ . , - : ' / & ( ) +`, ajustable a los que tenga la letra). Se recorre MAYÚS → minús → OTROS con la tecla de comandos y con SELECT, como en Esmeralda. Se aplica a todos los usos del teclado: el nombre del entrenador y el nombre de la sala. El código de sala ya usa su propio alfabeto.
  - **Nombre del entrenador:** pasa de 7 a 12 caracteres (`TRAINER_NAME_LENGTH`). El servidor ya admite 50, así que no cambia nada allí. Es el nombre en la app, no el del juego.

## Restricciones

- Android con Compose. Los componentes nuevos viven en `ui/gba/`.
- Letra: `emerald_pixel_vector.ttf`, ya en la app con la tilde aguda corregida. Si falta algún símbolo para OTROS, se quita de la lista; no se mezcla otra letra.
- Sprites a escala entera y sin suavizado (`ui/theme/Sprites.kt`).
- Rendimiento: dibujar los marcos con `drawBehind` como `GbaWindow`, sin capas ni sombras con difuminado. El macrobenchmark de arranque y scroll no debe empeorar de forma apreciable (último resultado: 305 ms y −4,6 ms, en `docs/perf/fase-1.md`).
- Accesibilidad: objetivos de 44 dp, `contentDescription` en iconos, rol de botón en las opciones de menú y cursor movible con mando (la app ya admite mando físico).

## Lo que decidió el usuario

- **Estilo:** Ventanas Esmeralda en toda la app.
- **Ventanas:** varios tipos repartidos por función.
- **Pestañas:** de colores (T3).
- **Bienvenida:** profesor centrado, teclado con números y nombre más largo.
- **Plazo:** todo antes del piloto.

## Decisiones mías, para revisar

- 12 caracteres para el nombre del entrenador.
- La página OTROS del teclado y su lista de símbolos.
- Lexend desaparece por completo, también en textos largos, como el reglamento y los créditos.
- Los textos de estado nuevos («Aún no has guardado.» en lugar de «Partida sin empezar»).
- La asignación concreta de colores e iconos de las pestañas.
- Las acciones de admin y OPCIONES van al menú del Diario, en lugar de iconos en la cabecera.
- No hay modo oscuro: la app ya usa un único tema y este sistema mantiene uno solo.
- El buscador de «Dar recompensa» admite escribir sin tildes («pocion» encuentra Poción). Es un arreglo pequeño que entra aquí porque toca la misma pantalla.

## Lo que queda a quien lo construya

- La API de los componentes nuevos y los nombres de archivo dentro de `ui/gba/`.
- Los colores exactos de la caja de texto, comparados con una captura del juego.
- El orden en que se migran las pantallas. Se recomienda empezar por el Diario y Partida, que son lo que más se ve.
- Actualizar las pruebas de interfaz que dependan de `InkButton` o de los textos que cambian.
- Reescribir `DESIGN.md` con este sistema y comprobarlo en el móvil, con capturas de cada pantalla y del macrobenchmark.
