#!/usr/bin/env python3
"""Desenha as texturas do mundo cretáceo: cascas, madeiras, folhas, solos, rochas e plantas (16×16, pixel a pixel).

Tudo é desenhado aqui, a partir de ruído que se repete na borda e de paletas curtas; nada vem de outro mod. Os nomes e as
famílias estão em `tools/nature.py`. Quem grava é `tools/gen_nature.py`; sozinho, este arquivo só monta a folha de prova:

    python3 tools/nature_textures.py /caminho/prova.png
"""

import math
import sys

import numpy as np
from PIL import Image

N = 16


# ---- Base ----

def rgb(hexa):
    hexa = hexa.lstrip('#')
    return tuple(int(hexa[i:i + 2], 16) for i in (0, 2, 4))


def ramp(text):
    return [rgb(c) for c in text.split()]


def rnd(seed):
    return np.random.default_rng(seed)


def noise(seed, cx=4, cy=4, w=N, h=N):
    """Ruído suave que se repete: cx × cy células no quadro. De 0 a 1."""
    grid = rnd(seed).random((cy, cx))
    out = np.zeros((h, w))
    for y in range(h):
        fy = y * cy / h
        y0, ty = int(fy) % cy, fy - int(fy)
        ty = ty * ty * (3 - 2 * ty)
        for x in range(w):
            fx = x * cx / w
            x0, tx = int(fx) % cx, fx - int(fx)
            tx = tx * tx * (3 - 2 * tx)
            x1, y1 = (x0 + 1) % cx, (y0 + 1) % cy
            out[y, x] = ((grid[y0, x0] * (1 - tx) + grid[y0, x1] * tx) * (1 - ty)
                         + (grid[y1, x0] * (1 - tx) + grid[y1, x1] * tx) * ty)
    return out


def spread(field):
    """Estica para usar a paleta inteira, sem deixar meia dúzia de pixels mandar nisso."""
    low, high = np.percentile(field, (2, 98))
    return np.clip((field - low) / max(high - low, 1e-6), 0, 1)


def paint(field, colors, dither=0.0, seed=0):
    """Do campo (0 a 1) para a paleta, do escuro para o claro."""
    h, w = field.shape
    jitter = (rnd(seed).random((h, w)) - 0.5) * dither
    index = np.clip(((field + jitter) * len(colors)).astype(int), 0, len(colors) - 1)
    out = np.zeros((h, w, 4), np.uint8)
    out[..., :3] = np.array(colors, np.uint8)[index]
    out[..., 3] = 255
    return out


def clear(w=N, h=N):
    return np.zeros((h, w, 4), np.uint8)


def dot(image, x, y, color, wrap=True):
    h, w = image.shape[:2]
    if wrap:
        x, y = x % w, y % h
    if 0 <= x < w and 0 <= y < h:
        image[y, x] = (*color, 255)


def shade(image, amount):
    """Clareia (>1) ou escurece (<1) sem mexer no alfa."""
    out = image.copy()
    out[..., :3] = np.clip(image[..., :3].astype(float) * amount, 0, 255).astype(np.uint8)
    return out


def over(base, top):
    out = base.copy()
    mask = top[..., 3] > 0
    out[mask] = top[mask]
    return out


# ---- Cascas ----

def bark_fibrous(seed, colors, furrow=0.30, strands=8):
    """Fibra comprida na vertical, com sulcos: metassequoia e cipreste."""
    r = rnd(seed)
    columns = spread(noise(seed, strands, 1)[0:1, :].repeat(N, 0) + 0.35 * r.random((1, N)).repeat(N, 0))
    wander = noise(seed + 1, 2, 3)
    field = np.zeros((N, N))
    for y in range(N):
        for x in range(N):
            field[y, x] = columns[y, int(x + 1.8 * wander[y, x]) % N]
    field = spread(0.26 * field + 0.80 * noise(seed + 2, 16, 3) + 0.30 * noise(seed + 3, 16, 8))
    field = np.where(field < furrow, field * 0.6, field)
    return paint(field, colors, 0.10, seed)


def bark_plates(seed, colors):
    """Anéis de placas, um por ano de galho caído: araucária."""
    field = 0.45 + 0.35 * noise(seed, 8, 8) + 0.20 * noise(seed + 1, 16, 5)
    r = rnd(seed)
    for ring, base in enumerate((2, 7, 13)):
        wobble = [round(1.3 * math.sin((x / N + ring / 3) * math.tau)) for x in range(N)]
        for x in range(N):
            y = (base + wobble[x]) % N
            field[y, x] = 0.05 + 0.12 * r.random()
            field[(y + 1) % N, x] = 0.95 - 0.25 * r.random()
            field[(y - 1) % N, x] *= 0.75
    for x, y0, size in ((1, 3, 4), (5, 9, 4), (9, 3, 3), (12, 8, 5), (14, 15, 3), (4, 15, 3), (8, 14, 4)):
        for k in range(size):
            field[(y0 + k) % N, x] *= 0.40
            field[(y0 + k) % N, (x + 1) % N] = min(1, field[(y0 + k) % N, (x + 1) % N] * 1.18)
    return paint(field, colors, 0.12, seed)


