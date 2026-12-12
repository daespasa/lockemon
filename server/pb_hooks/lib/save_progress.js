const { readGen4Progress, SRAM_SIZE: GEN4_SIZE } = require("./gen4_progress.js");
const { readGen5Progress } = require("./gen5_progress.js");
const { profileFor: gbaFamily, readGen3Progress, SRAM_SIZE, MAX_SAVE_SIZE } = require("./gen3_progress.js");

function profileFor(game) {
  const family = gbaFamily(game);
  if (family) return {
    platform: "gba", generation: 3, family, maxBadges: 8, hallOfFameBadges: 8, maxBoxes: 14, maxSpecies: 411, maxItem: 376, maxMoves: 354,
    maxUndecodable: 429, minSaveSize: SRAM_SIZE, maxSaveSize: MAX_SAVE_SIZE, readProgress: readGen3Progress,
  };

  let ndsFamily;
  if (/^(ADA|APA)[DEFIJKOPS]$/.test(game)) ndsFamily = "dp";
  else if (/^CPU[DEFIJKOPS]$/.test(game)) ndsFamily = "pt";
  else if (/^IP[KG][DEFIJKOPS]$/.test(game)) ndsFamily = "hgss";
  else if (/^IR[BA][DEFIJKOPS]$/.test(game)) ndsFamily = "bw";
  else if (/^IR[ED][DEFIJKOPS]$/.test(game) || game === "boundless-b2") ndsFamily = "b2w2";
  else return null;

  const gen5 = ndsFamily === "bw" || ndsFamily === "b2w2";
  const maxBoxes = gen5 ? 24 : 18;
  return {
    platform: "nds", generation: gen5 ? 5 : 4, family: ndsFamily, maxBadges: ndsFamily === "hgss" ? 16 : 8, hallOfFameBadges: 8, maxBoxes,
    maxSpecies: gen5 ? 649 : 493, maxItem: gen5 ? 638 : 536, maxMoves: gen5 ? 559 : 467,
    maxUndecodable: maxBoxes * 30 + 9, minSaveSize: GEN4_SIZE, maxSaveSize: GEN4_SIZE,
    readProgress: (bytes) => gen5 ? readGen5Progress(bytes, ndsFamily) : readGen4Progress(bytes, ndsFamily),
  };
}

function qualifiesForHallOfFame(prev, cur, profile) {
  return prev.badges >= profile.hallOfFameBadges && cur.badges >= profile.hallOfFameBadges && cur.hallOfFame === true;
}

function requireProfile(game) {
  const profile = profileFor(game);
  if (!profile) throw new BadRequestError("Juego de Pokémon no admitido");
  return profile;
}

function checkJoinCapability(game, body, rules) {
  if (rules?.randomizer?.version >= 3 && body.zxSources !== true) {
    throw new ApiError(409, "Actualiza Lockemon para jugar con esta receta");
  }
  const { platform } = requireProfile(game);
  const supported = platform === "nds" ? body.nds === true : game === "emerald-es" || body.gen3 === true;
  if (!supported) throw new ApiError(409, "Actualiza Lockemon para jugar en esta sala");
}

module.exports = { profileFor, requireProfile, checkJoinCapability, qualifiesForHallOfFame };
