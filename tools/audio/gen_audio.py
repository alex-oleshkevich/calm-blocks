#!/usr/bin/env python3
"""Procedural audio generator for Calm Blocks (SFX packs + music).

Run:  uv run --with numpy tools/audio/gen_audio.py
Needs ffmpeg/ffprobe on PATH. Fully deterministic (seeded); no samples, no downloads.
Writes app/src/main/assets/audio/** and ASSETS.md at the repo root.
"""
import re
import subprocess
from pathlib import Path

import numpy as np

SR = 48000
ROOT = Path(__file__).resolve().parents[2]
AUDIO = ROOT / "app/src/main/assets/audio"
TWO_PI = 2 * np.pi


# ----------------------------------------------------------------------------- dsp helpers
def mf(m):
    return 440.0 * 2.0 ** ((np.asarray(m, dtype=float) - 69.0) / 12.0)


def phase(f, n):
    """f: scalar, (f0, f1) exponential sweep, or array."""
    t = np.arange(n) / SR
    if isinstance(f, tuple):
        f = f[0] * (f[1] / f[0]) ** (t / max(n / SR, 1e-6))
    if np.isscalar(f):
        return TWO_PI * f * t, float(f)
    return TWO_PI * np.cumsum(f) / SR, float(np.max(f))


def osc(kind, f, n):
    ph, fmax = phase(f, n)
    nh = int(max(1, min(24, 6000 / fmax)))
    if kind == "sine":
        return np.sin(ph)
    y = np.zeros(n)
    if kind == "tri":
        for k in range(1, nh + 1, 2):
            y += (-1) ** ((k - 1) // 2) * np.sin(k * ph) / k ** 2
        return y * 8 / np.pi ** 2
    if kind == "sq":
        for k in range(1, nh + 1, 2):
            y += np.sin(k * ph) / k
        return y * 4 / np.pi
    if kind == "pulse":
        d = 0.25
        for k in range(1, nh + 1):
            y += 2 / (k * np.pi) * np.sin(k * np.pi * d) * np.cos(k * (ph - np.pi * d))
        return y
    raise ValueError(kind)


def freq_eq(x, lp=None, hp=None, axis=-1):
    """Zero-phase (and circular, hence loop-safe) 2nd-order-ish low/high-pass."""
    n = x.shape[axis]
    X = np.fft.rfft(x, axis=axis)
    f = np.fft.rfftfreq(n, 1 / SR)
    h = np.ones_like(f)
    if lp:
        h = h / (1 + (f / lp) ** 2)
    if hp:
        r = (f / hp) ** 2
        h = h * r / (1 + r)
    return np.fft.irfft(X * h, n=n, axis=axis)


def fftconv(x, k, n_out=None):
    n = len(x) + len(k) - 1
    nf = 1 << (n - 1).bit_length()
    y = np.fft.irfft(np.fft.rfft(x, nf) * np.fft.rfft(k, nf), nf)[:n]
    return y[:n_out] if n_out else y


def decay_ir(rt, rng, length=None, lp=5000):
    n = int((length or 3.5 * rt) * SR)
    t = np.arange(n) / SR
    ir = rng.standard_normal(n) * np.exp(-t / rt)
    ir[: int(0.004 * SR)] *= np.linspace(0, 1, int(0.004 * SR))
    ir = freq_eq(ir, lp=lp)
    return ir / np.sqrt(np.sum(ir ** 2))


def limit(x, t=0.55, c=0.85):
    a = np.abs(x)
    y = np.where(a <= t, x, np.sign(x) * (t + (c - t) * np.tanh((a - t) / (c - t))))
    return y


def fade_out(x, sec):
    n = min(int(sec * SR), x.shape[-1])
    x[..., -n:] *= np.cos(np.linspace(0, np.pi / 2, n)) ** 2
    return x


def peak_db(x):
    return 20 * np.log10(max(np.max(np.abs(x)), 1e-9))


def rms_db(x):
    return 10 * np.log10(max(np.mean(x ** 2), 1e-12))


# ----------------------------------------------------------------------------- encode / measure
def encode(x, path, music):
    path.parent.mkdir(parents=True, exist_ok=True)
    ch = 2 if music else 1
    data = (x.T if music else x).astype("<f4").tobytes()
    q = ["-b:a", "144k"] if music else ["-q:a", "5"]
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", str(SR), "-ac", str(ch), "-i", "-",
         "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", "libvorbis", *q, str(path)],
        input=data, check=True)


