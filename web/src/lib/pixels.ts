// Pixel art de la marca, copiado de la app: rótulo de ui/title/LockemonLogo.kt y
// candado de diseno/marca/candado-propuestas.html (propuesta 4).

const glyphs: Record<string, string[]> = {
  L: ["##...", "##...", "##...", "##...", "##...", "#####", "#####"],
  O: [".###.", "##.##", "##.##", "##.##", "##.##", "##.##", ".###."],
  C: [".###.", "##.##", "##...", "##...", "##...", "##.##", ".###."],
  K: ["##.##", "##.##", "####.", "###..", "####.", "##.##", "##.##"],
  E: ["#####", "##...", "##...", "####.", "##...", "##...", "#####"],
  M: ["##...##", "###.###", "#######", "##.#.##", "##...##", "##...##", "##...##"],
  N: ["##..##", "###.##", "######", "##.###", "##..##", "##..##", "##..##"],
};

const shackle = ["....KKKKKKKK....", "...KKKKKKKKKK...", "...KK......KK...", "...KK......KK...", "...KK......KK...", ".KKKKKKKKKKKKKK."];
const lock = [...shackle, ".KIIIIRRRRIIIIK.", ".KIIIRRRRRRIIIK.", ".KIIRRRRRRRRIIK.", ".KIIKKKOOKKKIIK.", ".KIIOOOOOOOOIIK.", ".KIIOOOOOOOOIIK.", ".KIIIOOOOOOIIIK.", ".KIIIIOOOOIIIIK.", ".KKKKKKKKKKKKKK.", "................"];
const lockColors: Record<string, string> = { K: "#2F2A22", I: "#2F2A22", R: "#D2503C", O: "#FFFFFF" };

/** Rectángulos de 1×1 agrupados por color, desplazados (dx, dy). */
function rects(cells: [number, number, string][], dx = 0, dy = 0, only?: string) {
  const byColor = new Map<string, string>();
  for (const [x, y, c] of cells) {
    const fill = only ?? c;
    byColor.set(fill, (byColor.get(fill) ?? "") + `M${x + dx} ${y + dy}h1v1h-1z`);
  }
  return [...byColor].map(([c, d]) => `<path fill="${c}" d="${d}"/>`).join("");
}

const lockCells = lock.flatMap((r, y) => [...r].flatMap((c, x): [number, number, string][] => (c === "." ? [] : [[x, y, lockColors[c]]])));

const logoCells: [number, number, string][] = [];
let x = 1;
for (const ch of "LOCKEMON") {
  glyphs[ch].forEach((row, y) => [...row].forEach((c, i) => c === "#" && logoCells.push([x + i, 1 + y, ""])));
  x += glyphs[ch][0].length + 1;
}

/** Rótulo LOCKEMON: letras en papel con sombra dura de tinta un píxel abajo a la derecha. 52×10. */
export const logoSvg = rects(logoCells, 1, 1, "#2F2A22") + rects(logoCells, 0, 0, "#F2F4EE");

/** Candado de 16×16 sin fondo, para la cabecera. */
export const lockSvg = rects(lockCells);

/** Icono de la app: candado sobre verde de ruta con sombra, 24×24. */
export const faviconSvg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" shape-rendering="crispEdges"><rect width="24" height="24" fill="#3E7A34"/>${rects(lockCells, 5, 5, "#2C5A25")}${rects(lockCells, 4, 4)}</svg>`;

/** Iconos Pixelarticons del sistema visual de Lockemon. Ver PixelIcons.kt. */
export const chapterIcons = {
  diario: "M8 2h2v2h2v2h-2v10H8V6H6V4h2V2zM4 8V6h2v2H4zm2 10v2H4v2H2V8h2v10h2zm0 0h2v-2H6v2zm6 0h-2v-2h2v2zm2-10V6h-2v2h2zm2 0h-2v10h-2v2h2v2h2v-2h2v-2h2v-2h2V2h-2v2h-2v2h-2v2zm0 0h2V6h2v10h-2v2h-2V8z",
  partida: "M2 5h20v14H2V5zm18 12V7H4v10h16zM8 9h2v2h2v2h-2v2H8v-2H6v-2h2V9zm6 0h2v2h-2V9zm4 4h-2v2h2v-2z",
  premios: "M6 2h12v2H6V2zM4 6V4h2v2H4zm0 12V6H2v12h2zm2 2v-2H4v2h2zm12 0v2H6v-2h12zm2-2v2h-2v-2h2zm0-12h2v12h-2V6zm0 0V4h-2v2h2zm-9-1h2v2h3v2h-6v2h6v6h-3v2h-2v-2H8v-2h6v-2H8V7h3V5z",
  admin: "M17 4h2v10h-2V4zm0 12h-2v2h2v2h2v-2h2v-2h-4zm-4-6h-2v10h2V10zm-8 2H3v2h2v6h2v-6h2v-2H5zm8-8h-2v2H9v2h6V6h-2V4zM5 4h2v6H5V4z",
} as const;

