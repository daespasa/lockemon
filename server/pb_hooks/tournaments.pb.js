/// <reference path="../pb_data/types.d.ts" />

routerAdd("POST", "/api/lockemon/tournaments", (e) =>
  require(`${__hooks}/lib/tournaments.js`).handle(e, "create"), $apis.requireAuth());
routerAdd("POST", "/api/lockemon/tournaments/{id}/entry", (e) =>
  require(`${__hooks}/lib/tournaments.js`).handle(e, "entry"), $apis.requireAuth());
routerAdd("POST", "/api/lockemon/tournaments/{id}/draw", (e) =>
  require(`${__hooks}/lib/tournaments.js`).handle(e, "draw"), $apis.requireAuth());
routerAdd("POST", "/api/lockemon/tournaments/matches/{id}/result", (e) =>
  require(`${__hooks}/lib/tournaments.js`).handle(e, "result"), $apis.requireAuth());

routerAdd("POST", "/api/lockemon/tournaments/matches/{id}/battle", (e) =>
  require(`${__hooks}/lib/tournament_battle.js`).handle(e), $apis.requireAuth());
