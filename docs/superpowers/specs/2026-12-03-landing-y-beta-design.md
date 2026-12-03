# Landing de lockemon.es y beta abierta: documento de diseño

Fecha: 2026-12-03. Estado: borrador para aprobar.

## 1. Qué es y por qué

Sustituir la página provisional de `https://lockemon.es` por una landing de verdad que cuente qué es Lockemon, enseñe la app funcionando y deje descargar el APK de la beta a las primeras 100 personas. La beta se cierra sola al llegar a 100 descargas.

La web tiene que parecer de la misma familia que la app (sistema «Ventanas Esmeralda» de `DESIGN.md`, voz de `BRAND.md`) y hablar como una persona del grupo, no como un folleto. Al abrir la descarga al público hacen falta además los textos legales (aviso legal, privacidad, condiciones y cookies) en la web y en la app, y frenar el abuso por bots: descargas en masa y cuentas en masa.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Landing en Astro, estática, responsive (desde 360 px hasta escritorio) y servida por el Caddy común del VPS.
- Contenido: qué es, cómo funciona, características reales con capturas y vídeos del móvil, el proyecto, lo que viene, el equipo, la beta con plazas restantes, preguntas frecuentes, pie con créditos y aviso de fan-made.
- Descarga de la beta limitada a 100, con enlace de un solo uso, prueba de trabajo antibot, una descarga por IP al día y límite de peticiones.
- Tope de cuentas nuevas por IP al día en la app.
- Textos legales en la web y su aceptación, consulta y borrado de cuenta en la app.

**No objetivos**
- Lista de correo, emails de verificación o SMTP (descartado: opción B).
- Analítica, píxeles o cualquier servicio de terceros en la web.
- Publicar en Google Play o desplegar sin autorización expresa del usuario.
- Versión en inglés.

**Antiobjetivos (fracasa aunque funcione)**
- Que la web parezca una plantilla de SaaS o «hecha por IA» (ver sección 6).
- Que se superen las 100 descargas por una condición de carrera, o que un enlace se pueda reutilizar o repartir.
- Que la web necesite banner de cookies por meter algo de terceros.
- Que alguna pieza haga creer que es material oficial de Pokémon, o insinúe que la app incluye juegos.
- Que se anuncien como disponibles funciones que no existen (torneos, randomizer).

## 3. Restricciones

- **Servidor:** PocketBase en `/opt/apps/lockemon` detrás del Caddy común (`/opt/proxy`, `deploy/caddy/lockemon.caddy`). `assetlinks.json` y la página de invitación `/s/*` deben seguir funcionando igual.
- **Identidad:** letra Emerald Pixel Vector (`app/src/main/res/font/emerald_pixel_vector.ttf`, Unlicense, reconstrucción de pizzacatz con la tilde retocada por Lockemon) y los colores y ventanas de `DESIGN.md`. **Decisión del usuario del 3 de diciembre de 2026:** se usa también en la landing, como excepción a la regla de `BRAND.md` de no usar tipografías de Pokémon, asumiendo el mismo riesgo que con la Pokéball del icono. Se acredita en el pie y se anota en `BRAND.md`.
- **Voz:** `BRAND.md` (Voice, Tonal Rules, Vocabulary). Frases cortas, tuteo, jerga de lockes sin explicarla, sin exclamaciones en serie, sin superlativos ni lenguaje de venta.
- **Afirmaciones:** solo lo que existe en `main`. Hoy existen: Diario en directo (captura en otro móvil en menos de 1,5 s), reglamentos y opciones (vidas, nivel máximo, final), ruleta de medallas, recompensas del admin (objetos, Pokémon, huevos), Salón de la Fama y clasificación, ficha de entrenador con historial, mapa de rutas, salas públicas en el mundo, privadas por código y reto individual, emulador integrado o el que elijas, invitación por enlace y QR, arranque en frío por debajo de 1 s. **No existen:** torneos ni combates, randomizer con semilla común, otros juegos además de Esmeralda, iOS, Google Play.
- **Repo y GPL-3.0:** repartir el APK obliga a ofrecer el código fuente. **Decisión del usuario:** el repo `github.com/daespasa/lockemon` se hace público antes de abrir la beta y la web lo enlaza junto al perfil `https://github.com/daespasa`. Dejar el repo listo para ser público (badges, GitHub Actions, documentación) es un proyecto aparte con su propio diseño. La beta no se abre hasta que ese proyecto esté hecho y el usuario autorice publicar.
- **Commits:** solo a nombre del usuario, sin líneas de coautoría.
- **Ley aplicable:** RGPD, LOPDGDD (consentimiento desde los 14 años) y LSSI. Es una plantilla razonable, no asesoramiento legal.

