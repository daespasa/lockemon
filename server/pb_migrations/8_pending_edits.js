/// <reference path="../pb_data/types.d.ts" />
// Ediciones pendientes de la partida de un jugador (regalos del admin, ruleta, tienda, sorteos).
// Las ve su dueño y los admins de la sala; solo las escriben los hooks.
migrate((app) => {
  const rooms = app.findCollectionByNameOrId("rooms");
  const members = app.findCollectionByNameOrId("members");
  const edits = new Collection({
    type: "base",
    name: "pending_edits",
    fields: [
      { type: "relation", name: "room", required: true, maxSelect: 1, cascadeDelete: true, collectionId: rooms.id },
      { type: "relation", name: "member", required: true, maxSelect: 1, cascadeDelete: true, collectionId: members.id },
      { type: "json", name: "op", required: true },
      { type: "select", name: "status", required: true, maxSelect: 1, values: ["pending", "applied", "failed"] },
      { type: "text", name: "source" },
      { type: "text", name: "reason" },
      { type: "date", name: "applied" },
      { type: "autodate", name: "created", onCreate: true },
    ],
    listRule: "member.user = @request.auth.id || room.admins.id ?= @request.auth.id",
    viewRule: "member.user = @request.auth.id || room.admins.id ?= @request.auth.id",
  });
  app.save(edits);
}, (app) => {
  app.delete(app.findCollectionByNameOrId("pending_edits"));
});
