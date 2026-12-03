/// <reference path="../pb_data/types.d.ts" />
// Aceptar condiciones y borrar la cuenta. Ningun endpoint rechaza por no tener terms_version: lo pide la app.

routerAdd("POST", "/api/lockemon/account/terms", (e) => {
  const { TERMS_VERSION } = require(`${__hooks}/lib/legal.js`);
  const body = e.requestInfo().body || {};
  if (body.terms_version !== TERMS_VERSION) throw new BadRequestError("terms_version: no es la versión vigente");
  // legal.pb.js solo filtra peticiones; guardar desde el servidor no pasa por ese hook.
  const user = e.app.findRecordById("users", e.auth.id);
  user.set("terms_version", TERMS_VERSION);
  user.set("terms_accepted", new DateTime());
  e.app.save(user);
  return e.json(200, { terms_version: TERMS_VERSION });
}, $apis.requireAuth("users"));

routerAdd("POST", "/api/lockemon/account/delete", (e) => {
  const body = e.requestInfo().body || {};
  const password = typeof body.password === "string" ? body.password : "";
  if (!password || !e.auth.validatePassword(password)) throw new BadRequestError("Contraseña incorrecta");
  const uid = e.auth.id;
  e.app.runInTransaction((tx) => {
    for (const room of tx.findRecordsByFilter("rooms", "owner = {:u}", "", 0, 0, { u: uid })) {
      // members no tiene campo created: @rowid es el orden de alta.
      const next = tx.findRecordsByFilter("members", "room = {:r} && user != {:u}", "@rowid", 1, 0,
        { r: room.id, u: uid });
      if (!next.length) {
        tx.delete(room);
        continue;
      }
      const heir = next[0].getString("user");
      room.set("owner", heir);
      room.set("admins", [...new Set([...room.getStringSlice("admins"), heir])]);
      tx.save(room);
    }
    for (const room of tx.findRecordsByFilter("rooms", "admins ~ {:u}", "", 0, 0, { u: uid })) {
      room.set("admins", room.getStringSlice("admins").filter((id) => id !== uid));
      tx.save(room);
    }
    tx.delete(tx.findRecordById("users", uid));
  });
  return e.noContent(204);
}, $apis.requireAuth("users"));