## 4. Enfoques considerados

**Cómo apuntarse a la beta**
- A. Email y enlace por correo: es lo más sólido contra bots, pero obliga a usar SMTP y a guardar datos personales. Descartado.
- **B. Botón y descarga (elegido por el usuario).** Sin datos personales; se protege con una prueba de trabajo, enlaces de un solo uso y cuotas por IP.
- C. Crear la cuenta en la web antes de descargar: el usuario lo consideró y prefirió B.

**Dónde vive el contador**
- **1. Endpoint en PocketBase (elegido).** La web es estática y los hooks de PocketBase emiten el reto, los enlaces y el contador. Reutiliza el servidor, la base de datos y las pruebas que ya hay.
- 2. Astro en modo servidor con Node: un proceso más que mantener y otra base de datos. Descartado.
- 3. Contar desde los registros de Caddy: no corta en 100 de forma fiable ni da enlaces de un solo uso. Descartado.

## 5. Diseño

### 5.1 Estructura del repo

- `web/`: proyecto Astro (salida estática). Sin framework de componentes: Astro, CSS propio y JS mínimo en el cliente. A `web/public/` se copian la fuente, las capturas y los vídeos. No van sprites ni medallas de Pokémon sueltos: solo aparecen dentro de las capturas de la app. El sello de medalla y los adornos se dibujan en pixel art propio (decisión del agente, por `BRAND.md`).
- `server/pb_hooks/beta.pb.js`, `server/pb_hooks/lib/beta.js` y una migración `m014_beta_downloads.js`.
- `server/pb_hooks/` para el tope de cuentas, más una migración para la aceptación legal y el borrado de cuenta.
- Pruebas nuevas en `server/tests/test_api.py` (o un fichero hermano) y en `app/`.

### 5.2 Secciones de la landing

Orden propuesto. Cada sección se apoya en una captura o un vídeo real, no en iconos.

1. **Cabecera:** rótulo LOCKEMON y candado, enlaces a Beta y GitHub, y menú plegable en el móvil.
2. **Portada:** «Juega tus lockes con tus amigos.», una frase de apoyo y el botón a la beta con las plazas que quedan. Al lado, el móvil reproduciendo en bucle un vídeo del Diario en directo. La entrada imita la pantalla de título: rótulo nítido, franja inferior y «PULSA START», que hace scroll a la beta.
3. **Cómo va:** tres pasos en cajas de texto («Crea la sala, pon las reglas y pasa el código» → cada uno juega en su móvil → la sala se cuenta sola). El texto aparece letra a letra al entrar en pantalla, como en el juego.
4. **Qué hace:** bloques alternos captura + texto corto. Diario en directo, reglamento y vidas, ruleta al ganar una medalla, recompensas del admin, mapa y ficha de entrenador, salas públicas, privadas o reto individual, y el emulador integrado o el tuyo. Cada bloque es una `TabCard` con el color de su sección (Diario verde, Partida roja, Premios amarillo, Admin gris azulado).
5. **El proyecto:** por qué existe (los lockes en grupo se llevan hoy con hojas de cálculo y capturas en el grupo de WhatsApp), que es de fans, gratis, sin anuncios ni pagos, y que no incluye juegos.
6. **Lo que viene:** torneos y combates entre supervivientes, ROM randomizada con semilla común, más juegos de GBA y luego DS, y Google Play. Marcado claramente como futuro, sin fechas.
7. **Equipo:** Daniel Espasa, con enlace a `github.com/daespasa` y al repo público. Una línea de «si quieres echar una mano, escribe».
8. **Beta:** ventana de menú con las plazas restantes («Quedan 37 de 100»), el botón «Descargar el APK», el estado del reto mientras se calcula, instrucciones para instalar un APK en Android (orígenes desconocidos) y el aviso de que necesitas tu propia ROM de Esmeralda en español. Si se acaban, pasa a «Beta cerrada».
9. **Preguntas:** ¿incluye el juego? (no), ¿iOS? (no), ¿es oficial? (no), ¿qué pasa con mi partida? (la app la lee, no la toca salvo las recompensas que aceptas), ¿por qué un APK y no Google Play?
10. **Pie:** aviso de fan-made sin relación con Nintendo, Game Freak, Creatures ni The Pokémon Company, créditos (fuente, sprites, Pixelarticons, mGBA, LibretroDroid), enlaces legales y contacto.

