function memberAction(e, action) {
  const { findMembership, findRoomMember, removeMember } = require("./members.js");
  const { finishRoom, isFinished } = require("./ending.js");
  const body = e.requestInfo().body || {};
  const user = e.auth.id;
  const roomId = e.request.pathValue("id");
  e.app.runInTransaction((tx) => {
    const room = tx.findRecordsByFilter("rooms", "id = {:id}", "", 1, 0, { id: roomId })[0];
    if (!room) {
      if (action === "leave") return;
      throw new NotFoundError("Sala desconocida");
    }
    const actor = findMembership(tx, roomId, user);
    const owner = room.getString("owner");
    const admins = room.getStringSlice("admins");
    if (action === "leave") {
      if (!actor) return;
      const others = tx.findRecordsByFilter("members", "room = {:r} && id != {:m}", "id", 0, 0,
        { r: roomId, m: actor.id });
      const successor = others.find((m) => admins.includes(m.getString("user")));
      if (others.length && admins.includes(user) && !successor) {
        throw new ApiError(409, "Nombra a otro administrador antes de salir de la sala.");
      }
      if (user === owner && successor) room.set("owner", successor.getString("user"));
      if (!others.length) {
        room.set("invite_code", "");
        if (!isFinished(room)) finishRoom(tx, room, null, "admin", user);
      }
      removeMember(tx, room, actor);
      return;
    }
    if (!actor || !admins.includes(user) || (action === "admins" && owner !== user)) {
      throw new ForbiddenError("No tienes permiso para gestionar a ese entrenador");
    }
    const member = findRoomMember(tx, roomId, action === "reset" ? e.request.pathValue("memberId") : body.member);
    if (!member) {
      if (action === "kick") return;
      throw new NotFoundError("Entrenador desconocido");
    }
    const target = member.getString("user");
    if (action === "reset") {
      member.set("reset_baseline", true);
      tx.save(member);
    } else if (action === "admins") {
      if (typeof body.admin !== "boolean") throw new BadRequestError("Indica si debe ser administrador");
      if (!body.admin && (target === owner || (admins.includes(target) && admins.length === 1))) {
        throw new ApiError(409, "La sala debe conservar a su propietario como administrador.");
      }
      room.set("admins", body.admin ? Array.from(new Set([...admins, target])) : admins.filter((id) => id !== target));
      tx.save(room);
    } else {
      if (target === owner) throw new ApiError(409, "No puedes expulsar al propietario de la sala.");
      if (target === user) throw new BadRequestError("Usa Salir de la sala para abandonar tu sala.");
      if (admins.includes(target) && user !== owner) throw new ForbiddenError("Solo el propietario puede expulsar a otro administrador");
      removeMember(tx, room, member);
    }
  });
  return e.json(200, { ok: true });
}

module.exports = { memberAction };
