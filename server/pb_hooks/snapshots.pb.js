/// <reference path="../pb_data/types.d.ts" />
// Tras subir una snapshot: compara con la anterior del miembro y crea eventos
// (badge, capture, death). Las bajas son el registro permanente del Nuzlocke:
// ante la duda no se genera ninguna. Una snapshot de "nueva base" (otra partida o
// reset_baseline) no genera eventos y conserva dead_pids.
onRecordCreateExecute((e) => {
  const originalApp = e.app;
  originalApp.runInTransaction((app) => {
    e.app = app;
    try {
      const KEEP = 10;
      const snap = e.record;
      const member = app.findRecordById("members", snap.getString("member"));
      const room = app.findRecordById("rooms", member.getString("room"));
      const json = (v) => (v == null || v === "" ? null : JSON.parse(String(v)));
      const cur = json(snap.get("summary"));
      // Validar antes de guardar para que un rechazo tampoco deje un fichero SAV.
      const { validateSummary } = require(`${__hooks}/lib/snapshot_validation.js`);
      const { requireProfile, qualifiesForHallOfFame } = require(`${__hooks}/lib/save_progress.js`);
      const game = room.getString("game");
      const profile = requireProfile(game);
      validateSummary(cur, profile);
      const { verifyUploadedProgress, readPreviousProgress } = require(`${__hooks}/lib/snapshot_progress.js`);
      verifyUploadedProgress(snap, cur, game, profile);
      snap.set("summary", cur);
      snap.set("progress_verified", true);
      const p = app.findRecordsByFilter("snapshots", "member = {:m}", "-@rowid", 1, 0, { m: member.id });
      const prev = p.length ? json(p[0].get("summary")) : null;
      let previousVerified = !!prev && p[0].getBool("progress_verified");
      if (prev && !previousVerified) {
        const previousProgress = readPreviousProgress(app, p[0], game, profile);
        if (previousProgress) {
          Object.assign(prev, previousProgress);
          previousVerified = true;
        }
      }

      // Una snapshot antigua sin un SAV legible no concede premios retroactivos.
      const otherGame = (k) => prev && Number.isInteger(prev[k]) && prev[k] !== cur[k];
      const baseline = !!prev && (!previousVerified || otherGame("trainerId") || otherGame("secretId") || member.getBool("reset_baseline"));
      if (prev && Number.isInteger(prev.saveIndex) && !baseline) {
        const delta = (cur.saveIndex - prev.saveIndex) >>> 0;
        if (delta === 0 || delta >= 0x80000000) {
          throw new ApiError(409, "Partida duplicada o anterior a la vigente");
        }
      }

      e.next();

      const party = (s) => (s && Array.isArray(s.party) ? s.party : []);
      const boxes = (s) => (s && Array.isArray(s.boxes) ? s.boxes.slice(0, profile.maxBoxes).map((box) => Array.isArray(box) ? box.slice(0, 30) : []) : []);
      // La Guarderia cuenta como presente: ni baja ni captura nueva.
      const daycare = (s) => (s && Array.isArray(s.daycare) ? s.daycare : []);
      const trainerOf = (s) => ((s.trainerId >>> 0) + (s.secretId >>> 0) * 65536) >>> 0;
      // Guarda los lugares aunque después se libere el Pokémon o caduque la snapshot.
      // Una partida distinta inicia su propio historial. En una nueva base del mismo entrenador se conserva.
      const hasTrainer = (s) => s && Number.isInteger(s.trainerId) && Number.isInteger(s.secretId);
      if (hasTrainer(cur)) {
        const trainer = trainerOf(cur);
        const history = json(member.get("caught_locations"));
        const caught = new Set(history && history.trainer === trainer ? history.locations : []);
        // Los iniciales en Ruta 101 y Castform en Ruta 119 son regalos, aunque compartan el formato de origen.
        const isRouteGift = (mon) => (game === "emerald-es" || game.startsWith("BPE")) && ((mon.metLocation === 16 && mon.species >= 277 && mon.species <= 285)
          || (mon.metLocation === 34 && mon.species === 385));
        const consider = (mon) => {
          if (mon && !mon.isEgg && Number.isInteger(mon.otId) && mon.otId === trainer
              && Number.isInteger(mon.metLevel) && mon.metLevel > 0 && mon.metLevel <= 100
              && Number.isInteger(mon.metLocation) && mon.metLocation >= 0 && mon.metLocation < 0xfd
              && !isRouteGift(mon)) {
            caught.add(mon.metLocation);
          }
        };
        const addCaught = (s) => {
          party(s).forEach(consider);
          boxes(s).forEach((box) => { if (Array.isArray(box)) box.forEach(consider); });
          daycare(s).forEach(consider);
        };
        if (hasTrainer(prev) && trainerOf(prev) === trainer) addCaught(prev);
        addCaught(cur);
        member.set("caught_locations", { trainer, locations: Array.from(caught).sort((a, b) => a - b) });
      }
      const pidsOf = (s) => {
        const set = {};
        party(s).forEach((p) => { if (p) set[p.pid >>> 0] = true; });
        boxes(s).forEach((b) => (b || []).forEach((p) => { if (p) set[p.pid >>> 0] = true; }));
        daycare(s).forEach((p) => { if (p) set[p.pid >>> 0] = true; });
        return set;
      };

      const events = [];
      member.set("reset_baseline", false);
      if (cur && prev && Number.isInteger(prev.saveIndex) && !baseline) {
        for (let b = Math.max(0, prev.badges || 0) + 1; b <= Math.min(profile.maxBadges, cur.badges || 0); b++) events.push(["badge", { badge: b }]);

        const known = pidsOf(prev);
        const trainer = trainerOf(cur);
        const seen = {};
        const consider = (p) => {
          if (!p || p.isEgg || known[p.pid >>> 0] || seen[p.pid >>> 0]) return;
          seen[p.pid >>> 0] = true;
          if ((p.otId >>> 0) === trainer) events.push(["capture", { species: p.species, nickname: p.nickname }]);
        };
        party(cur).forEach(consider);
        boxes(cur).forEach((b) => (b || []).forEach(consider));

        // Bajas: solo si la snapshot se descifro entera (un Pokemon ilegible parece "desaparecido").
        const whole = (x) => x && Array.isArray(x.party) && Array.isArray(x.boxes)
          && x.boxes.length === profile.maxBoxes && x.boxes.every((box) => Array.isArray(box) && box.length === 30);
        if (!(cur.undecodable > 0) && whole(cur) && whole(prev)) {
          let dead = json(member.get("dead_pids")) || [];
          const now = pidsOf(cur);
          const gyBox = (room.getInt("graveyard_box") || profile.maxBoxes) - 1;
          const inParty = {};
          party(cur).forEach((p) => { if (p) inParty[p.pid >>> 0] = p; });
          const inGrave = {};
          ((boxes(cur)[gyBox]) || []).forEach((p) => { if (p) inGrave[p.pid >>> 0] = true; });
          party(prev).forEach((p) => {
            if (!p || p.isEgg) return;
            const pid = p.pid >>> 0;
            if (dead.indexOf(pid) >= 0) return;
            const q = inParty[pid];
            const fainted = q && !q.isEgg && q.currentHp === 0;
            if (fainted || inGrave[pid] || !now[pid]) {
              dead.push(pid);
              events.push(["death", { pid: pid, species: p.species, nickname: p.nickname }]);
            }
          });
          member.set("dead_pids", dead);
        }
      }
      if (cur && typeof cur.badges === "number") member.set("badges", Math.max(0, Math.min(profile.maxBadges, cur.badges)));

      // Reglamento: uso del equipo, vidas, eliminación y Salón de la Fama. Con la sala terminada
      // se siguen registrando medallas, capturas y bajas, pero ya no cambian el resultado.
      const rules = json(room.get("rules")) || {};
      const lives = rules.lives || { mode: "none" };
      const playing = room.getString("status") !== "finished";
      if (playing && !member.getBool("full_box") && boxes(cur).some((box) => Array.isArray(box) && box.length === 30 && box.every(Boolean))) {
        member.set("full_box", true);
      }
      if (!baseline) {
        const usage = json(member.get("usage")) || {};
        party(cur).forEach((p) => { if (p && !p.isEgg) usage[String(p.species)] = (usage[String(p.species)] || 0) + 1; });
        member.set("usage", usage);
        const moves = json(member.get("move_usage")) || {};
        party(cur).forEach((mon) => {
          if (!mon || mon.isEgg || !Array.isArray(mon.moves)) return;
          mon.moves.slice(0, 4).forEach((id) => {
            if (Number.isInteger(id) && id > 0 && id <= profile.maxMoves) moves[id] = (moves[id] || 0) + 1;
          });
        });
        member.set("move_usage", moves);
      }
      let winner = null;
      let groupOut = false;
      if (playing && !member.getBool("eliminated")) {
        const { PRESETS } = require(`${__hooks}/lib/rules.js`);
        const { grantSpin, randomSpecies } = require(`${__hooks}/lib/roulette.js`);
        const { createEdit } = require(`${__hooks}/lib/edits.js`);
        const rewards = Object.assign({}, PRESETS.clasico, rules);
        const awarded = new Set(json(member.get("rewarded_badges")) || []);
        let coins = 0;
        events.forEach(([kind, payload]) => {
          if (kind === "capture") coins += rewards.coins.capture;
          if (kind !== "badge" || awarded.has(payload.badge)) return;
          awarded.add(payload.badge);
          coins += rewards.coins.badge;
          if (rewards.afterBadge === "roulette") grantSpin(app, room, member, payload.badge, rewards);
          if (rewards.afterBadge === "egg") {
            createEdit(app, room, member, { op: "give_egg", species: randomSpecies(rewards.noLegendaries, profile.platform === "nds") }, "badge");
          }
        });
        if (awarded.size) member.set("rewarded_badges", Array.from(awarded));
        if (coins) member.set("pokedollars", member.getInt("pokedollars") + coins);
        const deaths = events.filter((ev) => ev[0] === "death");
        const spend = (left) => {
          deaths.forEach((d) => {
            if (left > 0) { left--; events.push(["life_lost", { pid: d[1].pid, species: d[1].species, lives: left }]); }
          });
          return left;
        };
        if (lives.mode === "player" && deaths.length) {
          const left = spend(member.getInt("lives"));
          member.set("lives", left);
          if (left === 0) { member.set("eliminated", true); events.push(["eliminated", {}]); }
        } else if (lives.mode === "group" && deaths.length) {
          const left = spend(room.getInt("group_lives"));
          room.set("group_lives", left);
          app.save(room);
          groupOut = left === 0;
        }
        const ending = rules.ending || "hall_of_fame";
        // El requisito de la Liga puede ser inferior al total de medallas del juego.
        if (prev && !baseline && qualifiesForHallOfFame(prev, cur, profile) && !member.getBool("hall_of_fame") &&
            !member.getBool("eliminated") && !groupOut && ending === "hall_of_fame") {
          member.set("hall_of_fame", true);
          events.push(["hall_of_fame", {}]);
          winner = member.id;
        }
      }

      const col = app.findCollectionByNameOrId("events");
      events.forEach((ev) => {
        const r = new Record(col);
        r.set("room", room.id);
        r.set("member", member.id);
        r.set("kind", ev[0]);
        r.set("payload", ev[1]);
        app.save(r);
      });
      app.save(member);
      if (playing) {
        const { finishRoom } = require(`${__hooks}/lib/ending.js`);
        const all = app.findRecordsByFilter("members", "room = {:r}", "", 0, 0, { r: room.id });
        if (groupOut) {
          all.forEach((m) => {
            if (m.getBool("eliminated")) return;
            m.set("eliminated", true);
            app.save(m);
            const r = new Record(col);
            r.set("room", room.id);
            r.set("member", m.id);
            r.set("kind", "eliminated");
            r.set("payload", { actor_user: member.getString("user") });
            app.save(r);
          });
        }
        if (winner) finishRoom(app, room, winner, "hall_of_fame", member.getString("user"));
        else if (groupOut || (all.length && all.every((m) => m.id === member.id ? member.getBool("eliminated") : m.getBool("eliminated")))) {
          finishRoom(app, room, null, "all_eliminated", member.getString("user"));
        }
      }
      const old = app.findRecordsByFilter("snapshots", "member = {:m}", "-@rowid", 1000, KEEP, { m: member.id });
      old.forEach((o) => app.delete(o));
    } finally {
      e.app = originalApp;
    }
  });
}, "snapshots");

