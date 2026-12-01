/// <reference path="../pb_data/types.d.ts" />
// Colecciones de Lockemon. Lectura solo para miembros de la sala; las
// escrituras de rooms/members/events las hacen los hooks (Task 9).
const ME = "@request.auth.id";
// Pertenezco a la sala `r` (expresion que da el id de la sala).
const inRoom = (r) =>
  `@collection.members:me.room ?= ${r} && @collection.members:me.user ?= ${ME}`;

migrate((app) => {
  // users: name y color; el correo queda oculto (emailVisibility false).
  const users = app.findCollectionByNameOrId("users");
  if (!users.fields.getByName("name")) users.fields.add(new TextField({ name: "name", max: 50 }));
  users.fields.add(new TextField({ name: "color", pattern: "^#[0-9a-fA-F]{6}$" }));
  app.save(users);

  const rooms = new Collection({
    type: "base",
    name: "rooms",
    fields: [
      { type: "text", name: "name", required: true, max: 50 },
      { type: "select", name: "game", required: true, maxSelect: 1, values: ["emerald-es"] },
      { type: "text", name: "rom_sha1", required: true, min: 40, max: 40 },
      { type: "text", name: "invite_code", required: true, min: 6, max: 6 },
      { type: "relation", name: "owner", required: true, maxSelect: 1, collectionId: users.id },
      { type: "relation", name: "admins", maxSelect: 20, collectionId: users.id },
      { type: "number", name: "graveyard_box", onlyInt: true, min: 1, max: 14 },
    ],
    indexes: ["CREATE UNIQUE INDEX idx_rooms_invite ON rooms (invite_code)"],
  });
  app.save(rooms);

  const members = new Collection({
    type: "base",
    name: "members",
    fields: [
      { type: "relation", name: "room", required: true, maxSelect: 1, cascadeDelete: true, collectionId: rooms.id },
      { type: "relation", name: "user", required: true, maxSelect: 1, cascadeDelete: true, collectionId: users.id },
      { type: "select", name: "emulator_mode", required: true, maxSelect: 1, values: ["integrated", "external"] },
      { type: "json", name: "dead_pids", maxSize: 100000 },
      { type: "number", name: "badges", onlyInt: true, min: 0, max: 8 },
    ],
    indexes: ["CREATE UNIQUE INDEX idx_members_room_user ON members (room, user)"],
  });
  app.save(members);

  const snapshots = new Collection({
    type: "base",
    name: "snapshots",
    fields: [
      { type: "relation", name: "member", required: true, maxSelect: 1, cascadeDelete: true, collectionId: members.id },
      { type: "json", name: "summary", maxSize: 1000000 },
      { type: "file", name: "sav", maxSelect: 1, protected: true, maxSize: 262144 },
      { type: "autodate", name: "created", onCreate: true },
    ],
    indexes: ["CREATE INDEX idx_snapshots_member ON snapshots (member, created)"],
  });
  app.save(snapshots);

  const events = new Collection({
    type: "base",
    name: "events",
    fields: [
      { type: "relation", name: "room", required: true, maxSelect: 1, cascadeDelete: true, collectionId: rooms.id },
      { type: "relation", name: "member", required: true, maxSelect: 1, cascadeDelete: true, collectionId: members.id },
      { type: "select", name: "kind", required: true, maxSelect: 1, values: ["badge", "death", "capture", "joined"] },
      { type: "json", name: "payload", maxSize: 100000 },
      { type: "autodate", name: "created", onCreate: true },
    ],
    indexes: ["CREATE INDEX idx_events_room ON events (room, created)"],
  });
  app.save(events);

  // Reglas (null = solo superusuario/hooks). Se fijan al final: referencian colecciones ya creadas.
  rooms.listRule = rooms.viewRule = inRoom("id");
  app.save(rooms);

  members.listRule = members.viewRule = inRoom("room");
  members.updateRule =
    `user = ${ME} && @request.body.room:isset = false && @request.body.user:isset = false && @request.body.badges:isset = false && @request.body.dead_pids:isset = false`;
  app.save(members);

  snapshots.listRule = snapshots.viewRule = inRoom("member.room");
  snapshots.createRule =
    `@collection.members:own.id ?= @request.body.member && @collection.members:own.user ?= ${ME}`;
  app.save(snapshots);

  events.listRule = events.viewRule = inRoom("room");
  app.save(events);

  // Se ve a uno mismo y a quien comparte sala.
  const shared =
    "@collection.members:a.user ?= id && @collection.members:a.room ?= @collection.members:me.room" +
    ` && @collection.members:me.user ?= ${ME}`;
  users.listRule = users.viewRule = `id = ${ME} || (${shared})`;
  users.updateRule = users.deleteRule = `id = ${ME}`;
  users.createRule = "";
  app.save(users);
}, (app) => {
  for (const n of ["events", "snapshots", "members", "rooms"]) app.delete(app.findCollectionByNameOrId(n));
  const users = app.findCollectionByNameOrId("users");
  users.fields.removeByName("color");
  app.save(users);
});
