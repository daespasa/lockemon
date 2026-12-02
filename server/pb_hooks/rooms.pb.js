/// <reference path="../pb_data/types.d.ts" />
// Rutas de admin de la sala: cambiar el reglamento antes de empezar y cerrar el locke.

routerAdd("POST", "/api/lockemon/rooms/{id}/rules", (e) => {
  const { resolveRules } = require(`${__hooks}/lib/rules.js`);
  const { isFinished } = require(`${__hooks}/lib/ending.js`);
  let room;
  try { room = e.app.findRecordById("rooms", e.request.pathValue("id")); } catch (_) { throw new NotFoundError("Sala desconocida"); }
  if (room.getStringSlice("admins").indexOf(e.auth.id) < 0) throw new ForbiddenError("Solo el admin cambia el reglamento");
  if (isFinished(room)) throw new ApiError(409, "El locke ya ha terminado");
  const started = e.app.findRecordsByFilter("events", "room = {:r} && (kind = 'badge' || kind = 'capture' || kind = 'death')", "", 1, 0, { r: room.id });
  if (started.length) throw new ApiError(409, "El locke ya ha empezado");
  const rules = resolveRules(e.requestInfo().body || {});
  e.app.runInTransaction((tx) => {
    room.set("rules", rules);
    room.set("group_lives", rules.lives.mode === "group" ? rules.lives.count : null);
    tx.save(room);
    tx.findRecordsByFilter("members", "room = {:r}", "", 0, 0, { r: room.id }).forEach((m) => {
      m.set("lives", rules.lives.mode === "player" ? rules.lives.count : null);
      tx.save(m);
    });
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
