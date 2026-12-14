"""Partituras originales para crear-musica. Cada compás tiene 96 pulsos."""
from hashlib import sha256
import json
import os
from pathlib import Path
from subprocess import run
import sys
import wave

# Tempo, sección armónica y programas GM de melodía, respuesta, acompañamiento y bajo.
SONGS = {
    "theme": (128, "F C G Dm Am Em F G Dm Em F A7 Dm G C7 C F C G Dm Am Em F G Bb F C Am Dm G C7 C",
              (73, 11, 0, 32)),
    "trail": (112, "D G A D Bm Em G A G Fsm Em A Bm G Em A", (71, 72, 24, 33)),
    "plaza": (120, "Eb Cm Fm Bb Gm C7 Fm Bb Ab Gm Cm F Fm Bb Eb Bb", (65, 11, 4, 32)),
    "arena": (144, "Em C D B7 Em Am C B7 G D Fs B7 C Am D B7", (56, 48, 29, 33)),
}
# Símbolo, fundamental y tres notas del acorde con conducción de voces.
CHORDS = {
    "Bm": (35, 54, 59, 62),
    "C": (36, 55, 60, 64), "C7": (36, 58, 60, 64), "Dm": (38, 53, 57, 62),
    "D": (38, 54, 57, 62), "Em": (40, 55, 59, 64), "F": (41, 57, 60, 65),
    "Fs": (42, 54, 58, 61), "Fsm": (42, 54, 57, 61), "G": (43, 55, 59, 62),
    "Gm": (43, 55, 58, 62), "Am": (45, 57, 60, 64), "A": (45, 57, 61, 64),
    "A7": (45, 55, 57, 61), "B7": (35, 54, 57, 63), "Bb": (34, 53, 58, 62),
    "Eb": (39, 55, 58, 63), "Cm": (36, 55, 60, 63), "Fm": (41, 56, 60, 65),
    "Ab": (44, 56, 60, 63),
}
# Alturas por compás. El cero es una pausa. Los finales dejan sitio a la respuesta.
LINES = {
    "theme": [
        (0,69,72,79,77), (76,72,67,0), (71,74,79,81,74), (77,76,74,0),
        (72,76,81,83,84), (83,79,76,74), (72,69,65,67,69), (71,74,67,0),
        (74,77,81,79,77), (76,71,67,0), (69,72,77,81,84), (85,81,76,0),
        (86,81,77,74,76), (79,74,71,69), (70,72,76,79,76), (72,0,67,0),
        (69,72,79,77,81), (79,76,72,0), (74,79,83,81,79), (77,74,69,0),
        (76,81,84,83,81), (79,76,71,74), (77,76,72,69,65), (67,71,74,0),
        (70,74,77,81,82), (81,77,72,0), (79,76,72,67,64), (69,72,76,0),
        (77,74,69,72,74), (71,74,79,0), (82,79,76,74,70), (72,67,64,0),
    ],
    "trail": [
        (66,69,76,74,69), (71,67,62,0), (64,69,73,71,69), (66,62,69,0),
        (71,74,78,81,78), (79,76,71,0), (74,71,67,71,74), (76,73,69,0),
        (79,78,74,71,67), (69,73,78,0), (76,71,67,69,71), (73,76,81,0),
        (78,74,71,69,66), (67,71,74,76), (79,76,71,67,64), (69,73,76,0),
    ],
    "plaza": [
        (0,67,70,77,75), (72,67,63,0), (68,72,75,77,80), (77,74,70,0),
        (79,74,70,67,70), (76,79,82,0), (80,77,72,68,72), (74,77,70,0),
        (75,72,68,70,72), (74,70,67,0), (63,67,72,75,79), (81,77,72,0),
        (80,75,72,68,65), (70,74,77,80), (79,75,70,67,63), (65,70,74,0),
    ],
    "arena": [
        (64,71,70,71,76), (79,76,72,67), (74,69,78,76,74), (75,71,66,0),
        (76,83,82,83,79), (81,76,72,69), (72,79,84,83,79), (78,75,71,0),
        (67,74,79,83,81), (78,74,69,66), (70,73,78,82,78), (75,78,83,0),
        (84,79,76,72,67), (69,72,76,81), (86,81,78,74,69), (71,75,78,0),
    ],
}
RHYTHMS = {
    "theme": ((0, 12, 24, 54, 72), (0, 30, 48, 72)),
    "trail": ((0, 18, 30, 48, 72), (0, 12, 36, 60)),
    "plaza": ((0, 16, 24, 40, 64), (0, 24, 40, 64)),
    "arena": ((0, 12, 18, 24, 54), (0, 18, 36, 60)),
}


