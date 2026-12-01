/// <reference path="../pb_data/types.d.ts" />
// Crear sala y unirse por codigo. rooms/members/events solo los escriben los hooks.

// Los handlers no comparten ambito: cada uno lleva lo que usa.

routerAdd("POST", "/api/lockemon/rooms", (e) => {
  // Crea el miembro (con su evento `joined`) en la sala; devuelve el existente si ya estaba.
  const addMember = (app, room, userId) => {
    try {
      return app.findFirstRecordByFilter("members", "room = {:r} && user = {:u}", { r: room.id, u: userId });
    } catch (_) { /* no existe: se crea */ }
    const member = new Record(app.findCollectionByNameOrId("members"));
    member.set("room", room.id);
    member.set("user", userId);
    member.set("emulator_mode", "integrated");
    member.set("dead_pids", []);
    member.set("badges", 0);
    app.save(member);
    const ev = new Record(app.findCollectionByNameOrId("events"));
    ev.set("room", room.id);
    ev.set("member", member.id);
    ev.set("kind", "joined");
    ev.set("payload", {});
    app.save(ev);
    return member;
  };
  const body = e.requestInfo().body || {};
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
    tx.save(room);
    const member = addMember(tx, room, e.auth.id);
    out = { room: room.id, member: member.id, invite_code: code };
  });
  return e.json(200, out);
}, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/join", (e) => {
  // Crea el miembro (con su evento `joined`) en la sala; devuelve el existente si ya estaba.
  const addMember = (app, room, userId) => {
    try {
      return app.findFirstRecordByFilter("members", "room = {:r} && user = {:u}", { r: room.id, u: userId });
    } catch (_) { /* no existe: se crea */ }
    const member = new Record(app.findCollectionByNameOrId("members"));
    member.set("room", room.id);
    member.set("user", userId);
    member.set("emulator_mode", "integrated");
    member.set("dead_pids", []);
    member.set("badges", 0);
    app.save(member);
    const ev = new Record(app.findCollectionByNameOrId("events"));
    ev.set("room", room.id);
    ev.set("member", member.id);
    ev.set("kind", "joined");
    ev.set("payload", {});
    app.save(ev);
    return member;
  };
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
