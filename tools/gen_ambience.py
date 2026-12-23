#!/usr/bin/env python3
"""Sintetiza o som de ambiente dos biomas do Cretáceo: insetos, sapos, vento, mar, vulcão, e o chamado de um bicho
grande ao longe. Tudo de ruído filtrado e senoides; nada gravado nem copiado.

Escreve `assets/iceagesurvival/sounds/ambient/*.ogg` (mono, 44,1 kHz) e as entradas de `sounds.json`.
Os laços fecham sem emenda: o fim é fundido no começo.

Rodar de novo SOBRESCREVE. Precisa de numpy e do ffmpeg com libvorbis.
"""

import json
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

ASSETS = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/iceagesurvival'
OUT = ASSETS / 'sounds/ambient'
RATE = 44100
LOOP = 24.0
FADE = 3.0
rng = np.random.default_rng(65)


def band(seconds, lo, hi, tilt=0.0):
    n = int(seconds * RATE)
    spectrum = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / RATE)
    mask = 1 / (1 + (lo / np.maximum(f, 1)) ** 6) / (1 + (f / hi) ** 6)
    if tilt:
        mask *= (np.maximum(f, 20) / 1000.0) ** -tilt
    out = np.fft.irfft(spectrum * mask, n)
    return out / np.abs(out).max()


def slow(n, period, low=0.3):
    """Um sobe e desce lento e irregular, entre `low` e 1."""
    knots = rng.uniform(low, 1.0, int(n / RATE / period) + 3)
    x = np.linspace(0, len(knots) - 1.001, n)
    i = x.astype(int)
    w = 0.5 - 0.5 * np.cos((x - i) * np.pi)
    return knots[i] * (1 - w) + knots[i + 1] * w


def put(track, at, sound, gain=1.0):
    start = int(at * RATE)
    end = min(len(track), start + len(sound))
    if end > start:
        track[start:end] += sound[:end - start] * gain


def cicadas(n):
    t = np.arange(n) / RATE
    pulse = 0.55 + 0.45 * np.sign(np.sin(2 * np.pi * 46 * t)) * np.abs(np.sin(2 * np.pi * 46 * t)) ** 0.4
    return band(n / RATE, 4300, 6800)[:n] * pulse * slow(n, 3.5, 0.15) ** 2


def crickets(n, count, pitch=(3600, 4700)):
    track = np.zeros(n)
    for _ in range(count):
        f = rng.uniform(*pitch)
        rate = rng.uniform(1.6, 2.8)
        gain = rng.uniform(0.2, 1.0)
        syllable = int(0.018 * RATE)
        t = np.arange(syllable) / RATE
        tick = np.sin(2 * np.pi * f * t) * np.sin(np.pi * t / t[-1]) ** 2
        at = rng.uniform(0, 1.0)
        while at < n / RATE:
            for k in range(3):
                put(track, at + k * 0.034, tick, gain)
            at += 1 / rate * rng.uniform(0.93, 1.07)
    return track / max(count ** 0.5, 1)


def bird(kind):
    """Um pio: assobio que varre, trinado ou grasnado."""
    dur = {'whistle': 0.7, 'trill': 0.8, 'squawk': 0.4}[kind]
    n = int(dur * RATE)
    t = np.arange(n) / RATE
    if kind == 'whistle':
        f = np.interp(t / dur, [0, 0.35, 0.7, 1], [1500, 2300, 1900, 1350]) * rng.uniform(0.85, 1.2)
        s = np.sin(2 * np.pi * np.cumsum(f) / RATE)
    elif kind == 'trill':
        f = 2500 * rng.uniform(0.85, 1.15) + 420 * np.sin(2 * np.pi * 17 * t)
        s = np.sin(2 * np.pi * np.cumsum(f) / RATE)
    else:
        f = np.interp(t / dur, [0, 0.2, 1], [620, 880, 520]) * rng.uniform(0.9, 1.1)
        phase = 2 * np.pi * np.cumsum(f) / RATE
        s = np.tanh(3 * (np.sin(phase) + 0.6 * np.sin(2.02 * phase) + 0.3 * band(dur, 800, 3500)[:n]))
    return s * np.sin(np.pi * np.clip(t / dur, 0, 1)) ** 0.7


def frog(f, pulses):
    dur = pulses / 30
    n = int(dur * RATE)
    t = np.arange(n) / RATE
    s = np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * 2.1 * f * t)
    return s * np.clip(np.sin(2 * np.pi * 30 * t), 0, 1) ** 0.6 * np.sin(np.pi * t / dur) ** 0.5


def echo(s, seconds=1.6, wet=0.5, damp=1800):
    """Mata em volta: uma cauda de ruído que decai."""
    n = int(seconds * RATE)
    tail = band(seconds, 60, damp)[:n] * np.exp(-np.arange(n) / RATE / (seconds / 4))
    size = len(s) + n
    out = np.fft.irfft(np.fft.rfft(s, size) * np.fft.rfft(tail, size), size)
    out /= np.abs(out).max() or 1
    dry = np.zeros(size)
    dry[:len(s)] = s / (np.abs(s).max() or 1)
    return (1 - wet) * dry + wet * out


def loop(track):
    fade = int(FADE * RATE)
    body = track[:-fade].copy()
    ramp = np.linspace(0, 1, fade)
    body[:fade] = body[:fade] * np.sqrt(ramp) + track[-fade:] * np.sqrt(1 - ramp)
    return body


def blank():
    return np.zeros(int((LOOP + FADE) * RATE))


