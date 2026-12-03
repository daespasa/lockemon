/// <reference path="../pb_data/types.d.ts" />
// Actualizaciones de la app: manifiesto público y APK solo para jugadores con sesión (no gasta plazas de la beta).

routerAdd("GET", "/api/lockemon/app/latest", (e) => {
  const { releaseDir } = require(`${__hooks}/lib/beta.js`);
  let raw;
  try { raw = toString($os.readFile(`${releaseDir()}/latest.json`)); } catch (_) { throw new NotFoundError("No hay versión publicada"); }
  e.response.header().set("Cache-Control", "public, max-age=300");
  return e.json(200, JSON.parse(raw));
});

routerAdd("GET", "/api/lockemon/app/apk", (e) => {
  const { releaseDir, serveApk } = require(`${__hooks}/lib/beta.js`);
  try { $os.stat(`${releaseDir()}/lockemon.apk`); } catch (_) { throw new NotFoundError("No hay versión publicada"); }
  return serveApk(e, "lockemon.apk");
}, $apis.requireAuth());
