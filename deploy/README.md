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
