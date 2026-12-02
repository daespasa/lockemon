/// <reference path="../pb_data/types.d.ts" />
// Avatar de entrenador elegido en la bienvenida («¿Eres chico o chica?»). Sustituye el campo de
// archivo `avatar` que PocketBase trae por defecto en users (sin uso). Reglas: las de users (1_init.js).
migrate((app) => {
  const users = app.findCollectionByNameOrId("users");
  users.fields.removeByName("avatar");
  users.fields.add(new SelectField({ name: "avatar", maxSelect: 1, values: ["boy", "girl"] }));
  app.save(users);
}, (app) => {
  const users = app.findCollectionByNameOrId("users");
  users.fields.removeByName("avatar");
  users.fields.add(new FileField({
    name: "avatar", maxSelect: 1, maxSize: 0,
    mimeTypes: ["image/jpeg", "image/png", "image/svg+xml", "image/gif", "image/webp"],
  }));
  app.save(users);
});