const trailPalette: Record<string, string> = {
  K: "#2F2A22",
  G: "#3E7A34",
  B: "#58A8B8",
  Y: "#F4D45C",
  W: "#FFFFFF",
};

function gridToSvg(rows: string[]): string {
  const cells = rows.flatMap((row, y) =>
    [...row].flatMap((ch, x): [number, number, string][] => (ch === "." ? [] : [[x, y, trailPalette[ch]]])),
  );
  return rects(cells);
}

/** Iconos pixel art originales del cuaderno de campo (16×16). */
export const trailIcons = {
  tracks: gridToSvg([
    "................",
    ".........###....".replace(/#/g, "G"),
    "........KGGGK...",
    "........KGGGK...",
    "........KGGGK...",
    ".........KKK....",
    "..KKK...........",
    ".KGGGK...KKK....",
    ".KGGGK..KGGGK...",
    ".KGGGK...KKK....",
    "..KKK...........",
    "................",
    "..KKK...........",
    ".KGGGK..........",
    "..KKK...........",
    "................",
  ]),
  code: gridToSvg([
    "................",
    ".KKKKKKKKKKKKKK.",
    ".KWWWWWWKWWWWWK.",
    ".KWKKKKWKWYYKWK.",
    ".KWWWWWWKWYYKWK.",
    ".KWKKKKWKWYYKWK.",
    ".KWWWWWWKWWWWWK.",
    ".KWKKKKWKWWWWWK.",
    ".KWWWWWWKWKKKWK.",
    ".KWKKKKWKWWWWWK.",
    ".KWWWWWWKWKKKWK.",
    ".KWWWWWWKWWWWWK.",
    ".KGGGGGGKGGGGGK.",
    ".KKKKKKKKKKKKKK.",
    "................",
    "................",
  ]),
  training: gridToSvg([
    "................",
    "....KKKKKKKK....",
    "...KYYYYYYYYK...",
    "..KKYWYYYYYYKK..",
    "..KYKYWYYYYKYK..",
    "..KKYYYYYYYYKK..",
    "...KYYYYYYYYK...",
    "....KKKKKKKK....",
    ".....KGGGGK.....",
    "....KGGGGGGK....",
    "....KGGKKGGK....",
    "....KGK..KGK....",
    "....KK....KK....",
    "................",
    "................",
    "................",
  ]),
  partners: gridToSvg([
    "................",
    ".....KKKKKK.....",
    "....KGGGGGGK....",
    "....KGWGGGGK....",
    "....KGGGGGGK....",
    ".....KKKKKK.....",
    "....KKKKKKKK....",
    "...KGGGGGGGGK...",
    "...KGGGGGGGGK...",
    "...KGGGGGGGGK...",
    "...KKKKKKKKKK...",
    "....KK....KK....",
    "....KK....KK....",
    "................",
    "................",
    "................",
  ]),
  partnerSecond: gridToSvg([
    "................",
    ".....KKKKKK.....",
    "....KBBBBBBK....",
    "....KBWBBBBK....",
    "....KBBBBBBK....",
    ".....KKKKKK.....",
    "....KKKKKKKK....",
    "...KBBBBBBBBK...",
    "...KBBBBBBBBK...",
    "...KBBBBBBBBK...",
    "...KKKKKKKKKK...",
    "....KK....KK....",
    "....KK....KK....",
    "................",
    "................",
    "................",
  ]),
  nap: gridToSvg([
    "................",
    "......KKKKK.....",
    "....KKYYYYYK....",
    "...KYYYYYYK.....",
    "..KYYYYYK.......",
    "..KYYYYK....W...",
    "..KYYYYK...WWW..",
    "..KYYYYYK...W...",
    "...KYYYYYYK.....",
    "....KKYYYYYK....",
    "......KKKKK.....",
    "................",
    ".......W........",
    "................",
    "................",
    "................",
  ]),
} as const;
