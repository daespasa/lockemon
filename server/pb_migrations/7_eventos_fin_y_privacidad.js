/// <reference path="../pb_data/types.d.ts" />
// Eventos del final del locke y privacidad del historial: cada uno ve el suyo y el de quien
// comparte sala con él (la misma regla que los perfiles de usuario).
const NEW_KINDS = ["life_lost", "eliminated", "hall_of_fame", "locke_end"];
const ME = "@request.auth.id";
const SHARED =
  `user = ${ME} || (@collection.members:a.user ?= user && @collection.members:a.room ?= @collection.members:me.room` +
  ` && @collection.members:me.user ?= ${ME})`;

migrate((app) => {
  const events = app.findCollectionByNameOrId("events");
  const kind = events.fields.getByName("kind");
  kind.values = kind.values.concat(NEW_KINDS.filter((k) => kind.values.indexOf(k) < 0));
  app.save(events);

  const history = app.findCollectionByNameOrId("locke_history");
  history.listRule = history.viewRule = SHARED;
  app.save(history);
}, (app) => {
  const events = app.findCollectionByNameOrId("events");
  const kind = events.fields.getByName("kind");
  kind.values = kind.values.filter((k) => NEW_KINDS.indexOf(k) < 0);
  app.save(events);

  const history = app.findCollectionByNameOrId("locke_history");
  history.listRule = history.viewRule = "@request.auth.id != \"\"";
  app.save(history);
});
