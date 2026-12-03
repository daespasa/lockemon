const roomIdentity = (body) => {
  const name = typeof body.name === "string" ? body.name.trim() : "";
  const emblem = body.emblem === undefined ? "leaf" : body.emblem;
  if (name.length < 1 || name.length > 40) throw new BadRequestError("name: 1-40 caracteres");
  if (!["leaf", "flame", "wave", "star"].includes(emblem)) throw new BadRequestError("emblem: valor desconocido");
  return { name, emblem };
};

module.exports = { roomIdentity };
