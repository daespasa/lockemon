/// <reference path="../pb_data/types.d.ts" />
// Reglamento de la sala y final del locke. Solo los hooks escriben estos campos: el jugador no puede
// tocar sus vidas, su eliminación ni su Salón de la Fama. locke_history guarda una fila por jugador
// y locke terminado (base de la tarjeta de entrenador y del Locke Wrapped).
const LOCKED = ["lives", "eliminated", "hall_of_fame", "usage"];

migrate((app) => {
  const rooms = app.findCollectionByNameOrId("rooms");
  rooms.fields.add(new JSONField({ name: "rules" }));
  rooms.fields.add(new TextField({ name: "status" }));
  rooms.fields.add(new JSONField({ name: "result" }));
  rooms.fields.add(new DateField({ name: "finished" }));
  rooms.fields.add(new NumberField({ name: "group_lives", onlyInt: true }));
  app.save(rooms);

  const members = app.findCollectionByNameOrId("members");
  members.fields.add(new NumberField({ name: "lives", onlyInt: true }));
  members.fields.add(new BoolField({ name: "eliminated" }));
  members.fields.add(new BoolField({ name: "hall_of_fame" }));
  members.fields.add(new JSONField({ name: "usage" }));
  members.updateRule += LOCKED.map((f) => ` && @request.body.${f}:isset = false`).join("");
  app.save(members);

  const users = app.findCollectionByNameOrId("users");
  const history = new Collection({
    type: "base",
    name: "locke_history",
    fields: [
      { type: "relation", name: "user", required: true, maxSelect: 1, cascadeDelete: true, collectionId: users.id },
      { type: "relation", name: "room", required: true, maxSelect: 1, cascadeDelete: true, collectionId: rooms.id },
      { type: "relation", name: "member", maxSelect: 1, collectionId: members.id },
      { type: "number", name: "place", onlyInt: true },
      { type: "bool", name: "winner" },
      { type: "number", name: "badges", onlyInt: true },
      { type: "number", name: "deaths", onlyInt: true },
      { type: "number", name: "captures", onlyInt: true },
      { type: "number", name: "play_seconds", onlyInt: true },
      { type: "json", name: "team" },
      { type: "json", name: "usage" },
      { type: "text", name: "rules_preset" },
      { type: "date", name: "finished" },
    ],
    listRule: "@request.auth.id != \"\"",
    viewRule: "@request.auth.id != \"\"",
  });
  app.save(history);
}, (app) => {
  app.delete(app.findCollectionByNameOrId("locke_history"));
  const members = app.findCollectionByNameOrId("members");
  ["lives", "eliminated", "hall_of_fame", "usage"].forEach((f) => members.fields.removeByName(f));
  LOCKED.forEach((f) => { members.updateRule = members.updateRule.replace(` && @request.body.${f}:isset = false`, ""); });
  app.save(members);
  const rooms = app.findCollectionByNameOrId("rooms");
  ["rules", "status", "result", "finished", "group_lives"].forEach((f) => rooms.fields.removeByName(f));
  app.save(rooms);
});
