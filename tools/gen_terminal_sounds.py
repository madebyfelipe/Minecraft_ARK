#!/usr/bin/env python3
"""Os sons do terminal de campo, sintetizados com as peças de `gen_firearm_sounds.py`: zumbido, tela que acende, teclas,
venda, tratamento e a recriação de um animal. Nada gravado nem copiado de jogo nenhum.

Escreve `assets/iceagesurvival/sounds/terminal/*.ogg` e as entradas dele em `sounds.json` (as outras ficam). Rodar de novo
SOBRESCREVE. Precisa de numpy e do ffmpeg com libvorbis.
"""
import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_firearm_sounds as fs  # noqa: E402
from gen_firearm_sounds import RATE, Synth, finish, lowpass  # noqa: E402

ASSETS = fs.ASSETS
OUT = ASSETS / "sounds" / "terminal"


def add(track, sound, at=0.0):
    """Soma no lugar; o que passaria do fim da trilha fica de fora."""
    i = int(at * RATE)
    n = min(len(sound), len(track) - i)
    track[i:i + n] += sound[:n]


def time(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def tone(hz, seconds, attack=0.004, decay=None, shape=1.0, vibrato=0.0):
    """Uma nota de aparelho: senoide com um pouco de terceiro harmônico. `hz` pode ser um par (de, até)."""
    t = time(seconds)
    f = np.full(len(t), float(hz)) if np.isscalar(hz) else np.linspace(hz[0], hz[1], len(t))
    f = f * (1 + vibrato * np.sin(2 * np.pi * 6 * t))
    phase = 2 * np.pi * np.cumsum(f) / RATE
    wave = np.sin(phase) + 0.18 * shape * np.sin(3 * phase) + 0.06 * shape * np.sin(5 * phase)
    out = np.minimum(1, t / attack) * np.minimum(1, (seconds - t) / 0.012)
    return wave * out * (np.exp(-t / decay) if decay else 1.0)


def relay(s, gain=1.0):
    return s.strike(1400, 5200, 7, 0.012, hardness=1.2, body=0.5) * gain


def hum(k):
    """O transformador: 60 Hz e os múltiplos, com um ventilador por trás. Entra e sai devagar, para se emendar."""
    s = Synth(900 + k)
    t = time(2.4)
    body = sum(g * np.sin(2 * np.pi * hz * t + k) for hz, g in ((60, 0.5), (120, 1.0), (180, 0.35), (240, 0.4), (480, 0.12)))
    body *= 1 + 0.08 * np.sin(2 * np.pi * 1.7 * t)
    fan = s.noise(2.4, 180, 900) * 0.16
    envelope = np.minimum(1, np.minimum(t, 2.4 - t) / 0.7) ** 1.5
    return finish((body * 0.5 + fan) * envelope, peak=0.6, fade=0.2)


def screen_on(k):
    """O relé bate, o tubo carrega e a tela dá as duas notas."""
    s = Synth(910)
    track = np.zeros(int(0.95 * RATE))
    add(track, relay(s, 0.9), 0.0)
    t = time(0.5)
    add(track, tone((240, 2600), 0.34, decay=0.16) * 0.12, 0.02)
    add(track, s.noise(0.5, 2500, 9000) * np.exp(-t / 0.09) * 0.16, 0.01)
    add(track, np.sin(2 * np.pi * 62 * t) * np.exp(-t / 0.12) * 0.8, 0.01)
    add(track, tone(587, 0.16, decay=0.09) * 0.34, 0.34)
    add(track, tone(880, 0.42, decay=0.16) * 0.36, 0.45)
    return finish(track, peak=0.8)


def select(k):
    s = Synth(920 + k)
    track = np.zeros(int(0.12 * RATE))
    add(track, tone(1174 + 40 * k, 0.07, decay=0.022) * 0.5)
    add(track, s.strike(2200, 6000, 4, 0.006) * 0.5)
    return finish(track, peak=0.5, fade=0.01)


def deny(k):
    track = np.zeros(int(0.36 * RATE))
    for at in (0.0, 0.15):
        add(track, tone(196, 0.11, shape=2.4) * 0.6, at)
        add(track, tone(207, 0.11, shape=2.4) * 0.4, at)
    return finish(lowpass(track, 2600), peak=0.7, fade=0.02)


def buy(k):
    """A gaveta: trava solta, corre no trilho e bate no fim; a tela confirma."""
    s = Synth(930)
    track = np.zeros(int(0.95 * RATE))
    add(track, tone(880, 0.07, decay=0.04) * 0.3)
    add(track, relay(s, 0.8), 0.09)
    add(track, s.scrape(0.24, 500, 3400, rough=90, gain=0.5), 0.13)
    add(track, s.strike(240, 1900, 11, 0.07, hardness=1.0, body=1.2), 0.38)
    t = time(0.25)
    add(track, np.sin(2 * np.pi * 92 * t) * np.exp(-t / 0.05) * 0.9, 0.38)
    add(track, tone(1318, 0.3, decay=0.1) * 0.24, 0.56)
    return finish(track, peak=0.85)


def treat(k):
    """O injetor solta o ar e o monitor acha o pulso."""
    s = Synth(940)
    track = np.zeros(int(1.5 * RATE))
    add(track, relay(s, 0.7))
    t = time(0.42)
    add(track, s.noise(0.42, 2200, 11000) * np.minimum(1, t / 0.02) * np.exp(-t / 0.13) * 0.5, 0.05)
    for at, hz in ((0.5, 784), (0.78, 784), (1.06, 1175)):
        add(track, tone(hz, 0.34, decay=0.12) * 0.36, at)
    return finish(track, peak=0.75)


def revive(k):
    """A cuba: grave que sobe, bolhas, descarga elétrica e a tampa que abre com a pressão."""
    s = Synth(950)
    length = 3.4
    track = np.zeros(int(length * RATE))
    t = time(2.4)
    swell = np.minimum(1, t / 1.6) ** 1.6 * np.minimum(1, (2.4 - t) / 0.1)
    add(track, tone((46, 110), 2.4, attack=0.5) * swell * 0.8)
    add(track, tone((92, 223), 2.4, attack=0.5, vibrato=0.01) * swell * 0.3)
    for _ in range(46):
        at = 0.15 + 2.1 * s.rng.random() ** 0.7
        hz = 260 + 900 * s.rng.random()
        add(track, tone((hz, hz * 1.7), 0.05 + 0.04 * s.rng.random(), shape=0.0, decay=0.03) * (0.10 + 0.16 * s.rng.random()), at)
    for _ in range(9):
        at = 1.5 + 0.8 * s.rng.random()
        n = time(0.05)
        add(track, s.noise(0.05, 1500, 9000) * np.exp(-n / 0.012) * 0.35, at)
    boom = time(0.9)
    add(track, np.sin(2 * np.pi * (54 * boom - 8 * boom ** 2)) * np.exp(-boom / 0.22) * 1.3, 2.38)
    add(track, s.strike(180, 1500, 12, 0.12, body=1.0) * 0.9, 2.38)
    add(track, s.noise(0.9, 900, 8000) * np.exp(-boom / 0.26) * 0.36, 2.42)
    return finish(track, peak=0.9, fade=0.1)


SOUNDS = {"hum": (hum, 2, "hum"), "open": (screen_on, 1, "use"), "select": (select, 2, None), "deny": (deny, 1, "use"),
          "buy": (buy, 1, "use"), "treat": (treat, 1, "use"), "revive": (revive, 1, "revive")}


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    fs.OUT = OUT
    path = ASSETS / "sounds.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    for name, (make, count, subtitle) in SOUNDS.items():
        files = [name] if count == 1 else [f"{name}_{k}" for k in range(count)]
        for k, file in enumerate(files):
            signal = make(k)
            fs.write_ogg(file, signal)
            print(f"{file:10}{len(signal) / RATE:6.2f} s  pico {np.abs(signal).max():.2f}  RMS {20 * np.log10(np.sqrt((signal ** 2).mean())):6.1f} dB")
        entry = {"subtitle": f"subtitles.iceagesurvival.terminal.{subtitle}"} if subtitle else {}
        data[f"terminal.{name}"] = {**entry, "sounds": [{"name": f"iceagesurvival:terminal/{file}"} for file in files]}
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
