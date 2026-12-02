/// <reference path="../pb_data/types.d.ts" />
// Crear sala y unirse por codigo. rooms/members/events solo los escriben los hooks.

// Los handlers no comparten ambito: el codigo comun va en lib/ y se carga con require.

routerAdd("POST", "/api/lockemon/rooms", (e) => {
  const { addMember } = require(`${__hooks}/lib/members.js`);
  const { resolveRules } = require(`${__hooks}/lib/rules.js`);
  const body = e.requestInfo().body || {};
  const rules = resolveRules(body.rules);
  const name = typeof body.name === "string" ? body.name.trim() : "";
  const sha1 = typeof body.rom_sha1 === "string" ? body.rom_sha1 : "";
  if (name.length < 1 || name.length > 40) throw new BadRequestError("name: 1-40 caracteres");
  if (!/^[0-9a-fA-F]{40}$/.test(sha1)) throw new BadRequestError("rom_sha1: 40 caracteres hexadecimales");
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let out;
  e.app.runInTransaction((tx) => {
    let code;
    do {
      code = $security.randomStringWithAlphabet(6, alphabet);
      try { tx.findFirstRecordByData("rooms", "invite_code", code); code = null; } catch (_) { /* libre */ }
    } while (!code);
    const room = new Record(tx.findCollectionByNameOrId("rooms"));
    room.set("name", name);
    room.set("game", "emerald-es");
    room.set("rom_sha1", sha1.toLowerCase());
    room.set("invite_code", code);
    room.set("owner", e.auth.id);
    room.set("admins", [e.auth.id]);
    room.set("graveyard_box", 14);
    room.set("rules", rules);
    room.set("status", "playing");
    if (rules.lives.mode === "group") room.set("group_lives", rules.lives.count);
    tx.save(room);
    const member = addMember(tx, room, e.auth.id);
    out = { room: room.id, member: member.id, invite_code: code };
  });
  return e.json(200, out);
}, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/join", (e) => {
  const { addMember } = require(`${__hooks}/lib/members.js`);
  const body = e.requestInfo().body || {};
  const code = typeof body.invite_code === "string" ? body.invite_code.trim().toUpperCase() : "";
  let room;
  try {
    room = e.app.findFirstRecordByData("rooms", "invite_code", code);
  } catch (_) {
    throw new NotFoundError("Codigo de sala desconocido");
  }
  let out;
  e.app.runInTransaction((tx) => {
    out = { room: room.id, member: addMember(tx, room, e.auth.id).id };
  });
  return e.json(200, out);
}, $apis.requireAuth());
