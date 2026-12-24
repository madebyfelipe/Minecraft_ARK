#!/usr/bin/env python3
"""Malhas dos itens 3D (usada por `gen_dc2_weapons.py`): cantos chanfrados, canos redondos e silhuetas de verdade, com a
textura pintada em pixels a partir da posição de cada texel no modelo.

As coordenadas são as de `geckoitem.py` (Java, em 1/16 de bloco; o cano aponta para −Z). Três formas bastam:

- `prism`: a silhueta de lado (z, y) com espessura em X — armação, empunhadura, coronha, gatilho;
- `loft`: um corte (x, y) levado ao longo de Z, podendo mudar de tamanho — ferrolho, culatra, guarda-mão;
- `lathe` e `tube`: o torno — canos, luneta, cartuchos.

A geometria sai como `poly_mesh` dentro do osso (o GeckoLib lê o campo e o `MeshModelFactory` do mod o desenha), com as
posições já em coordenadas do Java. Os ossos e as animações são os de sempre.

A pintura: cada face vira uma ilha de texels; para cada um calcula-se o ponto do modelo, e daí saem o ruído, o
desgaste das quinas, a sombra de contato (o que está perto escurece) e os detalhes (`decals`), que são escritos em
coordenadas do modelo e não da textura. Arte autoral.
"""

import math
import random

import numpy as np
from PIL import Image

import geckoitem as gi


# ---------------------------------------------------------------- materiais

class Mat:
    """Cor-base e acabamento. `wear`: quanto as quinas ficam claras de uso; `grain`: ruído; `glow`: acende no escuro."""

    def __init__(self, base, grain=3.0, wear=26.0, blotch=5.0, glow=False, gloss=10.0, scratches=0.0):
        self.base = np.array(base, float)
        self.grain = grain
        self.wear = wear
        self.blotch = blotch
        self.glow = glow
        self.gloss = gloss
        self.scratches = scratches

    def but(self, **kw):
        m = Mat(self.base, self.grain, self.wear, self.blotch, self.glow, self.gloss, self.scratches)
        for k, v in kw.items():
            setattr(m, k, np.array(v, float) if k == "base" else v)
        return m


def value_noise(p, seed):
    """Ruído suave no espaço (interpolação trilinear de sorteios fixos), de −1 a 1."""
    i = np.floor(p).astype(np.int64)
    f = p - i
    f = f * f * (3 - 2 * f)
    out = np.zeros(p.shape[:-1])
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                h = (i[..., 0] + dx) * 374761393 + (i[..., 1] + dy) * 668265263 + (i[..., 2] + dz) * 2147483647 + seed * 97
                h = (h ^ (h >> 13)) * 1274126177
                r = ((h ^ (h >> 16)) & 0xFFFF) / 32767.5 - 1
                w = (f[..., 0] if dx else 1 - f[..., 0]) * (f[..., 1] if dy else 1 - f[..., 1]) \
                    * (f[..., 2] if dz else 1 - f[..., 2])
                out += r * w
    return out


# ---------------------------------------------------------------- detalhes, em coordenadas do modelo

EAST, WEST, BOTH, UP, DOWN, FRONT, BACK = "east", "west", "both", "up", "down", "front", "back"


def facing(n, side):
    return {EAST: n[0] > 0.6, WEST: n[0] < -0.6, BOTH: abs(n[0]) > 0.6, UP: n[1] > 0.6, DOWN: n[1] < -0.6,
            FRONT: n[2] < -0.6, BACK: n[2] > 0.6, "any": True}[side]


def plane(side, p):
    """As duas coordenadas do detalhe em cada lado: (z, y) nos lados, (x, z) em cima e embaixo, (x, y) nas pontas."""
    if side in (UP, DOWN):
        return p[..., 0], p[..., 2]
    if side in (FRONT, BACK):
        return p[..., 0], p[..., 1]
    return p[..., 2], p[..., 1]


class Paint:
    """O que um detalhe recebe: posição de cada texel, normal, cores (editáveis), brilho e tamanho do texel."""

    def __init__(self, p, n, c, g, a, texel, rng):
        self.p, self.n, self.c, self.g, self.a, self.texel, self.rng = p, n, c, g, a, texel, rng


def recess(a0, b0, a1, b1, side=BOTH, color=(16, 17, 19), rim=26):
    """Um rebaixo escuro (janela, fenda), com a borda de baixo clara."""
    a0, a1 = min(a0, a1), max(a0, a1)
    b0, b1 = min(b0, b1), max(b0, b1)

    def draw(q):
        if not facing(q.n, side):
            return
        a, b = plane(side, q.p)
        inside = (a > a0) & (a < a1) & (b > b0) & (b < b1)
        q.c[inside] = color
        q.c[inside & (b > b1 - q.texel)] = np.array(color) * 0.55
        q.c[(a > a0) & (a < a1) & (b <= b0) & (b > b0 - q.texel)] += rim
    return draw


