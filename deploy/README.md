# Servidor de Lockemon

PocketBase detras de Caddy, en Docker Compose. Igual en local y en un VPS; solo cambia `.env`.

## Local

```
cd deploy
cp .env.example .env      # pon tu correo y clave de superusuario
docker compose up -d --build
python3 -m unittest discover -s ../server/tests -v
```

- Panel: `http://localhost:8090/_/` (entra con `PB_ADMIN_EMAIL` / `PB_ADMIN_PASSWORD`).
- PocketBase solo escucha en `127.0.0.1:8090` por defecto. Para probar desde el movil en tu red local pon `PB_BIND=0.0.0.0` en `.env` y usa `http://IP-DE-TU-PC:8090`; nunca lo hagas en el VPS.
- El servidor se niega a arrancar si `PB_ADMIN_PASSWORD` esta vacia o es la de `.env.example`.
- Caddy sirve `https://localhost` con certificado interno. Si 80/443 estan ocupados, descomenta `CADDY_HTTP_PORT` / `CADDY_HTTPS_PORT` en `.env`.
- Beta: el APK se sirve desde `deploy/release/lockemon.apk` (fuera de Git), montado en `/pb/release` en solo lectura. Cambia la carpeta del host con `LOCKEMON_RELEASE_HOST_DIR`. Sin ese fichero la beta sale cerrada. Para las pruebas pon `LOCKEMON_BETA_LIMIT=3` y `LOCKEMON_BETA_BITS=8` en `.env`; las pruebas crean un APK falso de 1 KB si no hay ninguno.
- Parar sin perder datos: `docker compose down` (el volumen `pb_data` se conserva; `down -v` lo borra).

## Exponerlo a amigos sin VPS

- Cloudflare Tunnel: `cloudflared tunnel --url http://localhost:8090` da una URL publica https.
- Tailscale: instala Tailscale en el PC y en cada movil, y usa `http://IP-TAILSCALE:8090`.

## VPS

1. Copia `deploy/` y `server/` al VPS (misma estructura de carpetas).
2. En `deploy/`, `cp .env.example .env` y rellena correo, clave (distinta de la de ejemplo) y `LOCKEMON_DOMAIN=tu.dominio.com` (con el DNS apuntando al VPS y los puertos 80/443 abiertos; Caddy obtiene el certificado solo).
3. Deja `PB_BIND=127.0.0.1`: solo Caddy (80/443) debe ser publico.
4. `docker compose up -d --build`.

Las migraciones (`server/pb_migrations`) se aplican solas al arrancar. Los hooks van en `server/pb_hooks` (Task 9).

## Servidor compartido con otros proyectos

Si el VPS ya tiene un Caddy común en la red Docker externa `proxy`, usa `docker-compose.servidor.yml`: solo levanta PocketBase, sin Caddy propio ni puertos publicados, con el alias `lockemon-pocketbase` en esa red.

1. Copia `server/` (sin `tests/`) y `deploy/docker-compose.servidor.yml` a `/opt/apps/lockemon/` con la misma estructura.
2. Crea `deploy/.env` con `PB_ADMIN_EMAIL` y `PB_ADMIN_PASSWORD`, con permisos 600.
3. `docker compose -f docker-compose.servidor.yml up -d --build`.
4. Añade al Caddy común `sites/lockemon.caddy` con tu dominio y recárgalo:

   ```
   lockemon.tu.dominio {
   	reverse_proxy lockemon-pocketbase:8090
   }
   ```

PocketBase hace una copia de `pb_data` cada día a las 04:00 y guarda las 7 últimas en `pb_data/backups` (migración `5_backups.js`). Esas copias están en el mismo disco: guarda también alguna fuera del servidor.

## Administración en producción

El panel de PocketBase y el inicio de sesión de superusuarios se gestionan por SSH. Desde el VPS, consulta la IP privada del contenedor que devuelve Docker y abre un túnel desde tu equipo:

```bash
ssh vps 'docker inspect -f "{{(index .NetworkSettings.Networks \"proxy\").IPAddress}}" lockemon-pocketbase-1'
ssh -N -L 127.0.0.1:8090:IP_PRIVADA_DEL_CONTENEDOR:8090 vps
```

Con el túnel abierto, usa `http://127.0.0.1:8090/_/`. La IP privada puede cambiar al recrear el contenedor. La configuración de superusuarios del VPS permite el acceso desde el host y desde el propio contenedor.

## Reiniciar la partida de un jugador

Si alguien reinstala la app o pierde su partida local, el servidor rechaza sus guardados (son más antiguos que el último) y la app le avisa. Para aceptarlo, entra en el panel (`/_/`), abre `members`, busca su fila y marca `reset_baseline`. Su siguiente guardado se acepta como nueva base, sin bajas ni capturas, y la marca se quita sola.

## Landing y beta

