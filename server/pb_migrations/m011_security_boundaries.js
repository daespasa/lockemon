/// <reference path="../pb_data/types.d.ts" />

const SAV_OWNER = "(@request.context != 'protectedFile' || member.user = @request.auth.id)";
const RATE_RULES = [
  { label: "users:create", maxRequests: 12, duration: 60, audience: "" },
  { label: "POST /api/lockemon/rooms", maxRequests: 60, duration: 60, audience: "" },
  { label: "snapshots:create", maxRequests: 120, duration: 60, audience: "" },
  { label: "GET /api/lockemon/trainers/", maxRequests: 120, duration: 60, audience: "" },
];
const OLD_HISTORY = "user = @request.auth.id || (@collection.members:a.user ?= user && @collection.members:a.room ?= @collection.members:me.room && @collection.members:me.user ?= @request.auth.id)";

migrate((app) => {
  const snapshots = app.findCollectionByNameOrId("snapshots");
  snapshots.viewRule = "(" + snapshots.viewRule + ") && " + SAV_OWNER;
  app.save(snapshots);

  const history = app.findCollectionByNameOrId("locke_history");
  history.listRule = history.viewRule =
    "user = @request.auth.id || (@collection.members:viewer.room ?= room && @collection.members:viewer.user ?= @request.auth.id)";
  app.save(history);

  const settings = app.settings();
  const labels = new Set(settings.rateLimits.rules.map((rule) => rule.label));
  settings.rateLimits.rules = settings.rateLimits.rules.concat(RATE_RULES.filter((rule) => !labels.has(rule.label)));
  app.save(settings);
}, (app) => {
  const snapshots = app.findCollectionByNameOrId("snapshots");
  const suffix = ") && " + SAV_OWNER;
  if (snapshots.viewRule.startsWith("(") && snapshots.viewRule.endsWith(suffix)) {
    snapshots.viewRule = snapshots.viewRule.slice(1, -suffix.length);
    app.save(snapshots);
  }

  const history = app.findCollectionByNameOrId("locke_history");
  history.listRule = history.viewRule = OLD_HISTORY;
  app.save(history);

  const settings = app.settings();
  settings.rateLimits.rules = settings.rateLimits.rules.filter((rule) =>
    !RATE_RULES.some((added) => rule.label === added.label && rule.maxRequests === added.maxRequests
      && rule.duration === added.duration && rule.audience === added.audience));
  app.save(settings);
});