def fill(a0, b0, a1, b1, color, side=BOTH, grain=4.0, glow=False):
    """Um retângulo de outra cor (pintura, latão atrás da janela)."""
    a0, a1 = min(a0, a1), max(a0, a1)
    b0, b1 = min(b0, b1), max(b0, b1)

    def draw(q):
        if not facing(q.n, side):
            return
        a, b = plane(side, q.p)
        inside = (a > a0) & (a < a1) & (b > b0) & (b < b1)
        k = int(inside.sum())
        if k:
            q.c[inside] = np.array(color, float) + q.rng.normal(0, grain, (k, 1))
            q.g[inside] |= glow
    return draw


def line(a0, b0, a1, b1, side=BOTH, width=0.16, dark=0.55, light=18):
    """Uma linha funda (emenda de painel), com um fio claro embaixo."""
    def draw(q):
        if not facing(q.n, side):
            return
        a, b = plane(side, q.p)
        da, db = a1 - a0, b1 - b0
        t = np.clip(((a - a0) * da + (b - b0) * db) / max(1e-9, da * da + db * db), 0, 1)
        d = np.hypot(a - a0 - t * da, b - b0 - t * db)
        w = max(width, q.texel * 0.75) / 2 + 1e-6
        q.c[d < w] *= dark
        below = np.hypot(a - a0 - t * da, b + q.texel - b0 - t * db) < w
        q.c[below & (d >= w)] += light
    return draw


def outline(points, side=BOTH, closed=True, **kw):
    pts = list(points) + ([points[0]] if closed else [])
    parts = [line(*p, *q, side=side, **kw) for p, q in zip(pts, pts[1:])]

    def draw(q):
        for part in parts:
            part(q)
    return draw


def ridges(a0, a1, b0, b1, pitch, side=BOTH, slant=0.0, dark=0.6, light=20, along=0):
    """Ranhuras paralelas (serrilhado do ferrolho, frisos): `slant` inclina; `along` 1 deita as ranhuras."""
    a0, a1 = min(a0, a1), max(a0, a1)

    def draw(q):
        if not facing(q.n, side):
            return
        a, b = plane(side, q.p)
        inside = (a > a0) & (a < a1) & (b > b0) & (b < b1)
        k = ((a + (b - b0) * slant - a0) if along == 0 else (b - b0 + (a - a0) * slant)) / pitch
        phase = k - np.floor(k)
        q.c[inside & (phase < 0.5)] *= dark
        q.c[inside & (phase >= 0.5) & (phase < 0.5 + q.texel / pitch + 1e-6)] += light
    return draw


def vents(a0, a1, b, pitch, length, height, side=BOTH, slant=0.0, color=(12, 13, 15), rows=1, row_step=0.0, stagger=0.5):
    """Furos compridos em fila (escudo térmico, guarda-mão)."""
    def draw(q):
        if not facing(q.n, side):
            return
        a, bb = plane(side, q.p)
        for r in range(rows):
            yc = b + r * row_step
            k = (a - a0 + (bb - yc) * slant) / pitch + (stagger if r % 2 else 0.0)
            i = np.floor(k)
            u = (k - i - 0.5) * pitch
            d = np.hypot(np.maximum(0, np.abs(u) - (length - height) / 2), bb - yc)
            row = (a > a0) & (a < a1)
            hole = row & (d < height / 2)
            q.c[hole] = color
            q.c[row & (d >= height / 2) & (d < height / 2 + q.texel) & (bb < yc)] += 24
            q.c[row & (d >= height / 2) & (d < height / 2 + q.texel) & (bb > yc)] *= 0.72
    return draw


def dots(points, r, side=BOTH, color=(14, 14, 16), rim=22, glow=False):
    """Pinos, furos e parafusos."""
    def draw(q):
        if not facing(q.n, side):
            return
        a, b = plane(side, q.p)
        for pa, pb in points:
            d = np.hypot(a - pa, b - pb)
            q.c[d < r] = color
            q.g[d < r] |= glow
            ring = (d >= r) & (d < r + q.texel)
            q.c[ring & (b < pb)] += rim
            q.c[ring & (b >= pb)] -= rim * 0.6
    return draw


def screws(points, r=0.24, side=BOTH, color=(120, 124, 130)):
    def draw(q):
        if not facing(q.n, side):
            return
        a, b = plane(side, q.p)
        for k, (pa, pb) in enumerate(points):
            d = np.hypot(a - pa, b - pb)
            q.c[(d < r + q.texel * 0.8) & (d >= r)] *= 0.55
            q.c[d < r] = color
            slot = np.abs((a - pa) * (1 if k % 2 else 0.3) + (b - pb)) < q.texel * 0.5
            q.c[(d < r) & slot] = np.array(color) * 0.4
    return draw


