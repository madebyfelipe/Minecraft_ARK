#!/usr/bin/env python3
"""Sintetiza os sons das armas de fogo (D58, refeitos na D72). Tudo nasce aqui, de ruído e de modos que decaem — nada
gravado nem copiado de jogo nenhum.

Um tiro é uma soma do que se ouve num tiro de verdade: o estalo seco, a onda de pressão que sai do cano e a volta dela no
chão, o corpo do estouro (os agudos somem antes dos graves), os primeiros ecos nos troncos e o ferrolho batendo. O que a
mata devolve depois (`tail_open`) e o que devolvem as paredes (`tail_closed`) são sons à parte: o jogo escolhe pelo lugar.

O metal das recargas é síntese modal: cada peça tem um punhado de frequências que não são múltiplas umas das outras e
somem em tempos diferentes. Os tempos seguem as animações de `guns.py`.

Escreve `assets/iceagesurvival/sounds/firearm/*.ogg` (mono, 44,1 kHz, Vorbis via ffmpeg) e as entradas de
`assets/iceagesurvival/sounds.json` (as outras que já existem lá ficam). A fúria usa o rugido do devastador do vanilla.

Rodar de novo SOBRESCREVE os arquivos. Precisa de numpy e do ffmpeg com libvorbis. Conferência (níveis e espectrograma,
não vai para o jar): `python3 tools/gen_firearm_sounds.py --check <pasta>`.
"""

import json
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

import numpy as np

ASSETS = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "iceagesurvival"
OUT = ASSETS / "sounds" / "firearm"
RATE = 44100


class Synth:
    """As peças de som, com um sorteio próprio: cada arquivo sai igual sempre, e as variações, diferentes entre si."""

    def __init__(self, seed):
        self.rng = np.random.default_rng(seed)

    # ---- matéria-prima

    def noise(self, seconds, lo, hi, order=4):
        """Ruído na faixa [lo, hi] Hz, com volume médio 1."""
        n = int(seconds * RATE)
        f = np.fft.rfftfreq(n, 1 / RATE)
        mask = 1 / (1 + (lo / np.maximum(f, 1)) ** order) / (1 + (f / hi) ** order)
        out = np.fft.irfft(np.fft.rfft(self.rng.standard_normal(n)) * mask, n)
        return out / (np.sqrt((out ** 2).mean()) or 1)

    def burst(self, seconds, bands):
        """Ruído em que cada faixa tem o seu decaimento: [(lo, hi, volume, constante em s)]. Os agudos somem antes."""
        n = int(seconds * RATE)
        t = np.arange(n) / RATE
        return sum(self.noise(seconds, lo, hi) * gain * np.exp(-t / decay) for lo, hi, gain, decay in bands)

    def modes(self, seconds, modes, wobble=0.0):
        """Metal: [(Hz, volume, constante em s)] tocados juntos, cada um um pouco fora do lugar."""
        t = np.arange(int(seconds * RATE)) / RATE
        out = np.zeros(len(t))
        for hz, gain, decay in modes:
            hz *= 1 + self.rng.normal(0, 0.012)
            out += gain * np.sin(2 * np.pi * hz * t + self.rng.uniform(0, 0.6)) * np.exp(-t / decay)
        return out * (1 + wobble * np.sin(2 * np.pi * 31 * t))

    def strike(self, low, high, count, decay, hardness=1.0, body=0.0):
        """Uma peça de metal batendo em outra: modos sorteados entre `low` e `high`, o toque e, se pedido, o corpo oco."""
        seconds = max(0.08, decay * 9)
        hz = np.sort(np.exp(self.rng.uniform(np.log(low), np.log(high), count)))
        gains = self.rng.uniform(0.4, 1.0, count) * (low / hz) ** 0.35
        out = self.modes(seconds, [(h, g, decay * self.rng.uniform(0.5, 1.3) * (low / h) ** 0.3) for h, g in zip(hz, gains)])
        out /= np.abs(out).max() or 1
        touch = self.burst(seconds, [(1500, 9000, 0.35 * hardness, 0.0022), (400, 2500, 0.22, 0.007)])
        out = out * 0.55 + touch
        if body:
            out += self.modes(seconds, [(low * 0.42, body, decay * 1.4), (low * 0.71, body * 0.5, decay)])
        return out

    def scrape(self, seconds, lo, hi, rough=120.0, gain=0.25):
        """Metal ou plástico correndo num trilho: ruído com a aspereza do trilho por cima."""
        n = int(seconds * RATE)
        t = np.arange(n) / RATE
        grit = 0.55 + 0.45 * np.abs(np.sin(np.pi * rough * t + 2.0 * np.sin(2 * np.pi * 3 * t)))
        shape = np.sin(np.linspace(0, np.pi, n)) ** 0.7
        return self.noise(seconds, lo, hi) * grit * shape * gain * 0.5


