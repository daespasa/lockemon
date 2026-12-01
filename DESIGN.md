# Lockemon: sistema de diseño «Diario de entrenador»

App Android para jugar lockes de Pokémon con amigos. Se usa con una mano, en vertical, a 390 px de ancho. El tono es un cuaderno de viaje de un entrenador de la época GBA: retro en títulos, números e insignias, muy legible en reglas, menús y formularios.

## Principios

- El mapa de progreso y la actividad del grupo son protagonistas. Lo demás se abre al tocar.
- Poco texto: etiquetas cortas, estados visuales, detalles en hojas inferiores.
- Un sistema: un estilo de botón, un estilo de ficha, un radio, una sombra.
- Nada de degradados decorativos, fondos con cuadrícula o puntos, tarjetas genéricas repetidas, violeta, elementos inclinados ni animaciones en bucle.
- Iconos de Pixelarticons (pixel art, 24×24). Las medallas son insignias pixel propias de 8×8.
- Los Pokémon y los objetos se muestran con sus sprites originales de la generación del juego, a escala entera y sin suavizado. El color de su tipo queda como fondo de la ficha.

## Color

| Token | Hex | Uso |
|---|---|---|
| paper | #F2F4EE | Fondo de la app, plano |
| surface | #FFFFFF | Páginas, hojas, listas |
| ink | #2F2A22 | Texto, bordes de 2 px, sombras duras |
| ink-soft | #5E594E | Texto secundario (contraste AA sobre paper) |
| route | #3E7A34 | Acción principal (verde de ruta) |
| map-grass | #E3EDD6 | Mapa: hierba |
| map-field | #C9DEB4 | Mapa: campo |
| map-water | #B8D6EC | Mapa: agua |
| trail | #8A7A5A | Mapa: camino discontinuo |
| marker | #F6E27A | Subrayado tipo rotulador, notas adhesivas (#FFF4A8) |
| alert | #D2503C | Bajas, en directo, castigos |

Colores de jugador: Dani #D2503C, Lucía #2F78D0, Marcos #3E8A34, Irene #8A5A00.

Marcapáginas de navegación: Diario #CFE6BE, Partida #C6DAF4, Premios #F8E89A, Torneos #F4C2B6, Admin #E0DCD0.

## Tipografía

- Display, títulos, números y niveles: **Pixelify Sans** 700 (cifras tabulares). H1 30 px, H2 19–22 px, números grandes 18–26 px.
- Texto, menús, formularios y botones: **Lexend** 400/600. Cuerpo 15 px, secundario 13 px, interlineado 1.4.
- Frases en mayúscula inicial, nunca todo en mayúsculas.

## Forma y profundidad

- Bordes de 2 px en ink. Radio de 12 px en fichas y botones, 20 px en la parte superior de las hojas inferiores, 50 % en fichas de Pokémon y pins.
- Una sola sombra: dura, desplazada 3 px a la derecha y abajo, en ink, sin difuminado. Al pulsar, el botón baja 2 px y la sombra se reduce a 1 px.
- Objetivos táctiles de 44 px como mínimo.

## Componentes

- **Botón:** blanco con borde y sombra dura; el principal en verde route con texto blanco. Siempre verbo y objeto («Girar la ruleta», «Copiar equipo»).
- **Marcapáginas (navegación inferior):** cinco pestañas de papel de color pegadas al borde inferior; la activa sube 10 px.
- **Pestañas de índice:** pestañas de cuaderno con la esquina superior redondeada sobre una página blanca.
- **Línea de lista:** 56 px de alto, separador de 1 px #CFD8C2.
- **Nota adhesiva:** amarillo #FFF4A8, borde y sombra dura, para lo pendiente de aplicar al guardado.
- **Interruptor:** cápsula con borde de 2 px, verde claro #9BD08E cuando está activo.
- **Pin de jugador:** gota con el color del jugador y su inicial; el tuyo lleva un aro blanco y otro de tinta.
- **Sello de medalla:** círculo con borde discontinuo del color de la medalla.

## Movimiento

Solo como respuesta a una acción: la medalla cae como un sello (0,5 s), las hojas suben (0,22 s), la ruleta gira 3,2 s con frenado. Con movimiento reducido, todo queda quieto.
