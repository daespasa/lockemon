// Fin del locke: clasificación, evento locke_end y una fila de locke_history por jugador.
// Se llama dentro de la transacción de quien termina el locke (hook de partidas o cierre del admin).

const json = (v) => (v == null || v === "" ? null : JSON.parse(String(v)));

const lastSummary = (app, memberId) => {
  const s = app.findRecordsByFilter("snapshots", "member = {:m}", "-@rowid", 1, 0, { m: memberId });
  return s.length ? json(s[0].get("summary")) : null;
};

// reason: "hall_of_fame" | "all_eliminated" | "admin". winnerId: id del miembro ganador o null.
const finishRoom = (app, room, winnerId, reason, actorUserId) => {
  const members = app.findRecordsByFilter("members", "room = {:r}", "", 0, 0, { r: room.id });
  const rows = members.map((m) => {
    const summary = lastSummary(app, m.id);
    const captures = app.findRecordsByFilter("events", "member = {:m} && kind = 'capture'", "", 0, 0, { m: m.id }).length;
    const team = summary && Array.isArray(summary.party) ? summary.party.filter((p) => p && !p.isEgg).map((p) => p.species) : [];
    return {
      member: m,
      badges: m.getInt("badges"),
      deaths: (json(m.get("dead_pids")) || []).length,
      playSeconds: summary && Number.isInteger(summary.playSeconds) ? summary.playSeconds : 0,
      captures: captures,
      team: team,
    };
  });
  rows.sort((a, b) =>
    (b.member.id === winnerId) - (a.member.id === winnerId) ||
    b.badges - a.badges || a.deaths - b.deaths || a.playSeconds - b.playSeconds);

  const now = new DateTime();
  const preset = (json(room.get("rules")) || {}).preset || "";
  const ranking = rows.map((r, i) => ({ member: r.member.id, place: i + 1, badges: r.badges, deaths: r.deaths, playSeconds: r.playSeconds }));
  room.set("status", "finished");
  room.set("finished", now);
  room.set("result", { reason: reason, winner: winnerId || "", ranking: ranking });
  app.save(room);

  const history = app.findCollectionByNameOrId("locke_history");
  rows.forEach((r, i) => {
    const h = new Record(history);
    h.set("user", r.member.getString("user"));
    h.set("room", room.id);
    h.set("member", r.member.id);
    h.set("place", i + 1);
    h.set("winner", r.member.id === winnerId);
    h.set("badges", r.badges);
    h.set("deaths", r.deaths);
    h.set("captures", r.captures);
    h.set("play_seconds", r.playSeconds);
    h.set("team", r.team);
    h.set("usage", json(r.member.get("usage")) || {});
    h.set("move_usage", json(r.member.get("move_usage")) || {});
    h.set("rules_preset", preset);
    h.set("finished", now);
    app.save(h);
  });

  if (rows.length) {
    const ev = new Record(app.findCollectionByNameOrId("events"));
    ev.set("room", room.id);
    ev.set("member", winnerId || rows[0].member.id);
    ev.set("kind", "locke_end");
    ev.set("payload", { reason: reason, winner: winnerId || "", actor_user: actorUserId });
    app.save(ev);
  }
};

const isFinished = (room) => room.getString("status") === "finished";

module.exports = { finishRoom, isFinished, lastSummary };