- Compila la web desde `web/` con `npm ci` y `npm run build`. En el compose del proxy común, monta `/opt/apps/lockemon/web:/srv/lockemon-web:ro`. Usa `deploy/caddy/lockemon.caddy` como fichero de sitio. Conserva la red compartida con `lockemon-pocketbase`, `/.well-known/assetlinks.json` y `/s/*`.
- Crea `/opt/apps/lockemon/release` y móntalo en PocketBase como `/pb/release:ro` con `LOCKEMON_RELEASE_HOST_DIR`. Deja el directorio vacío hasta que quieras abrir las descargas. Define `LOCKEMON_IP_SECRET` y `LOCKEMON_BETA_SECRET` con valores aleatorios distintos y conserva los secretos fuera de Git. Ajusta `LOCKEMON_BETA_LIMIT` y `LOCKEMON_BETA_BITS` según `.env.example`.
- Prepara un APK release firmado con la clave existente y un `versionCode` creciente. Para preparar el manifiesto, copia el APK a `deploy/release/lockemon.apk` y crea `deploy/release/latest.json` con `versionCode`, `versionName`, `sha256` (de `sha256sum deploy/release/lockemon.apk`), `size` en bytes y `notes`. El cliente de Android solo ofrece códigos mayores y comprueba el SHA-256 antes de instalar. Usa el mismo APK para la beta y para las actualizaciones.
- Secuencia de publicación. Prepara y comprueba primero el APK firmado con las pantallas legales nuevas. Haz copia de PocketBase y aplica la migración 14 y los hooks. Comprueba el nuevo registro y la aceptación de condiciones en una instancia de pruebas. Instala el sitio y verifica las rutas legales y de invitación. El último paso es colocar el APK y el manifiesto en el directorio montado para abrir la beta. Los usuarios del piloto pueden entrar con sus cuentas existentes y aceptarán las condiciones al abrir la nueva versión. El APK 0.1.1 no permite nuevas altas con los hooks de la beta.
- `tools/web/deploy.sh --dry-run usuario@servidor` revisa la sincronización de `web/dist/` y de los dos ficheros release. Ejecuta `--apply` solo en la publicación aprobada, con los directorios remotos preparados y los pasos anteriores comprobados. El script valida el tamaño y el hash del APK. No instala migraciones ni modifica la configuración del proxy.
- Comprueba `GET /api/lockemon/beta` desde el origen web y `GET /api/lockemon/app/latest` desde el origen de la API. El canje real consume una plaza. Para pruebas de concurrencia, descarga e instalación, usa una instancia local separada. Un enlace de descarga canjeado se puede reutilizar hasta que caduque (10 minutos). El cupo cuenta las descargas públicas de la web. El APK de actualización se sirve a usuarios autenticados.
- Para reproducir las pruebas de web con PocketBase, prepara una instancia desechable con un APK de prueba, `LOCKEMON_BETA_LIMIT=3` y `LOCKEMON_BETA_BITS=8`. Sirve `web/dist/` desde un proxy local que enrute `/api/lockemon/beta*` a esa instancia. En `web/`, ejecuta `LOCKEMON_WEB_TEST_URL=http://127.0.0.1:14321 npm test` con el puerto de tu proxy. La prueba consume las tres plazas de esa instancia. En ese proxy local, conserva las IP de prueba que envía Playwright por `X-Forwarded-For` y configura la instancia desechable para leer la primera IP de esa cabecera. Para la suite de Python usa los ajustes de la instancia aislada y desactiva temporalmente sus límites de peticiones si ejecutas todas las pruebas juntas. Vuelve a activarlos al comprobar los casos de `test_zz*`.

## Avisos FCM

La migración `m016_push_tokens.js` crea tokens privados y la cola de avisos. PocketBase procesa la cola cada minuto. Cada llamada al puente tiene un plazo de dos segundos y el puente solo escucha en la red privada de Compose, sin puertos publicados. El puente usa una red aparte para salir hacia Firebase. El puente envía mensajes de datos dirigidos a una cuenta. Android verifica la cuenta y el ajuste AVISOS al recibirlos antes de mostrarlos en el canal `room_activity`. Los avisos son de mejor esfuerzo. Si una llamada falla o caduca, no se reenvía el aviso automáticamente.

Para activar el perfil `push` hacen falta el proyecto de Firebase, `app/google-services.json` en la compilación Android y `deploy/fcm-service-account.json` en el servidor (permisos 600). Configura el mismo `PUSH_SECRET` en el entorno de ambos servicios. El puente usa las variables de superusuario de PocketBase para retirar tokens que FCM marca como `UNREGISTERED`. El comando previsto, una vez autorizada la activación, es `docker compose -f docker-compose.servidor.yml --profile push up -d --build` desde `deploy/`. El perfil normal arranca sin los ficheros de Firebase.

## Torneos · motor Showdown privado

Crea una vez la red que comparten PocketBase y el simulador. El motor queda
en la red interna. El servicio Showdown escucha en loopback para diagnósticos.

```sh
docker network inspect lockemon-tournament-simulator >/dev/null 2>&1 ||
  docker network create --internal lockemon-tournament-simulator
docker compose -p lockemon-showdown -f deploy/docker-compose.showdown.yml up -d --build --wait
```

Después arranca PocketBase con `deploy/docker-compose.servidor.yml`.
Android usa la API HTTPS de PocketBase para inscribir equipos, enviar acciones
y consultar el duelo. PocketBase verifica la pertenencia a la sala, mantiene el
estado y confirma el resultado del motor. El motor no requiere publicar otro
puerto ni configurar DNS.
