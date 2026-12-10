/// <reference path="../pb_data/types.d.ts" />

const LEGACY_GAME = "emerald-es";
const GAME_CODES = ["AXP", "AXV", "BPE", "BPG", "BPR"]
  .flatMap((title) => [..."DEFIJS"].map((language) => title + language));

migrate((app) => {
  const rooms = app.findCollectionByNameOrId("rooms");
  rooms.fields.getByName("game").values = [LEGACY_GAME, ...GAME_CODES];
  app.save(rooms);
}, (app) => {
  if (app.findRecordsByFilter("rooms", "game != {:legacy}", "", 1, 0, { legacy: LEGACY_GAME }).length) {
    throw new Error("No se puede revertir mientras existan salas con juegos nuevos");
  }
  const rooms = app.findCollectionByNameOrId("rooms");
  rooms.fields.getByName("game").values = [LEGACY_GAME];
  app.save(rooms);
});
