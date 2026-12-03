const secret = () => {
  const value = $os.getenv("LOCKEMON_BETA_SECRET");
  if (!value) throw new Error("Falta LOCKEMON_BETA_SECRET");
  return value;
};

// Bits a cero al inicio de un hash en hexadecimal. Un carácter no hexadecimal corta la cuenta.
const leadingZeroBits = (hex) => {
  let bits = 0;
  for (const ch of String(hex)) {
    const nibble = parseInt(ch, 16);
    if (Number.isNaN(nibble)) return bits;
    if (nibble !== 0) return bits + Math.clz32(nibble) - 28;
    bits += 4;
  }
  return bits;
};

const signChallenge = (nonce, bits, expires) => $security.hs256(`${nonce}|${bits}|${expires}`, secret());

const verifyChallenge = ({ nonce, bits, expires, sig }) =>
  typeof sig === "string" && $security.equal(signChallenge(nonce, bits, expires), sig);

const intEnv = (name, fallback) => {
  const value = parseInt($os.getenv(name), 10);
  return Number.isInteger(value) && value >= 0 ? value : fallback;
};
const limit = () => intEnv("LOCKEMON_BETA_LIMIT", 100);
const releaseDir = () => $os.getenv("LOCKEMON_RELEASE_DIR") || "/pb/release";
const apkPath = () => `${releaseDir()}/lockemon.apk`;

// fileFS sirve el APK sin cargarlo entero en memoria y admite Range para reanudar.
const serveApk = (e, filename) => {
  const header = e.response.header();
  header.set("Content-Type", "application/vnd.android.package-archive");
  header.set("Content-Disposition", `attachment; filename="${filename}"`);
  return e.fileFS($os.dirFS(releaseDir()), "lockemon.apk");
};

// Fecha en el formato en que PocketBase guarda los campos date, para comparar en filtros.
const pbDate = (ms) => new Date(ms).toISOString().replace("T", " ");

const redeemedCount = (app) => app.countRecords("beta_downloads", $dbx.exp("redeemed != ''"));

const status = (app) => {
  let apk = true;
  try { $os.stat(apkPath()); } catch (_) { apk = false; }
  const remaining = Math.max(0, limit() - redeemedCount(app));
  return { apk, open: apk && remaining > 0, remaining, limit: limit(), bits: intEnv("LOCKEMON_BETA_BITS", 20) };
};

const requireOpen = (s) => {
  if (!s.apk) throw new ApiError(503, "La beta aún no está abierta");
  if (!s.open) throw new ApiError(410, "Ya no quedan plazas en la beta");
  return s;
};

// Purga de privacidad. Las descargas canjeadas se quedan sin hash de IP pero siguen contando plazas;
// borrarlas reabriría plazas pasados 30 días.
const purge = (app, now) => {
  const day = 24 * 60 * 60 * 1000;
  const run = (sql, ms) => app.db().newQuery(sql).bind({ before: pbDate(now - ms) }).execute();
  run("DELETE FROM beta_downloads WHERE created < {:before} AND redeemed = ''", 30 * day);
  run("UPDATE beta_downloads SET ip_hash = '' WHERE created < {:before} AND redeemed != ''", 30 * day);
  run("DELETE FROM beta_nonces WHERE created < {:before}", day);
  run("DELETE FROM signup_ips WHERE created < {:before}", day);
};

module.exports = {
  leadingZeroBits, signChallenge, verifyChallenge, limit, apkPath, releaseDir, serveApk, pbDate, redeemedCount, status, requireOpen, purge,
};
