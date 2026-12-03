const encoder = new TextEncoder();
const batchSize = 32;

function meetsDifficulty(buffer, bits) {
  const bytes = new Uint8Array(buffer);
  const wholeBytes = Math.floor(bits / 8);
  for (let index = 0; index < wholeBytes; index++) {
    if (bytes[index] !== 0) return false;
  }
  return bits % 8 === 0 || bytes[wholeBytes] >>> (8 - bits % 8) === 0;
}

self.onmessage = async ({ data: { nonce, bits } }) => {
  for (let start = 0; ; start += batchSize) {
    const hashes = await Promise.all(Array.from({ length: batchSize }, (_, offset) =>
      crypto.subtle.digest("SHA-256", encoder.encode(`${nonce}:${start + offset}`)),
    ));
    const winner = hashes.findIndex((hash) => meetsDifficulty(hash, bits));
    if (winner !== -1) {
      self.postMessage({ counter: start + winner });
      return;
    }
  }
};