def add(track, sound, at=0.0, gain=1.0):
    i = int(at * RATE)
    if i + len(sound) > len(track):
        track = np.concatenate([track, np.zeros(i + len(sound) - len(track))])
    track[i:i + len(sound)] += sound * gain
    return track


def lowpass(signal, hz, order=2):
    f = np.fft.rfftfreq(len(signal), 1 / RATE)
    return np.fft.irfft(np.fft.rfft(signal) / (1 + (f / hz) ** (2 * order)) ** 0.5, len(signal))


def highpass(signal, hz, order=2):
    f = np.maximum(np.fft.rfftfreq(len(signal), 1 / RATE), 0.1)
    return np.fft.irfft(np.fft.rfft(signal) / (1 + (hz / f) ** (2 * order)) ** 0.5, len(signal))


def finish(signal, peak=0.93, fade=0.03):
    """Tira o que está abaixo do ouvido, apaga o fim sem estalo e acerta o volume."""
    signal = highpass(signal, 28)
    n = min(len(signal) // 3, int(fade * RATE))
    signal[-n:] *= np.linspace(1, 0, n) ** 2
    return signal / (np.abs(signal).max() or 1) * peak


# ---------------------------------------------------------------- tiros

def blast(seconds, positive):
    """A onda de pressão na boca do cano (Friedlander): sobe de uma vez, cai abaixo do ar e volta."""
    t = np.arange(int(seconds * RATE)) / RATE
    return (1 - t / positive) * np.exp(-t / positive)


def gunshot(seed, crack, thump, body, ground=0.0045, drive=2.2, bolt=None, length=0.55, trees=9, tree_gain=0.32):
    """`crack`: volume do estalo; `thump`: [(duração da onda em ms, volume)]; `body`: as faixas do estouro; `bolt`: o
    ferrolho, (instante, chamada que faz o som, volume)."""
    s = Synth(seed)
    track = np.zeros(int(length * RATE))
    # O estalo: menos de um milésimo, em toda a faixa.
    track = add(track, s.burst(0.02, [(2500, 16000, crack, 0.0011), (900, 6000, crack * 0.7, 0.0028)]))
    for ms, gain in thump:
        wave_ = blast(min(length, ms / 1000 * 14), ms / 1000)
        track = add(track, wave_, 0.0002, gain)
        track = add(track, lowpass(wave_, 700), ground, gain * 0.45)          # a volta no chão
    track = add(track, s.burst(length, body), 0.0004)
    # A arma satura o ar (e o microfone): é o que faz o tiro soar cheio, e não só alto.
    track = np.tanh(track / (np.abs(track).max() or 1) * drive)
    dry = lowpass(track, 2600)
    for _ in range(trees):
        delay = s.rng.uniform(0.018, 0.16)
        track = add(track, dry[:int(0.12 * RATE)] * np.linspace(1, 0, int(0.12 * RATE)), delay,
                    tree_gain * np.exp(-delay / 0.07) * s.rng.uniform(0.4, 1.0) * s.rng.choice([-1, 1]))
    if bolt:
        at, part, gain = bolt
        track = add(track, part(s), at, gain)
    return finish(track[:int(length * RATE)], fade=0.12)


def slide_cycle(s):
    out = add(np.zeros(1), s.strike(1900, 9000, 9, 0.012), 0.0, 0.8)
    return add(out, s.strike(1500, 7000, 9, 0.016), 0.055, 1.0)


def heavy_cycle(s):
    out = add(np.zeros(1), s.strike(700, 5000, 9, 0.018, body=0.3), 0.0, 1.0)
    return add(out, s.strike(1000, 6500, 9, 0.014), 0.045, 0.8)


def shot_handgun(k):
    return gunshot(100 + k, 1.0, [(1.3, 1.3), (3.0, 0.7)],
                   [(3000, 11000, 0.30, 0.013), (900, 3000, 0.32, 0.028), (220, 900, 0.36, 0.050), (70, 220, 0.30, 0.060)],
                   bolt=(0.040, slide_cycle, 0.11), length=0.45)


def shot_shotgun(k):
    return gunshot(200 + k, 0.8, [(2.6, 1.3), (6.5, 1.2)],
                   [(2500, 9000, 0.34, 0.022), (700, 2500, 0.44, 0.052), (180, 700, 0.55, 0.095), (45, 180, 0.60, 0.130)],
                   ground=0.006, drive=3.0, length=0.75, tree_gain=0.36)


def shot_submachine_gun(k):
    return gunshot(300 + k, 1.0, [(0.9, 1.2), (2.0, 0.5)],
                   [(3500, 12000, 0.28, 0.008), (1100, 3500, 0.32, 0.016), (260, 1100, 0.32, 0.028), (90, 260, 0.20, 0.034)],
                   drive=2.0, bolt=(0.030, slide_cycle, 0.13), length=0.28, trees=6, tree_gain=0.22)


def shot_heavy_machine_gun(k):
    return gunshot(400 + k, 1.0, [(1.9, 1.3), (5.0, 1.0)],
                   [(2800, 10000, 0.32, 0.014), (800, 2800, 0.42, 0.034), (190, 800, 0.50, 0.060), (55, 190, 0.52, 0.080)],
                   ground=0.005, drive=2.8, bolt=(0.045, heavy_cycle, 0.16), length=0.42, trees=7, tree_gain=0.26)


def shot_anti_tank_rifle(k):
    return gunshot(500 + k, 1.3, [(2.2, 1.2), (6.0, 1.3), (13.0, 1.1)],
                   [(2200, 12000, 0.42, 0.030), (600, 2200, 0.52, 0.090), (150, 600, 0.66, 0.170), (32, 150, 0.80, 0.260)],
                   ground=0.007, drive=3.6, length=1.3, trees=14, tree_gain=0.42)


def shot_solid_cannon(k):
    """O canhão: o ar é empurrado, não queimado — um baque grave, a varredura que treme e o zunido das bobinas parando."""
    s = Synth(600 + k)
    length = 1.0
    t = np.arange(int(length * RATE)) / RATE
    fall = 46 + 520 * np.exp(-t / 0.055)
    phase = 2 * np.pi * np.cumsum(fall) / RATE
    thud = (np.sin(phase) + 0.35 * np.sin(2 * phase)) * np.exp(-t / 0.16)
    shiver = np.sin(2 * np.pi * np.cumsum(1900 * np.exp(-t / 0.35) + 240) / RATE) * np.exp(-t / 0.20) \
        * (0.5 + 0.5 * np.sin(2 * np.pi * 43 * t))
    air = s.burst(length, [(1500, 9000, 0.20, 0.030), (300, 1500, 0.30, 0.080)])
    coils = sum(np.sin(2 * np.pi * hz * np.cumsum(np.exp(-t / 0.9)) / RATE) for hz in (690, 1042, 1377)) * np.exp(-t / 0.33)
    out = np.tanh((thud * 1.1 + air + shiver * 0.22) * 1.6) + coils * 0.045
    out[:int(0.004 * RATE)] *= np.linspace(0, 1, int(0.004 * RATE))
    return finish(out, fade=0.2)


def shot_silenced(k):
    """Com silenciador: o gás sai devagar pelas câmaras, sem estalo; o que mais se ouve é o ferrolho batendo."""
    s = Synth(700 + k)
    length = 0.34
    out = s.burst(length, [(1400, 5200, 0.34, 0.016), (500, 1800, 0.55, 0.026), (130, 520, 0.60, 0.034)])
    out[:int(0.0015 * RATE)] *= np.linspace(0, 1, int(0.0015 * RATE))
    out = add(out, blast(0.06, 0.004), 0.0, 0.75)
    out = add(np.tanh(lowpass(out, 5200) * 1.5), slide_cycle(s), 0.030, 0.42)
    return finish(out[:int(length * RATE)], 0.85, fade=0.08)


def tracker_beep(k):
    """O bipe do rastreador: seco, com o eco curto da caixa de plástico."""
    t = np.arange(int(0.16 * RATE)) / RATE
    gate = np.minimum(1, t / 0.002) * np.where(t < 0.055, 1.0, np.exp(-(t - 0.055) / 0.012))
    tone = np.sin(2 * np.pi * 1480 * t) + 0.30 * np.sin(2 * np.pi * 2960 * t) + 0.12 * np.sin(2 * np.pi * 4440 * t)
    return finish(add(tone * gate, tone * gate, 0.031, 0.18)[:len(t)], 0.6, fade=0.02)


def tracker_sweep(k):
    """A varredura vazia: a membrana solta um sopro grave."""
    s = Synth(720 + k)
    t = np.arange(int(0.22 * RATE)) / RATE
    body = np.sin(2 * np.pi * np.cumsum(210 - 260 * t) / RATE) * np.exp(-t / 0.05) * np.minimum(1, t / 0.006)
    return finish(body + s.noise(0.22, 500, 2200) * np.exp(-t / 0.03) * 0.12, 0.45)


def solid_impact(k):
    s = Synth(650 + k)
    length = 0.9
    t = np.arange(int(length * RATE)) / RATE
    ring = s.modes(length, [(hz, g, 0.10) for hz, g in ((212, 1.0), (347, 0.8), (561, 0.6), (907, 0.45), (1468, 0.3))], 0.5)
    burst = s.burst(length, [(3000, 13000, 0.32, 0.022), (700, 3000, 0.36, 0.06), (90, 700, 0.5, 0.12)])
    drop = np.sin(2 * np.pi * np.cumsum(38 + 160 * np.exp(-t / 0.05)) / RATE) * np.exp(-t / 0.2)
    return finish(np.tanh((burst + drop + ring * 0.3) * 1.7), fade=0.2)


# ---------------------------------------------------------------- o que volta

def tail_open(k):
    """A mata: o rolar grave que vai longe, os troncos devolvendo pedaços e as folhas comendo os agudos."""
    s = Synth(700 + k)
    length = 2.8
    n = int(length * RATE)
    t = np.arange(n) / RATE
    # Começa depois do tiro: o primeiro eco leva mais de 40 ms para voltar.
    rise = np.clip((t - 0.03) / 0.09, 0, 1) ** 1.5
    out = s.burst(length, [(60, 200, 0.75, 0.62), (200, 520, 0.62, 0.48), (520, 1300, 0.34, 0.30), (1300, 3000, 0.10, 0.16)]) * rise
    # Clareiras e barrancos: voltas mais fortes, cada vez mais longe e mais abafadas.
    for _ in range(7):
        at = s.rng.uniform(0.12, 1.3)
        lump = s.noise(0.28, 90, 1500 * np.exp(-at / 0.6) + 260) * np.sin(np.linspace(0, np.pi, int(0.28 * RATE))) ** 2
        out = add(out, lump, at, 0.55 * np.exp(-at / 0.55))
    return finish(out[:n], peak=0.8, fade=0.9)


def tail_closed(k):
    """Entre paredes: denso, curto e metálico."""
    s = Synth(740 + k)
    length = 1.5
    out = s.burst(length, [(90, 300, 0.6, 0.30), (300, 1000, 0.6, 0.34), (1000, 3200, 0.4, 0.26), (3200, 8000, 0.14, 0.12)])
    out += s.modes(length, [(hz, 0.05, 0.35) for hz in (118, 176, 233, 391, 524)])
    out[:int(0.012 * RATE)] *= np.linspace(0, 1, int(0.012 * RATE))
    return finish(out, peak=0.8, fade=0.5)


# ---------------------------------------------------------------- mecânica

def empty(k):
    s = Synth(800 + k)
    out = add(np.zeros(int(0.3 * RATE)), s.strike(1700, 7500, 8, 0.010), 0.0)
    return finish(add(out, s.strike(1200, 5000, 7, 0.013), 0.085, 0.45), 0.6)


def shell_in(k):
    """Um cartucho empurrado para dentro do tubo: o plástico raspa, a mola cede e a trava estala."""
    s = Synth(820 + k)
    out = add(np.zeros(int(0.4 * RATE)), s.scrape(0.11, 700, 5200, 150, 0.5), 0.0)
    out = add(out, s.strike(520, 2600, 8, 0.016, 0.6, body=0.35), 0.10, 0.8)
    return finish(add(out, s.strike(1900, 7000, 8, 0.011), 0.135, 0.75), 0.8)


def pump(k):
    s = Synth(840 + k)
    out = add(np.zeros(int(0.55 * RATE)), s.scrape(0.10, 500, 4500, 95, 0.55), 0.0)
    out = add(out, s.strike(480, 4200, 11, 0.026, body=0.5), 0.10, 1.0)
    out = add(out, s.scrape(0.09, 600, 5200, 110, 0.5), 0.16)
    return finish(add(out, s.strike(650, 5600, 11, 0.022, body=0.4), 0.25, 1.1), 0.92)


def casing(k):
    """Um estojo de latão: um tubinho que toca alto e some depressa."""
    s = Synth(860 + k)
    base = s.rng.uniform(3300, 4100)
    out = s.modes(0.35, [(base, 1.0, 0.050), (base * 1.48, 0.7, 0.036), (base * 2.21, 0.5, 0.024), (base * 3.04, 0.3, 0.015)])
    return finish(out + s.burst(0.35, [(3000, 12000, 0.4, 0.0016)]), 0.7)


def hull(k):
    s = Synth(880 + k)
    out = s.modes(0.2, [(610, 1.0, 0.014), (1130, 0.8, 0.010), (1890, 0.5, 0.008)])
    return finish(out + s.burst(0.2, [(900, 5000, 0.35, 0.004)]) + s.modes(0.2, [(3600, 0.22, 0.03)]), 0.6)


# As recargas, no tempo das animações de `guns.py`.

def reload_handgun(k):
    s = Synth(900 + k)
    out = add(np.zeros(int(1.5 * RATE)), s.strike(2200, 8000, 7, 0.008), 0.11, 0.55)          # botão do pente
    out = add(out, s.scrape(0.17, 900, 5200, 140, 0.42), 0.14)                                 # escorrega para fora
    out = add(out, s.scrape(0.10, 300, 1500, 40, 0.16), 0.52)                                  # a mão no colete
    out = add(out, s.scrape(0.13, 900, 4800, 150, 0.40), 0.76)                                 # o novo sobe
    out = add(out, s.strike(620, 4600, 10, 0.018, body=0.45), 0.90, 1.0)                       # e encaixa
    out = add(out, s.scrape(0.05, 1200, 6000, 260, 0.5), 1.125)
    return finish(add(out, s.strike(1250, 8200, 12, 0.020), 1.175, 1.15), 0.9)                 # o ferrolho solta


def reload_shotgun(k):
    """Só o começo, a arma virando de barriga para cima; os cartuchos e a bomba têm os sons deles."""
    s = Synth(920 + k)
    out = add(np.zeros(int(0.42 * RATE)), s.scrape(0.24, 220, 1400, 24, 0.30), 0.02)
    return finish(add(out, s.strike(900, 4200, 7, 0.012, 0.5), 0.29, 0.35), 0.55)


def reload_submachine_gun(k):
    s = Synth(940 + k)
    out = add(np.zeros(int(2.25 * RATE)), s.strike(1700, 6500, 8, 0.010), 0.28, 0.6)
    out = add(out, s.scrape(0.24, 700, 4300, 130, 0.42), 0.31)
    out = add(out, s.scrape(0.14, 260, 1400, 36, 0.18), 0.80)
    out = add(out, s.scrape(0.18, 700, 4200, 140, 0.40), 1.10)
    out = add(out, s.strike(560, 4200, 11, 0.020, body=0.45), 1.28, 1.0)
    out = add(out, s.scrape(0.13, 1000, 5600, 170, 0.5), 1.63)                                 # alavanca para trás
    out = add(out, s.strike(900, 5200, 9, 0.014), 1.755, 0.7)
    return finish(add(out, s.strike(1000, 7600, 12, 0.020, body=0.2), 1.825, 1.15), 0.9)       # e solta


def reload_heavy_machine_gun(k):
    s = Synth(960 + k)
    out = add(np.zeros(int(4.0 * RATE)), s.strike(900, 5200, 9, 0.016), 0.30, 0.8)             # trinco da tampa
    out = add(out, s.scrape(0.24, 350, 2200, 38, 0.30), 0.33)
    out = add(out, s.strike(420, 3000, 11, 0.034, body=0.25), 0.60, 0.9)                        # a tampa chega ao fim
    for i in range(12):                                                                        # a fita sai chacoalhando
        out = add(out, s.strike(2600, 8500, 5, 0.013), 0.84 + i * 0.027 + s.rng.uniform(0, 0.012), s.rng.uniform(0.12, 0.3))
    out = add(out, s.strike(380, 2200, 10, 0.028, 0.8, body=0.25), 0.90, 0.8)                   # caixa solta
    out = add(out, s.scrape(0.30, 200, 1300, 26, 0.22), 1.55)
    out = add(out, s.scrape(0.20, 300, 2400, 60, 0.32), 2.16)
    out = add(out, s.strike(400, 2600, 12, 0.032, 1.0, body=0.3), 2.38, 1.1)                  # caixa nova
    for i in range(14):                                                                        # a fita se deita
        out = add(out, s.strike(2400, 8800, 5, 0.014), 2.50 + i * 0.029 + s.rng.uniform(0, 0.012), s.rng.uniform(0.12, 0.32))
    out = add(out, s.scrape(0.16, 350, 2300, 40, 0.28), 3.07)
    out = add(out, s.strike(460, 4000, 13, 0.032, 1.2, body=0.35), 3.245, 1.3)                       # a tampa bate
    return finish(add(out, s.strike(1100, 5600, 9, 0.014), 3.31, 0.6), 0.92)


def reload_solid_cannon(k):
    s = Synth(980 + k)
    length = 2.5
    out = add(np.zeros(int(length * RATE)), s.strike(700, 3800, 9, 0.020, body=0.3), 0.33, 0.8)
    n = int(0.5 * RATE)
    hiss = s.noise(0.5, 2500, 13000) * np.exp(-np.arange(n) / RATE / 0.13) * 0.20              # o gás da célula gasta
    out = add(out, hiss, 0.35)
    t = np.arange(int(0.45 * RATE)) / RATE
    out = add(out, np.sin(2 * np.pi * np.cumsum(620 * np.exp(-t / 0.22) + 60) / RATE) * np.exp(-t / 0.18) * 0.28, 0.36)
    out = add(out, s.scrape(0.40, 600, 3600, 70, 0.34), 1.20)                                  # a nova corre no berço
    out = add(out, s.strike(380, 3200, 12, 0.034, body=0.6), 1.63, 1.15)                       # trava
    t = np.arange(int(0.72 * RATE)) / RATE
    climb = 2 * np.pi * np.cumsum(140 + 560 * (t / 0.72) ** 1.6) / RATE                         # e as bobinas aceleram
    rise = np.sin(np.pi * np.minimum(1, t / 0.72)) ** 0.8
    return finish(add(out, (np.sin(climb) + 0.5 * np.sin(2.01 * climb) + 0.25 * np.sin(3.02 * climb)) * rise * 0.20, 1.72), 0.9)


def reload_anti_tank_rifle(k):
    s = Synth(1000 + k)
    out = add(np.zeros(int(3.0 * RATE)), s.strike(800, 4600, 10, 0.020, body=0.2), 0.20, 0.8)  # alavanca sobe
    out = add(out, s.scrape(0.17, 600, 4200, 90, 0.5), 0.32)
    out = add(out, s.strike(430, 3600, 12, 0.032, body=0.5), 0.49, 1.05)                       # recua até o fim
    out = add(out, s.strike(700, 3400, 8, 0.016), 0.76, 0.6)
    out = add(out, s.scrape(0.22, 400, 2800, 70, 0.34), 0.80)
    out = add(out, s.scrape(0.24, 220, 1300, 28, 0.20), 1.25)
    out = add(out, s.scrape(0.18, 400, 2800, 80, 0.34), 1.74)
    out = add(out, s.strike(300, 2700, 12, 0.036, body=0.7), 1.93, 1.1)                        # carregador
    out = add(out, s.scrape(0.15, 700, 4600, 100, 0.5), 2.26)
    out = add(out, s.strike(520, 4600, 12, 0.026, body=0.4), 2.41, 1.1)                        # fecha
    return finish(add(out, s.strike(900, 5600, 11, 0.022, body=0.2), 2.55, 0.9), 0.92)


GUNS = ("handgun", "shotgun", "submachine_gun", "heavy_machine_gun", "solid_cannon", "anti_tank_rifle")

# Arquivo → (como fazer, quantas variações). Na rajada, sempre o mesmo som entrega a máquina.
SOUNDS = {
    **{f"shot_{gun}": (globals()[f"shot_{gun}"], 4 if "machine" in gun else 3) for gun in GUNS},
    **{f"reload_{gun}": (globals()[f"reload_{gun}"], 1) for gun in GUNS},
    "empty": (empty, 1), "solid_impact": (solid_impact, 2), "shell_in": (shell_in, 3), "pump": (pump, 2),
    "shot_silenced": (shot_silenced, 3), "tracker_beep": (tracker_beep, 1), "tracker_sweep": (tracker_sweep, 1),
    "casing": (casing, 4), "hull": (hull, 3), "tail_open": (tail_open, 3), "tail_closed": (tail_closed, 2),
}

# Evento de som (sounds.json) → arquivo e legenda (nenhuma para o que só acompanha o tiro).
EVENTS = {
    **{f"firearm.shot.{gun}": (f"shot_{gun}", "subtitles.iceagesurvival.firearm.shot") for gun in GUNS},
    "firearm.shot.solid_cannon": ("shot_solid_cannon", "subtitles.iceagesurvival.firearm.shot.solid_cannon"),
    **{f"firearm.reload.{gun}": (f"reload_{gun}", "subtitles.iceagesurvival.firearm.reload") for gun in GUNS},
    "firearm.empty": ("empty", "subtitles.iceagesurvival.firearm.empty"),
    "firearm.solid_impact": ("solid_impact", "subtitles.iceagesurvival.firearm.solid_impact"),
    "firearm.shell_in": ("shell_in", "subtitles.iceagesurvival.firearm.reload"),
    "firearm.pump": ("pump", "subtitles.iceagesurvival.firearm.reload"),
    "firearm.shot.silenced": ("shot_silenced", "subtitles.iceagesurvival.firearm.shot.silenced"),
    "tracker.beep": ("tracker_beep", "subtitles.iceagesurvival.tracker"), "tracker.sweep": ("tracker_sweep", None),
    "firearm.casing": ("casing", None), "firearm.hull": ("hull", None),
    "firearm.tail.open": ("tail_open", None), "firearm.tail.closed": ("tail_closed", None),
}


def files(name):
    count = SOUNDS[name][1]
    return [name] if count == 1 else [f"{name}_{k}" for k in range(count)]


def write_ogg(name, signal):
    pcm = (np.clip(signal, -1, 1) * 32767).astype(np.int16)
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / f"{name}.wav"
        with wave.open(str(wav), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "6",
                        str(OUT / f"{name}.ogg")], check=True)