def bark_corky(seed, colors):
    """Cortiça em losangos rachados: ginkgo."""
    field = np.zeros((N, N))
    for y in range(N):
        for x in range(N):
            u, v = x / N * math.tau, y / N * math.tau
            net = min(abs(math.sin(2 * u + v + 0.6 * math.sin(v))), abs(math.sin(2 * u - v + 0.5 * math.sin(v + 1))))
            field[y, x] = net
    field = spread(np.minimum(field * 1.5, 1) + 0.35 * noise(seed, 16, 6) + 0.2 * noise(seed + 1, 8, 8))
    return paint(field, colors, 0.10, seed)


def bark_mottled(seed, patches, edge):
    """Casca que descama em manchas: plátano. `patches` são as cores, da mais nova para a mais velha."""
    r = rnd(seed)
    points = [(r.random() * N, r.random() * N, i % len(patches)) for i in range(11)]
    out = clear()
    owner = np.zeros((N, N), int)
    for y in range(N):
        for x in range(N):
            best = min(range(len(points)), key=lambda i: math.hypot(
                min(abs(x - points[i][0]), N - abs(x - points[i][0])) * 1.45,
                min(abs(y - points[i][1]), N - abs(y - points[i][1])) * 0.85))
            owner[y, x] = best
    grain = noise(seed + 5, 16, 8)
    for y in range(N):
        for x in range(N):
            color = np.array(patches[points[owner[y, x]][2]], float)
            border = owner[y, x] != owner[y, (x + 1) % N] or owner[y, x] != owner[(y + 1) % N, x]
            lit = owner[y, x] != owner[y - 1, x]
            tone = 0.94 + 0.12 * grain[y, x] + (0.07 if lit else 0)
            color = np.array(edge, float) if border and r.random() < 0.8 else color * tone
            out[y, x] = (*np.clip(color, 0, 255).astype(int), 255)
    return out


def bark_burnt(seed, colors):
    """Carvão rachado em quadros."""
    field = 0.35 + 0.45 * noise(seed, 8, 6) + 0.2 * noise(seed + 1, 16, 16)
    for x in (2, 6, 11, 14):
        for y in range(N):
            field[y, (x + round(math.sin(y / N * math.tau + x))) % N] = 0.02
    for x0, y in ((2, 3), (6, 6), (11, 2), (14, 9), (2, 12), (6, 14), (11, 11)):
        for k in range(4):
            field[y, (x0 + k) % N] = 0.05
    return paint(field, colors, 0.10, seed)


def bark_scarred(seed, colors, dark):
    """Caule de samambaia e de cicadácea: a cicatriz de cada folha que caiu, em fileiras desencontradas."""
    field = 0.40 + 0.35 * noise(seed, 16, 8) + 0.2 * noise(seed + 1, 8, 16)
    out = paint(field, colors, 0.15, seed)
    for row in range(4):
        for column in range(4):
            x, y = column * 4 + (2 if row % 2 else 0), row * 4
            for dx, dy, tone in ((0, 0, -1), (1, 0, -1), (2, 0, -1), (0, 1, -1), (1, 1, 4), (2, 1, -1), (1, 2, -1),
                                 (1, -1, 5), (0, -1, 4), (2, -1, 4)):
                dot(out, x + dx, y + dy, dark if tone < 0 else colors[min(tone, len(colors) - 1)])
    return out


# ---- Madeira ----

def log_top(bark, wood, seed):
    """O corte do tronco: casca em volta, anéis dentro."""
    out = clear()
    r = rnd(seed)
    for y in range(N):
        for x in range(N):
            dx, dy = x - 7.5, y - 7.5
            distance = 0.72 * max(abs(dx), abs(dy)) + 0.28 * math.hypot(dx, dy) * 1.05
            if max(abs(dx), abs(dy)) > 7:
                color = bark[1 + r.integers(0, len(bark) - 2)]
            elif max(abs(dx), abs(dy)) > 6:
                color = wood[0] if r.random() < 0.75 else bark[1]
            else:
                ring = distance + 0.35 * math.sin(math.atan2(dy, dx) * 3 + seed)
                color = wood[1] if int(ring * 1.05) % 2 == 0 else wood[3]
                if r.random() < 0.18:
                    color = wood[2]
                if distance < 1:
                    color = wood[1]
            out[y, x] = (*color, 255)
    return out


