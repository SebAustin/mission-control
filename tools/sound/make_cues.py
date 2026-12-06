"""Generates Mission Control's two sound cues (public domain / CC0, made from scratch here).

cue_spawn.wav: a soft rising two-tone blip when Panels open.
cue_close.wav: a soft falling blip when a Panel closes.
Run: python3 tools/sound/make_cues.py  (writes into app/app/src/main/res/raw)
"""
import math
import struct
import sys
import wave
from pathlib import Path

RATE = 44100
PEAK = 0.28  # quiet: well below full scale


def tone(f_start: float, f_end: float, ms: int) -> list[float]:
    n = int(RATE * ms / 1000)
    out, phase = [], 0.0
    for i in range(n):
        t = i / n
        freq = f_start + (f_end - f_start) * t
        phase += 2 * math.pi * freq / RATE
        attack = min(1.0, i / (RATE * 0.004))  # 4 ms fade-in, no click
        env = attack * (1 - t) ** 2  # smooth decay
        out.append(math.sin(phase) * env * PEAK)
    return out


def write(path: Path, samples: list[float]) -> None:
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(s * 32767)) for s in samples))


def main() -> None:
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2] / "app/app/src/main/res/raw"
    out.mkdir(parents=True, exist_ok=True)
    gap = [0.0] * int(RATE * 0.02)
    write(out / "cue_spawn.wav", tone(880, 990, 60) + gap + tone(1175, 1320, 90))
    write(out / "cue_close.wav", tone(990, 660, 110))


if __name__ == "__main__":
    main()
