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