def stipple(a0, a1, b0, b1, side=BOTH, amount=0.62, depth=15):
    """Textura de empunhadura."""
    a0, a1 = min(a0, a1), max(a0, a1)

    def draw(q):
        if not facing(q.n, side):
            return
        a, b = plane(side, q.p)
        i = np.floor(a / q.texel).astype(int)
        j = np.floor(b / q.texel).astype(int)
        inside = (a > a0) & (a < a1) & (b > b0) & (b < b1)
        on = inside & ((i + j) % 2 == 0) & (q.rng.random(a.shape) < amount)
        q.c[on] += depth
        q.c[inside & ((i + j) % 2 == 1) & (q.rng.random(a.shape) < amount)] -= depth * 0.7
    return draw


def hazard(a0, a1, b0, b1, side=BOTH, pitch=0.9, colors=((224, 178, 38), (26, 25, 24))):
    a0, a1 = min(a0, a1), max(a0, a1)

    def draw(q):
        if not facing(q.n, side):
            return
        a, b = plane(side, q.p)
        inside = (a > a0) & (a < a1) & (b > b0) & (b < b1)
        k = np.floor((a + b) / pitch).astype(int) % 2
        n = q.rng.normal(0, 4, a.shape + (1,))
        q.c[inside & (k == 0)] = (np.array(colors[0]) + n)[inside & (k == 0)]
        q.c[inside & (k == 1)] = (np.array(colors[1]) + n)[inside & (k == 1)]
    return draw


FONT = {
    "A": "010101111101101", "B": "110101110101110", "C": "011100100100011", "D": "110101101101110",
    "E": "111100110100111", "F": "111100110100100", "G": "011100101101011", "H": "101101111101101",
    "I": "111010010010111", "J": "001001001101010", "K": "101101110101101", "L": "100100100100111",
    "M": "101111111101101", "N": "110101101101101", "O": "010101101101010", "P": "110101110100100",
    "Q": "010101101110011", "R": "110101110101101", "S": "011100010001110", "T": "111010010010010",
    "U": "101101101101111", "V": "101101101101010", "W": "101101111111101", "X": "101101010101101",
    "Y": "101101010010010", "Z": "111001010100111", "0": "111101101101111", "1": "010110010010111",
    "2": "111001111100111", "3": "111001011001111", "4": "101101111001001", "5": "111100111001111",
    "6": "111100111101111", "7": "111001010010010", "8": "111101111101111", "9": "111101111001111",
    "-": "000000111000000", ".": "000000000000010", " ": "000000000000000", "/": "001001010100100",
}


def text(string, a, b, side, color, pixel=None, glow=False, tilt=0.0):
    """Texto 3x5 centrado em (a, b), lido de fora nos dois lados."""
    def draw(q):
        if not facing(q.n, side):
            return
        pa, pb = plane(side, q.p)
        # Um pixel da letra é um número inteiro de texels, senão a letra se desfaz.
        px = max(1, round((pixel or 0.0) / q.texel)) * q.texel
        # De fora: no lado direito (+X) a leitura vai para −Z; no esquerdo, para +Z; atrás (+Z), para +X.
        direction = -1.0 if side in (EAST, FRONT) or side == BOTH and q.n[0] > 0 else 1.0
        width = len(string) * 4 - 1
        u = np.floor(((pa - a) * direction) / px + width / 2 + 1e-6).astype(int)
        v = np.floor((b - pb) / px + 2.5 + 1e-6).astype(int)
        ok = (u >= 0) & (u < width) & (v >= 0) & (v < 5)
        for i, ch in enumerate(string):
            bits = FONT[ch]
            cu = u - i * 4
            here = ok & (cu >= 0) & (cu < 3)
            on = here.copy()
            on[here] = np.array([bits[y * 3 + x] == "1" for x, y in zip(cu[here], v[here])], bool)
            q.c[on] = color
            q.g[on] |= glow
    return draw


# ---------------------------------------------------------------- polígonos

def area2(poly):
    return sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(poly, poly[1:] + poly[:1]))


def ccw(poly):
    poly = [tuple(map(float, p)) for p in poly]
    return poly if area2(poly) > 0 else poly[::-1]


def inset(poly, d):
    """O polígono (anti-horário) encolhido de `d`, com as quinas em meia-esquadria."""
    out = []
    n = len(poly)
    for i in range(n):
        p, c, q = np.array(poly[i - 1]), np.array(poly[i]), np.array(poly[(i + 1) % n])
        e1 = (c - p) / (np.linalg.norm(c - p) or 1)
        e2 = (q - c) / (np.linalg.norm(q - c) or 1)
        n1, n2 = np.array([-e1[1], e1[0]]), np.array([-e2[1], e2[0]])
        m = n1 + n2
        k = m / max(0.35, float(m @ n1))
        out.append(tuple(c + k * d))
    return out


