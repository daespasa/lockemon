const assert = require("node:assert/strict");
const test = require("node:test");
const { profileFor, qualifiesForHallOfFame } = require("../pb_hooks/lib/save_progress.js");

test("HGSS can reach the Hall of Fame from eight badges through sixteen", () => {
  const profile = profileFor("IPKS");
  const progress = (badges, hallOfFame = true) => ({ badges, hallOfFame });

  assert.equal(qualifiesForHallOfFame(progress(7), progress(8), profile), false);
  assert.equal(qualifiesForHallOfFame(progress(8), progress(7), profile), false);
  assert.equal(qualifiesForHallOfFame(progress(8), progress(8, false), profile), false);
  assert.equal(qualifiesForHallOfFame(progress(8), progress(8), profile), true);
  assert.equal(qualifiesForHallOfFame(progress(8), progress(12), profile), true);
  assert.equal(qualifiesForHallOfFame(progress(16), progress(16), profile), true);
});

test("ZX sources match the unencrypted Android retail catalogs", () => {
  const { readFileSync } = require("node:fs");
  const { join } = require("node:path");
  const expected = {};
  for (const platform of ["gen3", "nds"]) {
    const file = join(__dirname, "../../app/src/main/assets/gamedata", platform + "-retail.txt");
    for (const line of readFileSync(file, "utf8").split("\n")) {
      if (!line || line.startsWith("#") || line.includes("(encrypted)")) continue;
      const [code, hash] = line.split(" ");
      expected[hash] = code;
    }
  }
  assert.deepEqual(require("../pb_hooks/lib/zx_sources.js").sources, expected);
});
