# Lockemon: identidad visual «abrir Esmeralda»

Fecha: 2026-12-02. Estado: aprobado por el usuario («vamos dale con todo»). Las decisiones de detalle son del agente y se revisan en el móvil.

## Intención

Abrir Lockemon debe sentirse como encender una GBA con Pokémon Esmeralda: nostalgia de la época, texto que aparece letra a letra, ventanas con marco, cursor ▶, transiciones del juego y un profesor que te da la bienvenida. La app se publicará al público como proyecto fan sin ánimo de lucro, con créditos a todas las fuentes ([diseño general](2026-12-01-lockemon-design.md), sección «Propiedad intelectual»).

## Decisiones del usuario

- Sensación: «como abrir Esmeralda», nostalgia GBA.
- La bienvenida la da un profesor. El profesor depende del juego de la sala: Abedul en Esmeralda, Oak en Rojo Fuego y Verde Hoja, y así en los juegos futuros. En la bienvenida inicial, cuando aún no hay juego elegido, aparece Oak.
- Se usan sprites y recursos de la comunidad (PokeAPI/sprites, sprites de entrenador de Pokémon Showdown) con crédito visible. No se copia tal cual el logo oficial de Pokémon.
- A mejorar: pantalla de inicio, ajustes, tipografías, animaciones, grafismo reconocible, el emulador, identidad visual y logo.

## Diseño

### Tipografía
- Texto de juego (diálogos, menús, ajustes, nombres): una fuente de estilo GBA Gen 3 de la comunidad, con licencia que permita redistribuirla, empaquetada en el APK y acreditada. Si no hay ninguna con licencia clara, se usa Pixelify Sans, que ya está empaquetada.
- Textos largos y formularios técnicos (correo, servidor, errores): Lexend, como hasta ahora.
- Los números y niveles usan la fuente de juego.

### Ventanas y componentes de juego
- `GbaWindow`: marco de ventana de 9 piezas dibujado en Compose, con varios estilos de marco elegibles en OPCIONES, como el «Marco» de Esmeralda (al menos tres).
- `DialogBox`: caja de diálogo inferior con texto que aparece letra a letra. La velocidad sale de OPCIONES (lenta, media o rápida). Lleva la flecha ▼ parpadeante al final de la página y avanza al tocar o con A.
- `ChoiceMenu`: menú vertical con cursor ▶ que se mueve con la cruceta o al tocar.
- `GbaKeyboard`: teclado de selección de letras como el de «¿Cómo te llamas?», con mayúsculas y minúsculas, BORRA y FIN, y acentos y ñ.
- Sonido opcional: pitidos cortos de cursor y de confirmación, de creación propia o con licencia libre. Silenciados por defecto si el móvil está en silencio.

### Pantalla de título
- Fondo animado de estilo GBA: cielo, nubes desplazándose y un Pokémon legendario o icónico en silueta, rotando según el juego futuro.
- Logo «LOCKEMON» original: letras gruesas con relleno amarillo y contorno azul, en el espíritu del logo de la saga pero sin copiarlo. Se entrega como vector (ImageVector o SVG) y en una versión pixel art para el icono.
- «PULSA START» parpadeando y versión pequeña abajo. Tocar en cualquier sitio equivale a START.
- Icono de la app y pantalla de arranque de Android coherentes con el logo.

### Bienvenida del profesor (registro e inicio de sesión)
- Si no hay sesión, tras START aparece el profesor (Oak) sobre el fondo de laboratorio, con el mismo encuadre que la introducción de Gen 3: foco circular y sprite centrado.
- El diálogo guía el alta:
  1. «¡Hola! ¡Bienvenido al mundo de los lockes!»
  2. «¿Ya tienes una cuenta de entrenador?» (Sí: inicio de sesión / No: registro).
  3. Registro:
     - «¿Eres chico o chica?» (avatar de entrenador; se guarda en el perfil);
     - «¿Cómo te llamas?» (con `GbaKeyboard`; es el nombre de entrenador);
     - correo y contraseña en una `GbaWindow` con campos;
     - la dirección del servidor va en una opción avanzada plegada.
  4. «¡Tu aventura está a punto de comenzar!», con la animación de encogerse y un fundido a «Mis salas».
- Inicio de sesión: correo y contraseña en la misma conversación.
- Los errores los dice el profesor («Hmm… esa contraseña no parece correcta»).

### Mis salas
- Se presenta como el menú CONTINUAR o NUEVA PARTIDA del juego. Cada sala es una ficha de partida con su ventana: nombre, juego, medallas, tiempo y jugadores.
- Las acciones son «Unirse con un código» y «Crear sala».

### OPCIONES (ajustes)
- Lista de OPCIONES con cursor, como en Esmeralda: velocidad del texto, marco de ventana, sonido, tamaño de los botones del emulador, vibración al pulsar, servidor (avanzado), cuenta (cerrar sesión), créditos y aviso legal.
- Las opciones se guardan en DataStore.

### Créditos y aviso legal
- Créditos con desplazamiento lento como los del juego. Incluyen todas las fuentes (PokeAPI, PokeAPI/sprites, Showdown/Smogon, pret/pokeemerald, WikiDex, Pixelarticons, fuentes tipográficas, mGBA y LibretroDroid) y el aviso: «Pokémon y todos sus nombres y gráficos pertenecen a Nintendo, Game Freak y The Pokémon Company. Lockemon es un proyecto de fans sin ánimo de lucro, sin anuncios ni pagos, y no incluye ROMs».

### Transiciones y animaciones
- Fundido a negro o a blanco entre pantallas principales.
- Remolino de entrada a combate al abrir el emulador o un combate.
- Animación de encogerse y fundido al terminar la bienvenida.
- Sprites con un pequeño salto de dos fotogramas al seleccionarlos. No hay animaciones en bucle infinito salvo «PULSA START» y la flecha ▼.
- Todo respeta la opción «Quitar animaciones» del sistema.

### Emulador
- La pantalla de juego va dentro de un marco de consola de estilo GBA: carcasa con el color de la marca, pantalla con bisel, cruceta en cruz, A y B en diagonal, START y SELECT pequeños, L y R en las esquinas superiores.
- Botones con estado pulsado visible y vibración opcional.
- En horizontal, controles a los lados de la pantalla.
- Menú de pausa con estilo de juego: «Continuar», «Guardar estado», «Ajustes» y «Salir del juego».
- Tamaño de los botones configurable en OPCIONES.

### Diario y Partida
- Se mantienen la estructura y los datos actuales.
- Los paneles pasan a `GbaWindow`, los textos de juego a la fuente GBA y las fichas de Pokémon muestran el sprite con el pequeño salto al tocarlas.

## No objetivos
- Música propia de la saga. Solo efectos de sonido propios o libres.
- Cambiar el modelo de datos, el servidor o el emulador por dentro.

## Criterios de aceptación
- En el móvil, una persona que jugó a Esmeralda reconoce el estilo en la pantalla de título, en la bienvenida y en OPCIONES sin que se lo expliquen.
- La bienvenida permite registrarse e iniciar sesión de principio a fin con solo la cruceta y A, o solo tocando.
- Arranque en frío por debajo de 1 s y desplazamiento sin fotogramas perdidos, como en la fase 1.
- Los créditos y el aviso legal se ven desde OPCIONES.
