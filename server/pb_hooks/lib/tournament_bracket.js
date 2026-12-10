// Entrants are ordered by the draw. Pair opposite halves so each bye is
// assigned to a distinct match in the opening round.
function firstRound(entrants) {
  if (entrants.length < 2 || new Set(entrants).size !== entrants.length) {
    throw new Error("Se necesitan al menos dos participantes distintos");
  }
  const matchCount = 2 ** (Math.ceil(Math.log2(entrants.length)) - 1);
  return entrants.slice(0, matchCount).map((playerA, index) => ({
    playerA,
    playerB: entrants[index + matchCount] ?? null,
  }));
}

module.exports = { firstRound };
