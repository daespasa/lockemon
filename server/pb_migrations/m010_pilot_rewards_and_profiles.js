/// <reference path="../pb_data/types.d.ts" />
const PROFILE_FIELDS = ["trainer_avatar", "trainer_banner", "trainer_title"];
const MEMBER_FIELDS = ["pokedollars", "full_box", "rewarded_badges", "move_usage"];
const EVENT_KINDS = ["roulette"];

migrate((app) => {
  const members = app.findCollectionByNameOrId("members");
  members.fields.add(new NumberField({ name: "pokedollars", onlyInt: true, min: 0 }));
  members.fields.add(new BoolField({ name: "full_box" }));
  members.fields.add(new JSONField({ name: "rewarded_badges", maxSize: 64 }));
  members.fields.add(new JSONField({ name: "move_usage" }));
  members.updateRule += MEMBER_FIELDS.map((f) => ` && @request.body.${f}:isset = false`).join("");
  app.save(members);

  const users = app.findCollectionByNameOrId("users");
  PROFILE_FIELDS.forEach((name) => users.fields.add(new TextField({ name, max: 40, pattern: "^[a-z0-9-]+$" })));
  app.save(users);

  const history = app.findCollectionByNameOrId("locke_history");
  history.fields.add(new JSONField({ name: "move_usage" }));
  app.save(history);

  const events = app.findCollectionByNameOrId("events");
  events.fields.getByName("kind").values = events.fields.getByName("kind").values.concat(EVENT_KINDS);
  app.save(events);

  const rooms = app.findCollectionByNameOrId("rooms");
  app.save(new Collection({
    type: "base",
    name: "roulette_spins",
    fields: [
      { type: "relation", name: "room", collectionId: rooms.id, required: true, cascadeDelete: true, maxSelect: 1 },
      { type: "relation", name: "member", collectionId: members.id, required: true, cascadeDelete: true, maxSelect: 1 },
      { type: "number", name: "badge", required: true, onlyInt: true, min: 1, max: 8 },
      { type: "json", name: "options", required: true },
      { type: "bool", name: "no_legendaries" },
      { type: "json", name: "result" },
    ],
    indexes: ["CREATE UNIQUE INDEX idx_roulette_member_badge ON roulette_spins (member, badge)"],
    listRule: "member.user = @request.auth.id",
    viewRule: "member.user = @request.auth.id",
  }));
}, (app) => {
  app.delete(app.findCollectionByNameOrId("roulette_spins"));
  const events = app.findCollectionByNameOrId("events");
  const kind = events.fields.getByName("kind");
  kind.values = kind.values.filter((k) => !EVENT_KINDS.includes(k));
  app.save(events);
  const users = app.findCollectionByNameOrId("users");
  PROFILE_FIELDS.forEach((name) => users.fields.removeByName(name));
  app.save(users);
  const history = app.findCollectionByNameOrId("locke_history");
  history.fields.removeByName("move_usage");
  app.save(history);
  const members = app.findCollectionByNameOrId("members");
  MEMBER_FIELDS.forEach((f) => {
    members.fields.removeByName(f);
    members.updateRule = members.updateRule.replace(` && @request.body.${f}:isset = false`, "");
  });
  app.save(members);
});
