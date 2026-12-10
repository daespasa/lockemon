const { findMembership } = require(`${__hooks}/lib/members.js`);
const { firstRound } = require(`${__hooks}/lib/tournament_bracket.js`);
const { resolveRules } = require(`${__hooks}/lib/rules.js`);

const formats = ["libre", "level_cap", "no_legendaries"];
const capacity = 32;

function save(app, table, fields, record = new Record(app.findCollectionByNameOrId(table))) {
  for (const [key, value] of Object.entries(fields)) record.set(key, value);
  app.save(record);
  return record;
}

function read(app, table, id) {
  if (typeof id !== "string" || !/^[a-z0-9]{15}$/.test(id)) throw new BadRequestError("Identificador no válido");
  const record = app.findRecordsByFilter(table, "id = {:id}", "", 1, 0, { id })[0];
  if (!record) throw new NotFoundError("Registro desconocido");
  return record;
}

function draw(app, tournament, room) {
  const links = { tournament: tournament.id, room: room.id };
  const entrants = app.findRecordsByFilter("tournament_entries", "tournament = {:t}", "id", capacity, 0,
    { t: tournament.id }).map((entry) => entry.getString("user"));
  if (entrants.length < 2) throw new BadRequestError("Se necesitan dos participantes");
  for (const entrant of entrants) {
    if (!findMembership(app, room.id, entrant)) throw new ApiError(409, "Un inscrito ya no forma parte de la sala");
  }
  for (let i = entrants.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [entrants[i], entrants[j]] = [entrants[j], entrants[i]];
  }
  const pairs = firstRound(entrants);
  const rounds = Math.log2(pairs.length) + 1;
  for (let round = rounds; round > 1; round--) {
    for (let slot = 0; slot < pairs.length / (2 ** (round - 1)); slot++) {
      save(app, "tournament_matches", { ...links, round, slot, status: "pending" });
    }
  }
  pairs.forEach(({ playerA, playerB }, slot) => {
    const match = save(app, "tournament_matches", {
      ...links, round: 1, slot, player_a: playerA, player_b: playerB || "",
      status: playerB ? "pending" : "confirmed", winner: playerB ? "" : playerA,
    });
    if (!playerB) advance(app, tournament, match, playerA);
  });
  save(app, "tournaments", { status: "playing", size: entrants.length }, tournament);
}

function advance(app, tournament, match, winner) {
  const round = match.getInt("round") + 1;
  const slot = Math.floor(match.getInt("slot") / 2);
  const next = app.findRecordsByFilter("tournament_matches",
    "tournament = {:t} && round = {:r} && slot = {:s}", "", 1, 0,
    { t: tournament.id, r: round, s: slot })[0];
  if (next) {
    const position = match.getInt("slot") % 2 === 0 ? "player_a" : "player_b";
    save(app, "tournament_matches", { [position]: winner }, next);
  } else {
    save(app, "tournaments", { status: "finished", winner }, tournament);
  }
  return !next;
}

function result(app, room, tournament, match, actor, admin, winner) {
  const players = [match.getString("player_a"), match.getString("player_b")];
  if (!admin && !players.includes(actor)) throw new ForbiddenError("Solo los jugadores o un admin pueden confirmar");
  if (players.some((player) => !player) || !players.includes(winner)) throw new BadRequestError("Ganador no válido");
  const status = match.getString("status");
  if (status === "confirmed") {
    if (match.getString("winner") !== winner) throw new ApiError(409, "El resultado ya está confirmado");
    return;
  }
  if (status === "reported" && !admin && match.getString("winner") !== winner) {
    throw new ApiError(409, "Los resultados no coinciden. Pide a un admin que resuelva el duelo");
  }
  if (!admin && (status === "pending" || match.getString("reported_by") === actor)) {
    save(app, "tournament_matches", { status: "reported", winner, reported_by: actor }, match);
    return;
  }
  save(app, "tournament_matches", { status: "confirmed", winner }, match);
  const finished = advance(app, tournament, match, winner);
  const member = findMembership(app, room.id, winner);
  if (!member) return;
  const rules = resolveRules(JSON.parse(String(room.get("rules") || "null")) || {});
  save(app, "members", { pokedollars: member.getInt("pokedollars") + rules.coins.duel }, member);
  const fields = { room: room.id, member: member.id, payload: { tournament: tournament.id, match: match.id } };
  save(app, "events", { ...fields, kind: "duel_win" });
  if (finished) save(app, "events", { ...fields, kind: "tournament_end" });
}

function handle(e, action) {
  const body = e.requestInfo().body;
  const actor = e.auth.id;
  const id = e.request.pathValue("id");
  let identifier;
  e.app.runInTransaction((app) => {
    const match = action === "result" ? read(app, "tournament_matches", id) : null;
    const tournament = action === "create" ? null : read(app, "tournaments", match ? match.getString("tournament") : id);
    const room = read(app, "rooms", tournament ? tournament.getString("room") : body.room);
    if (!findMembership(app, room.id, actor)) throw new ForbiddenError("Solo los miembros pueden acceder al torneo");
    const admin = room.getStringSlice("admins").includes(actor);
    if (["create", "draw"].includes(action) && !admin) throw new ForbiddenError("Solo un admin puede organizar torneos");
    identifier = tournament ? tournament.id : null;

    if (action === "create") {
      const name = typeof body.name === "string" ? body.name.trim() : "";
      if (!name || name.length > 80 || !formats.includes(body.format)) throw new BadRequestError("Nombre o formato no válido");
      const rules = resolveRules(JSON.parse(String(room.get("rules") || "null")) || {});
      if (body.format === "level_cap" && rules.levelCap.mode !== "fixed") {
        throw new BadRequestError("Configura un límite de nivel fijo en el reglamento de la sala");
      }
      identifier = save(app, "tournaments", { room: room.id, name, format: body.format,
        status: "open", created_by: actor, level_cap: body.format === "level_cap" ? rules.levelCap.level : 0 }).id;
    } else if (action === "result") {
      if (match.getBool("native") && !(admin && body.override === true)) {
        throw new ApiError(409, "El resultado de este duelo lo confirma el simulador");
      }
      result(app, room, tournament, match, actor, admin, body.winner);
    } else {
      if (tournament.getString("status") !== "open") throw new ApiError(409, "La inscripción ya está cerrada");
      if (action === "draw") {
        draw(app, tournament, room);
      } else {
        if (typeof body.active !== "boolean") throw new BadRequestError("Indica si quieres inscribirte");
        const entries = app.findRecordsByFilter("tournament_entries", "tournament = {:t}", "", capacity, 0, { t: id });
        const existing = entries.find((entry) => entry.getString("user") === actor);
        if (!body.active && existing) app.delete(existing);
        if (body.active && !existing) {
          if (entries.length >= capacity) throw new ApiError(409, "El torneo está lleno");
          save(app, "tournament_entries", { room: room.id, tournament: id, user: actor });
        }
      }
    }
  });
  return e.json(200, { id: identifier });
}

module.exports = { handle, read, result, save };
