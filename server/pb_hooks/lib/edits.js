// Operaciones sobre la partida (mismas que SaveEdit en core-gen3) y su alta como pendiente.

const fail = (field, msg) => { throw new BadRequestError(`op.${field}: ${msg}`); };
const intIn = (field, v, min, max) => {
  if (typeof v !== "number" || !Number.isInteger(v) || v < min || v > max) fail(field, `entero entre ${min} y ${max}`);
};

// Devuelve una copia limpia de la operación (sin claves ajenas) o lanza BadRequestError("op.<campo>: ...").
const validateOp = (op) => {
  if (op == null || typeof op !== "object" || Array.isArray(op)) fail("op", "objeto con op");
  switch (op.op) {
    case "give_item":
    case "remove_item":
      intIn("item", op.item, 1, 376); intIn("qty", op.qty, 1, 999);
      return { op: op.op, item: op.item, qty: op.qty };
    case "give_pokemon":
      intIn("species", op.species, 1, 411); intIn("level", op.level, 1, 100);
      return { op: op.op, species: op.species, level: op.level };
    case "give_egg":
      intIn("species", op.species, 1, 411);
      return { op: op.op, species: op.species };
    default:
      fail("op", "give_item, remove_item, give_pokemon o give_egg");
  }
};

const createEdit = (app, room, member, op, source) => {
  const r = new Record(app.findCollectionByNameOrId("pending_edits"));
  r.set("room", room.id);
  r.set("member", member.id);
  r.set("op", validateOp(op));
  r.set("status", "pending");
  r.set("source", source);
  app.save(r);
  return r;
};

module.exports = { validateOp, createEdit };
