// Reglamento de la sala: reglamentos de serie y validación de los cambios (overrides).
// La sala guarda el reglamento ya resuelto, así cambiar un reglamento de serie no altera salas en curso.

const CLASICO = {
  version: 1,
  preset: "clasico",
  lives: { mode: "none", count: 0 },
  levelCap: { mode: "leader", level: 0 },
  ending: "hall_of_fame",
  afterBadge: "roulette",
  captureRules: { firstOnly: true, duplicates: true, shiny: true, nicknames: true, battleItems: true, setMode: false, notes: "" },
  sideRewards: { missions: true, daily: true, scratch: true, gacha: true, gachaPrice: 400 },
  eggEvery: 2,
  randomMonEvery: 10,
  noLegendaries: true,
  coins: { badge: 300, capture: 20, cleanStretch: 100, duel: 150 },
  shop: {
    open: true,
    items: [
      { item: "potion", price: 300 },
      { item: "rare-candy", price: 1200 },
      { item: "mystery-egg", price: 3000 },
    ],
  },
  roulette: [
    { prize: "rare-candy", weight: 2 },
    { prize: "mystery-egg", weight: 1 },
    { prize: "revive", weight: 1 },
    { prize: "coins-300", weight: 2 },
    { prize: "lose-item", weight: 1 },
    { prize: "random-pokemon", weight: 1 },
    { prize: "nothing", weight: 2 },
    { prize: "random-tm", weight: 2 },
  ],
};

const copy = (v) => JSON.parse(JSON.stringify(v));
const withWeights = (base, weights) => base.roulette.map((s) => (s.prize in weights ? { prize: s.prize, weight: weights[s.prize] } : s));

const PRESETS = {
  clasico: CLASICO,
  tranquila: Object.assign(copy(CLASICO), {
    preset: "tranquila",
    levelCap: { mode: "free", level: 0 },
    captureRules: Object.assign(copy(CLASICO.captureRules), { nicknames: false }),
    coins: Object.assign(copy(CLASICO.coins), { badge: 400, capture: 30 }),
    shop: {
      open: true,
      items: [
        { item: "potion", price: 250 },
        { item: "rare-candy", price: 1000 },
        { item: "revive", price: 1500 },
        { item: "mystery-egg", price: 2500 },
      ],
    },
    sideRewards: Object.assign(copy(CLASICO.sideRewards), { gachaPrice: 300 }),
    noLegendaries: false,
    roulette: withWeights(CLASICO, { "mystery-egg": 2, revive: 2, "lose-item": 0, nothing: 0 }),
  }),
  altomando: Object.assign(copy(CLASICO), {
    preset: "altomando",
    lives: { mode: "player", count: 5 },
    captureRules: Object.assign(copy(CLASICO.captureRules), { battleItems: false, setMode: true }),
    coins: Object.assign(copy(CLASICO.coins), { badge: 250, capture: 15 }),
    shop: Object.assign(copy(CLASICO.shop), { open: false }),
    sideRewards: { missions: true, daily: true, scratch: false, gacha: false, gachaPrice: 500 },
    roulette: withWeights(CLASICO, { revive: 0, "lose-item": 2, nothing: 3, "random-tm": 1 }),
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
  captureRules: (v) => {
    ["firstOnly", "duplicates", "shiny", "nicknames", "battleItems", "setMode"].forEach((key) => {
      if (typeof v[key] !== "boolean") fail(`captureRules.${key}`, "true o false");
    });
    if (typeof v.notes !== "string" || v.notes.length > 2000) fail("captureRules.notes", "hasta 2000 caracteres");
    v.notes = v.notes.trim();
  },
  sideRewards: (v) => {
    ["missions", "daily", "scratch", "gacha"].forEach((key) => {
      if (typeof v[key] !== "boolean") fail(`sideRewards.${key}`, "true o false");
    });
    intIn("sideRewards.gachaPrice", v.gachaPrice, 0, 100000);
  },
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
    Object.keys(CHECKS).forEach((k) => { if (saved[k] != null) rules[k] = isObj(rules[k]) && isObj(saved[k]) ? Object.assign(rules[k], copy(saved[k])) : copy(saved[k]); });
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
  if (saved?.randomizer) rules.randomizer = saved.randomizer;
  if (body.randomizer != null) {
    if (saved) fail("randomizer", "se elige al crear la sala");
    if (!isObj(body.randomizer)) fail("randomizer", "objeto");
    const { version, seed, wild, starters, settings, seedMode = "shared" } = body.randomizer;
    intIn("randomizer.seed", seed, 1, 2147483647);
    oneOf("randomizer.version", version, [1, 2, 3]);
    oneOf("randomizer.seedMode", seedMode, ["shared", "personal"]);
    if (version === 1) {
      if (seedMode !== "shared" || settings != null ||
          typeof wild !== "boolean" || typeof starters !== "boolean" || (!wild && !starters)) {
        fail("randomizer", "elige iniciales, encuentros o ambos con semilla común");
      }
      rules.randomizer = { version, seed, wild, starters };
    } else {
      if (typeof settings !== "string" || !/^[A-Za-z0-9+/]{76,1024}={0,2}$/.test(settings) || settings.length % 4 !== 0) {
        fail("randomizer.settings", "ajustes válidos de ZX 4.6.1");
      }
      rules.randomizer = { version, seed, seedMode, settings };
      if (version === 3) {
        const source = body.randomizer.sourceSha1;
        if (typeof source !== "string" || !/^[0-9a-f]{40}$/.test(source)) fail("randomizer.sourceSha1", "huella SHA-1");
        rules.randomizer.sourceSha1 = source;
      }
    }
  }
  rules.version = 1;
  rules.preset = name;
  return rules;
};

module.exports = { PRESETS, resolveRules };