def decode(path, ch):
    out = subprocess.run(
        ["ffmpeg", "-loglevel", "error", "-i", str(path), "-f", "f32le", "-ar", str(SR), "-ac", str(ch), "-"],
        capture_output=True, check=True).stdout
    return np.frombuffer(out, dtype="<f4").reshape(-1, ch)


def lufs(path):
    r = subprocess.run(["ffmpeg", "-nostats", "-i", str(path), "-af", "ebur128=peak=true", "-f", "null", "-"],
                       capture_output=True, text=True).stderr
    i = float(re.findall(r"I:\s+(-?[\d.]+) LUFS", r)[-1])
    tp = float(re.findall(r"Peak:\s+(-?[\d.]+) dBFS", r)[-1])
    return i, tp


def duration(path):
    return float(subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(path)],
        capture_output=True, text=True, check=True).stdout.strip())


# ----------------------------------------------------------------------------- SFX
def soft_tone(f, tau, n):
    t = np.arange(n) / SR
    ph, _ = phase(f, n)
    env = np.minimum(1, t / 0.002) * np.exp(-t / tau)
    y = np.sin(ph) + 0.30 * np.sin(2 * ph) * np.exp(-t / (tau * 0.4)) + 0.10 * np.sin(4 * ph) * np.exp(-t / (tau * 0.15))
    return y * env


def retro_tone(f, tau, n):
    t = np.arange(n) / SR
    env = np.minimum(1, t / 0.002) * np.exp(-t / tau)
    return (0.55 * osc("pulse", f, n) + 0.45 * osc("tri", f, n)) * env


def nclick(rng, n, fc, tau):
    t = np.arange(n) / SR
    y = freq_eq(rng.standard_normal(n), lp=fc, hp=60)
    return y * np.minimum(1, t / 0.0005) * np.exp(-t / tau)


def swish(rng, n, fc):
    t = np.arange(n) / SR
    y = freq_eq(rng.standard_normal(n), lp=fc, hp=400)
    return y * np.sin(np.pi * t / (n / SR)) ** 2


class Buf:
    def __init__(self, sec):
        self.x = np.zeros(int(sec * SR))

    def put(self, t, arr, g=1.0):
        s = int(t * SR)
        arr = arr[: max(0, len(self.x) - s)]
        self.x[s:s + len(arr)] += g * arr


def finish(b, peak, wet=0.0, rt=0.15, lp=9000, rng=None):
    x = b.x
    if wet:
        x = x + wet * fftconv(x, decay_ir(rt, rng), len(x))
    x = freq_eq(x, lp=lp, hp=40)
    x = fade_out(x, 0.012)
    return x / np.max(np.abs(x)) * peak


