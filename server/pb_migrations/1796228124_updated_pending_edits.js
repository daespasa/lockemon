/// <reference path="../pb_data/types.d.ts" />
migrate((app) => {
  const collection = app.findCollectionByNameOrId("pbc_2420948182")

  // update collection data
  unmarshal({
    "listRule": "member.user = @request.auth.id || room.admins.id ?= @request.auth.id",
    "viewRule": "member.user = @request.auth.id || room.admins.id ?= @request.auth.id"
  }, collection)

  return app.save(collection)
}, (app) => {
  const collection = app.findCollectionByNameOrId("pbc_2420948182")

  // update collection data
  unmarshal({
    "listRule": "member.user = @request.auth.id || (@collection.rooms.id ?= room && @collection.rooms.admins ?= @request.auth.id)",
    "viewRule": "member.user = @request.auth.id || (@collection.rooms.id ?= room && @collection.rooms.admins ?= @request.auth.id)"
  }, collection)

  return app.save(collection)
})
