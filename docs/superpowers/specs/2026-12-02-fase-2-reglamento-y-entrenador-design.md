# Fase 2: reglamento, recompensas y tarjeta de entrenador

Fecha: 2026-12-02. Estado: decisiones tomadas por el agente por encargo del usuario («defínelo tú y empieza»). Revisables.

## 1. Intención

Que cada sala sea un locke con reglas propias, que lo que pasa en las partidas se convierta en premios, castigos y Pokédólares, y que cada entrenador tenga una identidad que crece locke a locke: tarjeta, nivel, título, historial y un resumen anual (Locke Wrapped).

Lo que pidió el usuario:

- Las reglas se definen al crear la sala: qué pasa tras una medalla, si hay tienda, qué da monedas y cuántas, y mucho más. Van en unas **opciones avanzadas**; por defecto todo viene configurado.
- Todo con **identidad Pokémon**, no como un formulario técnico.
- **Tarjeta de entrenador** en el perfil: avatar elegido entre muchos personajes, banner elegido entre muchos (generados o sin licencia), nivel con **título** (Joven, Cazabichos, Dominguero, Líder de gimnasio, Alto Mando… muy variado).
- **Historial de lockes con estadísticas** y un **Locke Wrapped** anual: Pokémon más usado, tipo preferido, muertos de media, lockes ganados y jugados, combates ganados…

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Reglamentos de serie elegibles en un toque y opciones avanzadas con valores por defecto.
- Un final claro para cada locke, con ganador y clasificación que alimentan el historial.
- Premios automáticos tirados en el servidor, monedas y tienda.
- Editor de partida y ediciones pendientes aplicadas al arrancar el juego.
- Tarjeta de entrenador, nivel, títulos, historial y Wrapped.

**No objetivos (de esta fase)**
- Combates y torneos (fase 5): sus estadísticas aparecerán vacías hasta entonces.
- «Movimiento preferido»: la partida guardada dice qué movimientos sabe cada Pokémon, no cuáles usa. Se mostrará «movimiento más aprendido» (el que más aparece en los equipos) y se dirá así.
- Hacer cumplir en el juego reglas que el emulador no puede ver (primera captura por zona, apodos). Se muestran como reglas del grupo, no se vigilan.

**Antiobjetivos**
- Que una edición o un premio corrompa una partida. Toda escritura guarda antes una copia y vuelve a leer la partida después.
- Que el reglamento sea un formulario largo que nadie entiende. Si un grupo no toca nada, juega bien.
- Que las estadísticas se inventen. Lo que no se puede medir no se muestra o se nombra con exactitud.

## 3. Restricciones

- Mismas tecnologías que la fase 1: Kotlin/Compose, `core-gen3`, PocketBase con hooks en JavaScript y migraciones versionadas.
- Los sorteos (ruleta, huevos, Pokémon aleatorio) se tiran en el servidor.
- Las ediciones se aplican al arrancar el juego (spec principal, 5.2).
- Recursos de terceros acreditados en `CREDITS.md`. Los banners son pixel art original.
- Lo que el usuario no vea en la marca (BRAND.md): jerga de los lockes, Pokédólares con ₽, botones con verbo y objeto.

## 4. Enfoques considerados

**Dónde vive el reglamento**
- *JSON en `rooms.rules`* (elegido): un documento versionado (`version`) con el reglamento de serie elegido y lo cambiado sobre él. Añadir una opción nueva no necesita migración de esquema; el servidor completa lo que falte con los valores del reglamento de serie.
- *Una columna por opción*: valida mejor en la base de datos, pero cada opción nueva es una migración y el reglamento crecerá mucho.
- *Colección `rulesets` reutilizable entre salas*: útil para compartir reglamentos propios, pero no hace falta todavía. Se puede añadir después leyendo el mismo JSON.

