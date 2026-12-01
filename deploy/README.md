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
- El movil, en la misma red, usa `http://IP-DE-TU-PC:8090`.
- Caddy sirve `https://localhost` con certificado interno. Si 80/443 estan ocupados, descomenta `CADDY_HTTP_PORT` / `CADDY_HTTPS_PORT` en `.env`.
- Parar sin perder datos: `docker compose down` (el volumen `pb_data` se conserva; `down -v` lo borra).

## Exponerlo a amigos sin VPS

- Cloudflare Tunnel: `cloudflared tunnel --url http://localhost:8090` da una URL publica https.
- Tailscale: instala Tailscale en el PC y en cada movil, y usa `http://IP-TAILSCALE:8090`.

## VPS

1. Copia `deploy/` y `server/` al VPS (misma estructura de carpetas).
2. En `deploy/`, `cp .env.example .env` y rellena correo, clave y `LOCKEMON_DOMAIN=tu.dominio.com` (con el DNS apuntando al VPS y los puertos 80/443 abiertos; Caddy obtiene el certificado solo).
3. `docker compose up -d --build`.

Las migraciones (`server/pb_migrations`) se aplican solas al arrancar. Los hooks van en `server/pb_hooks` (Task 9).
