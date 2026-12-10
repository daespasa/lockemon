/// <reference path="../pb_data/types.d.ts" />

const TOURNAMENT_RATE = { label: "POST /api/lockemon/tournaments/", maxRequests: 180, duration: 60, audience: "" };
const TOURNAMENT_KINDS = ["duel_win", "tournament_end"];

migrate((app) => {
  const membersOnly = "@request.auth.id != '' && room.members_via_room.user ?= @request.auth.id";
  const relation = (name, collection, required = true, cascadeDelete = false) => ({
    type: "relation", name, required, maxSelect: 1, cascadeDelete,
    collectionId: app.findCollectionByNameOrId(collection).id,
  });
  const select = (name, values) => ({ type: "select", name, required: true, maxSelect: 1, values });
  const integer = (name, min) => ({ type: "number", name, min, onlyInt: true });
  const save = (name, fields, indexes) => app.save(new Collection({
    type: "base", name, fields, indexes, listRule: membersOnly, viewRule: membersOnly,
  }));

  const events = app.findCollectionByNameOrId("events");
  const kind = events.fields.getByName("kind");
  kind.values = [...kind.values, ...TOURNAMENT_KINDS];
  app.save(events);

  save("tournaments", [
    relation("room", "rooms", true, true),
    { type: "text", name: "name", required: true, max: 80 },
    select("format", ["libre", "level_cap", "no_legendaries"]),
    select("status", ["open", "playing", "finished"]),
    integer("size", 0),
    integer("level_cap", 0),
    { type: "autodate", name: "created", onCreate: true },
    relation("winner", "users", false),
    relation("created_by", "users"),
  ], ["CREATE INDEX idx_tournaments_room ON tournaments (room)"]);

  save("tournament_entries", [
    relation("room", "rooms", true, true),
    relation("tournament", "tournaments", true, true),
    relation("user", "users", true, true),
  ], ["CREATE UNIQUE INDEX idx_tournament_entry ON tournament_entries (tournament, user)"]);

  save("tournament_matches", [
    relation("room", "rooms", true, true),
    relation("tournament", "tournaments", true, true),
    integer("round", 1),
    integer("slot", 0),
    relation("player_a", "users", false),
    relation("player_b", "users", false),
    relation("winner", "users", false),
    relation("reported_by", "users", false),
    select("status", ["pending", "reported", "confirmed"]),
    { type: "bool", name: "native" },
  ], ["CREATE UNIQUE INDEX idx_tournament_match ON tournament_matches (tournament, round, slot)"]);
  const settings = app.settings();
  settings.rateLimits.rules = [...settings.rateLimits.rules, TOURNAMENT_RATE];
  app.save(settings);

  app.save(new Collection({
    type: "base",
    name: "tournament_battles",
    fields: [
      relation("match", "tournament_matches", true, true),
      { type: "json", name: "state", required: true, maxSize: 200000 },
    ],
    indexes: ["CREATE UNIQUE INDEX idx_tournament_battle ON tournament_battles (match)"],
  }));
}, (app) => {
  const settings = app.settings();
  settings.rateLimits.rules = settings.rateLimits.rules.filter((rule) => rule.label !== TOURNAMENT_RATE.label);
  app.save(settings);
  const events = app.findCollectionByNameOrId("events");
  const kind = events.fields.getByName("kind");
  for (const event of app.findRecordsByFilter("events", "kind = 'duel_win' || kind = 'tournament_end'", "", 0, 0)) {
    app.delete(event);
  }
  kind.values = kind.values.filter((value) => !TOURNAMENT_KINDS.includes(value));
  app.save(events);
  for (const name of ["tournament_battles", "tournament_matches", "tournament_entries", "tournaments"]) {
    app.delete(app.findCollectionByNameOrId(name));
  }
});