**Cómo se decide el ganador**
- *Salón de la Fama* (elegido): gana el primero en vencer al Campeón. Es objetivo, se lee de la partida (indicador `FLAG_SYS_GAME_CLEAR`) y es como lo entiende la comunidad.
- *Puntos*: flexible, pero obliga a explicar una fórmula y fomenta jugar «para la fórmula».
- *Final de torneo*: depende de la fase 5.

**Cómo se calcula el nivel del entrenador**
- *Puntos de entrenador acumulados por hazañas* (elegido), con una curva de nivel y títulos por tramos, más títulos especiales por logros.
- *Nivel = lockes ganados*: demasiado lento para un grupo que juega dos lockes al año.

## 5. Diseño

### 5.1 Reglamento

Reglamentos de serie:

| Reglamento | Para quién | Resumen |
| --- | --- | --- |
| **Ruta tranquila** | Grupos que empiezan | Sin vidas ni nivel máximo. Ruleta solo con premios. Tienda abierta. |
| **Nuzlocke clásico** (por defecto) | La mayoría | Sin vidas. Nivel máximo: el as del próximo líder. Ruleta con premios y algún castigo. Tienda abierta. |
| **Alto Mando** | Quien quiere sufrir | 3 vidas por jugador. Nivel máximo estricto. Ruleta con más castigos. Tienda cerrada. |

Opciones avanzadas, agrupadas como el menú de un juego (cada una con su valor de serie):

- **Reglas del locke**: vidas (ninguna, por jugador, compartidas por el grupo), nivel máximo (libre, as del próximo líder, número fijo), caja de muertos, reglas de grupo de solo lectura (primera captura por zona, apodos, sin objetos en combate).
- **Tras cada medalla**: tirar la ruleta, recibir un huevo, nada.
- **Ruleta**: casillas y pesos (las del prototipo: Caramelo raro, Huevo misterioso, Revivir, +300 ₽, Pokémon aleatorio, MT al azar, Nada, Pierdes un objeto).
- **Sorteos**: un huevo cada N medallas, un Pokémon aleatorio cada N capturas, sin legendarios.
- **Pokédólares**: cuánto da una medalla, una captura, un tramo sin muertos (cada 2 medallas sin bajas) y una victoria en duelo.
- **Tienda Pokémon**: abierta o cerrada, catálogo y precios (por defecto Poción, Caramelo raro, Revivir y Huevo misterioso).
- **Final del locke**: Salón de la Fama (por defecto) o solo al cerrarlo el admin.

El JSON tiene `version`, `preset` y `overrides`. El servidor guarda el reglamento ya resuelto (`preset` + `overrides`) para que cambiar un reglamento de serie en una versión futura no altere salas en curso.

Al crear la sala se elige un reglamento, se revisan sus valores y se confirma tras los ajustes. El admin puede editarlo en cualquier momento. Las nuevas reglas se aplican desde el guardado del reglamento. Cambiar la modalidad o el número de vidas reinicia los contadores de quienes siguen en juego. Se conservan las bajas, eliminaciones, tiradas ya concedidas y clasificaciones registradas.

### 5.2 Final del locke y ganador

- Un locke está **en curso** hasta que alguien entra en el Salón de la Fama, todos están eliminados o el admin lo cierra.
- **Gana** el primero cuyo resumen trae `hallOfFame = true`. Se crea el evento `hall_of_fame` y la sala pasa a **terminada**.
- **Eliminado**: con vidas, quien las agota (cada muerto resta una); sin vidas, nadie queda eliminado por muertes.
- **Clasificación** al terminar: ganador primero; después más medallas, menos muertos y menos tiempo de juego. Se guarda en la sala (`result`) y en el historial de cada jugador.
- Tras terminar, las partidas siguen subiendo, pero ya no cambian el resultado.

### 5.3 Premios, Pokédólares y tienda

- El hook de partidas evalúa los logros de cada snapshot nueva (medalla, captura, tramo sin muertos) y, según el reglamento, suma Pokédólares, crea tiradas de ruleta pendientes y sortea huevos o Pokémon.
- La ruleta la tira el servidor cuando el jugador pulsa «Girar la ruleta»; la app solo anima el resultado que recibe.
- Cada premio que toca la partida se convierte en una **edición pendiente**.

