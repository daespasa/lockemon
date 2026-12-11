const record = (value) => value !== null && typeof value === "object" && !Array.isArray(value);
const within = (value, max) => Number.isInteger(value) && value >= 0 && value <= max;

function validateSummary(summary, profile) {
  if (!record(summary) || !within(summary.saveIndex, 0xffffffff)) {
    throw new BadRequestError("El resumen necesita un saveIndex válido de la partida");
  }
  for (const [field, max] of Object.entries({ badges: profile.maxBadges, trainerId: 65535, secretId: 65535, undecodable: profile.maxUndecodable })) {
    if (summary[field] !== undefined && !within(summary[field], max)) {
      throw new BadRequestError("Campo de resumen fuera de rango: " + field);
    }
  }
  if (summary.hallOfFame !== undefined && typeof summary.hallOfFame !== "boolean") {
    throw new BadRequestError("hallOfFame debe ser booleano");
  }

  const validateMon = (mon) => {
    if (mon === null) return;
    if (!record(mon) || !within(mon.pid, 0xffffffff) || !within(mon.otId, 0xffffffff)
      || !within(mon.species, profile.maxSpecies)
      || (mon.nickname !== undefined && (typeof mon.nickname !== "string" || mon.nickname.length > 40))
      || (mon.moves !== undefined && (!Array.isArray(mon.moves) || mon.moves.length > 4
        || !mon.moves.every((move) => within(move, 65535))))) {
      throw new BadRequestError("Pokémon no válido en el resumen");
    }
  };
  const validateList = (list, max, check) => {
    if (list === undefined) return;
    if (!Array.isArray(list) || list.length > max) throw new BadRequestError("Lista de Pokémon no válida");
    list.forEach(check);
  };
  validateList(summary.party, 6, validateMon);
  validateList(summary.boxes, profile.maxBoxes, (box) => {
    if (!Array.isArray(box)) throw new BadRequestError("Caja no válida");
    validateList(box, 30, validateMon);
  });
  validateList(summary.daycare, 3, validateMon);
}

module.exports = { validateSummary };
