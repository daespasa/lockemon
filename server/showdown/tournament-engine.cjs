"use strict";

const http = require("node:http");
const { BattleStream } = require("./dist/sim/battle-stream");
const { Dex } = require("./dist/sim/dex");
const { Teams } = require("./dist/sim/teams");
const { TeamValidator } = require("./dist/sim/team-validator");

const VALID_CHOICE = /^(?:move [1-4]|switch [1-6]|pass)$/;
const SIDES = ["p1", "p2"];

function simulate({ teams, seed, turns, format, levelCap, generation = 3 }) {
  if (![3, 4, 5].includes(generation) || !Array.isArray(teams) || teams.length !== 2 ||
      teams.some(team => typeof team !== "string" || team.length > 12_000) ||
      !Array.isArray(seed) || seed.length !== 4 || seed.some(n => !Number.isInteger(n) || n < 0 || n > 65535) ||
      !Array.isArray(turns) || turns.length > 400 ||
      turns.some(turn => !Array.isArray(turn) || turn.length !== 2 ||
        turn.some(choice => choice !== "" && !VALID_CHOICE.test(choice)))) {
    throw new Error("Estado de combate inválido");
  }
  const formatid = `gen${generation}customgame`;
  const packed = teams.map(text => {
    const team = Teams.import(text);
    if (!team || !team.length || team.length > 6) throw new Error("Equipo inválido");
    if (format === "level_cap" && team.some(pokemon => (pokemon.level ?? 100) > levelCap)) {
      throw new Error("Un Pokémon supera el nivel permitido");
    }
    if (format === "no_legendaries" && team.some(pokemon =>
      Dex.species.get(pokemon.species).tags.some(tag => /legendary|mythical/i.test(tag)))) {
      throw new Error("El formato no admite Pokémon legendarios");
    }
    const issues = TeamValidator.get(formatid).validateTeam(team);
    if (issues?.length) throw new Error(issues[0]);
    return Teams.pack(team);
  });

  const stream = new BattleStream({ noCatch: true });
  const requests = {};
  const history = [];
  const active = {};
  let winner = null;
  let tie = false;
  stream.pushMessage = (type, data) => {
    if (type === "update") {
      const publicLines = [];
      const lines = data.split("\n");
      for (let index = 0; index < lines.length; index++) {
        const line = lines[index];
        if (line.startsWith("|split|")) {
          publicLines.push(lines[index + 2]);
          index += 2;
        } else {
          publicLines.push(line);
        }
      }
      for (const line of publicLines) {
        const [, event, ident, details] = line.split("|");
        if (["switch", "drag", "replace"].includes(event)) {
          const [name, ...tags] = details.split(", ");
          const species = Dex.species.get(name);
          active[ident.slice(0, 2)] = { number: species.num, name: species.name, shiny: tags.includes("shiny") };
        }
      }
      history.push(...publicLines);
      winner = publicLines.find(line => line.startsWith("|win|"))?.slice(5) ?? winner;
      tie ||= publicLines.includes("|tie");
    } else if (type === "sideupdate") {
      const newline = data.indexOf("\n");
      const side = data.slice(0, newline);
      const message = data.slice(newline + 1);
      if (message.startsWith("|request|")) requests[side] = JSON.parse(message.slice(9));
      if (message.startsWith("|error|")) throw new Error(message.split("]").at(-1).trim());
    }
  };
  stream.write(`>start ${JSON.stringify({ formatid, seed })}`);
  SIDES.forEach((side, index) => stream.write(`>player ${side} ${JSON.stringify({ name: side, team: packed[index] })}`));
  // Preserve the submitted party order in generations that require a team preview response.
  for (const side of SIDES) {
    const preview = requests[side];
    if (preview?.teamPreview) {
      const order = preview.side.pokemon.map((_, index) => index + 1).join("");
      stream.write(`>${side} team ${order}`);
    }
  }
  for (const turn of turns) {
    for (const [index, side] of SIDES.entries()) {
      if (turn[index]) stream.write(`>${side} ${turn[index]}`);
    }
  }
  return { requests, active, history: history.slice(-160), winner, tie };
}

if (require.main === module) {
  http.createServer(async (req, res) => {
    res.setHeader("Content-Type", "application/json");
    if (req.method !== "POST" || req.url !== "/simulate") {
      res.writeHead(404).end("{}");
      return;
    }
    try {
      const chunks = [];
      let size = 0;
      for await (const chunk of req) {
        size += chunk.length;
        if (size > 64_000) {
          res.writeHead(413).end("{}");
          return;
        }
        chunks.push(chunk);
      }
      res.end(JSON.stringify(simulate(JSON.parse(Buffer.concat(chunks).toString()))));
    } catch (error) {
      res.writeHead(422).end(JSON.stringify({ error: error.message }));
    }
  }).listen(8080, "0.0.0.0");
}

module.exports = { simulate };