routerAdd("GET", "/api/lockemon/rooms/{id}/backup", (e) => {
  const { findMembership } = require(`${__hooks}/lib/members.js`);
  const { readStoredSave, readProgress } = require(`${__hooks}/lib/snapshot_progress.js`);
  const { requireProfile } = require(`${__hooks}/lib/save_progress.js`);
  const member = findMembership(e.app, e.request.pathValue("id"), e.auth.id);
  if (!member) throw new ForbiddenError("Solo puedes descargar tu propio guardado");

  const game = e.app.findRecordById("rooms", member.getString("room")).getString("game");
  const profile = requireProfile(game);
  const snapshots = e.app.findRecordsByFilter("snapshots", "member = {:m} && sav != ''",
    "-@rowid", 10, 0, { m: member.id });
  for (const snapshot of snapshots) {
    const bytes = readStoredSave(e.app, snapshot, profile);
    const progress = bytes && readProgress(bytes, game, profile);
    if (!progress) continue;
    const headers = e.response.header();
    headers.set("Cache-Control", "no-store");
    headers.set("X-Lockemon-Save-Index", String(progress.saveIndex));
    headers.set("X-Lockemon-Save-Created", snapshot.getString("created"));
    return e.blob(200, "application/octet-stream", bytes);
  }
  throw new NotFoundError("No hay ningún guardado en la nube");
}, $apis.requireAuth());
