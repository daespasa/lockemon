# Antes del piloto: proyectos 2 a 6

El usuario quiere nueve cambios antes del piloto con amigos. El proyecto 1, la coherencia visual, tiene su propio diseño en `2026-12-02-coherencia-visual-design.md`. Para estos cinco, el usuario delegó todas las decisiones («me parecerá todo bien lo que decidas»), así que cada decisión de este documento es mía y queda marcada como tal. Todas siguen el sistema del proyecto 1: Ventanas Esmeralda, ventanas por función, letra del juego y pestañas de colores.

## 2. Compartir el código de sala

**Por qué:** unirse escribiendo un código de 6 letras es sobrio y poco «guay». El usuario quiere un icono de compartir, poder enviarlo por distintos sitios e incluso un QR.

**Decisiones mías:**
- **Etiqueta del código:** al tocarla en el Diario (la etiqueta amarilla del proyecto 1, con el icono de compartir) se abre una ventana «INVITAR A PILOTO». Dentro van el código en grande, un QR, la opción ENVIAR (abre el menú de compartir de Android) y la opción COPIAR.
- **Texto compartido:** `¡Únete a mi locke «PILOTO» en Lockemon! Código: ZX987Q https://lockemon.es/s/ZX987Q`.
- **QR:** codifica el enlace `https://lockemon.es/s/<CÓDIGO>`. Se genera en el móvil con la librería `com.google.zxing:core`, sin red, y se pinta en píxeles nítidos con la paleta de tinta.
- **Enlace:** es un App Link verificado de Android para `https://lockemon.es/s/*`, con `autoVerify` y `/.well-known/assetlinks.json` con la huella SHA-256 de la clave de release (`CC:9F:FD:61:79:4F:58:4E:3A:4F:27:15:12:37:F8:64:37:F3:C5:E5:2B:40:48:33:15:CE:10:45:56:6D:24:09`). Con la app instalada, el enlace la abre.
- **Sin la app:** `lockemon.es/s/<CÓDIGO>` sirve una página con el código y una explicación de cómo unirse. Hoy dirá «pídele el APK a quien te invitó»; cuando haya ficha en Google Play, enlazará a ella.
- **Al abrir el enlace con la app:**
  - Si hay sesión, la app se une con `POST /api/lockemon/join`, que es idempotente (si ya eres miembro, devuelve tu miembro), y abre la sala.
  - Si no hay sesión, guarda el código, pasa por la bienvenida y se une al terminar.
  - Un código que no existe muestra «Ese código de sala no existe.» en caja de texto.
- **Escanear:** «Unirse con un código» en Mis salas gana la opción ESCANEAR QR, que abre la cámara con el lector del sistema (Google Code Scanner, `play-services-code-scanner`). No pide permiso de cámara y descarga el lector la primera vez. Si el móvil no tiene Google Play, se oculta la opción.

**Despliegue:** Caddy en el VPS sirve `assetlinks.json` y la página `/s/*` desde `/opt/proxy/sites/lockemon.caddy`. Tocar el VPS requiere autorización explícita del usuario (AGENTS.md).

## 3. Mapa real de Hoenn

**Por qué:** el mapa actual es un esquema inventado. El usuario quiere «el del juego real».

**Decisiones mías:**
- **Imagen:** el mapa de región del PokéNav de Esmeralda, compuesto por `tools/assets/build_assets.py` a partir de pret/pokeemerald (los tiles y el tilemap del mapa de región con su paleta) como `sprites/hoenn.webp` a resolución original y escalado entero en la app. Créditos en `CREDITS.md`, como el resto de pret.
- **Posición de los jugadores:** la real. El resumen de la partida ya trae `mapGroup` y `mapNum`. El paquete de datos añade la tabla `map_sections` (sección del mapa de región por mapa, desde `region_map_section` de `data/maps/*/map.json`) y `region_sections` (x, y, ancho y alto en tiles de cada sección, desde `src/data/region_map/region_map_entries.h`). El pin de cada jugador va al centro de su sección; si varios coinciden, se separan unos píxeles.
- **Interior sin sección** (edificios que heredan la de su ciudad): se usa la de su mapa. Si no se encuentra, el pin se queda en la última posición conocida. Sin partida, el pin no aparece y el jugador sale como «Aún no ha guardado» en Entrenadores.
- **Medallas:** las ciudades de los 8 gimnasios llevan su sello de medalla (`MedalBadge`) sobre el mapa, en color si la tiene el jugador que miras (por defecto, tú).
- **Nombre del lugar:** al tocar un pin se abre la ficha del jugador, que añade su ubicación (`locations.name_es` ya existe en el paquete de datos).
- **Interacción:** zoom con los dedos de 1× a 3× y desplazamiento, con escala entera para que el píxel no se emborrone.

## 4. Avance rápido

**Decisiones mías:**
- **Botón ⏩** en el marco de consola, junto al botón de pausa. Cada toque recorre 1× → 2× → 4× → 1×, y la etiqueta muestra la velocidad activa. Se usa `GLRetroView.frameSpeed` de LibretroDroid 0.13.2, que admite un entero.
- **Sonido:** a más de 1× se silencia, porque acelerado suena mal y LibretroDroid no lo corrige.
- **Velocidad recordada:** se recuerda entre partidas en `GameOptions` (OPCIONES, «VELOCIDAD»), y al pausar o salir no se pierde.
- **Mando:** el gatillo derecho trasero (R2) alterna la velocidad igual que el botón.
- **Guardado:** sigue funcionando igual a cualquier velocidad, porque el `SaveWatcher` lee la SRAM por tiempo real.

