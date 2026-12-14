"""Regeneración local de las cuatro partituras internas sin instalar skills."""
from array import array
from pathlib import Path
from subprocess import run
import sys
import wave


def ticks(value):
    if not 0 <= value < 16384:
        raise ValueError("Intervalo MIDI fuera del rango de estas partituras")
    if value < 128:
        return bytes([value])
    return bytes([128 | (value >> 7), value & 127])


def sequence(score, tempo):
    length = score["beats"] * 24
    parts = [b"\0\xff\x51\x03" + tempo.to_bytes(3, "big") + ticks(length * 3)]
    for voice in score["tracks"]:
        channel = voice["channel"] - 1
        part = bytearray([0, 0xC0 | channel, voice["program"]])
        events = []
        for start, duration, key, velocity in voice["notes"]:
            events.append((start, velocity, key))
            events.append((start + duration, 0, key))
        events.sort()
        cursor = 0
        for offset in range(0, length * 3, length):
            for time, velocity, key in events:
                part.extend(ticks(offset + time - cursor))
                part.extend([0x90 | channel, key, velocity])
                cursor = offset + time
        parts.append(part + ticks(length * 3 - cursor))
    header = b"MThd\0\0\0\6\0\1" + bytes([0, len(parts), 0, 24])
    return header + b"".join(
        b"MTrk" + (len(part) + 3).to_bytes(4, "big") + part + b"\xff\x2f\0"
        for part in parts
    )


def synthesize(score: dict, take: Path, bank: Path):
    take.mkdir()
    tempo = round(60_000_000 / score["bpm"])
    frames = round(score["beats"] * tempo * 44100 / 1_000_000)
    midi = take / "cycles.mid"
    midi.write_bytes(sequence(score, tempo))
    raw = take / "cycles.wav"
    run(["fluidsynth", "-ni", "-f", "/dev/null", "-g", "0.25", "-r", "44100",
         "-F", raw, "-T", "wav", "-O", "s16", bank.resolve(), midi], check=True, timeout=180)
    # La vuelta central contiene la reverberación de la anterior.
    with wave.open(str(raw)) as audio:
        audio.setpos(frames)
        signal = array("h", audio.readframes(frames))
    if sys.byteorder == "big":
        signal.byteswap()
    peak = max(map(abs, signal))
    if len(signal) != frames * 2 or not 0 < peak < 32767:
        raise ValueError("Toma incompleta, saturada o en silencio")
    gain = min(8, 23000 / peak)
    for frame in range(44):
        for channel in (0, 1):
            for index in (2 * frame + channel, 2 * (frames - frame - 1) + channel):
                signal[index] = round(signal[index] * frame / 44)
    pcm = array("h", (round(gain * sample) for sample in signal))
    if sys.byteorder == "big":
        pcm.byteswap()
    with wave.open(str(take / "music.wav"), "wb") as output:
        output.setparams((2, 2, 44100, frames, "NONE", ""))
        output.writeframes(pcm.tobytes())
