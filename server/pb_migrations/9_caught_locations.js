/// <reference path="../pb_data/types.d.ts" />
const RULE = " && @request.body.caught_locations:isset = false";

migrate((app) => {
  const members = app.findCollectionByNameOrId("members");
  members.fields.add(new JSONField({ name: "caught_locations", maxSize: 2048 }));
  members.updateRule += RULE;
  app.save(members);
}, (app) => {
  const members = app.findCollectionByNameOrId("members");
  members.updateRule = members.updateRule.replace(RULE, "");
  members.fields.removeByName("caught_locations");
  app.save(members);
});
