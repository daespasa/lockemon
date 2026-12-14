"""Genera los efectos por síntesis y la música a partir de las partituras."""
from array import array
from functools import lru_cache
from math import exp, sin, tau
from pathlib import Path
from shutil import copyfile
from subprocess import run
from tempfile import TemporaryDirectory
import sys

from score import SONGS, produce
from check import check

RATE = 32000
BEAT = 15000
# Ataque, caída exponencial y parciales del instrumento.
VOICES = {
    "reed": (.025, .48, ((2, .14), (3, .26), (5, .08))),
    "piano": (.004, 3.8, ((2, .46), (3.01, .25), (4.02, .10))),
    "bell": (.002, 5, ((2.76, .23), (4.08, .11))),
    "bass": (.008, 1.8, ((2, .43), (3, .17))),
    "pluck": (.003, 5, ((2, .3), (3, .15), (5, .16))),
}


@lru_cache(maxsize=512)
def voice(kind, pitch, frames, bend):
    attack, decay, partials = VOICES[kind]
    step = tau * 440 * 2 ** ((pitch - 69) / 12) / RATE
    sound = array("f")
    phase = 0
    for i in range(frames):
        t = i / RATE
        vibrato = .005 * sin(tau * 5.3 * t) * min(1, t * 5) if kind == "reed" else 0
        phase += step * (1 + vibrato + bend * exp(-38 * t))
        env = min(1, t / attack, (frames - i) / min(1800, frames * .3))
        wave = sin(phase) + sum(a * sin(r * phase) for r, a in partials)
        sound.append(wave * env * exp(-decay * t))
    return sound


class Mix:
    def __init__(self, beats):
        self.frames = round(beats * BEAT)
        self.stereo = array("f", [0]) * (self.frames * 2)

    def add(self, sample, beat, gain, pan=0):
        offset = round(beat * BEAT)
        left, right = gain * (1 - pan), gain * (1 + pan)
        for i, x in enumerate(sample):
            j = 2 * ((offset + i) % self.frames)
            self.stereo[j] += x * left
            self.stereo[j + 1] += x * right

    def note(self, kind, beat, length, pitch, gain, pan=0, bend=0):
        self.add(voice(kind, pitch, round(length * BEAT), bend), beat, gain, pan)

    def save(self, path):
        scale = 20000 / max(map(abs, self.stereo))
        pcm = array("h", (round(x * scale) for x in self.stereo))
        if sys.byteorder != "little":
            pcm.byteswap()
        run(["ffmpeg", "-v", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "2",
             "-i", "pipe:0", "-c:a", "libvorbis", "-q:a", "4", "-fflags", "+bitexact",
             "-flags:a", "+bitexact", "-y", str(path)], input=pcm.tobytes(), check=True)


def effects():
    # Instrumento, inicio y duración en pulsos, nota MIDI, nivel, panorama y barrido.
    return {
        "tab": [("pluck", 0, .2, 71, .4, -.25, -.18), ("pluck", .08, .18, 78, .3, .25, 0)],
        "enable": [("bell", 0, .32, 81, .4, .11, -.3)],
        "disable": [("pluck", 0, .27, 62, .5, -.11, .5)],
        "oak": [("piano", 0, .34, 67, .4, -.1, 0), ("reed", .13, .32, 72, .3, .1, 0)],
        "battle": [("bass", 0, .46, 47, .6, 0, .6), ("reed", .12, .34, 71, .4, .15, -.24)],
        "room": [("piano", i * .12, .38, pitch, .5, (i - 1) * .17, 0) for i, pitch in enumerate((62, 69, 74))],
        "save": [("bell", 0, .45, 76, .35, -.15, 0), ("bell", .16, .45, 79, .35, .15, 0)],
        "select": [("pluck", 0, .14, 76, .6, 0, -.25), ("bell", .065, .22, 83, .4, .1, 0)],
        "back": [("reed", 0, .22, 67, .5, 0, .55), ("pluck", .13, .22, 60, .4, -.1, 0)],
        "step": [("pluck", 0, .18, 57, .6, -.2, .6), ("pluck", .2, .17, 64, .5, .2, .4)],
        "catch": [("reed", 0, .31, 79, .4, -.2, -.7), ("pluck", .32, .2, 55, .7, 0, 1),
                  ("bell", .57, .58, 84, .45, .2, 0), ("bell", .61, .48, 88, .3, -.2, 0)],
        "reward": [("piano", i * .16, .6, pitch, .45, .12 * (-1)**i, 0)
                   for i, pitch in enumerate((65, 72, 81, 79, 84))]
                  + [("bell", .64, .95, pitch, .24, 0, 0) for pitch in (77, 81, 89)],
    }


def render(dest):
    dest.mkdir(parents=True, exist_ok=True)
    for name, notes in effects().items():
        effect = Mix(max(t + length for _, t, length, *_ in notes) + .03)
        for note in notes:
            effect.note(*note)
        effect.save(dest / f"menu_{name}.ogg")
    with TemporaryDirectory() as work:
        for name in SONGS:
            produce(name, Path(work), dest)
    check(dest)


if __name__ == "__main__":
    output = Path(sys.argv[1]).resolve()
    with TemporaryDirectory() as temp:
        render(Path(temp))
        output.mkdir(parents=True, exist_ok=True)
        for file in Path(temp).glob("menu_*.ogg"):
            copyfile(file, output / file.name)
