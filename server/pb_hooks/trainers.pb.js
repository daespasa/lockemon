/// <reference path="../pb_data/types.d.ts" />
routerAdd("GET", "/api/lockemon/trainers/{id}", (e) => {
  const app = e.app;
  const id = e.request.pathValue("id");
  let user;
  try { user = app.findRecordById("users", id); } catch (_) { throw new NotFoundError("Entrenador desconocido"); }
  let members = app.findRecordsByFilter("members", "user = {:u}", "", 0, 0, { u: id });
  let visibleRooms = null;
  if (id !== e.auth.id) {
    visibleRooms = new Set(app.findRecordsByFilter("members", "user = {:u}", "", 0, 0, { u: e.auth.id })
      .map((member) => member.getString("room")));
    members = members.filter((member) => visibleRooms.has(member.getString("room")));
    if (!members.length) throw new NotFoundError("Entrenador desconocido");
  }
  const json = (v) => JSON.parse(String(v || "null"));
  const history = app.findRecordsByFilter("locke_history", "user = {:u}", "-finished", 0, 0, { u: id })
    .filter((record) => visibleRooms == null || visibleRooms.has(record.getString("room")))
    .map((record) => ({
      room: record.getString("room"),
      member: record.getString("member"),
      name: app.findRecordById("rooms", record.getString("room")).getString("name"),
      place: record.getInt("place"),
      winner: record.getBool("winner"),
      badges: record.getInt("badges"),
      deaths: record.getInt("deaths"),
      captures: record.getInt("captures"),
      usage: json(record.get("usage")) || {},
      moveUsage: json(record.get("move_usage")) || {},
      team: json(record.get("team")) || [],
      preset: record.getString("rules_preset"),
      finished: record.getString("finished"),
    }));

  const closed = new Map(history.map((record) => [record.member, record]));
  const captureSpecies = {};
  let badges = 0;
  let points = 0;
  let deaths = 0;
  members.forEach((member) => {
    const final = closed.get(member.id);
    // El historial congela los logros en el momento del cierre del locke.
    const params = { m: member.id };
    let filter = "member = {:m} && (kind = 'badge' || kind = 'capture' || kind = 'death')";
    if (final?.finished) { filter += " && created <= {:f}"; params.f = final.finished; }
    let captures = 0;
    let streak = 0;
    let bestStreak = 0;
    app.findRecordsByFilter("events", filter, "@rowid", 0, 0, params).forEach((ev) => {
      switch (ev.getString("kind")) {
        case "badge":
          streak += 1;
          bestStreak = Math.max(bestStreak, streak);
          if (streak % 2 === 0) points += 50;
          break;
        case "death": streak = 0; break;
        case "capture": {
          captures += 1;
          const species = json(ev.get("payload"))?.species;
          if (Number.isInteger(species)) captureSpecies[species] = (captureSpecies[species] || 0) + 1;
          break;
        }
      }
    });
    const gym = final?.badges ?? member.getInt("badges");
    badges += gym;
    deaths += final?.deaths ?? (json(member.get("dead_pids")) || []).length;
    points += gym * 100 + (final?.captures ?? captures) * 10;
    if (final) final.bestStreak = bestStreak;
  });
  const won = history.filter((record) => record.winner).length;
  const clean = history.filter((record) => record.deaths === 0).length;
  points += history.length * 300 + won * 1000 + clean * 500;
  return e.json(200, {
    name: user.getString("name"),
    avatar: user.getString("trainer_avatar") || user.getString("avatar"),
    banner: user.getString("trainer_banner"),
    title: user.getString("trainer_title"),
    points, badges, deaths, won, captureSpecies, history,
    fullBox: members.some((member) => member.getBool("full_box")),
  });
}, $apis.requireAuth());
