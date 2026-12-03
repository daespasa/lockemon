/// <reference path="../pb_data/types.d.ts" />
// Beta abierta: reto con prueba de trabajo, ticket de 10 min por IP y día, y canje del APK con plazas limitadas.
// Una plaza se gasta al canjear el enlace por primera vez; los tickets sin canjear no reservan nada.

routerAdd("GET", "/api/lockemon/beta", (e) => {
  const { status } = require(`${__hooks}/lib/beta.js`);
  const { open, remaining, limit } = status(e.app);
  return e.json(200, { open, remaining, limit });
});

routerAdd("POST", "/api/lockemon/beta/challenge", (e) => {
  const { status, requireOpen, signChallenge } = require(`${__hooks}/lib/beta.js`);
  const s = requireOpen(status(e.app));
  const nonce = $security.randomStringWithAlphabet(32, "0123456789abcdef");
  const expires = Date.now() + 2 * 60 * 1000;
  return e.json(200, { nonce, bits: s.bits, expires, sig: signChallenge(nonce, s.bits, expires) });
});

routerAdd("POST", "/api/lockemon/beta/ticket", (e) => {
  const { status, requireOpen, verifyChallenge, leadingZeroBits, pbDate } = require(`${__hooks}/lib/beta.js`);
  const { ipHash } = require(`${__hooks}/lib/iphash.js`);
  requireOpen(status(e.app));
  const { nonce, bits, expires, sig, counter } = e.requestInfo().body || {};
  if (typeof nonce !== "string" || !Number.isInteger(bits) || !Number.isInteger(expires)
    || !verifyChallenge({ nonce, bits, expires, sig })) throw new BadRequestError("Reto no válido");
  if (expires < Date.now()) throw new BadRequestError("El reto ha caducado");
  if (!Number.isInteger(counter) || counter < 0
    || leadingZeroBits($security.sha256(`${nonce}:${counter}`)) < bits) throw new BadRequestError("Prueba de trabajo incorrecta");

  const ip = ipHash(e);
  const token = $security.randomString(43);
  const ticketExpires = Date.now() + 10 * 60 * 1000;
  e.app.runInTransaction((tx) => {
    if (tx.findRecordsByFilter("beta_nonces", "nonce = {:nonce}", "", 1, 0, { nonce }).length) {
      throw new ApiError(409, "Ese reto ya se ha usado");
    }
    const used = new Record(tx.findCollectionByNameOrId("beta_nonces"));
    used.set("nonce", nonce);
    tx.save(used);
    if (tx.findRecordsByFilter("beta_downloads", "ip_hash = {:ip} && created > {:since}", "", 1, 0,
      { ip, since: pbDate(Date.now() - 24 * 60 * 60 * 1000) }).length) {
      throw new ApiError(429, "Ya has pedido la beta hoy. Vuelve mañana");
    }
    requireOpen(status(tx));
    const ticket = new Record(tx.findCollectionByNameOrId("beta_downloads"));
    ticket.set("ip_hash", ip);
    ticket.set("token_hash", $security.sha256(token));
    ticket.set("expires", pbDate(ticketExpires));
    tx.save(ticket);
  });
  return e.json(200, { url: `/api/lockemon/beta/apk/${token}`, expires: ticketExpires });
});

routerAdd("GET", "/api/lockemon/beta/apk/{token}", (e) => {
  const { apkPath, limit, redeemedCount, pbDate } = require(`${__hooks}/lib/beta.js`);
  const path = apkPath();
  try { $os.stat(path); } catch (_) { throw new ApiError(503, "La beta aún no está abierta"); }
  let granted = false;
  // Contar y marcar en la misma transacción: las escrituras de PocketBase van en serie, así que nunca se pasa de LIMIT.
  e.app.runInTransaction((tx) => {
    const found = tx.findRecordsByFilter("beta_downloads", "token_hash = {:hash} && expires > {:now}", "", 1, 0,
      { hash: $security.sha256(e.request.pathValue("token")), now: pbDate(Date.now()) });
    if (!found.length) return;
    const ticket = found[0];
    if (ticket.getString("redeemed")) { granted = true; return; }
    if (redeemedCount(tx) >= limit()) return;
    ticket.set("redeemed", pbDate(Date.now()));
    tx.save(ticket);
    granted = true;
  });
  if (!granted) throw new ApiError(410, "Este enlace ha caducado o ya no quedan plazas");
  // fileFS sirve el fichero sin cargarlo entero en memoria y admite Range para reanudar.
  const header = e.response.header();
  header.set("Content-Type", "application/vnd.android.package-archive");
  header.set("Content-Disposition", 'attachment; filename="lockemon-beta.apk"');
  return e.fileFS($os.dirFS(path.slice(0, path.lastIndexOf("/"))), "lockemon.apk");
});

cronAdd("beta_purge", "15 4 * * *", () => {
  require(`${__hooks}/lib/beta.js`).purge($app, Date.now());
});

// Solo superusuario: lanza la purga a mano; `now` (ms) simula otra fecha en las pruebas.
routerAdd("POST", "/api/lockemon/beta/purge", (e) => {
  const { now } = e.requestInfo().body || {};
  require(`${__hooks}/lib/beta.js`).purge(e.app, Number.isInteger(now) ? now : Date.now());
  return e.noContent(204);
}, $apis.requireSuperuserAuth());
