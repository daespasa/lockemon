const names = require("./push_names.js");
const gen5Names = require("./push_names_gen5.js");
const gen4Names = require("./push_names_gen4.js");
const { requireProfile } = require("./save_progress.js");
const json = (value) => JSON.parse(String(value || "{}"));

function gameNames(game) {
  const profile = requireProfile(game);
  if (profile.generation === 5) return gen5Names;
  return profile.generation === 4 ? gen4Names : names;
}

const eventText = {
  capture: (who, p, game) => `${who} capturó a ${gameNames(game).species[p.species] || "un Pokémon"}`,
  death: (who, p, game) => `${who} perdió a ${gameNames(game).species[p.species] || "un Pokémon"}`,
  badge: (who, p, game) => `${who} ganó una medalla (${p.badge}/${requireProfile(game).maxBadges})`,
  life_lost: (who) => `${who} perdió una vida`,
  eliminated: (who) => `${who} ha sido eliminado`,
  hall_of_fame: (who) => `¡${who} entró en el Salón de la Fama!`,
  locke_end: () => "El locke ha terminado",
  joined: (who) => `${who} se unió a la sala`,
};

function recipients(app, roomId, exceptUserId) {
  return app.findRecordsByFilter("push_tokens",
    "user != {:actor} && user.members_via_user.room ?= {:room}", "", 0, 0,
    { actor: exceptUserId, room: roomId });
}

function message(app, event) {
  const room = app.findRecordById("rooms", event.getString("room"));
  const member = app.findRecordById("members", event.getString("member"));
  const user = app.findRecordById("users", member.getString("user"));
  const body = eventText[event.getString("kind")](user.getString("name") || "Un entrenador", json(event.get("payload")), room.getString("game"));
  return { title: room.getString("name"), body, room: room.id };
}

function send(tokens, msg) {
  const secret = $os.getenv("PUSH_SECRET");
  if (!secret || !tokens.length) return;
  try {
    const response = $http.send({
      url: "http://push:8080/send", method: "POST", timeout: 2,
      headers: { "Content-Type": "application/json", "X-Push-Secret": secret },
      body: JSON.stringify({ ...msg, tokens }),
    });
    if (response.statusCode !== 200) console.warn("Push: servicio no disponible", response.statusCode);
  } catch (_) {
    console.warn("Push: envío no disponible");
  }
}

function isAdminGift(edit) {
  return edit.getString("source") === "admin" && json(edit.get("op")).op !== "remove_item";
}

function enqueue(app, record, field) {
  if (!$os.getenv("PUSH_SECRET")) return;
  if (field === "event" && !Object.prototype.hasOwnProperty.call(eventText, record.getString("kind"))) return;
  try {
    if (field === "edit" && !isAdminGift(record)) return;
    const row = new Record(app.findCollectionByNameOrId("push_outbox"));
    row.set(field, record.id);
    app.save(row);
  } catch (_) {
    console.warn("Push: no se pudo encolar el aviso");
  }
}

function deliver(app, row) {
  if (row.getString("event")) {
    const event = app.findRecordById("events", row.getString("event"));
    const actor = json(event.get("payload")).actor_user ||
      app.findRecordById("members", event.getString("member")).getString("user");
    const msg = message(app, event);
    const byUser = new Map();
    for (const token of recipients(app, msg.room, actor)) {
      const user = token.getString("user");
      if (!byUser.has(user)) byUser.set(user, []);
      byUser.get(user).push(token.getString("token"));
    }
    for (const [recipient, tokens] of byUser) sendInBatches(tokens, { ...msg, recipient });
  } else {
    const edit = app.findRecordById("pending_edits", row.getString("edit"));
    if (edit.getString("status") !== "pending" || !isAdminGift(edit)) return;
    const room = app.findRecordById("rooms", edit.getString("room"));
    const user = app.findRecordById("members", edit.getString("member")).getString("user");
    const tokens = app.findRecordsByFilter("push_tokens", "user = {:user}", "", 0, 0, { user })
      .map((token) => token.getString("token"));
    const op = json(edit.get("op"));
    const labels = gameNames(room.getString("game"));
    const name = op.op === "give_egg" ? "Huevo" : labels.species[op.species] || labels.items[op.item] || "Regalo";
    sendInBatches(tokens, {
      room: room.id, recipient: user, title: room.getString("name"),
      body: `Tienes una recompensa: ${name}. Entra al juego para recibirla.`,
    });
  }
}

function sendInBatches(tokens, msg) {
  for (let i = 0; i < tokens.length; i += 32) send(tokens.slice(i, i + 32), msg);
}

function drain(app) {
  const cutoff = Date.now() - 10 * 60 * 1000;
  const deadline = Date.now() + 30_000;
  for (const row of app.findRecordsByFilter("push_outbox", "", "+@rowid", 100, 0)) {
    if (Date.now() >= deadline) break;
    try {
      app.delete(row);
      const created = new Date(row.getString("created").replace(" ", "T")).getTime();
      if (created >= cutoff) deliver(app, row);
    } catch (_) {
      console.warn("Push: no se pudo procesar un aviso");
    }
  }
}

module.exports = { recipients, message, send, enqueue, drain };
