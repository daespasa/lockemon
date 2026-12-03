// HMAC de la IP del cliente (e.realIP() respeta el proxy de confianza). Nunca se guarda la IP en claro.
const ipHash = (e) => {
  const secret = $os.getenv("LOCKEMON_IP_SECRET");
  if (!secret) throw new Error("Falta LOCKEMON_IP_SECRET");
  return $security.hs256(e.realIP(), secret);
};

module.exports = { ipHash };