def check(out):
    """Níveis de cada som e um espectrograma de todos, para conferir sem ouvir."""
    from PIL import Image, ImageDraw
    out.mkdir(parents=True, exist_ok=True)
    print(f"{'som':26}{'s':>6}{'pico':>7}{'RMS 50ms':>10}{'centro Hz':>11}{'<200 Hz':>9}{'cai 20 dB em':>14}")
    rows = []
    for name, (make, _) in SOUNDS.items():
        x = make(0)
        win = int(0.05 * RATE)
        loud = np.sqrt(np.convolve(x ** 2, np.ones(win) / win, "valid").max())
        power = np.abs(np.fft.rfft(x)) ** 2
        f = np.fft.rfftfreq(len(x), 1 / RATE)
        level = np.sqrt(np.convolve(x ** 2, np.ones(441) / 441, "same"))
        above = np.nonzero(level > level.max() / 10)[0]
        print(f"{name:26}{len(x) / RATE:6.2f}{np.abs(x).max():7.2f}{20 * np.log10(loud):9.1f}{(f * power).sum() / power.sum():11.0f}"
              f"{power[f < 200].sum() / power.sum():9.0%}{(above[-1] - level.argmax()) / RATE * 1000:11.0f} ms")
        hop, size = 256, 1024
        pad = np.concatenate([x, np.zeros(max(0, int(1.6 * RATE) - len(x)))])[:int(1.6 * RATE)]
        frames = np.stack([pad[i:i + size] * np.hanning(size) for i in range(0, len(pad) - size, hop)])
        spec = 20 * np.log10(np.abs(np.fft.rfft(frames, axis=1)) + 1e-5)
        bins = np.geomspace(2, size // 2 - 1, 96).astype(int)
        img = np.clip((spec[:, bins].T[::-1] + 45) / 75, 0, 1) * 255
        tile = Image.fromarray(img.astype(np.uint8)).resize((300, 120))
        ImageDraw.Draw(tile).text((4, 2), name, fill=255)
        rows.append(tile)
    sheet = Image.new("L", (300 * 5, 120 * -(-len(rows) // 5)))
    for i, tile in enumerate(rows):
        sheet.paste(tile, (300 * (i % 5), 120 * (i // 5)))
    sheet.save(out / "espectros.png")


def main():
    if len(sys.argv) > 2 and sys.argv[1] == "--check":
        check(Path(sys.argv[2]))
        return
    OUT.mkdir(parents=True, exist_ok=True)
    written = set()
    for name, (make, _) in SOUNDS.items():
        for k, file in enumerate(files(name)):
            write_ogg(file, make(k))
            written.add(f"{file}.ogg")
    for old in OUT.glob("*.ogg"):
        if old.name not in written:
            old.unlink()
    path = ASSETS / "sounds.json"
    data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
    for event, (name, subtitle) in EVENTS.items():
        entry = {"subtitle": subtitle} if subtitle else {}
        data[event] = {**entry, "sounds": [{"name": f"iceagesurvival:firearm/{file}"} for file in files(name)]}
    data["firearm.rage"] = {"subtitle": "subtitles.iceagesurvival.firearm.rage", "sounds": [
        {"name": "minecraft:mob/ravager/roar1", "pitch": 0.85}, {"name": "minecraft:mob/ravager/roar2", "pitch": 0.85},
        {"name": "minecraft:mob/ravager/roar3", "pitch": 0.85}]}
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    print(f"{len(written)} arquivos em {OUT} e {len(EVENTS) + 1} eventos em sounds.json")


if __name__ == "__main__":
    main()
