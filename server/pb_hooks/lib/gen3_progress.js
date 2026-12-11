// Mismo formato de SRAM que core-gen3/SaveFile y SaveReader.
const SRAM_SIZE = 0x20000;
const MAX_SAVE_SIZE = 262144;
const SECTION_SIZE = 0x1000;
const SECTION_DATA = 3968;
const EMERALD = { small: 0xf2c, large: 0x3d88, flags: 0x1270, badge: 0x867, clear: 0x864 };
const RUBY_SAPPHIRE = { small: 0x890, large: 0x3ac0, flags: 0x1220, badge: 0x807, clear: 0x804 };
const FIRE_RED_LEAF_GREEN = { small: 0xf24, large: 0x3d68, flags: 0xee0, badge: 0x820, clear: 0x82c };

const LAYOUTS = { emerald: EMERALD, rs: RUBY_SAPPHIRE, frlg: FIRE_RED_LEAF_GREEN };

function profileFor(game) {
  if (game === "emerald-es" || /^BPE[DEFIJS]$/.test(game)) return "emerald";
  if (/^AX[PV][DEFIJS]$/.test(game)) return "rs";
  if (/^BP[GR][DEFIJS]$/.test(game)) return "frlg";
  return null;
}

function sectionLength(id, profile) {
  if (id === 0) return profile.small;
  if (id === 4) return profile.large - 3 * SECTION_DATA;
  return id === 13 ? 2000 : SECTION_DATA;
}

const u16 = (bytes, o) => bytes[o] | (bytes[o + 1] << 8);
const u32 = (bytes, o) => (u16(bytes, o) | (u16(bytes, o + 2) << 16)) >>> 0;

function scanSlot(bytes, base, profile) {
  const sections = Array(14).fill(-1);
  const index = u32(bytes, base + 0xffc);
  for (let i = 0; i < sections.length; i++) {
    const start = base + i * SECTION_SIZE;
    const id = u16(bytes, start + 0xff4);
    if (id >= sections.length || sections[id] !== -1
      || u32(bytes, start + 0xff8) !== 0x08012025
      || u32(bytes, start + 0xffc) !== index) return null;
    let sum = 0;
    for (let offset = 0; offset < sectionLength(id, profile); offset += 4) {
      sum = (sum + u32(bytes, start + offset)) >>> 0;
    }
    const checksum = ((sum >>> 16) + (sum & 0xffff)) & 0xffff;
    if (checksum !== u16(bytes, start + 0xff6)) return null;
    sections[id] = start;
  }
  return { sections, index };
}

function readGen3Progress(bytes, game) {
  const profile = LAYOUTS[profileFor(game)];
  if (!profile) return null;
  if (bytes.length < SRAM_SIZE || bytes.length > MAX_SAVE_SIZE) return null;
  const first = scanSlot(bytes, 0, profile);
  const second = scanSlot(bytes, 0xe000, profile);
  const active = second && (!first || second.index > first.index) ? second : first;
  if (!active) return null;

  const block2 = active.sections[0];
  const flag = (id) => {
    const offset = profile.flags + (id >>> 3);
    const section = active.sections[1 + Math.floor(offset / SECTION_DATA)];
    return (bytes[section + offset % SECTION_DATA] >>> (id & 7)) & 1;
  };
  let badges = 0;
  for (let i = 0; i < 8; i++) badges += flag(profile.badge + i);
  return {
    badges,
    hallOfFame: flag(profile.clear) === 1,
    trainerId: u16(bytes, block2 + 0x0a),
    secretId: u16(bytes, block2 + 0x0c),
    playSeconds: u16(bytes, block2 + 0x0e) * 3600 + bytes[block2 + 0x10] * 60 + bytes[block2 + 0x11],
    saveIndex: active.index,
  };
}

module.exports = { readGen3Progress, profileFor, SRAM_SIZE, MAX_SAVE_SIZE };