def sfx_pack(pack):
    S = pack == "soft"
    tone = soft_tone if S else retro_tone
    rng = np.random.default_rng(7 if S else 11)
    lp = 9000 if S else 5500
    out = {}

    def note(b, t, m, tau, g=1.0, sec=None):
        n = int(min(sec or 6 * tau, len(b.x) / SR - t) * SR)
        b.put(t, tone(mf(m) if np.isscalar(m) else m, tau, n), g)

    def fnote(b, t, f, tau, g=1.0, sec=None):
        n = int(min(sec or 6 * tau, len(b.x) / SR - t) * SR)
        b.put(t, tone(f, tau, n), g)

    # move x3
    for v, f in enumerate((700, 780, 860), 1):
        b = Buf(0.03)
        if S:
            fnote(b, 0, f, 0.006)
            b.put(0, nclick(rng, int(0.012 * SR), 2500, 0.004), 0.25)
        else:
            fnote(b, 0, (f * 0.75, f * 0.7), 0.01)
        out[f"move_v{v}"] = finish(b, 0.12, lp=lp, rng=rng)
    # rotate
    for v, (f0, f1) in enumerate(((500, 700), (560, 800)), 1):
        b = Buf(0.06)
        if S:
            fnote(b, 0, f0 * 1.3, 0.02)
            b.put(0, nclick(rng, int(0.02 * SR), 2500, 0.005), 0.2)
        else:
            fnote(b, 0, (f0, f1), 0.03)
        out[f"rotate_v{v}"] = finish(b, 0.25, lp=lp, rng=rng)
    # rotate_kick (brighter)
    b = Buf(0.09)
    if S:
        fnote(b, 0, 880, 0.03)
        fnote(b, 0.025, 1320, 0.03, 0.7)
    else:
        fnote(b, 0, 660, 0.03, sec=0.04)
        fnote(b, 0.04, 990, 0.03, sec=0.045)
    out["rotate_kick"] = finish(b, 0.3, lp=lp, rng=rng)
    # hard_drop
    n = int(0.18 * SR)
    b = Buf(0.18)
    t = np.arange(n) / SR
    if S:
        b.put(0, np.sin(phase((170, 50), n)[0]) * np.minimum(1, t / 0.002) * np.exp(-t / 0.06))
        b.put(0, nclick(rng, int(0.06 * SR), 900, 0.02), 0.5)
    else:
        b.put(0, osc("tri", (160, 45), n) * np.exp(-t / 0.07))
        b.put(0, nclick(rng, int(0.06 * SR), 1500, 0.02), 0.4)
    out["hard_drop"] = finish(b, 0.6, wet=0.15, rt=0.08, lp=lp, rng=rng)
    # lock
    b = Buf(0.08)
    if S:
        fnote(b, 0, 420, 0.02)
        b.put(0, nclick(rng, int(0.02 * SR), 2500, 0.004), 0.5)
    else:
        fnote(b, 0, (330, 220), 0.035)
    out["lock"] = finish(b, 0.3, lp=lp, rng=rng)
    # hold / hold_denied
    b = Buf(0.1)
    if S:
        b.put(0, swish(rng, int(0.1 * SR), 3500), 0.8)
        fnote(b, 0, (400, 600), 0.05, 0.3)
    else:
        n = int(0.1 * SR)
        b.put(0, osc("tri", (400, 720), n) * np.sin(np.pi * np.arange(n) / n) ** 1.5)
    out["hold"] = finish(b, 0.25, lp=lp, rng=rng)
    b = Buf(0.08)
    if S:
        fnote(b, 0, (230, 170), 0.03)
    else:
        fnote(b, 0, 150, 0.02, sec=0.035)
        fnote(b, 0.042, 150, 0.02, sec=0.035)
    out["hold_denied"] = finish(b, 0.25, lp=lp, rng=rng)
    # clears
    spec = {1: ([72, 79], 0.35, 0.08, 0.35), 2: ([72, 76, 79], 0.5, 0.07, 0.42),
            3: ([72, 76, 79, 84], 0.7, 0.065, 0.5), 4: ([67, 72, 76, 79, 84], 0.9, 0.06, 0.6)}
    for k, (notes, L, gap, pk) in spec.items():
        b = Buf(L)
        for i, m in enumerate(notes):
            last = i == len(notes) - 1
            note(b, i * gap, m, 0.25 if last else 0.12, 1.0)
        if k == 4:
            t0 = len(notes) * gap
            for m in (72, 76, 79, 84):
                note(b, t0, m, 0.3, 0.45)
        out[f"clear_{k}"] = finish(b, pk, wet=0.3 if S else 0.1, rt=0.3, lp=lp, rng=rng)
    # twist, b2b
    b = Buf(0.26)
    for i, (m, tau) in enumerate(((74, 0.1), (81, 0.1), (86, 0.15))):
        note(b, i * 0.07, m, tau)
    out["twist"] = finish(b, 0.35, wet=0.2 if S else 0.05, rt=0.1, lp=lp, rng=rng)
    b = Buf(0.2)
    note(b, 0, 79, 0.08)
    note(b, 0.06, 84, 0.08)
    out["b2b"] = finish(b, 0.28, wet=0.15 if S else 0.0, rt=0.1, lp=lp, rng=rng)
    # perfect_clear: warm chord (Cmaj9)
    b = Buf(1.1)
    for i, m in enumerate((60, 64, 67, 71, 74)):
        note(b, i * 0.05, m, 0.55, 1.0 if m > 60 else 0.8)
    out["perfect_clear"] = finish(b, 0.5, wet=0.35 if S else 0.12, rt=0.45, lp=lp, rng=rng)
    # level_up chime
    b = Buf(0.7)
    for i, m in enumerate((79, 83, 86, 91)):
        note(b, i * 0.09, m, 0.22, 1.0 if i < 3 else 0.7)
    out["level_up"] = finish(b, 0.4, wet=0.25 if S else 0.08, rt=0.25, lp=lp, rng=rng)
    # game_over (descending)
    b = Buf(1.7)
    for i, m in enumerate((64, 62, 59, 55, 52)):
        note(b, i * 0.22, m, 0.35 if i < 4 else 0.5)
    out["game_over"] = finish(b, 0.45, wet=0.3 if S else 0.08, rt=0.4, lp=lp, rng=rng)
    # new_best (gentle motif)
    b = Buf(1.3)
    for i, m in enumerate((67, 72, 76, 79, 76, 84)):
        note(b, i * 0.15, m, 0.5 if i == 5 else 0.25)
    out["new_best"] = finish(b, 0.45, wet=0.3 if S else 0.08, rt=0.4, lp=lp, rng=rng)
    return out


