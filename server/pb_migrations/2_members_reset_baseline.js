/// <reference path="../pb_data/types.d.ts" />
// reset_baseline: el superusuario lo activa para que la siguiente snapshot del miembro se acepte
// aunque su saveIndex sea anterior (partida reinstalada) y cuente como nueva base. El cliente no puede tocarlo.
migrate((app) => {
  const members = app.findCollectionByNameOrId("members");
  members.fields.add(new BoolField({ name: "reset_baseline" }));
  members.updateRule += " && @request.body.reset_baseline:isset = false";
  app.save(members);
}, (app) => {
  const members = app.findCollectionByNameOrId("members");
  members.fields.removeByName("reset_baseline");
  members.updateRule = members.updateRule.replace(" && @request.body.reset_baseline:isset = false", "");
  app.save(members);
});