def jungle():
    s = blank()
    n = len(s)
    s += 0.16 * cicadas(n) + 0.12 * crickets(n, 6) + 0.16 * band(n / RATE, 60, 420, 0.6)[:n] * slow(n, 5)
    for _ in range(11):
        put(s, rng.uniform(0, LOOP), echo(bird(rng.choice(['whistle', 'trill', 'squawk'], p=[0.45, 0.35, 0.2]))),
            rng.uniform(0.03, 0.12))
    return loop(s)


def prairie():
    s = blank()
    n = len(s)
    s += 0.4 * band(n / RATE, 90, 700, 0.5)[:n] * slow(n, 4, 0.2) + 0.10 * crickets(n, 4, (3000, 3900))
    for _ in range(4):
        put(s, rng.uniform(0, LOOP), echo(bird('whistle'), 2.2, 0.7), rng.uniform(0.03, 0.07))
    return loop(s)


def marsh():
    s = blank()
    n = len(s)
    s += 0.12 * crickets(n, 7, (3900, 5200)) + 0.12 * band(n / RATE, 60, 300, 0.6)[:n] * slow(n, 6)
    for _ in range(26):
        put(s, rng.uniform(0, LOOP), echo(frog(rng.uniform(260, 620), rng.integers(8, 22)), 0.9, 0.35),
            rng.uniform(0.03, 0.13))
    return loop(s)


def shore():
    s = blank()
    n = len(s)
    swell = np.clip(slow(n, 3.2, 0.0), 0, 1) ** 1.6
    s += 0.5 * band(n / RATE, 120, 2600, 0.7)[:n] * swell + 0.14 * band(n / RATE, 50, 260, 0.6)[:n]
    return loop(s)


def volcano():
    s = blank()
    n = len(s)
    s += 0.55 * band(n / RATE, 22, 95, 0.4)[:n] * slow(n, 2.6, 0.35) + 0.10 * band(n / RATE, 200, 1500, 0.8)[:n]
    for _ in range(70):
        size = int(rng.uniform(0.01, 0.05) * RATE)
        put(s, rng.uniform(0, LOOP), band(size / RATE + 0.01, 500, 4000)[:size]
            * np.exp(-np.arange(size) / size * 5), rng.uniform(0.02, 0.12))
    return loop(s)


def call(seed, base, dur):
    """Chamado grave de um animal enorme, longe: cordas graves, garganta que muda e a mata devolvendo."""
    global rng
    rng = np.random.default_rng(seed)
    n = int(dur * RATE)
    t = np.arange(n) / RATE
    f = base * np.interp(t / dur, [0, 0.15, 0.55, 1], [0.75, 1.25, 1.0, 0.6]) * (1 + 0.02 * np.sin(2 * np.pi * 7 * t))
    phase = 2 * np.pi * np.cumsum(f) / RATE
    cords = sum(np.sin(k * phase + k) / k ** 0.8 for k in range(1, 14))
    rasp = 0.6 + 0.4 * np.sin(2 * np.pi * 27 * t + 2 * slow(n, 0.4))
    s = np.tanh(1.4 * cords * rasp) + 0.4 * band(dur, 80, 700, 0.5)[:n]
    s *= np.sin(np.pi * np.clip(t / dur, 0, 1)) ** 0.8
    spectrum = np.fft.rfft(s)
    freq = np.fft.rfftfreq(n, 1 / RATE)
    # A distância come os agudos.
    s = np.fft.irfft(spectrum / (1 + (freq / 520) ** 3), n)
    return echo(s, 3.4, 0.72, 600)


def eruption():
    n = int(6 * RATE)
    s = band(6, 18, 120, 0.4)[:n] * np.exp(-np.arange(n) / RATE / 1.8)
    return echo(s, 2.5, 0.4, 300)


def save(name, s, peak):
    OUT.mkdir(parents=True, exist_ok=True)
    s = s / np.abs(s).max() * peak
    with tempfile.NamedTemporaryFile(suffix='.wav') as tmp:
        with wave.open(tmp.name, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes((s * 32767).astype('<i2').tobytes())
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp.name, '-map_metadata', '-1', '-fflags',
                        '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '3',
                        str(OUT / f'{name}.ogg')], check=True)


def main():
    loops = {'jungle': (jungle, 0.42), 'prairie': (prairie, 0.34), 'marsh': (marsh, 0.42), 'shore': (shore, 0.4),
             'volcano': (volcano, 0.5)}
    for name, (make, peak) in loops.items():
        save(name, make(), peak)
    calls = [(3, 46, 2.6), (11, 62, 1.9), (29, 38, 3.2)]
    for i, args in enumerate(calls, 1):
        save(f'distant_call{i}', call(*args), 0.6)
    save('eruption', eruption(), 0.7)
    path = ASSETS / 'sounds.json'
    sounds = json.loads(path.read_text())
    for name in loops:
        sounds[f'ambient.{name}'] = {'sounds': [{'name': f'iceagesurvival:ambient/{name}', 'stream': True}]}
    sounds['ambient.distant_call'] = {'subtitle': 'subtitles.iceagesurvival.ambient.distant_call', 'sounds': [
        {'name': f'iceagesurvival:ambient/distant_call{i}', 'stream': True} for i in range(1, len(calls) + 1)]}
    sounds['ambient.eruption'] = {'subtitle': 'subtitles.iceagesurvival.ambient.eruption', 'sounds': [
        {'name': 'iceagesurvival:ambient/eruption', 'stream': True}]}
    path.write_text(json.dumps(sounds, indent=2, ensure_ascii=False) + '\n')


if __name__ == '__main__':
    main()