def ui_sfx():
    rng = np.random.default_rng(3)
    out = {}

    def mk(L, notes, peak, wet=0.0):
        b = Buf(L)
        for t, f, tau in notes:
            n = int(min(6 * tau, L - t) * SR)
            b.put(t, soft_tone(f, tau, n))
        return finish(b, peak, wet=wet, rt=0.08, rng=rng)

    out["ui_move"] = mk(0.025, [(0, 900, 0.007)], 0.1)
    out["ui_select"] = mk(0.1, [(0, 660, 0.03), (0.045, 990, 0.03)], 0.25)
    out["ui_back"] = mk(0.09, [(0, 660, 0.025), (0.04, 440, 0.03)], 0.22)
    out["ui_toggle"] = mk(0.06, [(0, 740, 0.015), (0.025, 1100, 0.02)], 0.2)
    return out


# ----------------------------------------------------------------------------- music
SCALE = [0, 2, 4, 5, 7, 9, 11]
# chord = (root pitch class, intervals incl. colour tone)
CH = {
    "I": (0, [0, 4, 7, 11]), "vi": (9, [0, 3, 7, 10]), "IV": (5, [0, 4, 7, 11]), "V": (7, [0, 4, 7, 14]),
    "ii": (2, [0, 3, 7, 10]), "iii": (4, [0, 3, 7, 10]),
}


def croot(c):
    pc = CH[c][0]
    return pc - 12 if pc > 6 else pc


