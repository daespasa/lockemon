const { findMembership } = require(`${__hooks}/lib/members.js`);
const { read, result, save } = require(`${__hooks}/lib/tournaments.js`);

const { requireProfile } = require(`${__hooks}/lib/save_progress.js`);

const sides = ["p1", "p2"];
const choicePattern = /^(move [1-4]|switch [1-6]|pass)$/;

function simulate(input) {
  let response;
  try {
    response = $http.send({
      url: "http://tournament-engine:8080/simulate",
      method: "POST",
      timeout: 2,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(input),
    });
  } catch (_) {
    throw new ApiError(503, "El simulador no está disponible");
  }
  if (response.statusCode === 422) throw new BadRequestError(response.json.error || "Equipo o movimiento inválido");
  if (response.statusCode !== 200 || !response.json.requests) throw new ApiError(503, "El simulador no respondió");
  return response.json;
}

function readBattle(app, id, actor) {
  const match = read(app, "tournament_matches", id);
  const tournament = read(app, "tournaments", match.getString("tournament"));
  const room = read(app, "rooms", tournament.getString("room"));
  if (!findMembership(app, room.id, actor)) throw new ForbiddenError("Solo los miembros pueden ver el combate");
  const players = [match.getString("player_a"), match.getString("player_b")];
  const record = app.findRecordsByFilter("tournament_battles", "match = {:m}", "", 1, 0, { m: id })[0];
  const state = record ? JSON.parse(String(record.get("state"))) : {
    teams: ["", ""], turns: [], pending: ["", ""], view: null,
    rematch: 0, revision: 0,
  };
  return { match, tournament, room, players, record, state };
}

function assertPlayable(battle, actor) {
  if (!battle.players.includes(actor) || battle.players.some((player) => !player)) {
    throw new ForbiddenError("Solo los dos jugadores pueden combatir");
  }
  if (battle.match.getString("status") !== "pending" || battle.tournament.getString("status") !== "playing") {
    throw new ApiError(409, "Este duelo no está pendiente");
  }
}

function play(battle, index, request) {
  const { state, tournament, room } = battle;
  const profile = requireProfile(room.getString("game"));
  if (profile.generation > 4) throw new BadRequestError("Esta generación aún no admite combates");
  const input = {
    teams: state.teams, seed: state.seed, turns: state.turns,
    generation: profile.generation,
    format: tournament.getString("format"), levelCap: tournament.getInt("level_cap") || 100,
  };
  if (request.team !== undefined) {
    if (state.view || typeof request.team !== "string" || !request.team.trim() || request.team.length > 12000) {
      throw new BadRequestError("Equipo no válido o el combate ya empezó");
    }
    const seed = Array.from({ length: 4 }, () => parseInt($security.randomStringWithAlphabet(4, "0123456789abcdef"), 16));
    // Validate the submitter's team immediately, even when their opponent has not joined.
    simulate({ ...input, teams: [request.team, request.team], seed, turns: [] });
    state.teams[index] = request.team;
    if (state.teams.every(Boolean)) {
      state.seed = seed;
      state.view = simulate({ ...input, seed });
    }
    return;
  }
  const side = sides[index];
  const move = request.choice;
  if (!state.view || typeof move !== "string" || !choicePattern.test(move) ||
      request.turn !== state.turns.length || request.rematch !== state.rematch ||
      state.pending[index] || !state.view.requests[side] || state.view.requests[side].wait) {
    throw new ApiError(409, "El movimiento ya no está disponible");
  }
  state.pending[index] = move;
  if (sides.every((name, i) => state.pending[i] || state.view.requests[name]?.wait)) {
    state.turns.push(state.pending);
    state.pending = ["", ""];
    state.view = simulate(input);
    if (state.view.tie || (state.turns.length >= 400 && !state.view.winner)) {
      state.rematch++;
      state.teams = ["", ""];
      state.turns = [];
      state.view = null;
    }
  } else {
    simulate({ ...input, turns: [...state.turns, state.pending.map((value, i) => i === index ? value : "")] });
  }
}

function handle(e) {
  const request = e.requestInfo().body;
  const actor = e.auth.id;
  const id = e.request.pathValue("id");
  let battle = readBattle(e.app, id, actor);
  if (request.team !== undefined || request.choice !== undefined) {
    for (let attempt = 0; ; attempt++) {
      assertPlayable(battle, actor);
      const revision = battle.state.revision;
      play(battle, battle.players.indexOf(actor), request);
      let stored = false;
      e.app.runInTransaction((app) => {
        const current = readBattle(app, id, actor);
        assertPlayable(current, actor);
        if (current.state.revision !== revision) return;
        battle.state.revision++;
        save(app, "tournament_battles", { match: id, state: battle.state }, current.record);
        if (battle.state.view && !current.match.getBool("native")) {
          save(app, "tournament_matches", { native: true }, current.match);
        }
        const winnerSide = sides.indexOf(battle.state.view?.winner);
        if (winnerSide >= 0) {
          const winner = current.players[winnerSide];
          result(app, current.room, current.tournament, current.match, winner, true, winner);
        }
        stored = true;
      });
      battle = readBattle(e.app, id, actor);
      if (stored) break;
      if (attempt === 2) throw new ApiError(409, "El combate cambió. Vuelve a intentarlo");
    }
  }

  const { state, match } = battle;
  const index = battle.players.indexOf(actor);
  return e.json(200, {
    ready: state.teams.map(Boolean),
    turn: state.turns.length,
    rematch: state.rematch,
    revision: state.revision,
    waiting: index >= 0 && Boolean(state.pending[index]),
    request: index >= 0 && state.view ? state.view.requests[sides[index]] : null,
    history: state.view?.history || [],
    active: Object.values(state.view?.active || {}),
    winner: match.getString("winner"),
  });
}

module.exports = { handle };
