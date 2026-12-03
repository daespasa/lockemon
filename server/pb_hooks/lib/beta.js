const secret = () => {
  const value = $os.getenv("LOCKEMON_BETA_SECRET");
  if (!value) throw new Error("Falta LOCKEMON_BETA_SECRET");
  return value;
};

// Bits a cero al inicio de un hash en hexadecimal.
const leadingZeroBits = (hex) => {
  let bits = 0;
  for (const ch of String(hex)) {
    const nibble = parseInt(ch, 16);
    if (nibble !== 0) return bits + Math.clz32(nibble) - 28;
    bits += 4;
  }
  return bits;
};

const signChallenge = (nonce, bits, expires) => $security.hs256(`${nonce}|${bits}|${expires}`, secret());

const verifyChallenge = ({ nonce, bits, expires, sig }) =>
  typeof sig === "string" && $security.equal(signChallenge(nonce, bits, expires), sig);

module.exports = { leadingZeroBits, signChallenge, verifyChallenge };
