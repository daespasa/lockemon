"""Verifica los recursos de distribución sin usar ROM ni muestras externas."""
from array import array
from json import loads
from pathlib import Path
from subprocess import check_output
import sys


def check(directory):
    signals = set()
    tracks = {"theme": 60, "trail": 3840 / 112, "plaza": 32, "arena": 3840 / 144}
    cues = ("select", "back", "step", "catch", "reward", "tab", "enable", "disable",
            "oak", "battle", "room", "save")
    for name in (*tracks, *cues):
        f = directory / f"menu_{name}.ogg"
        stream = loads(check_output(["ffprobe", "-v", "error", "-show_streams", "-of", "json", f]))["streams"][0]
        if (stream["codec_name"], stream["channels"], stream["sample_rate"]) != ("vorbis", 2, "32000"):
            raise ValueError(f"{name}: formato incompatible")
        duration = float(stream["duration"])
        if not (abs(duration - tracks[name]) <= 1 / 32000 if name in tracks else .08 <= duration < 1):
            raise ValueError(f"{name}: duración inesperada")
        samples = array("h", check_output(["ffmpeg", "-v", "error", "-xerror", "-i", f, "-f", "s16le", "-"]))
        if sys.byteorder != "little":
            samples.byteswap()
        peak = max(map(abs, samples))
        if not 12000 < peak < 28000 or samples[::2] == samples[1::2]:
            raise ValueError(f"{name}: pico o estéreo fuera de rango")
        if name in tracks:
            # Algunos decodificadores devuelven relleno después de la última muestra útil.
            frame = round(duration * 32000) * 2
            if len(samples) < frame or max(abs(samples[i] - samples[frame - 2 + i]) for i in (0, 1)) > 2500:
                raise ValueError("Salto al repetir el tema")
        signals.add(samples.tobytes())
        print(name, duration, peak)
    if len(signals) != len(tracks) + len(cues):
        raise ValueError("Señales duplicadas")


if __name__ == "__main__":
    check(Path(sys.argv[1]).resolve())