def ear_clip(poly):
    """Triângulos (índices) de um polígono simples anti-horário."""
    idx = list(range(len(poly)))
    tris = []

    def cross(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
    guard = 0
    while len(idx) > 3 and guard < 2000:
        guard += 1
        best = None
        for k in range(len(idx)):
            i, j, l = idx[k - 1], idx[k], idx[(k + 1) % len(idx)]
            a, b, c = poly[i], poly[j], poly[l]
            if cross(a, b, c) <= 1e-9:
                continue
            if any(cross(a, b, poly[m]) >= -1e-9 and cross(b, c, poly[m]) >= -1e-9 and cross(c, a, poly[m]) >= -1e-9
                   for m in idx if m not in (i, j, l)):
                continue
            best = (k, i, j, l)
            break
        if best is None:
            # Pontos alinhados: tira o mais reto.
            k = min(range(len(idx)), key=lambda k: abs(cross(poly[idx[k - 1]], poly[idx[k]],
                                                             poly[idx[(k + 1) % len(idx)]])))
            idx.pop(k)
            continue
        k, i, j, l = best
        tris.append((i, j, l))
        idx.pop(k)
    if len(idx) == 3:
        tris.append(tuple(idx))
    return tris


def thick(path, width):
    """Um caminho aberto engrossado: guarda-mato, coronha de vergalhão, alça."""
    pts = [np.array(p, float) for p in path]
    left, right = [], []
    for i, p in enumerate(pts):
        d1 = pts[i] - pts[i - 1] if i else pts[1] - pts[0]
        d2 = pts[i + 1] - pts[i] if i < len(pts) - 1 else d1
        d1, d2 = d1 / np.linalg.norm(d1), d2 / np.linalg.norm(d2)
        n1, n2 = np.array([-d1[1], d1[0]]), np.array([-d2[1], d2[0]])
        m = n1 + n2
        m = m / max(0.4, float(m @ n1))
        left.append(tuple(p + m * width / 2))
        right.append(tuple(p - m * width / 2))
    return left + right[::-1]


def ngon(cx, cy, r, sides, phase=None):
    phase = math.pi / sides if phase is None else phase
    return [(cx + r * math.cos(phase + 2 * math.pi * k / sides), cy + r * math.sin(phase + 2 * math.pi * k / sides))
            for k in range(sides)]


def chamfered(x, y0, y1, top=0.35, bottom=0.2):
    """O corte de uma caixa com as quinas de cima e de baixo cortadas (x: meia largura)."""
    pts = []
    pts += [(x, y0 + bottom), (x, y1 - top)] if bottom else [(x, y0), (x, y1 - top)]
    pts += [(x - top, y1), (-x + top, y1)] if top else [(x, y1), (-x, y1)]
    pts += [(-x, y1 - top), (-x, y0 + bottom)] if top else [(-x, y0 + bottom)]
    pts += [(-x + bottom, y0), (x - bottom, y0)] if bottom else [(-x, y0)]
    out = []
    for p in pts:
        if not out or math.dist(p, out[-1]) > 1e-6:
            out.append(p)
    return out


# ---------------------------------------------------------------- o modelo

class Island:
    """Faces num mesmo plano (ou quase): uma região da textura."""

    def __init__(self, polys, normal, mat, u_axis, v_axis, edge=False, decals=(), alpha=None):
        self.polys = polys
        self.normal = np.array(normal, float) / (np.linalg.norm(normal) or 1)
        self.mat = mat
        self.u = np.array(u_axis, float) / np.linalg.norm(u_axis)
        self.v = np.array(v_axis, float) / np.linalg.norm(v_axis)
        self.edge = edge
        self.decals = decals
        self.alpha = alpha
        pts = np.vstack([np.array(p, float) for p in polys])
        us, vs = pts @ self.u, pts @ self.v
        self.lo = (us.min(), vs.min())
        self.span = (max(1e-3, us.max() - us.min()), max(1e-3, vs.max() - vs.min()))
        # Um ponto do plano, para levar o texel de volta ao modelo.
        self.off = float((pts @ self.normal).mean())
        self.rect = None

    def frame_point(self, a, b):
        """O ponto do plano com estas duas coordenadas de quadro."""
        m = np.array([self.u, self.v, self.normal])
        inv = np.linalg.inv(m)
        rhs = np.stack([a, b, np.full(a.shape, self.off)], axis=-1)
        return rhs @ inv.T


class Mesh:
    """Ossos com malha, no lugar do `Model` de cubos; a exportação e a prévia usam os mesmos nomes."""

    def __init__(self, name, density=5.0, seed=7):
        self.name = name
        self.density = density
        self.seed = seed
        self.bones = []
        self.by_name = {}
        self.islands = {}
        self.tex_w = self.tex_h = 0
        self.unlit = set()

    def bone(self, name, parent=None, pivot=(0, 0, 0), rotation=None):
        b = gi.Bone(name, parent, pivot, rotation)
        self.bones.append(b)
        self.by_name[name] = b
        self.islands[name] = []
        return name

    def add(self, bone, polys, normal, mat, u_axis, v_axis, **kw):
        n = np.array(normal, float)
        fixed = []
        for poly in polys:
            pts = [np.array(p, float) for p in poly]
            m = np.cross(pts[1] - pts[0], pts[-1] - pts[0]) if len(pts) == 4 else np.cross(pts[1] - pts[0], pts[2] - pts[0])
            if np.linalg.norm(m) < 1e-9 and len(pts) == 4:
                m = np.cross(pts[2] - pts[1], pts[3] - pts[1])
            if m @ n < 0:
                pts = pts[::-1]
            fixed.append(pts)
        self.islands[bone].append(Island(fixed, normal, mat, u_axis, v_axis, **kw))

    # ---- formas

    def prism(self, bone, poly, x0, x1, mat, bevel=0.18, decals=(), rim=None, sides=(True, True)):
        """A silhueta (z, y) de `x0` a `x1`, com as quinas laterais chanfradas; `rim`: material da borda."""
        poly = ccw(poly)
        rim = rim or mat
        inner = inset(poly, bevel) if bevel else poly
        tris = ear_clip(inner)
        for x, sign, shown in ((x1, 1, sides[0]), (x0, -1, sides[1])):
            if shown:
                polys = [[(x, inner[i][1], inner[i][0]) for i in t] for t in tris]
                self.add(bone, polys, (sign, 0, 0), mat, (0, 0, -sign), (0, -1, 0), decals=decals)
        n = len(poly)
        for i in range(n):
            a, b = poly[i], poly[(i + 1) % n]
            e = (b[0] - a[0], b[1] - a[1])
            if math.hypot(*e) < 1e-6:
                continue
            out = (0.0, -e[0], e[1])  # para fora de um contorno anti-horário em (z, y)
            along = (0, e[1], e[0])
            xa, xb = x0 + bevel, x1 - bevel
            self.add(bone, [[(xa, a[1], a[0]), (xb, a[1], a[0]), (xb, b[1], b[0]), (xa, b[1], b[0])]], out, rim,
                     (1, 0, 0), along, decals=decals)
            if bevel:
                ia, ib = inner[i], inner[(i + 1) % n]
                for x, xe, sign in ((x1, xb, 1), (x0, xa, -1)):
                    normal = np.array(out) / (np.linalg.norm(out)) + np.array([sign, 0, 0])
                    self.add(bone, [[(xe, a[1], a[0]), (xe, b[1], b[0]), (x, ib[1], ib[0]), (x, ia[1], ia[0])]], normal, rim,
                             along, np.cross(normal, along), edge=True)

    def loft(self, bone, sections, mat, decals=(), caps=(True, True), mats=None, cap_mat=None, cap_decals=None, edge=0.32):
        """Cortes (z, [(x, y)…]) com o mesmo número de pontos, de trás para a frente ou ao contrário.

        As faces estreitas (menos de `edge` px) contam como quinas gastas. `mats`: material por índice de lado.
        """
        sections = sorted(sections, key=lambda s: s[0])
        polys = [(z, [tuple(map(float, p)) for p in pts]) for z, pts in sections]
        if area2(polys[0][1]) < 0:
            polys = [(z, pts[::-1]) for z, pts in polys]
        n = len(polys[0][1])
        for (z0, p0), (z1, p1) in zip(polys, polys[1:]):
            if abs(z1 - z0) < 1e-6:
                z1 += 1e-4
            for i in range(n):
                j = (i + 1) % n
                a0, b0, a1, b1 = p0[i], p0[j], p1[i], p1[j]
                quad = [(a0[0], a0[1], z0), (b0[0], b0[1], z0), (b1[0], b1[1], z1), (a1[0], a1[1], z1)]
                pts = np.array(quad)
                normal = np.cross(pts[2] - pts[0], pts[3] - pts[1])
                if np.linalg.norm(normal) < 1e-7:
                    continue
                e = np.array([(b0[0] - a0[0] + b1[0] - a1[0]) / 2, (b0[1] - a0[1] + b1[1] - a1[1]) / 2, 0.0])
                outward = np.array([e[1], -e[0], 0.0])
                if normal @ outward < 0 or abs(normal @ outward) < 1e-9 and normal[2] * (1 if z1 > z0 else -1) < 0:
                    normal = -normal
                if np.linalg.norm(e) < 1e-6:
                    continue
                width = np.linalg.norm(e)
                run = np.array([0, 0, 1.0])
                run = run - normal * (run @ normal) / (normal @ normal)
                if np.linalg.norm(run) < 1e-6:
                    run = np.cross(normal, e)
                self.add(bone, [quad], normal, (mats or {}).get(i, mat), run, e, decals=decals,
                         edge=width < edge or abs(z1 - z0) < edge * 0.6)
        for which, (z, pts), sign in ((0, polys[0], -1), (1, polys[-1], 1)):
            if caps[which]:
                tris = ear_clip(ccw(pts))
                pts = ccw(pts)
                self.add(bone, [[(pts[i][0], pts[i][1], z) for i in t] for t in tris], (0, 0, sign), cap_mat or mat,
                         (sign, 0, 0), (0, -1, 0), decals=cap_decals if cap_decals is not None else decals)

    def lathe(self, bone, center, rings, mat, sides=8, caps=(True, True), axis="z", decals=(), cap_mat=None,
              cap_decals=None, inside=False):
        """Um torno: anéis (posição ao longo do eixo, raio). Eixo 'z' com centro (x, y), ou 'y' com centro (x, z)."""
        cx, cy = center
        rings = sorted(rings, key=lambda r: r[0])

        def at(t, a, b):
            return (a, b, t) if axis == "z" else (a, t, b)
        direction = np.array(at(1.0, 0.0, 0.0))
        for (t0, r0), (t1, r1) in zip(rings, rings[1:]):
            p0, p1 = ngon(cx, cy, r0, sides), ngon(cx, cy, r1, sides)
            if abs(t1 - t0) < 1e-6:
                t1 += 1e-4
            for i in range(sides):
                j = (i + 1) % sides
                quad = [at(t0, *p0[i]), at(t0, *p0[j]), at(t1, *p1[j]), at(t1, *p1[i])]
                mid = 2 * math.pi * (i + 1) / sides
                radial = np.array(at(0.0, math.cos(mid), math.sin(mid)))
                slope = (r0 - r1) / abs(t1 - t0)
                normal = radial + direction * max(-60.0, min(60.0, slope))
                if inside:
                    normal = -normal
                tangent = np.array(at(0.0, -math.sin(mid), math.cos(mid)))
                run = np.cross(normal, tangent)
                self.add(bone, [quad], normal, mat, run if abs(run @ direction) > 1e-6 else direction, tangent,
                         decals=decals, edge=abs(t1 - t0) < 0.2 and abs(r1 - r0) > 0.02)
        if not inside:
            for which, (t, r), sign in ((0, rings[0], -1), (1, rings[-1], 1)):
                if caps[which] and r > 1e-3:
                    p = ngon(cx, cy, r, sides)
                    self.add(bone, [[at(t, *p[0]), at(t, *p[k]), at(t, *p[k + 1])] for k in range(1, sides - 1)],
                             direction * sign, cap_mat or mat, at(0.0, sign, 0.0), at(0.0, 0.0, -1.0) if axis == "z"
                             else (0, 0, 1), decals=cap_decals if cap_decals is not None else decals)

    def tube(self, bone, center, z0, z1, outer, inner, mat, sides=10, inner_mat=None, decals=()):
        """Um cano aberto dos dois lados: dá para olhar por dentro (luneta, alça de mira)."""
        self.lathe(bone, center, [(z0, outer), (z1, outer)], mat, sides, caps=(False, False), decals=decals)
        self.lathe(bone, center, [(z0, inner), (z1, inner)], inner_mat or mat, sides, caps=(False, False), inside=True)
        for z, sign in ((z0, -1), (z1, 1)):
            o, i = ngon(*center, outer, sides), ngon(*center, inner, sides)
            for k in range(sides):
                j = (k + 1) % sides
                self.add(bone, [[(*o[k], z), (*o[j], z), (*i[j], z), (*i[k], z)]], (0, 0, sign), mat, (1, 0, 0), (0, 1, 0),
                         edge=True)

    def box(self, bone, lo, hi, mat, bevel=0.0, decals=()):
        """Uma caixa, com as quinas laterais chanfradas se pedido."""
        (x0, y0, z0), (x1, y1, z1) = lo, hi
        self.prism(bone, [(z0, y0), (z1, y0), (z1, y1), (z0, y1)], x0, x1, mat, bevel=bevel, decals=decals)

    def card(self, bone, center, u, v, mat, alpha=None, decals=()):
        """Um quadro solto (clarão, ponto da mira), de meia largura `u` e meia altura `v` (vetores)."""
        c, u, v = (np.array(a, float) for a in (center, u, v))
        self.add(bone, [[c - u + v, c + u + v, c + u - v, c - u - v]], np.cross(v, u), mat, u, -v, alpha=alpha, decals=decals)

    def rail(self, bone, z0, z1, y, mat, width=0.55, pitch=0.72):
        """Trilho com dentes."""
        self.loft(bone, [(z0, [(width * 0.72, y), (width * 0.72, y + 0.22), (-width * 0.72, y + 0.22), (-width * 0.72, y)]),
                         (z1, [(width * 0.72, y), (width * 0.72, y + 0.22), (-width * 0.72, y + 0.22), (-width * 0.72, y)])],
                  mat, edge=0.0)
        count = max(1, int((z1 - z0) / pitch))
        step = (z1 - z0) / count
        tooth = [(width * 0.72, y + 0.2), (width, y + 0.34), (width * 0.86, y + 0.52), (-width * 0.86, y + 0.52), (-width, y + 0.34),
                 (-width * 0.72, y + 0.2)]
        for k in range(count):
            a = z0 + (k + 0.18) * step
            self.loft(bone, [(a, tooth), (a + step * 0.64, tooth)], mat, edge=0.0)

    # ---- textura

    def pack(self):
        todo = []
        for name in self.islands:
            for island in self.islands[name]:
                w = max(1, int(math.ceil(island.span[0] * self.density - 0.15)))
                h = max(1, int(math.ceil(island.span[1] * self.density - 0.15)))
                # Texel do mesmo tamanho em toda parte: a região arredonda para cima e a face usa só o que precisa.
                island.span = (w / self.density, h / self.density)
                todo.append((h, w, island))
        todo.sort(key=lambda t: (-t[0], -t[1]))
        for W, H in ((64, 64), (128, 64), (128, 128), (256, 128), (256, 256), (512, 256), (512, 512), (1024, 512), (1024, 1024)):
            x = y = shelf = 0
            ok = True
            for h, w, island in todo:
                if w > W:
                    ok = False
                    break
                if x + w > W:
                    x, y, shelf = 0, y + shelf, 0
                if y + h > H:
                    ok = False
                    break
                island.rect = (x, y, w, h)
                x += w
                shelf = max(shelf, h)
            if ok:
                self.tex_w, self.tex_h = W, H
                return
        raise ValueError(f"{self.name}: textura não cabe")

    def occupancy(self):
        """Quanto cada região do modelo está cheia de coisa perto (para a sombra de contato), em repouso."""
        cell = 0.4
        points = []
        for name, islands in self.islands.items():
            if name in ("flash", "shell", "silencer"):
                continue
            for island in islands:
                for poly in island.polys:
                    p = np.array(poly)
                    for tri in ((0, 1, 2), (0, 2, 3)) if len(p) == 4 else ((0, 1, 2),):
                        a, b, c = p[list(tri)]
                        k = max(1, int(max(np.linalg.norm(b - a), np.linalg.norm(c - a), np.linalg.norm(c - b)) / cell) + 1)
                        s, t = np.meshgrid(np.linspace(0, 1, k + 1), np.linspace(0, 1, k + 1))
                        keep = s + t <= 1.0001
                        s, t = s[keep][:, None], t[keep][:, None]
                        points.append(a + (b - a) * s + (c - a) * t)
        pts = np.vstack(points)
        lo = pts.min(axis=0) - 3
        size = np.ceil((pts.max(axis=0) + 3 - lo) / cell).astype(int) + 1
        grid = np.zeros(size, np.float32)
        i = ((pts - lo) / cell).astype(int)
        grid[i[:, 0], i[:, 1], i[:, 2]] = 1.0
        for axis in range(3):  # borra em caixa, duas vezes
            for _ in range(2):
                grid = (np.roll(grid, 1, axis) + grid + np.roll(grid, -1, axis)) / 3
        return grid, lo, cell

    def textures(self):
        self.pack()
        rng = np.random.default_rng(self.seed)
        tex = np.zeros((self.tex_h, self.tex_w, 4), np.uint8)
        glow = np.zeros_like(tex)
        grid, lo, cell = self.occupancy()
        texel = 1.0 / self.density
        for name, islands in self.islands.items():
            for island in islands:
                x, y, w, h = island.rect
                m = island.mat
                a = island.lo[0] + (np.arange(w) + 0.5) / w * island.span[0]
                b = island.lo[1] + (np.arange(h) + 0.5) / h * island.span[1]
                A, B = np.meshgrid(a, b)
                p = island.frame_point(A, B)
                c = np.tile(m.base, (h, w, 1)).astype(float)
                g = np.full((h, w), m.glow)
                alpha = np.ones((h, w), bool)
                if not m.glow:
                    c += value_noise(p * 0.55, self.seed)[..., None] * m.blotch
                    c += rng.normal(0, m.grain, (h, w, 1))
                    c += island.normal[1] * (m.gloss if island.normal[1] > 0 else m.gloss * 1.6)
                    if island.edge:
                        worn = np.clip(value_noise(p * 1.7, self.seed + 5) * 0.6 + 0.75, 0.15, 1.2)
                        c += (m.wear * worn)[..., None]
                    if m.scratches:
                        s = value_noise(p * np.array([1.5, 6.0, 0.9]), self.seed + 9)
                        c[s > 1 - m.scratches] += m.wear * 0.8
                q = Paint(p, island.normal, c, g, alpha, texel, rng)
                for decal in island.decals:
                    decal(q)
                if island.alpha is not None:
                    alpha &= island.alpha((A - island.lo[0]) / island.span[0], (B - island.lo[1]) / island.span[1], c, rng)
                if not m.glow and name not in ("flash", "shell"):
                    s = ((p + island.normal * 0.75 - lo) / cell).astype(int)
                    s = np.clip(s, 0, np.array(grid.shape) - 1)
                    near = grid[s[..., 0], s[..., 1], s[..., 2]]
                    dark = np.clip((near - 0.13) * 1.9, 0, 0.5)
                    c *= np.where(g, 1.0, 1 - dark)[..., None]
                rgb = np.clip(np.round(c), 0, 255).astype(np.uint8)
                tex[y:y + h, x:x + w, :3] = rgb
                tex[y:y + h, x:x + w, 3] = np.where(alpha, 255, 0)
                lit = g & alpha
                glow[y:y + h, x:x + w, :3][lit] = rgb[lit]
                glow[y:y + h, x:x + w, 3][lit] = 255
        return Image.fromarray(tex, "RGBA"), Image.fromarray(glow, "RGBA")

    # ---- faces prontas

    def quads(self, name):
        """(quatro pontos, UV em texels, normal) de cada face do osso, em repouso."""
        out = []
        for island in self.islands[name]:
            x, y, w, h = island.rect
            for poly in island.polys:
                pts = [np.array(p) for p in poly]
                if len(pts) == 3:
                    pts.append(pts[2])
                uv = []
                for p in pts:
                    u = (p @ island.u - island.lo[0]) / island.span[0]
                    v = (p @ island.v - island.lo[1]) / island.span[1]
                    uv.append((x + min(max(u * w, 0.02), w - 0.02), y + min(max(v * h, 0.02), h - 0.02)))
                out.append((np.array(pts), uv, island.normal))
        return out

    def geometry(self):
        bones = []
        for bone in self.bones:
            entry = {"name": bone.name, "pivot": [gi.r(-bone.pivot[0]), gi.r(bone.pivot[1]), gi.r(bone.pivot[2])]}
            if bone.parent:
                entry["parent"] = bone.parent
            if bone.rotation:
                rx, ry, rz = bone.rotation
                entry["rotation"] = [gi.r(-rx), gi.r(-ry), gi.r(rz)]
            quads = self.quads(bone.name)
            if quads:
                positions, normals, uvs, polys = [], [], [], []
                for pts, uv, n in quads:
                    normals.append([round(float(v), 3) for v in n])
                    poly = []
                    for p, t in zip(pts, uv):
                        poly.append([len(positions), len(normals) - 1, len(uvs)])
                        positions.append([round(float(v), 3) for v in p])
                        uvs.append([round(t[0] / self.tex_w, 5), round(t[1] / self.tex_h, 5)])
                    polys.append(poly)
                flat = lambda rows: [v for row in rows for v in row]  # noqa: E731
                entry["poly_mesh"] = {"normalized_uvs": True, "positions": flat(positions), "normals": flat(normals),
                                      "uvs": flat(uvs), "polys": polys}
            bones.append(entry)
        return {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": f"geometry.{self.name}", "texture_width": self.tex_w, "texture_height": self.tex_h,
                            "visible_bounds_width": 4, "visible_bounds_height": 3, "visible_bounds_offset": [0, 0.5, 0]},
            "bones": bones}]}

    def matrices(self, animation=None, t=0.0):
        """A matriz de cada osso, como o GeckoLib a monta."""
        world = {}
        for bone in self.bones:
            parent = world[bone.parent][0] if bone.parent else gi.tr(0, 0.01, 0)
            px, py, pz = (v / 16 for v in bone.pivot)
            pos, rot, scl = animation.sample(bone.name, t) if animation else ((0, 0, 0), (0, 0, 0), (1, 1, 1))
            base = bone.rotation or (0, 0, 0)
            m = parent @ gi.tr(*(v / 16 for v in pos)) @ gi.tr(px, py, pz) \
                @ gi.rot_zyx_java_deg([base[i] + rot[i] for i in range(3)]) @ gi.sc(*scl) @ gi.tr(-px, -py, -pz)
            hidden = min(scl) < 0.01 or (bone.parent and world[bone.parent][1])
            world[bone.name] = (m, hidden)
        return world

    def posed(self, animation=None, t=0.0, hidden=("silencer",)):
        out = []
        for name, (m, off) in self.matrices(animation, t).items():
            if off or name in hidden:
                continue
            for pts, uv, _ in self.quads(name):
                p = (m @ np.vstack([pts.T / 16, np.ones(4)]))[:3].T
                out.append((p, uv, "mesh"))
        return out


def star(points=5, seed=1):
    """O recorte de um clarão: pontas desiguais, miolo branco e borda laranja."""
    r = random.Random(seed)
    lengths = [r.uniform(0.62, 1.0) for _ in range(points)]

    def alpha(u, v, c, rng):
        x, y = u * 2 - 1, v * 2 - 1
        d = np.hypot(x, y)
        ang = (np.arctan2(y, x) / (2 * np.pi) * points) % points
        k = np.floor(ang).astype(int) % points
        spike = np.abs(ang - np.floor(ang) - 0.5) * 2
        reach = np.array(lengths)[k] * (0.28 + 0.72 * (1 - spike) ** 1.7)
        heat = np.clip(1 - d / np.maximum(reach, 1e-3), 0, 1)[..., None]
        c[:] = np.array([255, 150, 50]) + (np.array([255, 250, 225]) - np.array([255, 150, 50])) * np.clip(heat * 1.9, 0, 1)
        return d < reach
    return alpha
