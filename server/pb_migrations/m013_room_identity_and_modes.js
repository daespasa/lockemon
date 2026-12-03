/// <reference path="../pb_data/types.d.ts" />

const ROOM_RATES = [
  { label: "POST /api/lockemon/rooms/create", maxRequests: 60, duration: 60, audience: "" },
  { label: "GET /api/lockemon/world", maxRequests: 120, duration: 60, audience: "" },
  { label: "POST /api/lockemon/world/", maxRequests: 15, duration: 10, audience: "" },
];

migrate((app) => {
  const rooms = app.findCollectionByNameOrId("rooms");
  rooms.fields.add(new SelectField({ name: "mode", maxSelect: 1, values: ["private", "public", "solo"] }));
  rooms.fields.add(new SelectField({ name: "emblem", maxSelect: 1, values: ["leaf", "flame", "wave", "star"] }));
  rooms.fields.getByName("invite_code").required = false;
  rooms.removeIndex("idx_rooms_invite");
  rooms.addIndex("idx_rooms_invite", true, "invite_code", "invite_code <> ''");
  rooms.addIndex("idx_rooms_world", false, "mode, status, id", "");
  app.save(rooms);

  const settings = app.settings();
  settings.rateLimits.rules = settings.rateLimits.rules.concat(ROOM_RATES);
  app.save(settings);
}, (app) => {
  const rooms = app.findCollectionByNameOrId("rooms");
  for (const room of app.findRecordsByFilter("rooms", "invite_code = ''", "", 0, 0)) {
    let code;
    do {
      code = $security.randomStringWithAlphabet(6, "ABCDEFGHJKLMNPQRSTUVWXYZ23456789");
    } while (app.findRecordsByFilter("rooms", "invite_code = {:code}", "", 1, 0, { code }).length);
    room.set("invite_code", code);
    app.save(room);
  }
  rooms.fields.getByName("invite_code").required = true;
  rooms.fields.removeByName("mode");
  rooms.fields.removeByName("emblem");
  rooms.removeIndex("idx_rooms_world");
  rooms.removeIndex("idx_rooms_invite");
  rooms.addIndex("idx_rooms_invite", true, "invite_code", "");
  app.save(rooms);

  const settings = app.settings();
  settings.rateLimits.rules = settings.rateLimits.rules.filter((rule) =>
    !ROOM_RATES.some((removed) => removed.label === rule.label));
  app.save(settings);
});
