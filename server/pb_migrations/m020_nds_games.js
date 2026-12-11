/// <reference path="../pb_data/types.d.ts" />

const NDS_GAME_CODES = ["ADA", "APA", "CPU", "IPK", "IPG", "IRB", "IRA", "IRE", "IRD"]
  .flatMap((title) => [..."DEFIJKOPS"].map((region) => title + region))
  .concat("boundless-b2");

function setNdsLimits(app, rooms, savSize, boxes, badges) {
  const snapshots = app.findCollectionByNameOrId("snapshots");
  const members = app.findCollectionByNameOrId("members");
  const spins = app.findCollectionByNameOrId("roulette_spins");
  snapshots.fields.getByName("sav").maxSize = savSize;
  rooms.fields.getByName("graveyard_box").max = boxes;
  members.fields.getByName("badges").max = badges;
  spins.fields.getByName("badge").max = badges;
  app.save(rooms);
  app.save(snapshots);
  app.save(members);
  app.save(spins);
}

migrate((app) => {
  const rooms = app.findCollectionByNameOrId("rooms");
  const field = rooms.fields.getByName("game");
  field.values = [...field.values, ...NDS_GAME_CODES];
  setNdsLimits(app, rooms, 1048576, 24, 16);
}, (app) => {
  const rooms = app.findCollectionByNameOrId("rooms");
  const field = rooms.fields.getByName("game");
  const legacy = field.values.filter((code) => !NDS_GAME_CODES.includes(code));
  const params = Object.fromEntries(legacy.map((code, index) => ["game" + index, code]));
  const filter = Object.keys(params).map((key) => "game != {:" + key + "}").join(" && ");
  if (app.findRecordsByFilter("rooms", "game != '' && (" + filter + ")", "", 1, 0, params).length) {
    throw new Error("No se puede revertir mientras existan salas NDS");
  }
  field.values = legacy;
  setNdsLimits(app, rooms, 262144, 14, 8);
});
