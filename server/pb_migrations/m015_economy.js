migrate((app) => {
  const members = app.findCollectionByNameOrId("members");
  app.save(new Collection({
    name: "economy_receipts",
    type: "base",
    fields: [
      { type: "relation", name: "member", collectionId: members.id, maxSelect: 1, cascadeDelete: true, required: true },
      { type: "text", name: "key", max: 80, required: true },
      { type: "json", name: "result", required: true },
    ],
    indexes: ["CREATE UNIQUE INDEX idx_economy_member_key ON economy_receipts (member, key)"],
  }));
}, (app) => {
  app.delete(app.findCollectionByNameOrId("economy_receipts"));
});
