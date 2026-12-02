"""Ensancha un píxel la tilde aguda de Emerald Pixel Vector.

La tilde original es un píxel abajo a la izquierda y dos arriba a la derecha. Con la sombra de un
píxel del texto de GBA, la sombra rellena el hueco de la derecha y la tilde se lee como un acento
circunflejo («SÎ» en vez de «SÍ»). Con dos píxeles abajo, tilde y sombra forman un trazo inclinado.

Uso: python fix_emerald_acute.py ruta/emerald_pixel_vector.ttf  (necesita fonttools; modifica el fichero)
"""
import sys

from fontTools.pens.recordingPen import RecordingPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont

PIXEL = 100
ACUTE = "áéíóúÁÉÍÓÚ"


def contours(glyph_set, name):
    pen = RecordingPen()
    glyph_set[name].draw(pen)
    out, cur = [], []
    for op, pts in pen.value:
        cur.append((op, pts))
        if op == "closePath":
            out.append(cur)
            cur = []
    return out


def points(contour):
    return [p for _, pts in contour for p in pts]


def widen(contour):
    """Mueve el borde derecho de un contorno rectangular un píxel a la derecha."""
    right = max(x for x, _ in points(contour))
    return [(op, tuple((x + PIXEL if x == right else x, y) for x, y in pts)) for op, pts in contour]


def main(path):
    font = TTFont(path)
    cmap, glyph_set = font.getBestCmap(), font.getGlyphSet()
    new_glyphs = {}
    for ch in ACUTE:
        name = cmap[ord(ch)]
        parts = contours(glyph_set, name)
        # La tilde son los dos contornos más altos, de un píxel de alto, por encima del resto de la letra.
        parts_by_top = sorted(parts, key=lambda c: -min(y for _, y in points(c)))
        accent, rest = parts_by_top[:2], parts_by_top[2:]
        for c in accent:
            ys = [y for _, y in points(c)]
            assert max(ys) - min(ys) == PIXEL, f"{ch}: la tilde no es de un píxel de alto"
            assert all(min(ys) >= max(y for _, y in points(r)) for r in rest), f"{ch}: la tilde no está encima"
        lower = min(accent, key=lambda c: min(y for _, y in points(c)))
        width = max(x for x, _ in points(lower)) - min(x for x, _ in points(lower))
        assert width == PIXEL, f"{ch}: el píxel inferior de la tilde ya mide {width}"
        pen = TTGlyphPen(None)
        for c in parts:
            for op, pts in (widen(c) if c is lower else c):
                getattr(pen, op)(*pts)
        new_glyphs[name] = pen.glyph()
    for name, glyph in new_glyphs.items():
        font["glyf"][name] = glyph
        glyph.recalcBounds(font["glyf"])
    font.save(path)
    print(f"Tilde ensanchada en {len(new_glyphs)} glifos: {ACUTE}")


if __name__ == "__main__":
    main(sys.argv[1])
