/// <reference path="../pb_data/types.d.ts" />
// El admin manda una edición a la partida de un jugador; el jugador confirma si se aplicó.

routerAdd("POST", "/api/lockemon/rooms/{id}/edits", (e) => {
  const { createEdit } = require(`${__hooks}/lib/edits.js`);
  let room;
  try { room = e.app.findRecordById("rooms", e.request.pathValue("id")); } catch (_) { throw new NotFoundError("Sala desconocida"); }
  if (room.getStringSlice("admins").indexOf(e.auth.id) < 0) throw new ForbiddenError("Solo el admin da cosas");
  const body = e.requestInfo().body || {};
  let member;
  try { member = e.app.findRecordById("members", String(body.member || "")); } catch (_) { member = null; }
  if (!member || member.getString("room") !== room.id) throw new BadRequestError("member: no es de esta sala");
  let edit;
  e.app.runInTransaction((tx) => { edit = createEdit(tx, room, member, body.op, "admin"); });
  return e.json(200, { id: edit.id });
}, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/edits/{id}/ack", (e) => {
  let edit;
  try { edit = e.app.findRecordById("pending_edits", e.request.pathValue("id")); } catch (_) { throw new NotFoundError("Edición desconocida"); }
  const member = e.app.findRecordById("members", edit.getString("member"));
  if (member.getString("user") !== e.auth.id) throw new ForbiddenError("Solo el dueño de la partida confirma");
  if (edit.getString("status") !== "pending") throw new ApiError(409, "Ya estaba confirmada");
  const body = e.requestInfo().body || {};
  if (body.status !== "applied" && body.status !== "failed") throw new BadRequestError("status: applied o failed");
  edit.set("status", body.status);
  edit.set("reason", typeof body.reason === "string" ? body.reason.slice(0, 40) : "");
  if (body.status === "applied") edit.set("applied", new DateTime());
  e.app.save(edit);
  return e.json(200, { ok: true });
}, $apis.requireAuth());