Páginas aparte: `/aviso-legal`, `/privacidad`, `/condiciones`, `/cookies`, con la misma plantilla. La página `/s/<código>` puede pasar a Astro con el mismo comportamiento o quedarse en Caddy; lo decide quien lo construya, pero no puede romperse.

### 5.3 Capturas y vídeos

- Capturas y grabaciones reales del release en el CPH2797 por `adb exec-out screencap` / `adb shell screenrecord`, con una sala de ejemplo de nombres ficticios (los del `DESIGN.md`: Dani, Lucía, Marcos, Irene). No deben verse datos reales de otras personas.
- Vídeos cortos (5–10 s) en MP4 H.264 y WebM, sin audio, con `autoplay muted loop playsinline` y una imagen de póster. Con `prefers-reduced-motion` se muestra solo el póster.
- Marco de móvil dibujado en CSS o SVG propio, en pixel art y sin imitar un modelo comercial. La skill `app-preview-craft` puede servir para componerlos.
- Si el móvil no está conectado cuando se construya, se deja el hueco con un póster provisional y se marca en el relevo.

### 5.4 Descarga de la beta (servidor)

Colección `beta_downloads` (sin reglas de lectura ni escritura públicas):
- `ip_hash` (HMAC-SHA256 de la IP con un secreto del servidor), `token` (aleatorio de 32 bytes, guardado con hash), `issued` (fecha), `redeemed` (fecha o vacío).
- Configuración en el entorno: `LOCKEMON_BETA_LIMIT=100`, `LOCKEMON_BETA_APK=/ruta/al/apk` y `LOCKEMON_BETA_SECRET`.

Endpoints:
- `GET /api/lockemon/beta`: `{ open, remaining }`. `remaining = LIMIT − canjeadas`. Se puede cachear 30 s en Caddy.
- `POST /api/lockemon/beta/challenge`: devuelve `{ nonce, bits, expires, sig }`, sin estado (`sig` = HMAC del resto). `bits` empieza en 20 (alrededor de un millón de SHA-256, 1–3 s en un móvil medio) y es configurable.
- `POST /api/lockemon/beta/ticket` con `{ nonce, expires, sig, counter }`. Se comprueban, por este orden:
  1. La firma y que no haya caducado (vida de 2 min).
  2. Que el nonce no se haya usado ya.
  3. Que `SHA-256(nonce + counter)` tenga `bits` ceros iniciales.
  4. Que esa IP no tenga ya un ticket en las últimas 24 h.
  5. Que la beta siga abierta.

  Si todo pasa, se crea el registro y se devuelve `{ url: "/api/lockemon/beta/apk/<token>" }`, que caduca a los 10 min.
- `GET /api/lockemon/beta/apk/<token>`: en una transacción comprueba que el token existe y no ha caducado. En el primer canje comprueba además que las canjeadas son menos de `LIMIT` y marca `redeemed`. Durante los 10 min de vida del token se puede volver a usar para reintentar una descarga cortada sin gastar otra plaza (decisión del agente). Responde con el APK (`application/vnd.android.package-archive`, `Content-Disposition: attachment; filename="lockemon-beta.apk"`). Si no, devuelve 410 con un mensaje legible.
- Límites de PocketBase sobre `/api/lockemon/beta/*` (por ejemplo, 10 cada 60 s por IP), en la misma línea que `3_rate_limits.js`.
- Una descarga cuenta cuando se canjea el enlace. Los tickets sin canjear no reservan plaza, así que nunca se pasa de 100.
- Los registros con IP en hash se borran a los 30 días (tarea programada de PocketBase).
- El APK vive fuera de `pb_public` y de la web estática, montado en el contenedor de PocketBase en solo lectura.

