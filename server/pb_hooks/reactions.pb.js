/// <reference path="../pb_data/types.d.ts" />
routerAdd("POST", "/api/lockemon/events/{id}/react", (e) => {
  const { kind, active } = e.requestInfo().body;
  if (!["f", "cheer", "fire", "wow"].includes(kind) || typeof active !== "boolean") {
    throw new BadRequestError("Indica la reacción y si debe quedar activa");
  }
  e.app.runInTransaction((app) => {
    const eventId = e.request.pathValue("id");
    const event = app.findRecordsByFilter("events", "id = {:id}", "", 1, 0, { id: eventId })[0];
    if (!event) throw new NotFoundError("Evento desconocido");
    const room = event.getString("room");
    const user = e.auth.id;
    const membership = app.findRecordsByFilter("members", "room = {:room} && user = {:user}", "", 1, 0, { room, user });
    if (!membership.length) throw new ForbiddenError("Solo los miembros pueden reaccionar");
    if (!["badge", "death", "capture"].includes(event.getString("kind"))) {
      throw new BadRequestError("Este evento no admite reacciones");
    }
    const existing = app.findRecordsByFilter("event_reactions",
      "event = {:eventId} && user = {:user} && kind = {:kind}", "", 1, 0, { eventId, user, kind })[0];
    if (active && !existing) {
      const row = new Record(app.findCollectionByNameOrId("event_reactions"));
      row.set("event", eventId);
      row.set("room", room);
      row.set("user", user);
      row.set("kind", kind);
      app.save(row);
    } else if (!active && existing) {
      app.delete(existing);
    }
  });
  return e.json(200, { active });
}, $apis.requireAuth());
