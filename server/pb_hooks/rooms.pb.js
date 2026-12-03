/// <reference path="../pb_data/types.d.ts" />
// Rutas de administración de la sala.

routerAdd("POST", "/api/lockemon/rooms/{id}/rules", (e) => {
  const { resolveRules } = require(`${__hooks}/lib/rules.js`);
  const { isFinished } = require(`${__hooks}/lib/ending.js`);
  const body = e.requestInfo().body || {};
  let rules;
  e.app.runInTransaction((tx) => {
    let room;
    try { room = tx.findRecordById("rooms", e.request.pathValue("id")); } catch (_) { throw new NotFoundError("Sala desconocida"); }
    if (!room.getStringSlice("admins").includes(e.auth.id)) throw new ForbiddenError("Solo el admin cambia el reglamento");
    const stored = JSON.parse(String(room.get("rules") || "null"));
    const previous = stored || resolveRules({});
    rules = resolveRules(body, stored);
    const resetLives = !isFinished(room) &&
      (previous.lives.mode !== rules.lives.mode || previous.lives.count !== rules.lives.count);
    room.set("rules", rules);
    if (resetLives) room.set("group_lives", rules.lives.mode === "group" ? rules.lives.count : null);
    tx.save(room);
    if (resetLives) {
      tx.findRecordsByFilter("members", "room = {:r} && eliminated = false", "", 0, 0, { r: room.id }).forEach((m) => {
        m.set("lives", rules.lives.mode === "player" ? rules.lives.count : null);
        tx.save(m);
      });
    }
  });
  return e.json(200, { rules: rules });
}, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/rooms/{id}/close", (e) => {
  const { finishRoom, isFinished } = require(`${__hooks}/lib/ending.js`);
  let room;
  try { room = e.app.findRecordById("rooms", e.request.pathValue("id")); } catch (_) { throw new NotFoundError("Sala desconocida"); }
  if (room.getStringSlice("admins").indexOf(e.auth.id) < 0) throw new ForbiddenError("Solo el admin cierra el locke");
  if (isFinished(room)) throw new ApiError(409, "El locke ya ha terminado");
  e.app.runInTransaction((tx) => finishRoom(tx, tx.findRecordById("rooms", room.id), null, "admin"));
  return e.json(200, { ok: true });
}, $apis.requireAuth());
