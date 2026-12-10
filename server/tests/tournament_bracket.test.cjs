const assert = require("node:assert/strict");
const test = require("node:test");
const { firstRound } = require("../pb_hooks/lib/tournament_bracket");

test("three entrants produce one duel and a bye", () => {
  assert.deepEqual(firstRound(["a", "b", "c"]), [
    { playerA: "a", playerB: "c" },
    { playerA: "b", playerB: null },
  ]);
});

test("four entrants each play once in the opening round", () => {
  assert.deepEqual(firstRound(["a", "b", "c", "d"]), [
    { playerA: "a", playerB: "c" },
    { playerA: "b", playerB: "d" },
  ]);
});

test("a bracket needs at least two unique entrants", () => {
  assert.throws(() => firstRound(["a"]));
  assert.throws(() => firstRound(["a", "a"]));
});
