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