def stripped(seed, colors):
    field = 0.45 + 0.42 * (noise(seed, 8, 1) - 0.5) + 0.42 * (noise(seed + 1, 16, 2) - 0.5) + 0.18 * (
        noise(seed + 2, 16, 6) - 0.5)
    out = paint(spread(field) * 0.72 + 0.20, colors, 0.06, seed)
    return out


def stripped_top(wood, seed):
    out = log_top([wood[0]] * 4, wood, seed)
    for y in range(N):
        for x in range(N):
            if max(abs(x - 7.5), abs(y - 7.5)) > 7:
                out[y, x] = (*wood[1 if (x + y) % 5 else 0], 255)
    return out


def boards(seed, colors, rows=(4, 4, 4, 4), joints=(5, 13, 2, 10), grain=1.0, knots=(), flecks=0, nails=False):
    """Tábuas na horizontal. `rows` é a altura de cada fiada e `joints` onde fica a emenda."""
    r = rnd(seed)
    out = clear()
    top = 0
    long_grain = noise(seed, 3, 16)
    fine = noise(seed + 1, 6, 16)
    for row, height in enumerate(rows):
        tone = (r.random() - 0.5) * 0.16
        for y in range(top, top + height):
            for x in range(N):
                field = 0.62 + tone + grain * (0.34 * (long_grain[y, x] - 0.5) + 0.40 * (fine[y, x] - 0.5))
                if y == top:
                    field += 0.14
                if y == top + height - 1:
                    field = 0.10 + 0.14 * fine[y, x]
                elif x == joints[row]:
                    field = 0.16
                elif x == (joints[row] + 1) % N:
                    field += 0.10
                out[y, x] = (*colors[int(np.clip(field * len(colors), 0, len(colors) - 1))], 255)
        if nails:
            for x in (joints[row] - 2, joints[row] + 2):
                dot(out, x, top + height // 2 - 1, colors[0])
        top += height
    for x, y in knots:
        for dx, dy, tone in ((0, 0, 0), (1, 0, 0), (0, 1, 0), (1, 1, 1), (-1, 0, 1), (2, 0, 1), (0, -1, 1), (1, -1, 1),
                             (-1, 1, 2), (2, 1, 2)):
            dot(out, x + dx, y + dy, colors[tone])
    for _ in range(flecks):
        x, y = r.integers(0, N), r.integers(0, N)
        if tuple(out[y, x, :3]) not in (colors[0], colors[1]):
            dot(out, x, y, colors[-1])
            dot(out, x + 1, y, colors[-1])
    return out


def parquet(seed, colors):
    """Tábuas em pé: o ginkgo é madeira de móvel, clara e lisa."""
    return np.rot90(boards(seed, colors, joints=(3, 11, 7, 15), grain=0.7)).copy()


# ---- Portas e alçapões ----

def door(planks, colors, seed, style):
    """16×32: metade de cima e metade de baixo. `style`: quais aberturas e reforços a porta tem."""
    base = np.concatenate([np.rot90(planks), np.rot90(planks)]).copy()
    dark, edge, light = colors[0], colors[1], colors[-1]
    out = base
    out[:, 0] = out[:, 15] = (*edge, 255)
    out[0, :] = out[31, :] = (*edge, 255)
    out[:, 1] = (*light, 255)
    out[1, 1:15] = (*light, 255)
    out[:, 14] = (*dark, 255)
    out[30, 1:15] = (*dark, 255)

    def window(x0, y0, x1, y1, bars=()):
        for y in range(y0 - 1, y1 + 2):
            for x in range(x0 - 1, x1 + 2):
                inside = x0 <= x <= x1 and y0 <= y <= y1
                if inside and x not in bars:
                    out[y, x] = (0, 0, 0, 0)
                else:
                    out[y, x] = (*(dark if y == y0 - 1 or x == x0 - 1 else edge if inside else light), 255)

    def panel(x0, y0, x1, y1):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if y == y0 or x == x0:
                    out[y, x] = (*dark, 255)
                elif y == y1 or x == x1:
                    out[y, x] = (*light, 255)

    def beam(y):
        out[y, 1:15] = (*light, 255)
        out[y + 1, 1:15] = (*edge, 255)
        out[y + 2, 1:15] = (*dark, 255)

    if style == 'araucaria':
        window(4, 4, 11, 9, bars=(7, 8))
        beam(14)
        beam(24)
    elif style == 'metasequoia':
        for x in (4, 7, 10):
            window(x, 3, x + 1, 12)
        panel(3, 17, 12, 28)
        panel(5, 19, 10, 26)
    elif style == 'swamp_cypress':
        beam(5)
        beam(15)
        beam(25)
        for k in range(8):
            for t in (0, 1):
                dot(out, 3 + k + t, 24 - k, light if t else dark, False)
    elif style == 'ginkgo':
        # O leque da folha, vazado.
        for y in range(4, 12):
            half = 5.2 * math.cos((y - 6) / 6.4) if y >= 6 else 5 - (6 - y) * 1.2
            for x in range(3, 13):
                if abs(x - 7.5) < half and not (abs(x - 7.5) < 0.6 and y < 8):
                    out[y, x] = (0, 0, 0, 0)
        panel(3, 17, 12, 28)
    else:
        window(3, 3, 6, 8)
        window(9, 3, 12, 8)
        panel(3, 12, 6, 28)
        panel(9, 12, 12, 28)
    for y in (17, 18):
        dot(out, 13, y, rgb('#2E3033'), False)
    dot(out, 13, 16, rgb('#7C8287'), False)
    return out[:16].copy(), out[16:].copy()


def trapdoor(planks, colors, style):
    out = planks.copy()
    dark, edge, light = colors[0], colors[1], colors[-1]
    holes = {'araucaria': [(3, 3, 12, 6), (3, 9, 12, 12)],
             'metasequoia': [(x, 3, x + 1, 12) for x in (3, 7, 11)],
             'swamp_cypress': [],
             'ginkgo': [(3, 3, 6, 6), (9, 3, 12, 6), (3, 9, 6, 12), (9, 9, 12, 12), (7, 7, 8, 8)],
             'sycamore': [(4, 4, 11, 11)]}[style]
    for x0, y0, x1, y1 in holes:
        for y in range(y0 - 1, y1 + 2):
            for x in range(x0 - 1, x1 + 2):
                if x0 <= x <= x1 and y0 <= y <= y1:
                    out[y, x] = (0, 0, 0, 0)
                elif out[y, x, 3]:
                    out[y, x] = (*(dark if y < y0 or x < x0 else light), 255)
    if style == 'swamp_cypress':
        for x in range(16):
            for t, color in ((0, light), (1, edge), (2, dark)):
                dot(out, x, 3 + t, color, False)
                dot(out, x, 11 + t, color, False)
    out[0, :] = out[:, 0] = (*edge, 255)
    out[15, :] = out[:, 15] = (*dark, 255)
    out[1, 1:15] = (*light, 255)
    return out


# ---- Folhas ----

def stamp(out, x, y, shape, colors, r, wrap=True):
    """`shape`: linhas de texto; cada dígito é um tom da paleta."""
    flip = r.random() < 0.5
    for dy, line in enumerate(shape):
        line = line[::-1] if flip else line
        for dx, mark in enumerate(line):
            if mark != '.':
                dot(out, x + dx, y + dy, colors[int(mark)], wrap)


LEAF_BROAD = (['.33.', '3422', '3221', '.21.'], ['.443', '4432', '3321', '.11.'], ['33.', '421', '.10'],
              ['..34', '.342', '3421', '321.', '1...'], ['.4.', '432', '321', '.1.'])
LEAF_FAN = (['.444.', '44344', '.323.', '..1..'], ['434.', '4433', '.32.', '..1.'], ['.44', '433', '.21'],
            ['4.4', '343', '.2.'], ['34343', '.332.', '..1..'])
LEAF_SPIKE = (['3...', '.41.', '..42', '...3'], ['..4.', '.42.', '31..'], ['4', '3', '1'], ['34.', '.31'],
              ['...4', '..42', '.31.', '1...'])
LEAF_FEATHER = (['..4..', '43332', '..3..', '32221', '..2..'], ['4.3.2', '.434.', '3.2.1'], ['.4.', '323', '.2.', '211'],
                ['3.4', '.3.', '2.1'])
LEAF_WISP = (['.4.', '3.3', '.3.', '2.1', '.1.'], ['43..', '.32.', '..21'], ['.3', '42', '.2', '31', '.1'])


def leaves(seed, colors, shapes, count, base=0.42):
    """Uma camada escura no fundo, folhas por cima: o de dentro da copa aparece pelos furos."""
    r = rnd(seed)
    out = clear()
    under = noise(seed + 9, 6, 6) + 0.5 * r.random((N, N))
    level = np.quantile(under, 1 - base)
    for y in range(N):
        for x in range(N):
            if under[y, x] > level:
                out[y, x] = (*colors[0 if r.random() < 0.6 else 1], 255)
    for _ in range(count):
        stamp(out, int(r.integers(0, N)), int(r.integers(0, N)), shapes[int(r.integers(0, len(shapes)))], colors, r)
    return out


def tuft(seed, colors, shapes, twig, count=70, size=32):
    """O tufo que sai da face da copa: ramos em leque a partir do meio da borda de baixo."""
    r = rnd(seed)
    out = clear(size, size)
    middle = size / 2
    spots = []
    for k in range(9):
        angle = math.radians(-78 + 156 * (k + 0.5) / 9 + r.uniform(-7, 7))
        length = size * (0.62 + 0.30 * r.random()) * (1 - 0.18 * abs(math.sin(angle)))
        for step in range(int(length)):
            bend = 0.10 * math.sin(angle) * step * step / size
            x, y = middle + math.sin(angle) * step, size - 1 - math.cos(angle) * step + abs(bend)
            if 0 <= x < size and 0 <= y < size:
                if r.random() < 0.7:
                    out[int(y), int(x)] = (*twig, 255)
                if step > 4:
                    spots.append((x, y, step / length))
    r.shuffle(spots)
    for x, y, reach in spots[:count]:
        stamp(out, int(x) - 2 + int(r.integers(-1, 2)), int(y) - 2 + int(r.integers(-1, 2)),
              shapes[int(r.integers(0, len(shapes)))], colors if reach > 0.4 else [colors[0]] + colors[:-1], r, False)
    return out


def sapling(seed, colors, shapes, twig, height=13, spread_=4, count=22):
    r = rnd(seed)
    out = clear()
    for y in range(N - height, N):
        dot(out, 7 + (y % 5 == 0), y, twig, False)
    for _ in range(count):
        t = r.random()
        y = N - height + t * (height - 4)
        half = 1 + spread_ * math.sin(math.pi * (0.25 + 0.6 * t))
        stamp(out, int(7.5 + r.uniform(-half, half)) - 1, int(y) - 1, shapes[int(r.integers(0, len(shapes)))], colors, r,
              False)
    return out


# ---- Plantas ----

def frond(seed, colors, rib, w=16, h=32, leaflets=13, fill=0.92, droop=0.25, taper=1.6, gap=True):
    """Uma fronde inteira, do pé (embaixo) à ponta (em cima), com os folíolos dos dois lados da nervura."""
    r = rnd(seed)
    out = clear(w, h)
    middle = (w - 1) / 2
    for y in range(h):
        t = 1 - y / (h - 1)
        envelope = fill * middle * min(1, (t + 0.05) / 0.22) * (1 - max(0, (t - 0.22) / 0.78) ** taper)
        for x in range(w):
            distance = abs(x - middle)
            if distance <= 0.55:
                continue
            if distance > envelope + 0.35:
                continue
            row = (y + distance * droop * 2) * leaflets / h
            phase = row % 1
            if gap and phase > 0.72 and distance > 0.9:
                continue
            tone = 1 + (1 - phase) * 2.0 + 0.9 * (distance / max(envelope, 1)) - (0.6 if x > middle else 0)
            tone += r.uniform(-0.45, 0.45)
            out[y, x] = (*colors[int(np.clip(tone, 0, len(colors) - 1))], 255)
        if t < 0.97:
            for x in (int(middle), int(middle + 0.5)) if w > 8 else (int(middle),):
                out[y, x] = (*rib, 255)
            if w <= 8 and envelope > 0.4:
                out[y, int(middle) + 1] = (*colors[1 if y % 2 else 2], 255)
    return out


def pair(draw):
    """Duas folhas estreitas lado a lado no mesmo arquivo de 16: o atlas perde nitidez de longe com arquivo mais fino."""
    return np.concatenate([draw(0), draw(1)], axis=1)


def broad_leaf(seed, colors, rib, w=16, h=24):
    """Uma folha larga e inteira, com nervuras: arbusto do sub-bosque."""
    r = rnd(seed)
    out = clear(w, h)
    middle = (w - 1) / 2
    for y in range(h):
        t = 1 - y / (h - 1)
        half = (w - 2.6) / 2 * math.sin(math.pi * min(1, max(0, (t - 0.12) / 0.88)) ** 0.8) if t > 0.12 else 0
        for x in range(w):
            d = abs(x - middle)
            if t < 0.97 and (d <= 0.55 if w > 8 else x == int(middle)):
                out[y, x] = (*rib, 255)
            elif d <= half:
                vein = (y + d * 0.9) % 5 < 1
                tone = 2.2 + (0.9 if vein else 0) - (0.9 if x > middle else 0) - 1.2 * (d > half - 1) + r.uniform(-.4, .4)
                out[y, x] = (*colors[int(np.clip(tone, 0, len(colors) - 1))], 255)
    return out


def horsetail(seed, colors, node, top):
    """Colmos com anéis; `top` fecha em ponta com o cone."""
    r = rnd(seed)
    out = clear()
    for x, start in ((2, 2), (6, 0), (10, 4), (13, 1)):
        offset = int(r.integers(0, 5))
        for y in range(N):
            if top and y < start + 2:
                continue
            ring = (y + offset) % 5 == 0
            out[y, x] = (*(node if ring else colors[2]), 255)
            out[y, (x + 1) % N] = (*(node if ring else colors[1]), 255)
            if ring:
                for side in (-1, 2):
                    dot(out, x + side, y - 1, colors[3])
                    if r.random() < 0.7:
                        dot(out, x + side + (1 if side > 0 else -1), y - 2, colors[4])
        if top:
            for k, color in ((0, '#C9A35A'), (1, '#9A7436'), (2, '#7A5828')):
                dot(out, x, start + k, rgb(color), False)
                dot(out, x + 1, start + k, rgb(color if k else '#B58D48'), False)
    return out


def lichen(seed, colors, tip):
    r = rnd(seed)
    out = clear()
    for x in range(N):
        if r.random() < 0.24:
            continue
        end = int(N * (0.35 + 0.6 * r.random()) * (1 - 0.35 * abs(x - 7.5) / 7.5)) if tip else N
        for y in range(end):
            if r.random() < (0.90 if not tip else 0.95 - 0.35 * y / N):
                dot(out, x + (1 if (y + x) % 7 == 0 else 0), y, colors[int(np.clip(1 + 3 * r.random() - y / N * tip, 0,
                                                                                  len(colors) - 1))])
    return out


def flower(seed, petals, heart, stem, leaf):
    """Archaeanthus: a parente da magnólia, uma flor grande na ponta do ramo."""
    out = clear()
    r = rnd(seed)
    for y in range(8, N):
        dot(out, 7 + (y > 12), y, stem, False)
    for x, y in ((4, 11), (9, 9), (9, 13), (3, 8)):
        stamp(out, x, y, ['.33.', '3422', '.21.'], leaf, r, False)
    shape = ['...33....', '.33443.33', '.34444343', '344455443', '.344h5443', '2344hh432', '.23444432', '..223322.']
    for dy, line in enumerate(shape):
        for dx, mark in enumerate(line):
            if mark == 'h':
                dot(out, 3 + dx, 1 + dy, heart, False)
            elif mark != '.':
                dot(out, 3 + dx, 1 + dy, petals[int(mark) - 1], False)
    return out


def pad(seed, colors):
    """Folha de nenúfar, com o corte até o talo."""
    out = clear()
    r = rnd(seed)
    for y in range(N):
        for x in range(N):
            dx, dy = x - 7.5, y - 7.5
            distance = math.hypot(dx, dy)
            angle = math.degrees(math.atan2(dy, dx))
            if distance > 7.3 or abs(angle - 60) < 13 and distance > 1:
                continue
            vein = abs(math.sin(math.radians(angle) * 5)) < 0.20 and distance > 1.5
            tone = 2 + (1.2 if vein else 0) - (1.3 if distance > 6.4 else 0) + r.uniform(-0.5, 0.5)
            out[y, x] = (*colors[int(np.clip(tone, 0, len(colors) - 1))], 255)
    return out


def petal(seed, colors, heart):
    """Uma pétala, com a ponta em cima e o amarelo do miolo no pé."""
    out = clear()
    r = rnd(seed)
    for y in range(N):
        half = 7 * math.sin(math.pi * min(1, (y + 1) / 12) / 2) * (1 if y < 11 else 1 - (y - 11) / 7)
        for x in range(N):
            if abs(x - 7.5) < half:
                tone = 3.2 - y / N * 2.2 + r.uniform(-0.5, 0.5) - (0.8 if abs(x - 7.5) > half - 1.2 else 0)
                out[y, x] = (*(heart if y > 13 else colors[int(np.clip(tone, 0, 3))]), 255)
    return out


# ---- Solos ----

def turf(seed):
    """Tapete de samambaia miúda e musgo visto de cima, em cinza: a cor vem do bioma."""
    r = rnd(seed)
    grays = [(v, v, v) for v in (92, 112, 132, 150, 168, 188)]
    out = paint(0.18 + 0.40 * spread(noise(seed, 8, 8)) + 0.22 * r.random((N, N)), grays)
    for _ in range(17):
        x, y, dx, dy = int(r.integers(0, N)), int(r.integers(0, N)), *[(1, 0), (0, 1), (1, 1), (1, -1)][r.integers(0, 4)]
        for k in range(int(r.integers(3, 6))):
            dot(out, x + dx * k, y + dy * k, grays[4])
            if k % 2 == 0:
                dot(out, x + dx * k + dy, y + dy * k - dx, grays[5])
                dot(out, x + dx * k - dy, y + dy * k + dx, grays[2])
    return out


def turf_side(soil, seed):
    """A barra de samambaia que cai pela lateral: só ela leva a cor do bioma (camada à parte)."""
    top = turf(seed)
    out = clear()
    depth = [3, 4, 3, 5, 4, 3, 2, 4, 5, 3, 4, 3, 2, 4, 5, 4]
    for x in range(N):
        for y in range(depth[x]):
            out[y, x] = top[y, x]
            if y == depth[x] - 1:
                out[y, x, :3] = (out[y, x, :3] * 0.72).astype(np.uint8)
    return out


def soil(seed, colors, pebbles=(), grain=1.0):
    r = rnd(seed)
    field = 0.5 + grain * (0.55 * (noise(seed, 8, 8) - 0.5) + 0.62 * (r.random((N, N)) - 0.5))
    out = paint(field, colors)
    for color in pebbles:
        x, y = int(r.integers(0, N)), int(r.integers(0, N))
        dot(out, x, y, color)
        if r.random() < 0.6:
            dot(out, x + 1, y, tuple(int(c * 0.82) for c in color))
    return out


def litter(seed, soil_, colors):
    """Serrapilheira: agulhas e folhas caídas em cima da terra."""
    out = shade(soil_, 0.78)
    r = rnd(seed)
    for _ in range(46):
        x, y = int(r.integers(0, N)), int(r.integers(0, N))
        dx, dy = [(1, 0), (0, 1), (1, 1), (1, -1)][r.integers(0, 4)]
        color = colors[int(r.integers(0, len(colors)))]
        for k in range(int(r.integers(2, 4))):
            dot(out, x + dx * k, y + dy * k, color)
        dot(out, x + dy, y + dx + 1, tuple(int(c * 0.55) for c in color))
    return out


def litter_side(soil_, top):
    out = soil_.copy()
    depth = [2, 3, 2, 2, 3, 4, 3, 2, 2, 3, 3, 2, 4, 3, 2, 3]
    for x in range(N):
        out[:depth[x], x] = top[:depth[x], x]
        out[depth[x], x, :3] = (out[depth[x], x, :3] * 0.72).astype(np.uint8)
    return out


def bedded(seed, colors, layers=5, grain=0.5):
    """Rocha sedimentar: camadas finas, quase retas."""
    field = np.zeros((N, N))
    rows = spread(noise(seed, 1, layers)[:, 0:1])
    bend = noise(seed + 1, 2, 1)[0]
    for x in range(N):
        for y in range(N):
            field[y, x] = rows[int(y + 1.6 * bend[x]) % N, 0]
    field = 0.20 + 0.60 * field + grain * 0.5 * (rnd(seed).random((N, N)) - 0.5) + 0.25 * (noise(seed + 2, 8, 8) - 0.5)
    return paint(field, colors)


def crossbedded(seed, colors):
    """Arenito de rio: lâminas inclinadas, cortadas por uma camada reta — a duna que andava no fundo."""
    r = rnd(seed)
    field = np.zeros((N, N))
    for y in range(N):
        for x in range(N):
            slope = 0.55 if y < 8 else -0.45
            field[y, x] = 0.52 + 0.24 * math.sin((x * slope + y) / 16 * math.tau * 4) + 0.30 * (r.random() - 0.5)
    field += 0.2 * (noise(seed, 6, 6) - 0.5)
    out = paint(field, colors)
    for x in range(N):
        for y in (7, 15):
            out[y, x] = (*colors[1 if r.random() < 0.7 else 0], 255)
            if r.random() < 0.6:
                out[(y + 1) % N, x] = (*colors[-1], 255)
    return out


def chalk(seed, colors, flints=0):
    r = rnd(seed)
    out = paint(0.60 + 0.45 * (noise(seed, 5, 5) - 0.5) + 0.22 * (r.random((N, N)) - 0.5), colors)
    for x, y, size in ((2, 4, 3), (10, 9, 4), (6, 13, 2), (13, 2, 2))[:flints]:
        for k in range(size):
            for h in range(2):
                dot(out, x + k, y + h, rgb('#2F343B' if h else '#4A515B'))
        dot(out, x + size, y, rgb('#8D8F8C'))
        dot(out, x - 1, y + 1, rgb('#8D8F8C'))
    return out


def polished(base, colors, seed):
    """O bloco cortado e polido: moldura clara em cima e escura embaixo."""
    out = (base.astype(float) * 0.45 + np.array((*colors[len(colors) // 2], 255)) * 0.55).astype(np.uint8)
    out[..., 3] = 255
    out[0, :] = out[:, 0] = (*colors[-1], 255)
    out[15, :] = out[:, 15] = (*colors[0], 255)
    out[0, 15] = out[15, 0] = (*colors[2], 255)
    return out


def bricks(base, colors, rows=4, length=8):
    out = base.copy()
    height = N // rows
    for row in range(rows):
        shift = (length // 2) * (row % 2)
        for y in range(height):
            for x in range(N):
                column = (x + shift) % length
                if y == height - 1 or column == length - 1:
                    out[row * height + y, x] = (*colors[0], 255)
                elif y == 0 or column == 0:
                    out[row * height + y, x] = (*colors[-1], 255)
                elif (row * 7 + (x + shift) // length) % 3 == 0:
                    out[row * height + y, x, :3] = (out[row * height + y, x, :3] * 0.93).astype(np.uint8)
    return out


def scoria(seed, colors):
    """Escória: lava espumada, cheia de furos."""
    r = rnd(seed)
    out = paint(0.55 + 0.6 * (noise(seed, 6, 6) - 0.5) + 0.3 * (r.random((N, N)) - 0.5), colors)
    for _ in range(15):
        x, y = int(r.integers(0, N)), int(r.integers(0, N))
        dot(out, x, y, colors[0])
        if r.random() < 0.5:
            dot(out, x + 1, y, colors[0])
        dot(out, x, y + 1, colors[-1])
    return out


def seam(rock, seed, colors, count, size=3):
    """Minério: gotas de `colors` presas na rocha."""
    r = rnd(seed)
    out = rock.copy()
    spots = [(2, 2), (9, 4), (4, 10), (11, 11), (7, 7), (13, 1)][:count]
    for x, y in spots:
        for dy in range(size):
            for dx in range(size + 1):
                if (dx in (0, size) and dy in (0, size - 1)) or r.random() < 0.10:
                    continue
                tone = 3 - dy + (1 if dx < 2 else 0) - (1 if dx == size else 0)
                dot(out, x + dx, y + dy, colors[int(np.clip(tone, 0, len(colors) - 1))])
        dot(out, x + 1, y + size, tuple(int(c * 0.6) for c in out[(y + size) % N, (x + 1) % N, :3]))
        dot(out, x + 2, y + size, tuple(int(c * 0.6) for c in out[(y + size) % N, (x + 2) % N, :3]))
    return out


def glassy(seed, colors):
    """Bloco de âmbar: resina translúcida com bolhas, e um mosquito."""
    field = 0.45 + 0.55 * (noise(seed, 3, 3) - 0.5) + 0.25 * (noise(seed + 1, 8, 8) - 0.5)
    out = paint(field, colors)
    out[..., 3] = 205
    out[0, :] = out[:, 0] = (*colors[-1], 235)
    out[15, :] = out[:, 15] = (*colors[0], 235)
    for x, y in ((4, 3), (11, 5), (3, 11), (12, 12)):
        out[y, x] = (*colors[-1], 235)
    for x, y in ((8, 8), (9, 8), (7, 7), (10, 7), (9, 9), (7, 9), (8, 10), (10, 10), (6, 8)):
        out[y, x] = (*rgb('#2A1A0C'), 240)
    return out


# ---- Folha de prova ----

def sheet(textures, path, scale=7, across=12):
    names = list(textures)
    cell = 16 * scale + 8
    rows, row_height, x, y = [], 0, 0, 0
    places = []
    for name in names:
        h, w = textures[name].shape[:2]
        if x + w * scale > across * cell:
            y += row_height + 8
            x, row_height = 0, 0
        places.append((name, x, y))
        x += w * scale + 8
        row_height = max(row_height, h * scale)
    canvas = Image.new('RGB', (across * cell, y + row_height + 8), (96, 98, 116))
    for name, px, py in places:
        image = Image.fromarray(textures[name], 'RGBA')
        image = image.resize((image.width * scale, image.height * scale), Image.NEAREST)
        canvas.paste(image, (px, py), image)
    canvas.save(path)
    return places


if __name__ == '__main__':
    import nature

    places = sheet(nature.textures(), sys.argv[1])
    print('\n'.join(f'{y:5} {x:5} {name}' for name, x, y in places))
