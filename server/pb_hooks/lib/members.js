// Crea el miembro (con su evento `joined`) en la sala; devuelve el existente si ya estaba.
const addMember = (app, room, userId) => {
  if (room.getString("mode") === "solo" && room.getString("owner") !== userId) {
    throw new ForbiddenError("El reto individual solo admite a su propietario");
  }
  try {
    return app.findFirstRecordByFilter("members", "room = {:r} && user = {:u}", { r: room.id, u: userId });
  } catch (_) { /* no existe: se crea */ }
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

module.exports = { addMember };