def ctone(c, i):
    iv = CH[c][1][:3]
    return 60 + croot(c) + iv[i % 3] + 12 * (i // 3)


def step(m, s):
    if not s:
        return m
    o, pc = divmod(int(m), 12)
    pos = min(range(7), key=lambda i: abs(SCALE[i] - pc)) + s
    return o * 12 + 12 * (pos // 7) + SCALE[pos % 7]


# melodies: 4-bar phrases of (beat, chord-tone index, beats, scale-step)
A1 = [[(0, 4, 1.5), (1.5, 5, .5), (2, 4, 1), (3, 2, 1)],
      [(0, 3, 1), (1, 4, 1), (2, 5, 1.5), (3.5, 4, .5)],
      [(0, 5, 1), (1, 4, .5), (1.5, 3, .5), (2, 4, 2)],
      [(0, 4, 1), (1, 3, 1), (2, 2, 1), (3, 4, 1, 1)]]
A2 = [[(0, 5, 1), (1, 4, .5), (1.5, 5, .5), (2, 6, 2)],
      [(0, 4, 1.5), (1.5, 3, .5), (2, 2, 2)],
      [(0, 5, 1), (1, 6, .5), (1.5, 5, .5), (2, 4, 1), (3, 3, 1)],
      [(0, 4, 2), (2, 3, 1), (3, 2, 1)]]
B1 = [[(0, 5, 2), (2, 4, 1), (3, 3, 1)],
      [(0, 4, 1), (1, 5, 1), (2, 6, 2)],
      [(0, 5, 1.5), (1.5, 4, .5), (2, 3, 2)],
      [(0, 4, 3), (3, 3, 1)]]
B2 = [[(0, 4, 1), (1, 5, 1), (2, 6, 1.5), (3.5, 5, .5)],
      [(0, 5, 2), (2, 4, 2)],
      [(0, 3, 1), (1, 4, 1), (2, 5, 1), (3, 4, 1, 1)],
      [(0, 3, 4)]]
C1 = [[(0, 4, 4)], [(0, 5, 2), (2, 4, 2)], [(0, 3, 3), (3, 4, 1)], [(0, 2, 4)]]
C2 = [[(0, 3, 3), (3, 4, 1)], [(0, 5, 4)], [(0, 4, 2), (2, 5, 2)], [(0, 4, 4)]]
M1 = [[(0, 5, 3), (3, 4, 1)], [(0, 4, 2), (2, 5, 2)], [(0, 3, 3), (3, 4, 1)], [(0, 4, 4)]]
M2 = [[(0, 5, 2), (2, 6, 2)], [(0, 5, 3), (3, 4, 1)], [(0, 4, 2), (2, 3, 2)], [(0, 3, 4)]]

CA = ["I", "vi", "IV", "V", "I", "iii", "IV", "V"]
CB = ["vi", "IV", "I", "V", "vi", "IV", "V", "I"]
CC = ["vi", "IV", "I", "V", "vi", "IV", "I", "V"]
CM1 = ["I", "V", "vi", "IV", "I", "V", "IV", "V"]
CM2 = ["I", "V", "vi", "iii", "IV", "I", "ii", "V"]

FULL = {"pad", "bass", "arp", "mel", "kick", "hat"}
NODRUM = {"pad", "bass", "arp", "mel"}
INTRO = {"pad", "bass", "arp"}


def pad_note(m, n_bar, key, rng):
    n = n_bar + int(1.6 * SR)
    t = np.arange(n) / SR
    att = 0.5
    env = np.where(t < att, np.sin(np.pi / 2 * np.minimum(t / att, 1)) ** 2, 1.0)
    rel = int(1.6 * SR)
    env[n_bar:] *= np.cos(np.linspace(0, np.pi / 2, n - n_bar)) ** 2
    f = mf(m + key)
    out = np.zeros((2, n))
    for ch, d in ((0, 1.0016), (1, 0.9984)):
        out[ch] = (np.sin(TWO_PI * f * d * t) + 0.4 * np.sin(TWO_PI * f * 0.5 * t) * 0 + 0.22 * np.sin(TWO_PI * f * 2 * d * t))
    return out * env * 0.075


def pluck(f, tau, kind="soft"):
    n = int(min(5 * tau, 3.0) * SR)
    t = np.arange(n) / SR
    env = np.minimum(1, t / 0.003) * np.exp(-t / tau)
    ph = TWO_PI * f * t
    y = np.sin(ph) + 0.35 * np.sin(2 * ph) * np.exp(-t / (tau * 0.4)) + 0.10 * np.sin(3 * ph) * np.exp(-t / (tau * 0.2))
    return y * env


def bass_note(f, dur, att=0.008):
    n = int((dur + 0.2) * SR)
    t = np.arange(n) / SR
    env = np.minimum(1, t / att)
    env[int(dur * SR):] *= np.cos(np.linspace(0, np.pi / 2, n - int(dur * SR))) ** 2
    ph = TWO_PI * f * t
    return (np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.12 * np.sin(3 * ph)) * env * np.exp(-t / (dur * 2.0 + 0.3))


def kick():
    n = int(0.3 * SR)
    t = np.arange(n) / SR
    f = 45 + 90 * np.exp(-t / 0.03)
    return np.sin(TWO_PI * np.cumsum(f) / SR) * np.minimum(1, t / 0.001) * np.exp(-t / 0.09)


def hat(rng):
    n = int(0.06 * SR)
    t = np.arange(n) / SR
    x = np.diff(rng.standard_normal(n + 1))
    x = np.convolve(x, [0.25, 0.5, 0.25], "same")
    return x * np.exp(-t / 0.012)


def rim(rng):
    n = int(0.1 * SR)
    t = np.arange(n) / SR
    return (np.sin(TWO_PI * 520 * t) + 0.5 * freq_eq(rng.standard_normal(n), lp=3000, hp=300)) * np.exp(-t / 0.03)


def wadd(buf, start, sig, gl=1.0, gr=1.0):
    """Add sig (mono or (2,n)) into (2,N) buf at start, wrapping around the loop end."""
    N = buf.shape[1]
    start %= N
    n = sig.shape[-1]
    first = min(n, N - start)
    for part, a, b in ((sig[..., :first], start, start + first), (sig[..., first:], 0, n - first)):
        if part.shape[-1] == 0:
            continue
        if sig.ndim == 1:
            buf[0, a:b] += part * gl
            buf[1, a:b] += part * gr
        else:
            buf[0, a:b] += part[0] * gl
            buf[1, a:b] += part[1] * gr


def pan(p):
    return np.cos(p * np.pi / 2), np.sin(p * np.pi / 2)


def render_loop(bpm, key, sections, arp_pat, bass_pat, drum, seed, hat_vol, kick_beats, rim_beats, arp_tau, arp_gap=0.5):
    rng = np.random.default_rng(seed)
    beat = int(round(SR * 60 / bpm))
    bar = beat * 4
    bars = 8 * len(sections)
    N = bar * bars
    dry = np.zeros((2, N))
    wet = np.zeros((2, N))
    kk = kick()
    for si, (chords, mel, layers) in enumerate(sections):
        for bi, cname in enumerate(chords):
            gb = si * 8 + bi
            s0 = gb * bar
            r = croot(cname)
            # pad
            if "pad" in layers:
                for iv in CH[cname][1]:
                    wadd(wet, s0, pad_note(60 + r + iv, bar, key, rng))
            # bass
            if "bass" in layers:
                for (b0, off, dur) in bass_pat:
                    wadd(dry, s0 + int(b0 * beat), bass_note(mf(36 + CH[cname][0] + off + key), dur * beat / SR * 1.0 * (SR / SR)) * 0.5,
                         *pan(0.5))
            # arp
            if "arp" in layers:
                steps = int(4 / arp_gap)
                for k in range(steps):
                    idx = arp_pat[k % len(arp_pat)]
                    f = mf(ctone(cname, idx) + key + 12)
                    jit = int(rng.normal(0, 0.003) * SR)
                    v = 0.2 * (1.0 + 0.1 * rng.standard_normal()) * (1.15 if k % 2 == 0 else 0.85)
                    wadd(wet, s0 + int(k * arp_gap * beat) + jit, pluck(f, arp_tau) * v, *pan(0.35 if k % 2 == 0 else 0.65))
            # melody
            if "mel" in layers and mel is not None:
                phrase = mel[0] if bi < 4 else mel[1]
                for note in phrase[bi % 4]:
                    b0, idx, dur = note[:3]
                    st = note[3] if len(note) > 3 else 0
                    m = step(ctone(cname, idx), st)
                    jit = int(rng.normal(0, 0.004) * SR)
                    tau = min(1.2, 0.35 + 0.25 * dur)
                    wadd(wet, s0 + int(b0 * beat) + jit, pluck(mf(m + key), tau) * 0.42 * (1 + 0.08 * rng.standard_normal()),
                         *pan(0.56))
            # drums
            if "kick" in layers:
                for b0 in kick_beats:
                    wadd(dry, s0 + int(b0 * beat), kk * 0.55)
                for b0 in rim_beats:
                    wadd(dry, s0 + int(b0 * beat), rim(rng) * hat_vol * 1.2, *pan(0.45))
            if "hat" in layers:
                for k in range(8):
                    acc = 1.0 if k % 2 else 0.55
                    if drum == "offbeat" and k % 2 == 0:
                        continue
                    wadd(dry, s0 + int(k * 0.5 * beat), hat(rng) * hat_vol * acc, *pan(0.62))
    return dry, wet, N


def reverb_bus(wet, rt, wetmix, seed):
    rng = np.random.default_rng(seed)
    N = wet.shape[1]
    out = np.zeros_like(wet)
    for ch in range(2):
        ir = decay_ir(rt, rng, length=min(3.5 * rt, N / SR / 2))
        nf = N
        out[ch] = np.fft.irfft(np.fft.rfft(wet[ch]) * np.fft.rfft(ir, nf), nf)  # circular => seamless loop
    return wet + wetmix * out


def master(x, target_db):
    x = freq_eq(x, lp=6500, hp=35)
    g = 10 ** (target_db / 20) / np.sqrt(np.mean(x ** 2))
    return limit(x * g)


def finish_music(name, mix, rms_target, results, trim=None):
    path = AUDIO / "music" / f"{name}.ogg"
    target = rms_target
    for _ in range(4):
        y = master(mix, target)
        if trim:
            y = y[:, :trim]
        encode(y, path, True)
        i, tp = lufs(path)
        if abs(i + 16) < 0.6 and tp <= -1.0:
            break
        target += (-16 - i) if abs(i + 16) >= 0.6 else 0
        if tp > -1.0:
            target -= 0.5
    return path


def gen_music():
    out = []
    # menu: 72 bpm, F major, 24 bars
    menu_secs = [
        (CM1, None, INTRO),
        (CM1, (M1, M2), INTRO | {"mel"}),
        (CM2, (M2, M1), INTRO | {"mel"}),
    ]
    dry, wet, N = render_loop(72, 5, menu_secs, [0, 1, 2, 1], [(0, 0, 3.6)], "none", 21, 0, [], [], 0.9, arp_gap=1.0)
    mix = dry + reverb_bus(wet, 1.8, 0.35, 5)
    out.append(finish_music("mus_menu", mix, -17.0, None))

    # play_a: 112 bpm, C major, 56 bars
    pa_bass = [(0, 0, 1.4), (2, 0, 0.8), (2.5, 7, 0.8), (3.5, 0, 0.4)]
    pa_secs = [
        (CA, None, INTRO),
        (CA, (A1, A2), FULL),
        (CB, (B1, B2), FULL),
        (CA, (A2, A1), FULL),
        (CC, (C1, C2), INTRO | {"mel"}),
        (CB, (B2, B1), FULL),
        (CA, (A1, A2), FULL),
    ]
    dry, wet, N = render_loop(112, 0, pa_secs, [0, 1, 2, 1, 3, 2, 1, 2], pa_bass, "offbeat", 22, 0.1, [0, 2], [], 0.4)
    mix = dry + reverb_bus(wet, 1.6, 0.3, 6)
    out.append(finish_music("mus_play_a", mix, -17.0, None))

    # play_b: 126 bpm, D major, 64 bars, more drive
    pb_bass = [(0, 0, 0.45), (0.5, 0, 0.4), (1, 12, 0.4), (1.5, 0, 0.4), (2, 0, 0.45), (2.5, 0, 0.4), (3, 12, 0.4), (3.5, 7, 0.4)]
    pb_secs = [
        (CA, None, INTRO),
        (CA, (A2, A1), FULL),
        (CB, (B2, B1), FULL),
        (CA, (A1, A2), FULL),
        (CC, (C2, C1), INTRO | {"mel"}),
        (CB, (B1, B2), FULL),
        (CA, (A2, A1), FULL),
        (CA, (A1, A2), FULL),
    ]
    dry, wet, N = render_loop(126, 2, pb_secs, [0, 2, 1, 3, 2, 4, 3, 2], pb_bass, "all", 23, 0.11, [0, 1, 2, 3], [1, 3], 0.32)
    mix = dry + reverb_bus(wet, 1.4, 0.28, 7)
    out.append(finish_music("mus_play_b", mix, -17.0, None))

    # game over sting (6.5 s), non-looping: descending line resolving to a warm chord
    rng = np.random.default_rng(31)
    L = 14 * SR
    wet = np.zeros((2, L))
    bar = 6 * SR // 3 * 1
    chords = [(0.0, [57, 60, 64, 67, 71]), (1.8, [53, 57, 60, 64, 67]), (3.6, [48, 55, 60, 64, 67, 71])]
    for t0, notes in chords:
        for m in notes:
            wadd(wet, int(t0 * SR), pad_note(m, int(2.2 * SR), 0, rng) * 1.3)
    for t0, m, tau in ((0.0, 76, .8), (0.9, 74, .8), (1.8, 72, .8), (2.7, 69, .8), (3.6, 67, 1.4), (4.1, 64, 1.6)):
        wadd(wet, int(t0 * SR), pluck(mf(m), tau) * 0.45, *pan(0.55))
    wadd(wet, int(3.6 * SR), bass_note(mf(36), 2.2) * 0.4)
    mix = reverb_bus(wet, 1.8, 0.4, 8)
    mix = mix[:, : int(8.5 * SR)]
    mix = fade_out(mix, 2.0)
    mix = np.concatenate([mix[:, : int(6.5 * SR)]], axis=1)
    path = AUDIO / "music" / "mus_gameover.ogg"
    target = -17.0
    for _ in range(4):
        y = master(mix, target)
        y = fade_out(y, 2.0)
        encode(y, path, True)
        i, tp = lufs(path)
        if abs(i + 16) < 0.6 and tp <= -1.0:
            break
        target += -16 - i
    out.append(path)
    return out


# ----------------------------------------------------------------------------- main
def main():
    files = []
    sfx_names = []
    for pack in ("soft", "retro"):
        for name, x in sfx_pack(pack).items():
            p = AUDIO / "sfx" / pack / f"{name}.ogg"
            encode(x, p, False)
            files.append(p)
    for name, x in ui_sfx().items():
        p = AUDIO / "sfx" / "ui" / f"{name}.ogg"
        encode(x, p, False)
        files.append(p)
    print("sfx done", flush=True)
    files += gen_music()

    rows = []
    totals = {}
    for p in files:
        music = "music" in p.parts
        ch = 2 if music else 1
        pcm = decode(p, ch)
        pk, rm = peak_db(pcm), rms_db(pcm)
        d = duration(p)
        sz = p.stat().st_size
        extra = ""
        if music:
            i, tp = lufs(p)
            extra = f"  LUFS {i:6.1f} TP {tp:5.1f}"
        rel = p.relative_to(AUDIO)
        grp = "music" if music else str(rel.parts[1])
        totals[grp] = totals.get(grp, 0) + sz
        assert pk <= -1.0, f"{rel} peak {pk:.2f} dBFS too hot"
        rows.append(p)
        print(f"{str(rel):38s} {sz/1024:8.1f} KB {d:7.2f} s  peak {pk:6.1f} dBFS  rms {rm:6.1f} dBFS{extra}")
    for g, s in totals.items():
        print(f"TOTAL {g}: {s/1024/1024:.2f} MB")
    assert totals["soft"] < 1 << 20 and totals["retro"] < 1 << 20 and totals["music"] < 8 << 20

    lines = [
        "# Assets",
        "",
        "All audio is original, synthesized procedurally (no samples, no downloads).",
        "",
        "Regenerate (requires `uv` and `ffmpeg`):",
        "",
        "```",
        "uv run --with numpy tools/audio/gen_audio.py",
        "```",
        "",
        "The script is deterministic, rewrites every file below and regenerates this file.",
        "",
        "| File | Source | Author | License | Edits |",
        "|------|--------|--------|---------|-------|",
    ]
    for p in sorted(files):
        rel = p.relative_to(ROOT).as_posix()
        lines.append(f"| `{rel}` | generated by tools/audio/gen_audio.py | project | project-owned original | none |")
    (ROOT / "ASSETS.md").write_text("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
