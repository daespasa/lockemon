"""Diario de ruta. Partitura original a 120 bpm y síntesis aditiva sin muestras."""
from array import array
from math import exp, sin, tau
from pathlib import Path
from subprocess import run
import sys

RATE = 24000
BEAT = RATE // 2


def note(track, start, length, pitch, gain, brightness=0.2):
    offset = round(start * BEAT)
    count = round(length * BEAT)
    step = tau * 440 * 2 ** ((pitch - 69) / 12) / RATE
    for i in range(count):
        phase = i * step
        envelope = min(1, i / 180, (count - i) / 800) * exp(-2 * i / count)
        wave = sin(phase) + brightness * (sin(phase * 2) + 0.4 * sin(phase * 3))
        track[(offset + i) % len(track)] += gain * wave * envelope


def menu():
    track = array("f", [0]) * (128 * BEAT)
    chords = [(50, 57, 61, 66), (45, 56, 61, 64), (47, 54, 57, 62),
              (43, 55, 59, 62), (42, 54, 57, 61), (43, 55, 59, 62),
              (40, 55, 59, 64), (45, 57, 61, 64)]
    phrases = [(66, 69, 73, 76, 74), (73, 69, 64, 68, 69),
               (71, 74, 78, 76, 74), (71, 69, 67, 66, 62),
               (64, 66, 69, 73, 69), (71, 74, 79, 78, 74),
               (76, 71, 67, 69, 71), (73, 71, 69, 64, 69)]
    for bar in range(32):
        bridge = 16 <= bar < 24
        index = (bar + (2 if bridge else 0)) % 8
        root, a, b, c = chords[index]
        base = 4 * bar
        note(track, base, 1.8, root, .52)
        note(track, base + 2, 1.4, root + 7, .32)
        for i, pitch in enumerate((a, b, c, b, a, c, b, c)):
            note(track, base + i / 2, .85, pitch, .17, .45)
        rhythm = (0, .75, 1, 2, 3.5) if bar // 8 % 2 else (0, .5, 1.5, 2, 3)
        for i, pitch in enumerate(phrases[index]):
            if bridge and i % 2:
                continue
            t = base + rhythm[i]
            length = rhythm[i+1] - rhythm[i] if i < 4 else 4 - rhythm[i]
            note(track, t, length, pitch, .45, .32)
            note(track, t + .75, length, pitch, .08, .15)
    return track


def save(path, track):
    scale = 20000 / max(map(abs, track))
    pcm = array("h", (round(x * scale) for x in track))
    if sys.byteorder != "little":
        pcm.byteswap()
    run(["ffmpeg", "-v", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "1",
         "-i", "pipe:0", "-c:a", "libvorbis", "-q:a", "4", "-fflags", "+bitexact",
         "-flags:a", "+bitexact", "-y", str(path)], input=pcm.tobytes(), check=True)


if __name__ == "__main__":
    dest = Path(sys.argv[1]).resolve()
    dest.mkdir(parents=True, exist_ok=True)
    for name, pitches in {"select": [74, 81], "back": [69, 62], "step": [66, 69, 74],
                          "catch": [69, 73, 76, 81], "reward": [62, 69, 74, 78, 81, 86]}.items():
        spacing = .08 if len(pitches) == 2 else .16
        effect = array("f", [0]) * round((len(pitches) + 2) * spacing * BEAT)
        for i, pitch in enumerate(pitches):
            note(effect, i * spacing, 3 * spacing, pitch, .6, .35)
        save(dest / f"menu_{name}.ogg", effect)
    save(dest / "menu_theme.ogg", menu())
