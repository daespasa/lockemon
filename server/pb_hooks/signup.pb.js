/// <reference path="../pb_data/types.d.ts" />
// Alta pública: exige aceptar las condiciones y limita a 3 cuentas por IP cada 24 h.
// Los terms_* los pone el servidor; lo que mande el cliente se descarta. El superusuario queda fuera.
onRecordCreateRequest((e) => {
  if (e.hasSuperuserAuth()) return e.next();
  const { TERMS_VERSION } = require(`${__hooks}/lib/legal.js`);
  const { ipHash } = require(`${__hooks}/lib/iphash.js`);
  const { pbDate } = require(`${__hooks}/lib/beta.js`);

  const body = e.requestInfo().body || {};
  if (body.terms_version !== TERMS_VERSION || body.terms_accepted_now !== true) {
    throw new BadRequestError("Acepta las condiciones para crear la cuenta");
  }
  const ip = ipHash(e);
  const since = pbDate(Date.now() - 24 * 60 * 60 * 1000);
  if (e.app.countRecords("signup_ips", $dbx.exp("ip_hash = {:ip} AND created > {:since}", { ip, since })) >= 3) {
    throw new ApiError(429, "Demasiadas cuentas nuevas desde esta conexión. Prueba mañana.");
  }
  e.record.set("terms_version", TERMS_VERSION);
  e.record.set("terms_accepted", pbDate(Date.now()));
  e.next();

  const row = new Record(e.app.findCollectionByNameOrId("signup_ips"));
  row.set("ip_hash", ip);
  e.app.save(row);
}, "users");