En el cliente, la isla de la beta pide el reto, calcula el contador en un Web Worker con `crypto.subtle.digest` y muestra el avance con texto («Comprobando que no eres un bot…»). Sin JS, el botón explica que hace falta JavaScript.

### 5.5 Abuso en la app

- Se mantiene `users:create` a 12 por minuto por IP.
- Hook en la creación de usuarios: como máximo 3 cuentas por IP cada 24 h, contando con el mismo `ip_hash` en una colección `signup_ips` que se purga a las 24 h. Si se supera, se responde 429 con un mensaje que la app ya muestra como error.
- Detrás de Caddy, la IP sale de `X-Forwarded-For` como ya hace PocketBase (`trustedProxy`).

### 5.6 Parte legal

Titular y responsable: **Daniel Espasa**, contacto **daespasa@gmail.com** (decisión del usuario). Sin NIF ni domicilio, porque no hay actividad económica; si algún día la hay, se añaden.

- **Aviso legal:** titular, contacto, objeto del sitio, proyecto de fans sin relación con las marcas citadas, propiedad intelectual y licencias (código GPL-3.0, créditos).
- **Privacidad:**
  - Datos de la web: IP en hash para las descargas, retenida 30 días.
  - Datos de la app: email, nombre de entrenador, avatar, partidas guardadas y eventos de la sala, IP en hash al registrarse (24 h) y registros del servidor.
  - Finalidad y base jurídica: ejecutar el servicio y el interés legítimo en la seguridad.
  - Servidor: Contabo, en la UE.
  - Conservación, derechos (acceso, rectificación, supresión, oposición y portabilidad) y su ejercicio por email, reclamación ante la AEPD y edad mínima de 14 años.
- **Condiciones:** beta sin garantías, cada jugador usa su propia copia del juego, la app no incluye ni descarga ROMs, normas de conducta en salas públicas, cierre de cuentas por abuso y GPL-3.0.
- **Cookies:** la web no usa cookies; si alguna vez guarda algo en el navegador, será técnico. La página lo dice así y no hay banner.

En la app:
- En la bienvenida, al registrarse, una casilla sin marcar: «Tengo 14 años o más y acepto las condiciones y la privacidad», con enlaces que abren la web. El servidor guarda `terms_version` y `terms_accepted` en el usuario y rechaza el alta sin ellos.
- En OPCIONES, una entrada LEGAL con los cuatro enlaces y BORRAR CUENTA. Esta última pide confirmación y borra el usuario y sus datos en cascada: membresías y partidas. El borrado de las salas que posee se resuelve según lo que ya hagan las reglas de propiedad; si no hay nada definido, quien lo construya elige y lo anota.
- Si cambia la versión de las condiciones, la app las vuelve a pedir al abrirse.
- Piloto (decisión del agente): los usuarios ya existentes aceptan las condiciones la próxima vez que abran la versión nueva; la migración no rellena nada por ellos. Un APK 0.1.1 no podrá registrar cuentas nuevas (el servidor exige la aceptación), lo cual es aceptable porque el piloto son pocas personas a las que se les pasa el APK nuevo. Las instalaciones del piloto no cuentan en las 100.
- Orden de despliegue: primero la versión de la app con lo legal (se sube `versionCode`), luego la migración y los hooks, y el último paso es abrir la beta con ese APK.

### 5.6 bis Actualizaciones dentro de la app

Decisión del usuario: la app busca actualizaciones y las instala sola, con una entrada en OPCIONES.

- `GET /api/lockemon/app/latest` (público, con caché de 5 min) devuelve `{ versionCode, versionName, sha256, size, notes }`, leídos de un fichero de manifiesto junto al APK montado (`LOCKEMON_BETA_APK`). Publicar una versión es subir el APK y actualizar ese fichero.
- `GET /api/lockemon/app/apk` (con sesión iniciada): sirve el mismo APK. No pasa por el contador de la beta. Límite de peticiones por usuario e IP.
- Al abrir la app y como mucho una vez cada 12 h, se consulta `latest`. Si `versionCode` es mayor, se descarga en segundo plano (WorkManager, solo con red), se comprueba el SHA-256 y se avisa con una caja de texto: «Hay versión nueva (0.1.3). ¿Actualizar?». Al aceptar, se instala con `PackageInstaller`.
- Permiso `REQUEST_INSTALL_PACKAGES`. Si falta «instalar apps desconocidas» para Lockemon, la app lleva al ajuste del sistema con una explicación corta.
- En Android 12 o superior se pide `setRequireUserAction(USER_ACTION_NOT_REQUIRED)`. La primera actualización tras instalar desde el navegador pedirá confirmar igualmente, y las siguientes pueden ser silenciosas. En versiones anteriores, el sistema pide confirmar siempre. Esto se documenta en la web.
- Android rechaza cualquier APK firmado con otra clave. Además, un APK con hash distinto se descarta y no se instala.
- OPCIONES → VERSIÓN: versión actual, fecha de la última comprobación y «Buscar actualización».
- Pruebas: comparación de versiones, hash incorrecto descartado, la comprobación no se repite antes de 12 h y la instalación de una versión nueva en el móvil (dos APK firmados con `versionCode` consecutivos).

