const assert = require("node:assert/strict");
const test = require("node:test");
const blocks = require("../pb_hooks/lib/gen5_blocks.js");
const { readGen5Progress } = require("../pb_hooks/lib/gen5_progress.js");

function crc16(bytes) {
  let crc = 65535;
  for (const byte of bytes) {
    crc ^= byte << 8;
    for (let bit = 0; bit < 8; bit++) {
      crc = ((crc << 1) ^ (crc & 32768 ? 0x1021 : 0)) & 65535;
    }
  }
  return crc;
}

function slot(bytes, base, family, index, badgeFlags, fame) {
  const part = bytes.subarray(base);
  part.writeUInt16LE(1234, 0x19414);
  part.writeUInt16LE(4321, 0x19416);
  part.writeUInt16LE(2, 0x19424);
  part[0x19426] = 4;
  part[0x19427] = 8;
  part[family === "bw" ? 0x21204 : 0x21104] = badgeFlags;
  part[0x1d93c] = fame ? 1 : 0;
  const [offset, length] = blocks[family].at(-1);
  part.writeUInt32LE(index, offset + length);
  part.writeUInt32LE(offset + length + 16, offset + length + 4);
  for (const [offset, length, local, mirror] of blocks[family]) {
    const value = crc16(part.subarray(offset, offset + length));
    part.writeUInt16LE(value, local);
    part.writeUInt16LE(value, mirror);
  }
}

for (const [family, stride] of [["bw", 0x24000], ["b2w2", 0x26000]]) {
  test(`${family} validates mirrored blocks, selects the newest save and recovers its backup`, () => {
    const bytes = Buffer.alloc(0x80000);
    slot(bytes, 0, family, 0xffffffff, 7, false);
    slot(bytes, stride, family, 0, 255, true);
    assert.deepEqual(readGen5Progress(bytes, family), {
      trainerId: 1234, secretId: 4321, playSeconds: 7448, saveIndex: 0, badges: 8, hallOfFame: true,
    });
    bytes[stride + 0x18e08] ^= 1;
    const fallback = readGen5Progress(bytes, family);
    assert.equal(fallback.saveIndex, 0xffffffff);
    assert.equal(fallback.badges, 3);
    assert.equal(fallback.hallOfFame, false);
    bytes[0x19414] ^= 1;
    assert.equal(readGen5Progress(bytes, family), null);
  });
}

test("random Gen 5 rewards exclude Victini and other legendaries when configured", () => {
  const { randomSpecies } = require("../pb_hooks/lib/roulette.js");
  const random = Math.random;
  const drawn = new Set();
  try {
    for (let i = 0; i < 1000; i++) {
      Math.random = () => i / 1000;
      drawn.add(randomSpecies(true, 5));
    }
  } finally {
    Math.random = random;
  }
  assert.ok(drawn.has(495));
  assert.ok(drawn.has(637));
  assert.ok(!drawn.has(494));
  assert.ok(!drawn.has(649));
});
