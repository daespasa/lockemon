/// <reference path="../pb_data/types.d.ts" />
const REACTION_RATE = { label: "POST /api/lockemon/events/", maxRequests: 40, duration: 10, audience: "" };

migrate((app) => {
  const memberRule = "@request.auth.id != '' && room.members_via_room.user ?= @request.auth.id";
  app.save(new Collection({
    type: "base",
    name: "event_reactions",
    fields: [
      ...[[ "event", "events" ], [ "room", "rooms" ], [ "user", "users" ]].map(([name, collection]) => ({
        type: "relation", name, required: true, maxSelect: 1, cascadeDelete: true,
        collectionId: app.findCollectionByNameOrId(collection).id,
      })),
      { type: "select", name: "kind", required: true, maxSelect: 1, values: ["f", "cheer", "fire", "wow"] },
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_event_reaction ON event_reactions (event, user, kind)",
      "CREATE INDEX idx_event_reaction_room ON event_reactions (room)",
    ],
    listRule: memberRule,
    viewRule: memberRule,
  }));
  const settings = app.settings();
  settings.rateLimits.rules = [...settings.rateLimits.rules, REACTION_RATE];
  app.save(settings);
}, (app) => {
  const settings = app.settings();
  settings.rateLimits.rules = settings.rateLimits.rules.filter((rule) => rule.label !== REACTION_RATE.label);
  app.save(settings);
  app.delete(app.findCollectionByNameOrId("event_reactions"));
});
