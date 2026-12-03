/// <reference path="../pb_data/types.d.ts" />
routerAdd("POST", "/api/lockemon/roulette/{id}/spin", (e) => {
  const { resolveSpin } = require(`${__hooks}/lib/roulette.js`);
  const { createEdit } = require(`${__hooks}/lib/edits.js`);
  const { lastSummary } = require(`${__hooks}/lib/ending.js`);
  let result;
  e.app.runInTransaction((app) => {
    let spin;
    try { spin = app.findRecordById("roulette_spins", e.request.pathValue("id")); }
    catch (_) { throw new NotFoundError("Tirada desconocida"); }
    const member = app.findRecordById("members", spin.getString("member"));
    if (member.getString("user") !== e.auth.id) throw new NotFoundError("Tirada desconocida");
    // Una petición repetida tras perder la conexión devuelve el mismo premio.
    result = JSON.parse(String(spin.get("result") || "null"));
    if (!result) {
      const room = app.findRecordById("rooms", spin.getString("room"));
      result = resolveSpin(app, room, member, spin, createEdit, lastSummary);
    }
  });
  return e.json(200, result);
}, $apis.requireAuth());
