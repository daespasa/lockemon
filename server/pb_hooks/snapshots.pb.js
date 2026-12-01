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
      if (!cur) throw new BadRequestError("Falta el resumen de la partida");

      // Validar ANTES de guardar: un rechazo no deja fila ni fichero sav.
      const p = app.findRecordsByFilter("snapshots", "member = {:m}", "-@rowid", 1, 0, { m: member.id });
      const prev = p.length ? json(p[0].get("summary")) : null;

      if ((!Number.isInteger(cur.saveIndex) || cur.saveIndex < 0 || cur.saveIndex > 0xffffffff)) {
        throw new BadRequestError("El resumen necesita un saveIndex de la partida");
      }
      // Nueva base (sin eventos): otra partida (cambia el ID de entrenador) o reinicio pedido por el admin.
      const otherGame = (k) => prev && Number.isInteger(prev[k]) && Number.isInteger(cur[k]) && prev[k] !== cur[k];
      const baseline = !!prev && (otherGame("trainerId") || otherGame("secretId") || member.getBool("reset_baseline"));
      if (prev && Number.isInteger(prev.saveIndex) && !baseline) {
        const delta = (cur.saveIndex - prev.saveIndex) >>> 0;
        if (delta === 0 || delta >= 0x80000000) {
          throw new ApiError(409, "Partida duplicada o anterior a la vigente");
        }
      }

      e.next();

      const party = (s) => (s && Array.isArray(s.party) ? s.party : []);
      const boxes = (s) => (s && Array.isArray(s.boxes) ? s.boxes : []);
      // La Guarderia cuenta como presente: ni baja ni captura nueva.
      const daycare = (s) => (s && Array.isArray(s.daycare) ? s.daycare : []);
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
        for (let b = Math.max(0, prev.badges || 0) + 1; b <= Math.min(8, cur.badges || 0); b++) events.push(["badge", { badge: b }]);

        const known = pidsOf(prev);
        const trainer = ((cur.trainerId >>> 0) + (cur.secretId >>> 0) * 65536) >>> 0;
        const seen = {};
        const consider = (p) => {
          if (!p || p.isEgg || known[p.pid >>> 0] || seen[p.pid >>> 0]) return;
          seen[p.pid >>> 0] = true;
          if ((p.otId >>> 0) === trainer) events.push(["capture", { species: p.species, nickname: p.nickname }]);
        };
        party(cur).forEach(consider);
        boxes(cur).forEach((b) => (b || []).forEach(consider));

        // Bajas: solo si la snapshot se descifro entera (un Pokemon ilegible parece "desaparecido").
        const whole = (x) => x && Array.isArray(x.party) && Array.isArray(x.boxes) && x.boxes.length === 14;
        if (!(cur.undecodable > 0) && whole(cur) && whole(prev)) {
          let dead = json(member.get("dead_pids")) || [];
          const now = pidsOf(cur);
          const gyBox = (room.getInt("graveyard_box") || 14) - 1;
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
      if (cur && typeof cur.badges === "number") member.set("badges", Math.max(0, Math.min(8, cur.badges)));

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
      const old = app.findRecordsByFilter("snapshots", "member = {:m}", "-@rowid", 1000, KEEP, { m: member.id });
      old.forEach((o) => app.delete(o));
    } finally {
      e.app = originalApp;
    }
  });
}, "snapshots");
