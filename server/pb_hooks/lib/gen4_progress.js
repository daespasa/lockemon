// Sinnoh usa un pie de 20 bytes (contador global y de bloque).
// HGSS usa un pie de 16 bytes con un contador compartido por los dos bloques.
const SRAM_SIZE = 0x80000;
const PARTITION = 0x40000;
const LAYOUT = {
  dp:   { general: 0xc100, storage: 0xc100, storageSize: 0x121e0, crcFooter: 20, trainer: 0x64 },
  pt:   { general: 0xcf2c, storage: 0xcf2c, storageSize: 0x121e4, crcFooter: 20, trainer: 0x68 },
  hgss: { general: 0xf628, storage: 0xf700, storageSize: 0x12310, crcFooter: 16, trainer: 0x64 },
};

const u16 = (bytes, i) => bytes[i] | (bytes[i + 1] << 8);
const u32 = (bytes, i) => (u16(bytes, i) | (u16(bytes, i + 2) << 16)) >>> 0;

function crc16(bytes, start, end) {
  let crc = 0xffff;
  for (let i = start; i < end; i++) {
    let v = (crc >>> 8) ^ bytes[i];
    v ^= v >>> 4;
    crc = ((crc << 8) ^ (v << 12) ^ (v << 5) ^ v) & 0xffff;
  }
  return crc;
}

function readBlock(bytes, start, length, crcFooter, id) {
  const end = start + length;
  const magic = u32(bytes, end - 8);
  if (u32(bytes, end - 12) !== length || (magic !== 0x20060623 && magic !== 0x20070903) ||
      u16(bytes, end - 4) !== id || crc16(bytes, start, end - crcFooter) !== u16(bytes, end - 2)) return null;
  return { start, major: crcFooter === 16 ? 0 : u32(bytes, end - 20), minor: u32(bytes, end - 16) };
}

function compareCounter(a, b) {
  if (a === 0xffffffff && b === 0) return -1;
  if (a === 0 && b === 0xffffffff) return 1;
  return a - b;
}

function activeGeneral(bytes, layout, johto) {
  const bases = [0, PARTITION];
  const storageBlocks = bases.map((base) =>
    readBlock(bytes, base + layout.storage, layout.storageSize, layout.crcFooter, 1));
  let selected = null;
  let selectedStorage = null;
  for (const [slot, base] of bases.entries()) {
    const general = readBlock(bytes, base, layout.general, layout.crcFooter, 0);
    if (!general) continue;
    for (const storage of johto ? [storageBlocks[slot]] : storageBlocks) {
      if (!storage || (johto ? general.minor !== storage.minor : general.major !== storage.major)) continue;
      if (!selected || (compareCounter(general.major, selected.major) ||
          compareCounter(general.minor, selected.minor) ||
          compareCounter(storage.minor, selectedStorage.minor)) > 0) {
        selected = general;
        selectedStorage = storage;
      }
    }
  }
  return selected;
}

function readGen4Progress(bytes, family) {
  const layout = LAYOUT[family];
  if (!layout || bytes.length !== SRAM_SIZE) return null;
  const general = activeGeneral(bytes, layout, family === "hgss");
  if (!general) return null;
  const trainer = general.start + layout.trainer;
  const flags = bytes[trainer + 0x1a] | (family === "hgss" ? bytes[trainer + 0x1f] << 8 : 0);
  let badges = 0;
  for (let bits = flags; bits; bits &= bits - 1) badges++;
  return {
    trainerId: u16(bytes, trainer + 0x10),
    secretId: u16(bytes, trainer + 0x12),
    playSeconds: u16(bytes, trainer + 0x22) * 3600 + bytes[trainer + 0x24] * 60 + bytes[trainer + 0x25],
    saveIndex: general.minor,
    badges,
    hallOfFame: (bytes[trainer + 0x1d] & 1) !== 0,
  };
}

module.exports = { readGen4Progress, SRAM_SIZE, crc16 };