## 5. Ficha de tus Pokémon

**Por qué:** el usuario quiere ver de sus Pokémon las estadísticas, los movimientos, la habilidad «y eso», como la ficha del juego. No una Pokédex de todas las especies.

**Decisiones mías:**
- **Dónde se abre:** al tocar cualquier Pokémon en Partida (Equipo, Cajas, Guardería si sale) y en la ficha de otro jugador (su equipo). Los Pokémon de los demás jugadores de la sala también se pueden ver, porque el servidor ya comparte sus resúmenes con la sala.
- **Ventana:** tres páginas como la ficha de Esmeralda, cambiando con pestañas pequeñas o con ◀ ▶:
  1. **INFO:** sprite grande (variocolor si lo es), mote, especie, nivel, tipos, naturaleza, objeto equipado con su sprite, entrenador original y número, dónde lo conoció (`metLocation`), amistad y experiencia hasta el siguiente nivel.
  2. **ESTADÍSTICAS:** PS actuales y máximos, Ataque, Defensa, At. Esp., Def. Esp. y Velocidad, con la naturaleza marcada (subida en rojo, bajada en azul, como el juego). Debajo, los IV y EV de cada estadística, más la habilidad con su descripción.
  3. **MOVIMIENTOS:** los cuatro movimientos con tipo, PP actuales y máximos, potencia, precisión y descripción.
- **Pokémon de caja:** la partida no trae su nivel ni sus estadísticas, así que se calculan con las fórmulas de Gen 3. El nivel sale de la experiencia y el ritmo de crecimiento (`growth_rate` ya existe). Las estadísticas salen de las base, los IV, los EV, el nivel y la naturaleza. En caja los PS están siempre al máximo, como en el juego.
- **Datos nuevos en el paquete:**
  - estadísticas base de `species`, desde pret `species_info.h`;
  - `power` y `accuracy` de `moves`, desde pret `battle_moves.h`;
  - descripción en español de movimientos y habilidades, desde PokeAPI `move_flavor_text` y `ability_flavor_text` con el grupo de versiones de Esmeralda en español; si no hay texto en español, en inglés.
- **Huevos:** solo muestran «Huevo» y los ciclos que le quedan, sin estadísticas.

## 6. Notificaciones push

**Por qué:** que el grupo se entere en el móvil de lo que pasa en la sala sin tener la app abierta.

**Enfoques considerados:**
1. **Firebase Cloud Messaging (elegido).** Es la única forma de que Android entregue avisos con la app cerrada sin gastar batería ni pedir nada raro a los jugadores. Exige una cuenta de Firebase y depende de Google Play Services, que tienen los móviles del grupo.
2. **ntfy o UnifiedPush autoalojado.** Descartado: obliga a cada amigo a instalar y configurar otra app.
3. **Consultar el servidor cada 15 minutos con WorkManager.** Descartado: los avisos llegarían tarde, a veces horas, por el ahorro de batería.

**Decisiones mías:**
- **Avisos que llegan a cada miembro de la sala**, salvo a quien lo provoca:
  - captura: «LUCÍA capturó a Zigzagoon»;
  - baja: «MARCOS perdió a Breloom»;
  - medalla: «LUCÍA ganó la medalla Piedra»;
  - vida perdida, eliminado, Salón de la Fama y final del locke;
  - nuevo miembro: «PRUEBA se unió a PILOTO».
- **Aviso solo para el destinatario:** «Tienes una recompensa: Torchic. Entra al juego para recibirla.»
- **Al tocar un aviso** se abre la sala correspondiente en el Diario.
- **Servidor:** un hook único `onRecordAfterCreateSuccess` en `events` (y en `pending_edits` para las recompensas) llama a un servicio pequeño `push` en el mismo Compose del VPS. Es Python con `google-auth` y `requests`, y envía por la API HTTP v1 de FCM con la cuenta de servicio. Va aparte porque PocketBase no puede firmar el JWT RS256 que pide Google. El servicio solo escucha en la red interna de Docker y comprueba un secreto compartido.
- **Tokens:** colección nueva `push_tokens` (`user`, `token` único, `updated`). El dueño puede crear y borrar los suyos y nadie más los lee. Un token que FCM da por inválido (`UNREGISTERED`) se borra.
- **App:**
  - registra el token al iniciar sesión y cuando FCM lo renueva, y lo borra al cerrar sesión;
  - en Android 13 o superior pide el permiso de notificaciones al entrar por primera vez en una sala, con una caja de texto que explica para qué;
  - OPCIONES gana «AVISOS: SÍ/NO»; en NO borra el token.
- **Canal de notificación:** «Actividad de la sala».
- **Icono:** el candado monocromo del icono de la app.

**Lo que necesita el usuario:** crear el proyecto en Firebase con la app `dev.lockemon` y pasarme `google-services.json` y la clave de la cuenta de servicio. La clave va solo al VPS, fuera de Git. El despliegue del servicio en el VPS requiere su autorización.

## Orden

1. Coherencia visual.
2. Compartir.
3. Mapa.
4. Avance rápido.
5. Ficha.
6. Notificaciones: va al final porque depende de Firebase, que solo puede configurar el usuario.

Los proyectos 2 a 5 ya usan el estilo del 1.
