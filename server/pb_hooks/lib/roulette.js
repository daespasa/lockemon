const json = (v) => (v == null || v === "" ? null : JSON.parse(String(v)));
const LEGENDARIES = new Set([144, 145, 146, 150, 151, 243, 244, 245, 249, 250, 251,
  401, 402, 403, 404, 405, 406, 407, 408, 409, 410]);
const PRIZES = [
  "rare-candy", "mystery-egg", "revive", "coins-300", "lose-item", "random-pokemon", "nothing", "random-tm",
];

const randomIndex = (size) => Math.floor(Math.random() * size);

const randomSpecies = (noLegendaries) => {
  const choices = [];
  for (let id = 1; id <= 411; id++) {
    if ((id <= 251 || id >= 277) && (!noLegendaries || !LEGENDARIES.has(id))) choices.push(id);
  }
  return choices[randomIndex(choices.length)];
};

const grantSpin = (app, room, member, badge, rules) => {
  const options = rules.roulette.filter((slot) => PRIZES.includes(slot.prize) && slot.weight > 0);
  if (!options.length || app.findRecordsByFilter(
    "roulette_spins", "member = {:m} && badge = {:b}", "", 1, 0, { m: member.id, b: badge },
  ).length) return;
  const r = new Record(app.findCollectionByNameOrId("roulette_spins"));
  r.set("room", room.id);
  r.set("member", member.id);
  r.set("badge", badge);
  r.set("options", options);
  r.set("no_legendaries", rules.noLegendaries);
  app.save(r);
};

const resolveSpin = (app, room, member, spin, createEdit, lastSummary) => {
  const options = json(spin.get("options"));
  let ticket = randomIndex(options.reduce((sum, option) => sum + option.weight, 0));
  const index = options.findIndex((option) => (ticket -= option.weight) < 0);
  const prize = options[index].prize;
  const result = { prize, index };
  let op = null;
  switch (prize) {
    case "rare-candy": op = { op: "give_item", item: 68, qty: 1 }; break;
    case "revive": op = { op: "give_item", item: 24, qty: 1 }; break;
    case "random-tm": op = { op: "give_item", item: 289 + randomIndex(50), qty: 1 }; break;
    case "mystery-egg": op = { op: "give_egg", species: randomSpecies(spin.getBool("no_legendaries")) }; break;
    case "random-pokemon":
      op = { op: "give_pokemon", species: randomSpecies(spin.getBool("no_legendaries")), level: 5 };
      break;
    case "coins-300":
      member.set("pokedollars", member.getInt("pokedollars") + 300);
      app.save(member);
      break;
    case "lose-item": {
      const summary = lastSummary(app, member.id) || {};
      const slots = (summary.bag?.items || []).filter((s) => Number.isInteger(s.item) && s.item >= 1 && s.item <= 376 && s.quantity > 0);
      if (slots.length) op = { op: "remove_item", item: slots[randomIndex(slots.length)].item, qty: 1 };
      else result.emptyBag = true;
      break;
    }
  }
  if (op) {
    createEdit(app, room, member, op, "roulette");
    result.op = op;
  }
  spin.set("result", result);
  app.save(spin);
  const event = new Record(app.findCollectionByNameOrId("events"));
  event.set("room", room.id);
  event.set("member", member.id);
  event.set("kind", "roulette");
  event.set("payload", result);
  app.save(event);
  return result;
};

module.exports = { grantSpin, resolveSpin, randomSpecies, PRIZES };
