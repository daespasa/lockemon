/// <reference path="../pb_data/types.d.ts" />

const RATES = [
  { label: "/api/lockemon/beta/", maxRequests: 10, duration: 60, audience: "" },
  { label: "/api/lockemon/app/", maxRequests: 30, duration: 60, audience: "" },
  { label: "POST /api/lockemon/account/delete", maxRequests: 5, duration: 10, audience: "" },
];
const PRIVATE = { listRule: null, viewRule: null, createRule: null, updateRule: null, deleteRule: null };
const created = { type: "autodate", name: "created", onCreate: true, onUpdate: false };

migrate((app) => {
  app.save(new Collection({
    type: "base", name: "beta_downloads", ...PRIVATE,
    fields: [
      { type: "text", name: "ip_hash", required: true },
      { type: "text", name: "token_hash", required: true },
      { type: "date", name: "expires" },
      { type: "date", name: "redeemed" },
      created,
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_beta_token ON beta_downloads (token_hash)",
      "CREATE INDEX idx_beta_ip ON beta_downloads (ip_hash, created)",
    ],
  }));
  app.save(new Collection({
    type: "base", name: "beta_nonces", ...PRIVATE,
    fields: [{ type: "text", name: "nonce", required: true }, created],
    indexes: ["CREATE UNIQUE INDEX idx_beta_nonce ON beta_nonces (nonce)"],
  }));
  app.save(new Collection({
    type: "base", name: "signup_ips", ...PRIVATE,
    fields: [{ type: "text", name: "ip_hash", required: true }, created],
    indexes: ["CREATE INDEX idx_signup_ip ON signup_ips (ip_hash, created)"],
  }));

  const users = app.findCollectionByNameOrId("users");
  users.fields.add(new TextField({ name: "terms_version" }));
  users.fields.add(new DateField({ name: "terms_accepted" }));
  app.save(users);

  const settings = app.settings();
  const labels = new Set(settings.rateLimits.rules.map((rule) => rule.label));
  settings.rateLimits.rules = settings.rateLimits.rules.concat(RATES.filter((rule) => !labels.has(rule.label)));
  app.save(settings);
}, (app) => {
  for (const name of ["beta_downloads", "beta_nonces", "signup_ips"]) {
    try { app.delete(app.findCollectionByNameOrId(name)); } catch (_) { /* ya no existe */ }
  }
  const users = app.findCollectionByNameOrId("users");
  users.fields.removeByName("terms_version");
  users.fields.removeByName("terms_accepted");
  app.save(users);

  const settings = app.settings();
  settings.rateLimits.rules = settings.rateLimits.rules.filter((rule) =>
    !RATES.some((added) => rule.label === added.label && rule.maxRequests === added.maxRequests
      && rule.duration === added.duration && rule.audience === added.audience));
  app.save(settings);
});
