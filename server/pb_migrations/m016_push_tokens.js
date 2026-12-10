/// <reference path="../pb_data/types.d.ts" />
migrate((app) => {
  const owner = "@request.auth.id != '' && user = @request.auth.id";
  app.save(new Collection({
    type: "base",
    name: "push_tokens",
    fields: [
      { type: "relation", name: "user", required: true, maxSelect: 1, cascadeDelete: true,
        collectionId: app.findCollectionByNameOrId("users").id },
      { type: "text", name: "token", required: true, max: 4096, pattern: "^[A-Za-z0-9_:-]+$" },
    ],
    indexes: ["CREATE UNIQUE INDEX idx_push_token ON push_tokens (token)", "CREATE INDEX idx_push_user ON push_tokens (user)"],
    listRule: owner, viewRule: owner, deleteRule: owner,
    createRule: "@request.auth.id != '' && @request.body.user = @request.auth.id",
  }));
  app.save(new Collection({
    type: "base",
    name: "push_outbox",
    fields: [
      { type: "relation", name: "event", maxSelect: 1, cascadeDelete: true,
        collectionId: app.findCollectionByNameOrId("events").id },
      { type: "relation", name: "edit", maxSelect: 1, cascadeDelete: true,
        collectionId: app.findCollectionByNameOrId("pending_edits").id },
      { type: "autodate", name: "created", onCreate: true },
    ],
  }));
}, (app) => {
  app.delete(app.findCollectionByNameOrId("push_outbox"));
  app.delete(app.findCollectionByNameOrId("push_tokens"));
});
