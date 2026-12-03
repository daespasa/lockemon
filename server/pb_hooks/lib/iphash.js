// Normaliza la IP antes del HMAC: IPv4 completa; IPv6 solo el prefijo /64 (quien tiene un /64 rota direcciones a voluntad);
// ::ffff:a.b.c.d cuenta como IPv4.
const normalizeIp = (ip) => {
  ip = String(ip).trim().toLowerCase().split("%")[0];
  if (ip.indexOf(":") < 0) return ip;
  const mapped = ip.match(/^(?:0*:)*:ffff:(\d+\.\d+\.\d+\.\d+)$/);
  if (mapped) return mapped[1];
  const tail = ip.match(/:(\d+\.\d+\.\d+\.\d+)$/); // IPv4 incrustada: ocupa dos hextets
  if (tail) {
    const o = tail[1].split(".").map(Number);
    ip = ip.slice(0, -tail[1].length) + ((o[0] << 8) | o[1]).toString(16) + ":" + ((o[2] << 8) | o[3]).toString(16);
  }
  const halves = ip.split("::");
  const head = halves[0] ? halves[0].split(":") : [];
  const rest = halves.length > 1 && halves[1] ? halves[1].split(":") : [];
  const full = halves.length > 1 ? head.concat(Array(Math.max(0, 8 - head.length - rest.length)).fill("0"), rest) : head;
  return full.slice(0, 4).map((h) => parseInt(h || "0", 16).toString(16)).join(":") + "::/64";
};

// HMAC de la IP del cliente (e.realIP() respeta el proxy de confianza). Nunca se guarda la IP en claro.
const ipHash = (e) => {
  const secret = $os.getenv("LOCKEMON_IP_SECRET");
  if (!secret) throw new Error("Falta LOCKEMON_IP_SECRET");
  return $security.hs256(normalizeIp(e.realIP()), secret);
};

module.exports = { ipHash, normalizeIp };