def compose(name):
    bpm, changes, instruments = SONGS[name]
    bars = changes.split()
    melody = LINES[name]
    if len(bars) != len(melody):
        raise ValueError(f"{name}: faltan acordes")
    tracks = []
    for channel, title, program in zip(
        (1, 2, 3, 4, 5, 6, 7, 10),
        ("Melodía", "Respuesta", "Compás", "Bajo", "Cuerdas", "Destellos", "Contracanto", "Ritmo"),
        (*instruments, 48, 9, 60 if name == "arena" else 68, 0),
    ):
        tracks.append(dict(name=title, channel=channel, program=program, notes=[]))

    for bar, (symbol, phrase) in enumerate(zip(bars, melody)):
        root, a, b, c = CHORDS[symbol]
        strong = bar % 8 >= 4
        last = bar % 4 == 3
        battle = name == "arena"
        city = name == "plaza"

        def play(part, tick, length, pitch, velocity):
            if pitch:
                tracks[part]["notes"].append([bar * 96 + tick, min(length, 96 - tick), pitch, velocity])

        rhythm = RHYTHMS[name][bar % 2]
        for j, (tick, pitch) in enumerate(zip(rhythm, phrase, strict=True)):
            span = (rhythm + (96,))[j+1] - tick
            voice = 1 if name == "theme" and 8 <= bar < 16 else 0
            play(voice, tick, span - (1 if span < 12 else 4), pitch, (89, 73, 82, 91, 76)[j])
            if pitch and strong and j in (0, 3):
                play(5, tick, 9, pitch + (12 if pitch < 79 else 0), 47)
        if not bar % 2:
            play(6, 48, 30, c + 12, 45 if not battle else 70)
        elif phrase[-1] == 0:
            for j, note in enumerate((c, a + 12, b + 12)):
                play(0 if voice else 1, 72 + 8*j, 7, note, (52, 65, 74)[j])
        if strong or battle or name == "theme" and bar >= 16:
            for pitch in (a, b, c):
                play(4, 0, 82 if last else 93, pitch, 46 if not battle else 58)
        if city:
            for tick in (16, 40, 72):
                for pitch in (a, b, c):
                    play(2, tick, 11, pitch, 58 if tick == 16 else 49)
            bass = (root, root+7, root+12, CHORDS[bars[(bar+1) % len(bars)]][0]+1)
        elif battle:
            for j, pitch in enumerate((root, root+7, root+12, root+7, root, root+12, root+7, root+12)):
                play(2, 12*j, 8, pitch+12, 63 if j % 3 == 0 else 47)
            bass = (root, root+12, root, root+7)
        else:
            for j, pitch in enumerate((a, c, b, a+12, c, b)):
                play(2, (0, 12, 30, 48, 66, 78)[j], 16, pitch, (68, 50, 59, 62, 49, 56)[j])
            bass = (root, 0, root+7, root+12 if strong else 0)
        for j, pitch in enumerate(bass):
            play(3, 24*j, 19 if city or battle else 23, pitch, (88, 65, 80, 63)[j])
        if name == "theme" and bar < 4 or name == "trail" and 8 <= bar < 10:
            continue
        for tick in ((0, 36, 48, 66) if battle else (0, 48)):
            play(7, tick, 5, 36, 81 if battle else 51)
        for tick in (24, 72):
            play(7, tick, 5, 38 if battle else 37, 85 if battle else 51)
        for j in range(8):
            play(7, j*12 + (4 if city and j % 2 else 0), 4, 42, (44 if j % 2 else 33) + (14 if battle else 0))
        if last:
            for j, pitch in enumerate((50, 47, 45) if battle else (64, 63, 62)):
                play(7, 78+j*6, 4, pitch, 50 + 10*j)
    return dict(bpm=bpm, beats=4*len(bars), tracks=tracks)


def produce(name, work, dest):
    score = compose(name)
    source = work / f"{name}.json"
    source.write_text(json.dumps(score, ensure_ascii=False), encoding="utf-8")
    take = work / name
    renderer = Path.home() / ".agents/skills/crear-musica/scripts/render.py"
    bank = Path(os.getenv("LOCKEMON_SF2", "/usr/share/sounds/sf2/TimGM6mb.sf2"))
    if sha256(bank.read_bytes()).hexdigest() != "c5378b62028c920cb11e4803327983fee2f2cdff5dc89c708e39da417e51c854":
        raise ValueError("Se necesita el banco TimGM6mb original. Revisa LOCKEMON_SF2")
    if renderer.is_file() and os.getenv("LOCKEMON_PORTABLE") != "1":
        run([sys.executable, renderer, source, take, "--loop", "--sf2", bank], check=True)
    else:
        from portable import synthesize
        synthesize(score, take, bank)
    encode(name, take, dest)


def encode(name, take, dest):
    score = compose(name)
    frames = round(score["beats"] * 60 * 32000 / score["bpm"])
    with wave.open(str(take / "music.wav")) as audio:
        if abs(audio.getnframes() / audio.getframerate() - frames / 32000) > .0001:
            raise ValueError(f"{name}: duración de toma incorrecta")
    # Estrechar el campo estéreo para conservar el centro en altavoces pequeños.
    direct, cross, gain = (.60, .40, 1.15) if name == "arena" else (.67, .33, 1)
    filters = (f"aresample=32000,apad,atrim=end_sample={frames},"
               f"pan=stereo|c0={direct}*c0+{cross}*c1|c1={cross}*c0+{direct}*c1,"
               f"highpass=f=40,highshelf=f=2400:g=2,volume={gain},"
               f"afade=t=in:ns=96,afade=t=out:ss={frames-128}:ns=128")
    run(["ffmpeg", "-nostdin", "-v", "error", "-y", "-i", take / "music.wav",
         "-af", filters, "-ac", "2", "-c:a", "libvorbis", "-q:a", "6",
         "-fflags", "+bitexact", "-flags:a", "+bitexact", dest / f"menu_{name}.ogg"], check=True)


if __name__ == "__main__":
    work, dest = (Path(arg).resolve() for arg in sys.argv[1:])
    work.mkdir(parents=True, exist_ok=False)
    dest.mkdir(parents=True, exist_ok=True)
    for name in SONGS:
        produce(name, work, dest)
