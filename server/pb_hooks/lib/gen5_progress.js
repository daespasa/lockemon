const blocks = require("./gen5_blocks.js");
const { crc16 } = require("./gen4_progress.js");

const SRAM_SIZE = 0x80000;
const layouts = {
  bw: { stride: 0x24000, badges: 0x21204 },
  b2w2: { stride: 0x26000, badges: 0x21104 },
};

const u16 = (bytes, i) => bytes[i] | (bytes[i + 1] << 8);
const u32 = (bytes, i) => (u16(bytes, i) | (u16(bytes, i + 2) << 16)) >>> 0;

function readSlot(bytes, base, entries) {
  for (const [offset, length, local, mirror] of entries) {
    const expected = u16(bytes, base + local);
    if (expected !== u16(bytes, base + mirror) || expected !== crc16(bytes, base + offset, base + offset + length)) return null;
  }
  const [offset, length] = entries[entries.length - 1];
  return { base, saveIndex: u32(bytes, base + offset + length) };
}

function readGen5Progress(bytes, family) {
  const layout = layouts[family];
  if (!layout || bytes.length !== SRAM_SIZE) return null;
  const primary = readSlot(bytes, 0, blocks[family]);
  const backup = readSlot(bytes, layout.stride, blocks[family]);
  const active = !primary || (backup && ((backup.saveIndex - primary.saveIndex) | 0) > 0) ? backup : primary;
  if (!active) return null;
  const { base, saveIndex } = active;
  const trainer = base + 0x19400;
  let badges = 0;
  for (let bits = bytes[base + layout.badges]; bits; bits &= bits - 1) badges++;
  return {
    trainerId: u16(bytes, trainer + 0x14),
    secretId: u16(bytes, trainer + 0x16),
    playSeconds: u16(bytes, trainer + 0x24) * 3600 + bytes[trainer + 0x26] * 60 + bytes[trainer + 0x27],
    saveIndex,
    badges,
    hallOfFame: u32(bytes, base + 0x1d93c) !== 0 || u32(bytes, base + 0x1d940) !== 0,
  };
}

module.exports = { readGen5Progress };
