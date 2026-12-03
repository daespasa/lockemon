/// <reference path="../pb_data/types.d.ts" />

const LOCKED = " && @request.body.progress_verified:isset = false";

migrate((app) => {
  const snapshots = app.findCollectionByNameOrId("snapshots");
  snapshots.fields.add(new BoolField({ name: "progress_verified" }));
  snapshots.createRule += LOCKED;
  app.save(snapshots);
}, (app) => {
  const snapshots = app.findCollectionByNameOrId("snapshots");
  snapshots.createRule = snapshots.createRule.replace(LOCKED, "");
  snapshots.fields.removeByName("progress_verified");
  app.save(snapshots);
});