### 5.4 Editor de partida y ediciones pendientes

- `core-gen3` aprende a aplicar operaciones: dar objeto, quitar objeto, dar Pokémon (a la primera plaza libre del equipo o de las cajas), dar huevo, cambiar nivel. Escribe en la ranura activa con sus sumas de comprobación (`withBlocks`, `PokemonCodec.encode`).
- Colección `pending_edits` (miembro, operación, estado pendiente/aplicada/fallida, origen: ruleta, tienda, admin).
- La app aplica las pendientes al arrancar el juego, antes de cargar la partida: copia del `.sav`, aplicar, volver a leer, confirmar al servidor. Si llegan con el juego abierto, aviso «Tienes recompensas pendientes. Guarda y reinicia para recibirlas».
- El admin usa el mismo mecanismo desde su panel para dar o quitar cosas.

### 5.5 Tarjeta de entrenador, nivel y títulos

- **Avatar**: sprites de entrenador de Gen 3 (Pokémon Showdown, ya acreditados), decenas para elegir.
- **Banner**: escenas en pixel art originales (hierba alta, cueva, playa, ceniza, nieve, desierto, Centro Pokémon de noche…), hechas para Lockemon.
- **Puntos de entrenador**: medalla 100, captura 10, tramo sin muertos 50, locke terminado 300, locke ganado 1000, locke sin muertos 500, duelo ganado 150 (fase 5).
- **Nivel**: `nivel = floor(sqrt(puntos / 40)) + 1`. Cada tramo de nivel da un título de clase de entrenador, de Joven a Campeón (unos 20 títulos). Los nombres se comprueban contra los textos españoles del juego.
- **Títulos especiales** por hazañas, que el jugador elige cuál lucir: Cazabichos (10 de tipo bicho), Coleccionista (una caja llena), Superviviente (locke sin muertos), Médium (20 muertos), Ornitólogo (10 voladores), Pescador (10 acuáticos)…
- **Tarjeta**: avatar, banner, nombre, título, nivel y cuatro cifras (lockes jugados, ganados, muertos de media, medallas totales). Debajo, el historial.

### 5.6 Historial y Locke Wrapped

- Al terminar un locke se guarda, por jugador, una entrada de historial: sala, fechas, puesto, medallas, muertos, capturas, equipo final, Pokémon más usado y tipo preferido.
- **Pokémon más usado**: el que más snapshots ha estado en el equipo. **Tipo preferido**: el tipo que más se repite en el equipo a lo largo del locke.
- **Locke Wrapped**: resumen del año con lockes jugados y ganados, muertos totales y de media, Pokémon más usado, tipo preferido, movimiento más aprendido, mejor racha sin muertos y medallas. Se genera a petición o en diciembre.
- Los datos se empiezan a guardar desde el primer subproyecto para que el historial no nazca vacío.

## 6. Orden de construcción

1. **Reglamento y final del locke** (5.1, 5.2): reglamento en la sala, reglamentos de serie, opciones avanzadas básicas (vidas, nivel máximo, final), Salón de la Fama, eliminación, clasificación y entrada de historial.
2. **Editor de partida y pendientes** (5.4).
3. **Premios, Pokédólares y tienda** (5.3).
4. **Tarjeta de entrenador, títulos, historial y Wrapped** (5.5, 5.6).

Cada subproyecto tiene su plan en `docs/superpowers/plans/`.

## 7. Lo que queda al constructor

- La forma exacta del JSON del reglamento y sus validaciones.
- Las casillas y pesos de la ruleta de cada reglamento de serie.
- La lista completa de títulos y sus umbrales.
- Las pantallas, siguiendo DESIGN.md y el estilo GBA ya construido (OPCIONES, ventanas, menú con cursor).
