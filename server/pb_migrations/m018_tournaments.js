/// <reference path="../pb_data/types.d.ts" />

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

  save("tournaments", [
    relation("room", "rooms", true, true),
    { type: "text", name: "name", required: true, max: 80 },
    select("format", ["libre", "level_cap", "no_legendaries"]),
    select("status", ["open", "playing", "finished"]),
    integer("size", 0),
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
  ], ["CREATE UNIQUE INDEX idx_tournament_match ON tournament_matches (tournament, round, slot)"]);
}, (app) => {
  for (const name of ["tournament_matches", "tournament_entries", "tournaments"]) {
    app.delete(app.findCollectionByNameOrId(name));
  }
});