### 5.7 Movimiento

Solo el que aporte algo, siguiendo «Movimiento» de `DESIGN.md`:
- La entrada de la portada imita la pantalla de título.
- El texto de las cajas aparece letra a letra una vez.
- La medalla cae como un sello en la sección de la ruleta.
- El contador de plazas parpadea al cambiar.
- Los vídeos de las capturas.

Nada de aparecer subiendo con fundido en cada bloque. Con `prefers-reduced-motion`, todo queda quieto.

### 5.8 Despliegue

- `npm run build` en `web/` genera `web/dist/`, que se copia al VPS (por ejemplo, `/opt/apps/lockemon/web`). Se monta en el Caddy común y `lockemon.caddy` cambia el `handle` final por `root` + `file_server`, conservando `assetlinks.json` y `/s/*`.
- `deploy/caddy/lockemon.caddy` en el repo refleja el cambio.
- El APK de la beta se sube a la ruta montada y la migración y los hooks se despliegan como los anteriores.
- **Nada de esto se publica sin la autorización expresa del usuario en el momento de desplegar.**

## 6. Dirección visual

- Se usan las skills `design-taste-frontend` y `no-ai-slop` durante la construcción y la revisión. Tienen prioridad las reglas de este documento y de `DESIGN.md` cuando choquen.
- Fondo `GbaMenuSky` (#58A8B8) en la portada y papel (#F2F4EE) en el cuerpo, con texto en tinta (#383838 o #2F2A22) y la letra de Esmeralda con su sombra de un píxel en titulares, menús y cajas.
- Para el texto largo (legales y preguntas) hay que comprobar la legibilidad. Si la letra pixel no se lee bien a ese tamaño, se usa la misma letra a escala entera mayor; una segunda fuente solo con justificación anotada.
- Ventanas por función como en la app: menú con cursor ▶ para las acciones, caja de texto para avisos, letrero de madera para el título de sección y `TabCard` para las características. Bordes en píxeles enteros, sombras duras y `image-rendering: pixelated` para los sprites.
- Ni degradados, ni glassmorphism, ni rejillas de tarjetas con icono, ni etiquetas sobre los titulares, ni rayas largas en el texto.

## 7. Pruebas

- Servidor: pruebas en Python contra PocketBase local para el reto, firma caducada, nonce reutilizado, prueba de trabajo incorrecta, una descarga por IP, token de un solo uso y cierre exacto en el límite (con `LIMIT` bajo y peticiones en paralelo, nunca más de `LIMIT` canjeadas). También para el tope de 3 altas por IP, el alta sin aceptación rechazada y el borrado de cuenta en cascada.
- App: pruebas unitarias de la casilla obligatoria, la nueva versión de condiciones y BORRAR CUENTA, y un recorrido en el móvil.
- Web: `astro build` sin errores, Playwright a 360, 768 y 1280 px, comprobación de que no se piden recursos de terceros, Lighthouse (rendimiento y accesibilidad ≥ 90) y el flujo completo de descarga contra PocketBase local.

## 8. Lo que queda a criterio de quien lo construya

- Componentes de Astro y estructura de CSS.
- Dificultad exacta de la prueba de trabajo, siempre que tarde unos segundos en un móvil medio.
- Si `/s/*` pasa a Astro o se queda en Caddy.
- Redacción final de los textos, siguiendo `BRAND.md`.
- Qué se hace con las salas de alguien que borra su cuenta, si no está definido.
