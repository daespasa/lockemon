// Mismo formato de SRAM que core-gen3/SaveFile y SaveReader.
const SRAM_SIZE = 0x20000;
const MAX_SAVE_SIZE = 262144;
const SECTION_SIZE = 0x1000;
const SECTION_DATA = 3968;
const SECTION_LENGTHS = [3884, 3968, 3968, 3968, 3848, 3968, 3968, 3968, 3968, 3968, 3968, 3968, 3968, 2000];

const u16 = (bytes, o) => bytes[o] | (bytes[o + 1] << 8);
const u32 = (bytes, o) => (u16(bytes, o) | (u16(bytes, o + 2) << 16)) >>> 0;

function scanSlot(bytes, base) {
  const sections = Array(SECTION_LENGTHS.length).fill(-1);
  const index = u32(bytes, base + 0xffc);
  for (let i = 0; i < sections.length; i++) {
    const start = base + i * SECTION_SIZE;
    const id = u16(bytes, start + 0xff4);
    if (id >= sections.length || sections[id] !== -1
      || u32(bytes, start + 0xff8) !== 0x08012025
      || u32(bytes, start + 0xffc) !== index) return null;
    let sum = 0;
    for (let offset = 0; offset < SECTION_LENGTHS[id]; offset += 4) {
      sum = (sum + u32(bytes, start + offset)) >>> 0;
    }
    const checksum = ((sum >>> 16) + (sum & 0xffff)) & 0xffff;
    if (checksum !== u16(bytes, start + 0xff6)) return null;
    sections[id] = start;
  }
  return { sections, index };
}

function readEmeraldProgress(bytes) {
  if (bytes.length < SRAM_SIZE || bytes.length > MAX_SAVE_SIZE) return null;
  const first = scanSlot(bytes, 0);
  const second = scanSlot(bytes, 0xe000);
  const active = second && (!first || second.index > first.index) ? second : first;
  if (!active) return null;

  const block2 = active.sections[0];
  const flag = (id) => {
    const offset = 0x1270 + (id >>> 3);
    const section = active.sections[1 + Math.floor(offset / SECTION_DATA)];
    return (bytes[section + offset % SECTION_DATA] >>> (id & 7)) & 1;
  };
  let badges = 0;
  for (let i = 0; i < 8; i++) badges += flag(0x867 + i);
  return {
    badges,
    hallOfFame: flag(0x864) === 1,
    trainerId: u16(bytes, block2 + 0x0a),
    secretId: u16(bytes, block2 + 0x0c),
    playSeconds: u16(bytes, block2 + 0x0e) * 3600 + bytes[block2 + 0x10] * 60 + bytes[block2 + 0x11],
    saveIndex: active.index,
  };
}

module.exports = { readEmeraldProgress, SRAM_SIZE, MAX_SAVE_SIZE };
