# Lockemon: sistema de diseño «Ventanas Esmeralda»

App Android para jugar lockes de Pokémon con amigos. Se usa con una mano, en vertical, a 390 px de ancho. Tiene que parecer Pokémon Esmeralda: sus ventanas, su letra y sus colores. Cada ventana tiene su propio aspecto según la función que cumple.

## Principios

- Un sistema: todo se construye con las ventanas y controles de `ui/gba/`. No hay botones Material, campos nativos ni indicadores de progreso sueltos.
- La ubicación, el próximo rival y la actividad de hoy quedan a la vista. El mapa se abre por defecto y se puede plegar. Los entrenadores y el historial se abren al tocar.
- Poco texto: etiquetas cortas y estados en caja de texto.
- Los Pokémon y los objetos aparecen con sus sprites originales, a escala entera y sin suavizado.
- Los marcos se dibujan en píxeles enteros: un píxel GBA mide 3 dp redondeados a px, sin difuminado.

## Color

| Token | Hex | Uso |
|---|---|---|
| `GbaMenuSky` | #58A8B8 | Fondo de las pantallas de sala, Mis salas y OPCIONES |
| `GbaInk` | #383838 | Texto, bordes y cursor |
| `GbaShadow` | #B8B8C0 | Sombra de un píxel bajo el texto |
| Etiqueta | #F8D030 | Código de la sala |
| Diario | #48A040 | Pestaña y fichas del Diario |
| Partida | #D85838 | Pestaña y fichas de Partida, muertos |
| Premios | #D8A820 | Pestaña Premios y selector de recompensas |
| Admin | #7880A0 | Pestaña de administración para el rol admin |

En cabeceras de sección (`TabCard`, `SectionTabs`, `SmallTabs` y `RoomAction`), `Color.onSectionColor()` elige automáticamente tinta oscura (`#15150E`) o blanca según luminancia para garantizar contraste WCAG AA (≥ 4,5:1).

Colores de jugador: Dani #D2503C, Lucía #2F78D0, Marcos #3E8A34, Irene #8A5A00.

## Letra

- Una sola letra, la de Esmeralda (`R.font.emerald_pixel_vector`), en toda la app. Va en `GbaInk` con una sombra `GbaShadow` de un píxel.
- `gbaText()` mide 24 sp, de modo que cada píxel de la letra ocupa 1,5 dp. El diálogo usa `dialogText()`, un escalón de píxel entero más grande.
- Material usa `LockemonTypography`, con la misma letra: cuerpo de 18 sp, secundario de 16 sp y títulos de 22 a 26 sp.
- Títulos de ficha y opciones de menú en mayúsculas, como en el juego. Los avisos, en frases normales.

## Ventanas por función

| Ventana | Componente | Aspecto | Para qué |
|---|---|---|---|
| Menú | `MenuWindow`, `ChoiceMenu` | El marco elegido en OPCIONES → MARCO, con cursor ▶ | Acciones: JUGAR, MIS SALAS, ENVIAR… |
| Caja de texto | `TextBox`, `DialogBox` | Borde verde azulado; ▼ si hay más | Avisos, estados y errores |
| Letrero | `SignWindow` | Madera (marco PAPER fijo) | Cartel de la sala y marco del mapa |
| Ficha con pestaña | `TabCard` | Cabecera del color de la sección (tinta adaptativa AA), borde de tinta y sombra dura | Listas: equipo, cajas, eventos, entrenadores |
| Etiqueta | `InfoTag` | Cápsula amarilla | El código de la sala |
| Acción | `RoomAction` | Botón rectangular con borde de tinta, pulsación crema y foco verde | Acciones de sala, envíos y confirmaciones |
| Campo de texto | `GbaTextField` | Fondo blanco, borde de tinta, mínimo 44 dp | Nombres, búsquedas, semillas y servidor |
| Carga y corte | `GbaLoadingBar`, `GbaLoadingDots`, `GbaDivider` | Bloques pixel art y línea de 2 dp | Progreso en barra, espera de sala y listas |

Solo el menú sigue el MARCO de OPCIONES. Las demás ventanas tienen siempre el mismo aspecto, para que se distinga a simple vista qué es cada cosa.

## Pestañas

- **Secciones (`SectionTabs`):** carpetas de colores en el borde inferior, cada una con el icono de un objeto del juego (mapa, Poké Ball, estuche de monedas y llave tarjeta). La activa es más alta y tiene el color pleno. Una franja de su color separa las pestañas del contenido.
- **Páginas (`SmallTabs`):** pestañas pequeñas con el color de la sección para cambiar de página dentro de una pantalla (EQUIPO, CAJAS, MOCHILA, MUERTOS; RULETA, TIENDA, RETOS, JUEGOS; OBJETO, POKÉMON, HUEVO). Cuando hay 4 pestañas, `fillWidth = true` las reparte sin recorte ni desplazamiento oculto.

## Otros elementos

- **Pin de jugador:** gota con el color del jugador y su inicial. El tuyo lleva un aro blanco y otro de tinta.
- **Sello de medalla:** círculo con borde discontinuo del color de la medalla.
- El teclado de nombres tiene páginas MAYÚS, minús y OTROS (cifras y signos). La tecla de comandos y SELECT pasan de página. Para las salas, el espacio y los números también aparecen junto a las letras.

## Accesibilidad

- Objetivos táctiles de 44 dp como mínimo. Las opciones de menú tienen el rol de botón y las pestañas el de pestaña.
- Todo se maneja con mando: la cruceta mueve el cursor, A elige y B vuelve.
- La cabecera reserva la esquina superior derecha para el retrato. Jugar y Compartir van juntos debajo del título y el estado de la partida ocupa todo el ancho.

## Movimiento

Solo como respuesta a una acción: el texto aparece letra a letra, las transiciones funden a negro o hacen el remolino de combate, y la medalla cae como un sello. Con movimiento reducido, todo queda quieto.
