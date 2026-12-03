// Reglamento de la sala: reglamentos de serie y validación de los cambios (overrides).
// La sala guarda el reglamento ya resuelto, así cambiar un reglamento de serie no altera salas en curso.

const CLASICO = {
  version: 1,
  preset: "clasico",
  lives: { mode: "none", count: 0 },
  levelCap: { mode: "leader", level: 0 },
  ending: "hall_of_fame",
  afterBadge: "roulette",
  eggEvery: 2,
  randomMonEvery: 10,
  noLegendaries: true,
  coins: { badge: 300, capture: 20, cleanStretch: 100, duel: 150 },
  shop: {
    open: true,
    items: [
      { item: "potion", price: 300 },
      { item: "rare-candy", price: 1200 },
      { item: "revive", price: 1500 },
      { item: "mystery-egg", price: 3000 },
    ],
  },
  roulette: [
    { prize: "rare-candy", weight: 2 },
    { prize: "mystery-egg", weight: 1 },
    { prize: "revive", weight: 2 },
    { prize: "coins-300", weight: 2 },
    { prize: "lose-item", weight: 1 },
    { prize: "random-pokemon", weight: 1 },
    { prize: "nothing", weight: 2 },
    { prize: "random-tm", weight: 1 },
  ],
};

const copy = (v) => JSON.parse(JSON.stringify(v));
const withWeights = (base, weights) => base.roulette.map((s) => (s.prize in weights ? { prize: s.prize, weight: weights[s.prize] } : s));

const PRESETS = {
  clasico: CLASICO,
  tranquila: Object.assign(copy(CLASICO), {
    preset: "tranquila",
    levelCap: { mode: "free", level: 0 },
    roulette: withWeights(CLASICO, { "lose-item": 0, nothing: 0 }),
  }),
  altomando: Object.assign(copy(CLASICO), {
    preset: "altomando",
    lives: { mode: "player", count: 3 },
    shop: Object.assign(copy(CLASICO.shop), { open: false }),
    roulette: withWeights(CLASICO, { "lose-item": 3, nothing: 3 }),
  }),
};

const fail = (field, msg) => { throw new BadRequestError(`rules.${field}: ${msg}`); };
const isInt = (v) => typeof v === "number" && Number.isInteger(v);
const intIn = (field, v, min, max) => { if (!isInt(v) || v < min || v > max) fail(field, `entero entre ${min} y ${max}`); };
const oneOf = (field, v, values) => { if (values.indexOf(v) < 0) fail(field, `uno de ${values.join(", ")}`); };
const isObj = (v) => v != null && typeof v === "object" && !Array.isArray(v);

// Cada clave de primer nivel que se puede cambiar, con su validación sobre el valor ya fusionado.
const CHECKS = {
  lives: (v) => {
    oneOf("lives.mode", v.mode, ["none", "player", "group"]);
    if (v.mode === "none") v.count = 0; else intIn("lives.count", v.count, 1, 20);
  },
  levelCap: (v) => {
    oneOf("levelCap.mode", v.mode, ["free", "leader", "fixed"]);
    if (v.mode === "fixed") intIn("levelCap.level", v.level, 5, 100); else v.level = 0;
  },
  ending: (v) => oneOf("ending", v, ["hall_of_fame", "admin"]),
  afterBadge: (v) => oneOf("afterBadge", v, ["roulette", "egg", "none"]),
  eggEvery: (v) => intIn("eggEvery", v, 1, 50),
  randomMonEvery: (v) => intIn("randomMonEvery", v, 1, 50),
  noLegendaries: (v) => { if (typeof v !== "boolean") fail("noLegendaries", "true o false"); },
  coins: (v) => ["badge", "capture", "cleanStretch", "duel"].forEach((k) => intIn(`coins.${k}`, v[k], 0, 100000)),
  shop: (v) => {
    if (typeof v.open !== "boolean") fail("shop.open", "true o false");
    if (!Array.isArray(v.items) || v.items.length > 30) fail("shop.items", "lista de hasta 30 objetos");
    v.items.forEach((it, i) => {
      if (!isObj(it) || typeof it.item !== "string" || !/^[a-z0-9-]{1,40}$/.test(it.item)) fail(`shop.items.${i}.item`, "identificador de objeto");
      intIn(`shop.items.${i}.price`, it.price, 0, 100000);
    });
  },
  roulette: (v) => {
    if (!Array.isArray(v) || v.length < 2 || v.length > 12) fail("roulette", "de 2 a 12 casillas");
    v.forEach((s, i) => {
      if (!isObj(s) || typeof s.prize !== "string" || !/^[a-z0-9-]{1,40}$/.test(s.prize)) fail(`roulette.${i}.prize`, "identificador de premio");
      intIn(`roulette.${i}.weight`, s.weight, 0, 9);
    });
    if (!v.some((s) => s.weight > 0)) fail("roulette", "al menos una casilla con peso");
  },
};

// { preset, overrides } -> reglamento resuelto. Lanza BadRequestError("rules.<campo>: ...").
const resolveRules = (input, saved) => {
  const body = input == null ? {} : input;
  if (!isObj(body)) fail("", "objeto con preset y overrides");
  const name = body.preset == null ? (saved?.preset || "clasico") : body.preset;
  if (!Object.prototype.hasOwnProperty.call(PRESETS, name)) fail("preset", "desconocido");
  const rules = copy(PRESETS[name]);
  if (saved && saved.preset === name && body.resetPreset !== true) {
    Object.keys(CHECKS).forEach((k) => { if (saved[k] != null) rules[k] = copy(saved[k]); });
  }
  const overrides = body.overrides == null ? {} : body.overrides;
  if (!isObj(overrides)) fail("overrides", "objeto");
  Object.keys(overrides).forEach((key) => {
    if (!Object.prototype.hasOwnProperty.call(CHECKS, key)) fail(key, "opción desconocida");
    const value = overrides[key];
    rules[key] = isObj(rules[key]) && isObj(value) ? Object.assign(rules[key], copy(value)) : copy(value);
  });
  Object.keys(CHECKS).forEach((key) => {
    if (isObj(CLASICO[key]) && !isObj(rules[key])) fail(key, "objeto");
    CHECKS[key](rules[key]);
  });
  rules.version = 1;
  rules.preset = name;
  return rules;
};

module.exports = { PRESETS, resolveRules };
