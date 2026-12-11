routerAdd("GET", "/api/lockemon/rooms/{id}/economy", (e) => {
  const { MISSIONS, calendar, receipt, shopRotation } = require(`${__hooks}/lib/economy.js`);
  const { requireProfile } = require(`${__hooks}/lib/save_progress.js`);
  const room = e.request.pathValue("id");
  const member = e.app.findRecordsByFilter("members", "room = {:room} && user = {:user}", "", 1, 0, { room, user: e.auth.id })[0];
  if (!member) throw new NotFoundError("Sala desconocida.");
  const now = new Date();
  const progress = calendar(e.app, member.id, now, member.getInt("badges"));
  const record = e.app.findRecordById("rooms", room);
  const rules = JSON.parse(String(record.get("rules") || "null"));
  const nds = requireProfile(record.getString("game")).platform === "nds";
  const rotation = rules?.shop?.open === false ? null : shopRotation(room, now, nds);
  if (rotation) rotation.offers.forEach((offer) => {
    offer.purchased = Boolean(receipt(e.app, member.id, `offer-${offer.id}`));
  });
  return e.json(200, {
    ...progress,
    shopRotation: rotation,
    missions: MISSIONS.map(({ id, badges, coins }) => ({
      id, badges, coins, ready: progress.badges >= badges,
      claimed: Boolean(receipt(e.app, member.id, `mission-${id}`)),
    })),
    dailyClaimed: Boolean(receipt(e.app, member.id, `daily-${progress.day}`)),
    scratchClaimed: Boolean(receipt(e.app, member.id, `scratch-${progress.day}`)),
    gachaClaimed: Boolean(receipt(e.app, member.id, `gacha-${progress.day}`)),
  });
}, $apis.requireAuth());

routerAdd("POST", "/api/lockemon/rooms/{id}/economy", (e) => {
  const { calendar, receipt, resolveAction, reward, shopRotation, offerReceiptKey } = require(`${__hooks}/lib/economy.js`);
  const { requireProfile } = require(`${__hooks}/lib/save_progress.js`);
  const { resolveRules } = require(`${__hooks}/lib/rules.js`);
  const { randomSpecies } = require(`${__hooks}/lib/roulette.js`);
  const { createEdit } = require(`${__hooks}/lib/edits.js`);
  const { action, item, nonce } = e.requestInfo().body || {};
  const roomId = e.request.pathValue("id");
  let result;
  e.app.runInTransaction((app) => {
    const member = app.findRecordsByFilter("members", "room = {:room} && user = {:user}", "", 1, 0, { room: roomId, user: e.auth.id })[0];
    if (!member) throw new NotFoundError("Sala desconocida.");
    const room = app.findRecordById("rooms", roomId);
    const { generation, platform } = requireProfile(room.getString("game"));
    const nds = platform === "nds";
    const rules = resolveRules({}, JSON.parse(String(room.get("rules") || "null")));
    const now = new Date();
    const isOffer = action === "shop_offer";
    const actionSpec = isOffer
      ? { key: offerReceiptKey(item, nonce), item }
      : resolveAction(rules, calendar(app, member.id, now, member.getInt("badges")), action, item, nonce);
    const previous = receipt(app, member.id, actionSpec.key);
    if (previous) {
      result = JSON.parse(String(previous.get("result")));
      if (isOffer && result.nonce !== nonce) throw new ApiError(409, "Ya compraste esta oferta.");
      if (action === "shop" && result.item !== item) throw new BadRequestError("Identificador de compra ya utilizado.");
      return;
    }
    if (room.getString("status") === "finished" || member.getBool("eliminated")) {
      throw new BadRequestError("Tu participación en el locke ha terminado.");
    }
    const offer = isOffer ? shopRotation(roomId, now, nds).offers.find((entry) => entry.id === item) : null;
    if (isOffer && (!rules.shop.open || !offer)) throw new ApiError(409, "La oferta ya no está disponible.");
    const balance = member.getInt("pokedollars");
    const price = offer?.price ?? (actionSpec.price || 0);
    if (balance < price) throw new BadRequestError("No tienes suficientes pokédólares.");
    const coins = action === "scratch" ? [0, 50, 100, 200][Math.floor(Math.random() * 4)] : (actionSpec.coins || 0);
    const op = offer ? { op: "give_item", item: offer.item, qty: 1 } : reward(action, item, rules, randomSpecies, generation);
    if (op) createEdit(app, room, member, op, isOffer ? "shop" : action);
    const newBalance = balance - price + coins;
    if (newBalance !== balance) {
      member.set("pokedollars", newBalance);
      app.save(member);
    }
    result = { action, coins, price, item: actionSpec.item || "", nonce: action === "shop" || isOffer ? nonce : "", op };
    const completed = new Record(app.findCollectionByNameOrId("economy_receipts"));
    completed.set("member", member.id);
    completed.set("key", actionSpec.key);
    completed.set("result", result);
    app.save(completed);
  });
  return e.json(200, result);
}, $apis.requireAuth());
