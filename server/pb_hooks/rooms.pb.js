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
    rules = resolveRules(body, previous);
    if (rules.randomizer && !["emerald-es", "BPES"].includes(room.getString("game"))) {
      throw new BadRequestError("El randomizador admite Esmeralda en español");
    }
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
  e.app.runInTransaction((tx) => finishRoom(tx, tx.findRecordById("rooms", room.id), null, "admin", e.auth.id));
  return e.json(200, { ok: true });
}, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/rooms/{id}/identity", (e) => {
  const { roomIdentity } = require(`${__hooks}/lib/room_identity.js`);
  const { name, emblem } = roomIdentity(e.requestInfo().body || {});
  e.app.runInTransaction((tx) => {
    let room;
    try { room = tx.findRecordById("rooms", e.request.pathValue("id")); } catch (_) { throw new NotFoundError("Sala desconocida"); }
    if (room.getString("owner") !== e.auth.id) throw new ForbiddenError("Solo el propietario cambia la identidad");
    room.set("name", name);
    room.set("emblem", emblem);
    tx.save(room);
  });
  return e.json(200, { name, emblem });
}, $apis.requireAuth());

routerAdd("GET", "/api/lockemon/world", (e) => {
  const after = e.request.url.query().get("after");
  const limit = 12;
  const rooms = e.app.findRecordsByFilter("rooms", "mode = 'public' && status = 'playing' && id > {:after}",
    "id", limit + 1, 0, { after });
  const page = rooms.slice(0, limit);
  return e.json(200, {
    rooms: page.map((room) => ({ id: room.id, name: room.getString("name"), emblem: room.getString("emblem") })),
    next: rooms.length > limit ? page[limit - 1].id : null,
  });
}, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/rooms/{id}/members/{memberId}/reset-baseline", (e) =>
  require(`${__hooks}/lib/member_actions.js`).memberAction(e, "reset"), $apis.requireAuth());
routerAdd("POST", "/api/lockemon/rooms/{id}/admins", (e) =>
  require(`${__hooks}/lib/member_actions.js`).memberAction(e, "admins"), $apis.requireAuth());
routerAdd("POST", "/api/lockemon/rooms/{id}/kick", (e) =>
  require(`${__hooks}/lib/member_actions.js`).memberAction(e, "kick"), $apis.requireAuth());
routerAdd("POST", "/api/lockemon/rooms/{id}/leave", (e) =>
  require(`${__hooks}/lib/member_actions.js`).memberAction(e, "leave"), $apis.requireAuth());
