"""Brisa de abril. Partitura original a 128 bpm, sin bancos de muestras."""
from array import array
from functools import lru_cache
from math import exp, sin, tau
from pathlib import Path
from random import Random
from subprocess import run
import sys

RATE = 32000
BEAT = 15000
# Ataque, caída exponencial y parciales del instrumento.
VOICES = {
    "reed": (.025, .48, ((2, .14), (3, .26), (5, .08))),
    "piano": (.004, 3.8, ((2, .46), (3.01, .25), (4.02, .10))),
    "bell": (.002, 5, ((2.76, .23), (4.08, .11))),
    "strings": (.14, .26, ((1.005, .55), (2, .31), (3, .19), (4, .11))),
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


@lru_cache
def drum(kind):
    rng = Random(31)
    previous = 0
    sound = array("f")
    for i in range(RATE // 4):
        t = i / RATE
        noise = rng.uniform(-1, 1)
        if kind == "kick":
            x = sin(tau * (65 * t + 2 * (1 - exp(-60 * t)))) * exp(-23 * t)
        elif kind == "brush":
            x = (.6 * noise + .4 * sin(tau * 186 * t)) * exp(-29 * t)
        else:
            x = (noise - previous) * exp(-75 * t)
        sound.append(x * min(1, i / 32, (RATE // 4 - i) / 128))
        previous = noise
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


# Bajo, tres voces del acorde y frase. Un cero deja respirar a la melodía.
VERSE = [
    (41, (57, 60, 64), (72, 76, 77, 81, 79)),
    (40, (55, 60, 64), (76, 72, 74, 76, 0)),
    (38, (53, 57, 60), (69, 72, 76, 74, 69)),
    (43, (55, 59, 62), (71, 74, 79, 0, 76)),
    (45, (57, 60, 64), (81, 79, 76, 72, 74)),
    (40, (55, 59, 64), (76, 71, 67, 71, 0)),
    (41, (57, 60, 65), (69, 72, 77, 76, 74)),
    (43, (55, 59, 65), (74, 71, 69, 67, 0)),
]
BRIDGE = [
    (46, (58, 62, 65), (74, 77, 81, 82, 0)),
    (41, (57, 60, 65), (81, 77, 72, 69, 0)),
    (43, (55, 58, 62), (70, 74, 77, 79, 81)),
    (45, (57, 61, 64), (76, 73, 69, 0, 76)),
    (38, (53, 57, 62), (77, 81, 84, 81, 77)),
    (45, (57, 60, 64), (76, 72, 69, 72, 76)),
    (41, (57, 60, 65), (77, 76, 72, 69, 0)),
    (43, (55, 59, 62), (71, 74, 79, 83, 79)),
]


def theme():
    mix = Mix(128)
    for bar, (root, chord, melody) in enumerate(VERSE * 2 + BRIDGE + VERSE):
        base = 4 * bar
        section = bar // 8
        if bar == 31:
            root, chord, melody = 36, (55, 60, 64), (76, 74, 72, 0, 67)
        a, b, c = chord
        for i, pitch in enumerate(chord):
            mix.note("strings", base, 4.12, pitch, .075, (i - 1) * .46)
        for t, pitch in ((0, root), (1.5, root + 12), (2.5, root + 7)):
            mix.note("bass", base + t, 1.28, pitch, .39 if t == 0 else .25)
        for i, pitch in enumerate((a, c, b, c, a + 12, b)):
            mix.note("pluck", base + (0, .5, 1, 1.75, 2.5, 3)[i], .84, pitch, .19, -.36)
        rhythm = (0, .75, 1, 2, 3) if bar % 2 == 0 else (0, .5, 1.5, 2.25, 3.5)
        for i, pitch in enumerate(melody):
            if not pitch:
                continue
            t = base + rhythm[i]
            length = (rhythm + (4,))[i + 1] - rhythm[i]
            lead = "piano" if section == 2 or (section == 0 and bar % 2) else "reed"
            mix.note(lead, t, length, pitch, .39, .09)
            mix.note(lead, t + .75, length, pitch, .062, -.56)
            if section in (1, 3) and i in (0, 3):
                mix.note("bell", t, 1.4, pitch + 12, .105, .38)
        if section != 0:
            for i, pitch in enumerate((c, b, a)):
                mix.note("piano", base + 2.75 + .5 * i, .9, pitch + 12, .17, .42)
        if not (16 <= bar < 20):
            for t in (0, 2.5):
                mix.add(drum("kick"), base + t, .45)
            for t in (1, 3):
                mix.add(drum("brush"), base + t, .19, -.12)
            for t in (.5, 1.5, 2.5, 3.5):
                mix.add(drum("hat"), base + t, .055, .38)
    return mix


# Dos frases de cuatro compases por tema. La segunda vuelta cambia la respuesta.
SONGS = {
    "trail": (112, "pluck", [
        (38, (53,57,62), (74, 69, 77, 76)), (46, (53,58,62), (74, 70, 65, 69)),
        (41, (53,57,60), (72, 77, 81, 79)), (36, (55,60,64), (76, 72, 67, 0)),
        (43, (55,58,62), (70, 74, 79, 77)), (38, (53,57,62), (76, 74, 69, 0)),
        (46, (53,58,62), (70, 77, 74, 70)), (45, (52,57,61), (69, 73, 76, 81)),
    ]),
    "plaza": (120, "piano", [
        (43, (55,59,62), (71, 74, 76, 79)), (47, (54,59,62), (78, 74, 71, 0)),
        (36, (55,60,64), (76, 79, 83, 81)), (38, (54,57,62), (78, 76, 74, 0)),
        (40, (55,59,64), (67, 71, 76, 74)), (45, (57,60,64), (72, 76, 81, 79)),
        (36, (55,60,64), (76, 72, 67, 69)), (38, (54,57,62), (74, 78, 81, 0)),
    ]),
    "arena": (144, "reed", [
        (40, (52,55,59), (76, 83, 79, 78)), (36, (55,60,64), (76, 72, 79, 76)),
        (38, (54,57,62), (74, 81, 78, 74)), (35, (54,59,63), (75, 78, 83, 0)),
        (40, (55,59,64), (83, 79, 76, 71)), (43, (55,59,62), (74, 79, 83, 86)),
        (45, (57,60,64), (84, 81, 79, 76)), (35, (54,59,63), (75, 71, 78, 83)),
    ]),
}


def arrange(bpm, lead, bars):
    beat = 128 / bpm
    mix = Mix(64 * beat)
    for bar, (root, chord, melody) in enumerate(bars * 2):
        base = 4 * bar
        for i, pitch in enumerate(chord):
            mix.note("strings", base * beat, 4.1 * beat, pitch, .085, (i - 1) * .5)
        for t in (0, 2):
            mix.note("bass", (base + t) * beat, 1.65 * beat, root + (7 if t else 0), .37)
            mix.add(drum("kick"), (base + t) * beat, .27)
            mix.add(drum("brush"), (base + t + 1) * beat, .13)
        for i in range(8):
            t = (base + i / 2) * beat
            mix.note("piano" if lead == "pluck" else "pluck", t, .85 * beat,
                     chord[(i + bar) % 3], .16, -.35)
            if lead == "reed" or i % 2:
                mix.add(drum("hat"), t, .045, .32)
        rhythm = {"reed": (0, .5, 1.5, 2.5), "piano": (0, 1, 1.75, 3),
                  "pluck": (0, .75, 2, 2.75)}[lead]
        for i, pitch in enumerate(melody):
            if pitch:
                t = (base + rhythm[i]) * beat
                mix.note(lead, t, ((rhythm + (4,))[i+1] - rhythm[i]) * beat, pitch, .44, .1)
                if bar >= 8:
                    mix.note("bell", t + .5 * beat, .9, pitch + (12 if pitch < 78 else 0), .12, .4)
        if bar % 2:
            mix.note("reed", (base + 3.25) * beat, .7 * beat, chord[1] + 12, .16, -.42)
    return mix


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


if __name__ == "__main__":
    dest = Path(sys.argv[1]).resolve()
    dest.mkdir(parents=True, exist_ok=True)
    for name, notes in effects().items():
        effect = Mix(max(t + length for _, t, length, *_ in notes) + .03)
        for note in notes:
            effect.note(*note)
        effect.save(dest / f"menu_{name}.ogg")
    for name, song in SONGS.items():
        arrange(*song).save(dest / f"menu_{name}.ogg")
    theme().save(dest / "menu_theme.ogg")
