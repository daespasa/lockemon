/// <reference path="../pb_data/types.d.ts" />
// Crear sala y unirse por código o desde el mundo. rooms/members/events solo los escriben los hooks.

// Los handlers no comparten ambito: el codigo comun va en lib/ y se carga con require.

const createRoom = (e) => {
  const { addMember } = require(`${__hooks}/lib/members.js`);
  const { resolveRules } = require(`${__hooks}/lib/rules.js`);
  const { roomIdentity } = require(`${__hooks}/lib/room_identity.js`);
  const body = e.requestInfo().body || {};
  const { name, emblem } = roomIdentity(body);
  const mode = body.mode === undefined ? "private" : body.mode;
  if (!["private", "public", "solo"].includes(mode)) throw new BadRequestError("mode: valor desconocido");
  const rules = resolveRules(body.rules);
  const { requireProfile } = require(`${__hooks}/lib/save_progress.js`);
  const game = body.game === undefined ? "emerald-es" : body.game;
  if (typeof game !== "string") throw new BadRequestError("Juego de Pokémon no admitido");
  const profile = requireProfile(game);
  if (rules.randomizer && !["emerald-es", "BPES"].includes(game)) {
    throw new BadRequestError("El randomizador admite Esmeralda en español");
  }
  const sha1 = typeof body.rom_sha1 === "string" ? body.rom_sha1 : "";
  if (!/^[0-9a-fA-F]{40}$/.test(sha1)) throw new BadRequestError("rom_sha1: 40 caracteres hexadecimales");
  if (rules.randomizer && sha1.toLowerCase() === "fe1558a3dcb0360ab558969e09b690888b846dd9") {
    throw new BadRequestError("La sala randomizada necesita el hash de la ROM generada.");
  }
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let out;
  e.app.runInTransaction((tx) => {
    let code = "";
    if (mode === "private") {
      do {
        code = $security.randomStringWithAlphabet(6, alphabet);
      } while (tx.findRecordsByFilter("rooms", "invite_code = {:code}", "", 1, 0, { code }).length);
    }
    const room = new Record(tx.findCollectionByNameOrId("rooms"));
    room.set("name", name);
    room.set("emblem", emblem);
    room.set("mode", mode);
    room.set("game", game);
    room.set("rom_sha1", sha1.toLowerCase());
    room.set("invite_code", code);
    room.set("owner", e.auth.id);
    room.set("admins", [e.auth.id]);
    room.set("graveyard_box", profile.maxBoxes);
    room.set("rules", rules);
    room.set("status", "playing");
    if (rules.lives.mode === "group") room.set("group_lives", rules.lives.count);
    tx.save(room);
    const member = addMember(tx, room, e.auth.id);
    out = { room: room.id, member: member.id, invite_code: code };
  });
  return e.json(200, out);
};
routerAdd("POST", "/api/lockemon/rooms", createRoom, $apis.requireAuth());
routerAdd("POST", "/api/lockemon/rooms/create", createRoom, $apis.requireAuth());
routerAdd("POST", "/api/lockemon/rooms/gen3", createRoom, $apis.requireAuth());
routerAdd("POST", "/api/lockemon/rooms/nds", createRoom, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/join", (e) => {
  const { addMember } = require(`${__hooks}/lib/members.js`);
  const body = e.requestInfo().body || {};
  const code = typeof body.invite_code === "string" ? body.invite_code.trim().toUpperCase() : "";
  if (code.length !== 6) throw new NotFoundError("Codigo de sala desconocido");
  const { checkJoinCapability } = require(`${__hooks}/lib/save_progress.js`);
  let out;
  e.app.runInTransaction((tx) => {
    const rooms = tx.findRecordsByFilter("rooms",
      "invite_code = {:code} && (mode = 'private' || mode = '')", "", 1, 0, { code });
    if (!rooms.length) throw new NotFoundError("Codigo de sala desconocido");
    const room = rooms[0];
    checkJoinCapability(room.getString("game"), e.requestInfo().body || {});
    out = { room: room.id, member: addMember(tx, room, e.auth.id).id };
  });
  return e.json(200, out);
}, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/world/{id}/join", (e) => {
  const { addMember } = require(`${__hooks}/lib/members.js`);
  const { checkJoinCapability } = require(`${__hooks}/lib/save_progress.js`);
  let out;
  e.app.runInTransaction((tx) => {
    const rooms = tx.findRecordsByFilter("rooms",
      "id = {:id} && mode = 'public' && status = 'playing'", "", 1, 0, { id: e.request.pathValue("id") });
    if (!rooms.length) throw new NotFoundError("Sala pública desconocida");
    const room = rooms[0];
    checkJoinCapability(room.getString("game"), e.requestInfo().body || {});
    out = { room: room.id, member: addMember(tx, room, e.auth.id).id };
  });
  return e.json(200, out);
}, $apis.requireAuth());
