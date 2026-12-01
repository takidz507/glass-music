#!/usr/bin/env python3
"""Generate 4 demo chord-pad tracks as 16-bit mono WAV files (pure stdlib).

Each track: slow chord pads + soft bass + a gentle pentatonic melody.
Distinct key/feel per track, matching the 4 tracks of the player.
"""
import math
import random
import struct
import wave
import os

SR = 22050


def mtof(midi: int) -> float:
    return 440.0 * (2.0 ** ((midi - 69) / 12.0))


def adsr(t: float, dur: float, attack: float = 0.08, release: float = 0.25) -> float:
    """Simple attack/decay envelope, 0..1."""
    if t < 0 or t > dur:
        return 0.0
    a = min(1.0, t / attack) if attack > 0 else 1.0
    r = min(1.0, (dur - t) / release) if release > 0 else 1.0
    return min(a, r)


def render_track(path: str, chords, melody_scale, total: float,
                 chord_secs: float, step: float, seed: int,
                 pad_amp: float = 0.10, bass_amp: float = 0.16,
                 mel_amp: float = 0.11):
    n = int(SR * total)
    buf = [0.0] * n
    rng = random.Random(seed)

    # --- chord pads + bass ---
    n_chords = int(total / chord_secs)
    for ci in range(n_chords):
        chord = chords[ci % len(chords)]
        start = int(ci * chord_secs * SR)
        end = min(n, int((ci + 1) * chord_secs * SR))
        seg_len = end - start
        root = chord[0]
        for i in range(seg_len):
            t = i / SR
            # slow swell in/out across the whole chord segment
            swell = min(1.0, t / 1.2) * min(1.0, (seg_len / SR - t) / 1.2)
            s = 0.0
            for f in chord:
                s += math.sin(2 * math.pi * f * t) * pad_amp
                s += math.sin(2 * math.pi * f * 2 * t) * pad_amp * 0.25
            # bass: root one octave down
            s += math.sin(2 * math.pi * (root / 2.0) * t) * bass_amp
            buf[start + i] += s * swell

    # --- melody: random walk over the pentatonic, with rests ---
    pos = 0.0
    idx = len(melody_scale) // 2
    while pos < total - step:
        if rng.random() < 0.22:
            pos += step
            continue
        idx = max(0, min(len(melody_scale) - 1, idx + rng.choice([-2, -1, -1, 0, 1, 1, 2])))
        freq = mtof(melody_scale[idx])
        dur = step * rng.choice([1, 1, 1, 2])
        start = int(pos * SR)
        end = min(n, int((pos + dur) * SR))
        for i in range(start, end):
            t = (i - start) / SR
            env = adsr(t, dur, attack=0.05, release=min(0.3, dur * 0.6))
            v = math.sin(2 * math.pi * freq * t) * mel_amp
            v += math.sin(2 * math.pi * freq * 2 * t) * mel_amp * 0.2
            buf[i] += v * env
        pos += dur

    # --- overall fade in/out + normalize ---
    fade = int(0.6 * SR)
    for i in range(min(fade, n)):
        buf[i] *= i / fade
        buf[n - 1 - i] *= i / fade
    peak = max(abs(v) for v in buf) or 1.0
    gain = 0.85 / peak

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        frames = b"".join(
            struct.pack("<h", max(-32768, min(32767, int(v * gain * 32767))))
            for v in buf
        )
        w.writeframes(frames)
    print(f"{path}: {total:.0f}s, {os.path.getsize(path)} bytes")


TRACKS = [
    # (filename, chords as midi lists, melody pentatonic midi, total s, chord s, step s, seed)
    ("track1.wav",
     [[45, 48, 52, 55, 59], [41, 45, 48, 52], [48, 52, 55, 59], [43, 47, 50, 52]],
     [69, 72, 74, 76, 79, 81], 24.0, 6.0, 0.45, 11),
    ("track2.wav",
     [[48, 52, 55], [45, 48, 52], [41, 45, 48], [43, 47, 50]],
     [72, 74, 76, 79, 81, 84], 20.0, 5.0, 0.35, 22),
    ("track3.wav",
     [[50, 54, 57], [47, 50, 54], [43, 47, 50], [45, 49, 52]],
     [74, 76, 78, 81, 83, 86], 22.0, 5.5, 0.45, 33),
    ("track4.wav",
     [[40, 43, 47], [36, 40, 43], [33, 40, 45], [35, 42, 46]],
     [64, 67, 69, 71, 74, 76], 26.0, 6.5, 0.6, 44),
]

if __name__ == "__main__":
    outdir = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                          "..", "app", "src", "main", "res", "raw")
    for name, chords, scale, total, chord_secs, step, seed in TRACKS:
        chords_hz = [[mtof(m) for m in chord] for chord in chords]
        render_track(os.path.join(outdir, name), chords_hz, scale,
                     total, chord_secs, step, seed)
