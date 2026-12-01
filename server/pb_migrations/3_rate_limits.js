/// <reference path="../pb_data/types.d.ts" />
// Limites de peticiones por IP (los superusuarios no cuentan): login/refresh y unirse por codigo.
// Detras de Caddy la IP real llega en X-Forwarded-For (Caddy la reescribe; se toma la de la derecha).
// Si PocketBase se expone sin Caddy, un cliente podria falsear esa cabecera y saltarse el limite.
// 5 cada 10 s frena la fuerza bruta (contrasenas, codigos de 6 caracteres) sin molestar a un grupo de amigos.
const RULES = [
  { label: "*:auth", maxRequests: 5, duration: 10, audience: "" },
  { label: "POST /api/lockemon/join", maxRequests: 5, duration: 10, audience: "" },
];

migrate((app) => {
  const settings = app.settings();
  settings.rateLimits.enabled = true;
  settings.rateLimits.rules = RULES;
  settings.trustedProxy.headers = ["X-Forwarded-For"];
  settings.trustedProxy.useLeftmostIP = false;
  app.save(settings);
}, (app) => {
  const settings = app.settings();
  settings.rateLimits.enabled = false;
  settings.trustedProxy.headers = [];
  app.save(settings);
});
