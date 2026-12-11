const MISSIONS = [
  { id: "first-badge", badges: 1, coins: 300 },
  { id: "four-badges", badges: 4, coins: 600 },
  { id: "eight-badges", badges: 8, coins: 1000 },
];
const SHOP_ITEMS = { potion: 13, "rare-candy": 68, revive: 24, "mystery-egg": 0 };

const NDS_ITEM_IDS = { 2: 2, 13: 17, 19: 23, 20: 24, 24: 28, 25: 29, 34: 38, 36: 40, 68: 50, 69: 51 };
const rewardItem = (gbaId, nds) => nds ? NDS_ITEM_IDS[gbaId] : gbaId;

const DAY_MS = 86400000;
const SPECIAL_STOCK = [
  { item: 2, regularPrice: 1200, price: 900 },
  { item: 19, regularPrice: 2400, price: 1800 },
  { item: 20, regularPrice: 1800, price: 1350 },
  { item: 25, regularPrice: 3000, price: 2250 },
  { item: 34, regularPrice: 1500, price: 1050 },
  { item: 36, regularPrice: 3000, price: 2100 },
  { item: 69, regularPrice: 3600, price: 2520 },
];

const shopRotation = (roomId, now, nds = false) => {
  const dayIndex = Math.floor(now.getTime() / DAY_MS);
  const day = now.toISOString().slice(0, 10);
  let seed = 0;
  for (let i = 0; i < roomId.length; i++) seed = (Math.imul(seed, 31) + roomId.charCodeAt(i)) >>> 0;
  const start = (seed + dayIndex * 2) % SPECIAL_STOCK.length;
  const offers = [0, 1].map((delta) => {
    const entry = SPECIAL_STOCK[(start + delta) % SPECIAL_STOCK.length];
    const item = rewardItem(entry.item, nds);
    return { ...entry, item, id: `${day}-${item}` };
  });
  return { endsInMs: (dayIndex + 1) * DAY_MS - now.getTime(), offers };
};

const offerReceiptKey = (id, nonce) => {
  if (typeof id !== "string" || !/^\d{4}-\d{2}-\d{2}-\d{1,3}$/.test(id) ||
      typeof nonce !== "string" || !/^[a-f0-9-]{36}$/.test(nonce)) {
    throw new BadRequestError("Oferta o identificador de compra no válido.");
  }
  return `offer-${id}`;
};

const first = (app, table, filter, params) =>
  app.findRecordsByFilter(table, filter, "", 1, 0, params)[0];

const receipt = (app, member, key) =>
  first(app, "economy_receipts", "member = {:member} && key = {:key}", { member, key });

const calendar = (app, member, now, badges) => {
  const day = now.toISOString().slice(0, 10);
  const mid = new Date(`${day}T00:00:00.000Z`);
  const start = mid.toISOString().replace("T", " ");
  const end = new Date(mid.getTime() + DAY_MS).toISOString().replace("T", " ");
  const dailyCapture = first(app, "events",
    "member = {:member} && kind = 'capture' && created >= {:start} && created < {:end}", { member, start, end });
  return { day, badges, dailyReady: Boolean(dailyCapture) };
};

const resolveAction = (rules, progress, action, item, nonce) => {
  const side = rules.sideRewards;
  switch (action) {
    case "shop": {
      if (!rules.shop.open) throw new BadRequestError("La tienda está cerrada.");
      if (typeof nonce !== "string" || !/^[a-f0-9-]{36}$/.test(nonce)) throw new BadRequestError("Compra sin identificador.");
      const entry = rules.shop.items.find((product) => product.item === item);
      if (!entry || !Object.prototype.hasOwnProperty.call(SHOP_ITEMS, item)) throw new BadRequestError("Objeto fuera del catálogo.");
      return { key: `shop-${nonce}`, price: entry.price, item };
    }
    case "mission": {
      const mission = MISSIONS.find(({ id }) => id === item);
      if (side.missions && mission && progress.badges >= mission.badges) {
        return { key: `mission-${mission.id}`, coins: mission.coins, item: mission.id };
      }
      break;
    }
    case "daily":
      if (side.daily && progress.dailyReady) return { key: `daily-${progress.day}`, coins: 150 };
      break;
    case "scratch":
      if (side.scratch) return { key: `scratch-${progress.day}` };
      break;
    case "gacha":
      if (side.gacha) return { key: `gacha-${progress.day}`, price: side.gachaPrice };
      break;
  }
  throw new BadRequestError("Esta recompensa todavía no está disponible.");
};

const reward = (action, item, rules, randomSpecies, generation = 3) => {
  if (action === "shop") {
    return SHOP_ITEMS[item] > 0
      ? { op: "give_item", item: rewardItem(SHOP_ITEMS[item], generation !== 3), qty: 1 }
      : { op: "give_egg", species: randomSpecies(rules.noLegendaries, generation) };
  }
  if (action === "gacha") return { op: "give_egg", species: randomSpecies(rules.noLegendaries, generation) };
  return null;
};

module.exports = { MISSIONS, calendar, receipt, resolveAction, reward, shopRotation, offerReceiptKey, rewardItem };
