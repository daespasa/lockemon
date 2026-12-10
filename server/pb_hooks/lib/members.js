const findMembership = (app, roomId, userId) =>
  app.findRecordsByFilter("members", "room = {:r} && user = {:u}", "", 1, 0,
    { r: roomId, u: userId })[0];

const findRoomMember = (app, roomId, memberId) => {
  if (typeof memberId !== "string" || !/^[a-z0-9]{15}$/.test(memberId)) {
    throw new BadRequestError("Entrenador no válido");
  }
  return app.findRecordsByFilter("members", "room = {:r} && id = {:m}", "", 1, 0,
    { r: roomId, m: memberId })[0];
};

// Las relaciones de snapshots y eventos son en cascada; locke_history conserva
// su fila por usuario y sala y pierde solo la referencia opcional al miembro.
const removeMember = (app, room, member) => {
  const user = member.getString("user");
  room.set("admins", room.getStringSlice("admins").filter((id) => id !== user));
  app.save(room);
  app.delete(member);
};

// Crea el miembro (con su evento `joined`) en la sala; devuelve el existente si ya estaba.
const addMember = (app, room, userId) => {
  if (room.getString("mode") === "solo" && room.getString("owner") !== userId) {
    throw new ForbiddenError("El reto individual solo admite a su propietario");
  }
  const existing = findMembership(app, room.id, userId);
  if (existing) return existing;
  const member = new Record(app.findCollectionByNameOrId("members"));
  member.set("room", room.id);
  member.set("user", userId);
  member.set("emulator_mode", "integrated");
  member.set("dead_pids", []);
  member.set("badges", 0);
  const rules = room.get("rules");
  const lives = rules == null ? null : JSON.parse(String(rules)).lives;
  if (lives && lives.mode === "player") member.set("lives", lives.count);
  app.save(member);
  const ev = new Record(app.findCollectionByNameOrId("events"));
  ev.set("room", room.id);
  ev.set("member", member.id);
  ev.set("kind", "joined");
  ev.set("payload", {});
  app.save(ev);
  return member;
};

module.exports = { addMember, findMembership, findRoomMember, removeMember };
