#!/usr/bin/env python3
"""Ícones 32×32 dos itens da biotecnologia e do terminal, tirados de pequenas malhas com as formas e a pintura de
`gunkit.py` — o mesmo traço dos ícones das armas e da munição. Arte autoral.

Rodar de novo SOBRESCREVE os arquivos. Prévia de todos, ampliados: `python3 tools/gen_biotech_icons.py --preview <png>`.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gunkit as gk  # noqa: E402
from gen_dc2_weapons import gun_icon  # noqa: E402
from gunkit import BOTH, FRONT, UP, Mat, Mesh, dots, fill, line, outline, ridges, screws, text  # noqa: E402

ASSETS = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "iceagesurvival"

STEEL = Mat((150, 158, 162), wear=40, gloss=18)
DARK = Mat((56, 62, 66), wear=30)
RUBBER = Mat((34, 38, 40), wear=14, blotch=3)
CASE = Mat((206, 210, 202), wear=22, blotch=6)
GAUZE = Mat((222, 214, 194), wear=10, blotch=8, grain=5)


def mesh(name, density=5.0):
    m = Mesh(name, density=density, seed=5)
    m.bone("all")
    return m


def biological_sample():
    """O tubo de coleta: vidro com o líquido aceso, entre duas tampas de aço, na armação que se encaixa na seringa."""
    m = mesh("biological_sample")
    fluid = Mat((60, 214, 150), grain=6, wear=10, blotch=26, glow=True)

    def level(q):
        y = q.p[..., 1]
        gas = y > 9.6
        q.c[gas] = (150, 206, 200)
        q.c[(y > 9.2) & (y <= 9.6)] = (206, 255, 226)
        q.c[y < 4.6] = q.c[y < 4.6] * 0.7
        # O reflexo do vidro, de cima a baixo.
        q.c[np.abs(q.p[..., 0] + 0.95) < 0.25] += 60

    m.lathe("all", (0, 0), [(3.2, 1.9), (11.0, 1.9)], fluid, sides=10, axis="y", decals=[level])
    for y0, y1 in ((1.0, 3.2), (11.0, 13.2)):
        m.lathe("all", (0, 0), [(y0, 2.2), (y0 + 0.4, 2.6), (y1 - 0.4, 2.6), (y1, 2.2)], STEEL, sides=10, axis="y")
    m.lathe("all", (0, 0), [(13.2, 1.1), (14.6, 1.1), (14.9, 0.8)], RUBBER, sides=8, axis="y")
    for x in (-2.45, 2.45):
        m.box("all", (x - 0.35, 3.0, -0.5), (x + 0.35, 11.2, 0.5), DARK)
    return m, [0, 0, -28]


def bandage():
    """O rolo de gaze, com a ponta solta e o fecho."""
    m = mesh("bandage")

    def weave(q):
        k = (np.floor(q.p[..., 2] / q.texel) + np.floor(q.p[..., 1] / q.texel)).astype(int) % 2
        q.c[k == 0] -= 9

    def spiral(q):
        if abs(q.n[0]) < 0.6:
            return
        a, b = q.p[..., 2], q.p[..., 1] - 6
        r = np.hypot(a, b) - np.arctan2(b, a) / (2 * np.pi) * 1.0
        q.c[(r % 1.0) < 0.34] *= 0.68
        q.c[np.hypot(a, b) < 0.9] = (120, 112, 98)

    ring = gk.ngon(0, 6, 4.4, 14)
    m.prism("all", ring, -3.0, 3.0, GAUZE, bevel=0.3, decals=[weave, spiral])
    m.prism("all", [(-4.4, 5.4), (-3.9, 5.6), (-5.0, 1.2), (-7.6, 0.9), (-7.6, 0.4), (-4.8, 0.6)], -2.9, 2.9, GAUZE, bevel=0.0,
            decals=[weave])
    m.box("all", (-1.0, 9.9, -1.2), (1.0, 10.7, 1.4), Mat((190, 60, 44), wear=20))
    return m, [24, 128, 0]


def med_kit():
    """O kit médico: caixa clara de quinas pretas, fechos de aço e a cruz verde."""
    m = mesh("med_kit", density=4.0)
    green = (34, 158, 92)
    cross = [fill(-0.85, 2.2, 0.85, 7.8, green, side=FRONT), fill(-2.8, 4.15, 2.8, 5.85, green, side=FRONT)]
    m.prism("all", [(-2.4, 0), (2.4, 0), (2.4, 10), (-2.4, 10)], -6.4, 6.4, CASE, bevel=0.7,
            decals=[*cross, line(-6.4, 8.7, 6.4, 8.7, side=FRONT, width=0.3), line(-2.4, 8.7, 2.4, 8.7, side=BOTH, width=0.3),
                    ridges(-5.6, 5.6, -1.8, 1.8, 1.2, side=UP)])
    for x in (-6.5, 5.1):
        for y in (-0.1, 7.9):
            m.box("all", (x, y, -2.6), (x + 1.4, y + 2.2, 2.6), RUBBER, bevel=0.2)
    for x in (-3.9, 2.5):
        m.box("all", (x, 7.7, -2.9), (x + 1.4, 9.5, -2.3), STEEL, decals=[screws([(x + 0.7, 9.0)], r=0.22, side=FRONT)])
    m.prism("all", [(-0.6, 10), (0.6, 10), (0.6, 12.2), (-0.6, 12.2)], -2.6, 2.6, DARK, bevel=0.3,
            decals=[outline([(-0.4, 10.2), (0.4, 10.2)], side=BOTH)])
    return m, [16, 204, 0]


BONE = Mat((216, 202, 170), wear=16, blotch=12, grain=5)
COPPER = Mat((206, 122, 70), wear=30, gloss=22)
GOLD = Mat((232, 190, 74), wear=26, gloss=24)


def ribbon(points, width):
    """Faixa de espessura que muda: pontos (x, y) e a largura em cada um, da base à ponta."""
    pts = np.array(points, float)
    step = np.gradient(pts, axis=0)
    side = np.stack([-step[:, 1], step[:, 0]], 1) / np.maximum(np.linalg.norm(step, axis=1), 1e-6)[:, None]
    w = np.asarray(width, float)[:, None] / 2
    return [tuple(p) for p in np.concatenate([pts + side * w, (pts - side * w)[::-1]])]


def arc(cx, cy, r, a0, a1, n=9):
    t = np.radians(np.linspace(a0, a1, n))
    return [(cx + r * math.cos(a), cy + r * math.sin(a)) for a in t]


def plant_fiber():
    """Feixe de fibra batida, amarrado no meio, com as pontas abertas."""
    m = mesh("plant_fiber")
    rng = np.random.default_rng(4)
    for k in range(13):
        x = (k - 6) * 0.62
        spread, z = x * 1.5, rng.uniform(-1.1, 1.1)
        green = Mat(tuple(np.array((150, 176, 84)) + rng.integers(-34, 30) * np.array((1, 0.8, 0.5))), wear=20, grain=7)
        path = [(spread + rng.uniform(-.5, .5), 0.2 + rng.uniform(0, 1.6)), (x * 0.62, 6.2), (x * 0.62, 8.2),
                (spread * 1.15 + rng.uniform(-.6, .6), 15.4 - rng.uniform(0, 2.2))]
        m.prism("all", ribbon(path, [0.45, 0.8, 0.8, 0.35]), z - 0.35, z + 0.35, green, bevel=0.0)
    m.box("all", (-2.9, 6.3, -1.8), (2.9, 8.1, 1.8), Mat((112, 84, 48), wear=20, grain=6), bevel=0.2,
          decals=[ridges(6.3, 8.1, -1.8, 1.8, 0.6, side=BOTH, along=1)])
    return m, [0, 90, -24]


def resin():
    """Gota de resina endurecida, acesa por dentro, com um pedaço da casca de onde escorreu."""
    m = mesh("resin")
    amber = Mat((206, 104, 26), wear=30, blotch=26, grain=5, gloss=40)

    def light(q):
        inner = np.exp(-((q.p[..., 1] - 4.6) ** 2) / 9.0)
        q.c += inner[..., None] * np.array((40, 58, 26))
        speck = np.hypot(q.p[..., 0] - 0.9, q.p[..., 1] - 5.2) < 0.55
        q.c[speck] = (86, 40, 14)

    m.lathe("all", (0, 0), [(0.4, 1.5), (1.4, 3.3), (3.4, 4.4), (5.6, 4.1), (8.0, 2.8), (10.2, 1.5), (12.6, 0.6)], amber,
            sides=9, axis="y", decals=[light])
    m.lathe("all", (4.4, 1.0), [(0.3, 0.8), (1.0, 1.5), (2.3, 1.4), (3.2, 0.5)], amber, sides=7, axis="y", decals=[light])
    m.box("all", (-2.6, 11.2, -1.5), (2.2, 14.4, 1.1), Mat((96, 70, 48), wear=26, grain=9), bevel=0.4,
          decals=[ridges(-2.6, 2.2, 11.2, 14.4, 0.9, side=FRONT)])
    return m, [8, 20, -10]


def tendon():
    """O tendão enrolado em laço, com as fibras à vista e as pontas soltas."""
    m = mesh("tendon")
    flesh = Mat((214, 164, 142), wear=26, blotch=14, grain=6)

    def fibre(q):
        r = np.hypot(q.p[..., 2], q.p[..., 1] - 7.0)
        q.c[(r % 0.8) < 0.3] *= 0.76

    for z, r, turn in ((-1.5, 4.9, 12), (0.0, 5.4, 70), (1.5, 4.7, 128)):
        m.prism("all", ribbon(arc(0, 7, r, turn, turn + 336, 22), [1.7] * 22), z - 0.75, z + 0.75, flesh, bevel=0.15, decals=[fibre])
    m.prism("all", ribbon([(4.6, 4.2), (6.4, 2.4), (7.6, 0.4)], [1.6, 1.5, 0.7]), -0.8, 0.8, flesh, bevel=0.0)
    m.prism("all", ribbon([(-4.4, 10.6), (-6.4, 12.2), (-7.4, 14.2)], [1.6, 1.4, 0.6]), 0.4, 1.7, flesh, bevel=0.0)
    m.box("all", (-2.2, 1.2, -1.3), (2.2, 3.4, 1.3), Mat((236, 218, 204), wear=20, grain=6), bevel=0.3)
    return m, [14, 66, 0]


def thick_hide():
    """Manta de couro grosso com escama de um lado e a borda crua do corte."""
    m = mesh("thick_hide")
    outer = Mat((104, 112, 74), wear=22, blotch=22, grain=6)

    def scales(q):
        a, b = q.p[..., 2] / 1.35, q.p[..., 1] / 1.2
        row = np.floor(b)
        u, v = (a + (row % 2) * 0.5) % 1 - 0.5, b % 1 - 0.5
        q.c[np.hypot(u, v * 1.1) > 0.46] *= 0.52
        q.c[np.hypot(u + 0.12, v - 0.16) < 0.13] += 34

    shape = [(-6.2, 1.6), (-3.4, 0.2), (-0.6, 1.4), (2.6, 0.0), (6.4, 1.2), (7.2, 5.0), (6.0, 8.2), (7.0, 12.2), (4.4, 14.6),
             (0.8, 13.2), (-2.6, 14.8), (-6.4, 13.4), (-7.2, 9.6), (-5.8, 6.0)]
    m.prism("all", shape, 0.2, 1.5, outer, bevel=0.35, decals=[scales])
    m.prism("all", [(x * 1.05, 7.4 + (y - 7.4) * 1.05) for x, y in shape], -0.9, 0.2, Mat((190, 138, 104), wear=16, grain=7), bevel=0.2)
    return m, [0, -90, 9]


def bone_plate():
    """Osteodermo: a placa óssea que nasce dentro da pele, com a quilha no meio e os furos dos vasos."""
    m = mesh("bone_plate")

    def pores(q):
        cell = np.floor(q.p / 0.9)
        h = np.sin(cell @ np.array((12.9, 78.2, 37.7))) * 43758.5
        q.c[(h - np.floor(h)) > 0.86] *= 0.55

    def slab(r, keel):
        """Contorno de folha: ponta atrás e na frente, e a quilha que se fecha no meio."""
        return [(0.78 * r * math.sin(a) * (1 - keel * 0.86), 7 + 1.12 * r * math.cos(a) * (1 - 0.12 * abs(math.sin(2 * a))))
                for a in np.linspace(0, 2 * math.pi, 14, endpoint=False)]

    m.loft("all", [(-1.6, slab(5.6, 0)), (-0.7, slab(7.0, 0)), (0.5, slab(6.7, 0)), (1.5, slab(5.6, 0.45)), (3.6, slab(4.6, 1.0))],
           Mat((206, 184, 144), wear=26, blotch=18, grain=6), decals=[pores])
    return m, [-16, 146, 26]


def curved_claw():
    """A garra em foice do segundo dedo: bainha escura, sulco lateral e a base de osso."""
    m = mesh("curved_claw")
    horn = Mat((74, 62, 52), wear=44, blotch=16, gloss=34)

    def groove(q):
        r = np.hypot(q.p[..., 2] + 2.0, q.p[..., 1] - 2.0)
        q.c[np.abs(r - 8.9) < 0.22] *= 0.45
        q.c[np.abs(r - 9.4) < 0.18] += 40

    path = arc(-2.0, 2.0, 8.8, 4, 146, 15)
    width = [4.6, 4.9, 4.9, 4.7, 4.4, 4.0, 3.6, 3.2, 2.8, 2.4, 2.0, 1.55, 1.1, 0.7, 0.2]
    m.prism("all", ribbon(path, width), -1.25, 1.25, horn, bevel=0.45, decals=[groove])
    m.prism("all", [(3.6, -1.6), (9.8, -1.8), (9.6, 3.4), (4.2, 3.2)], -1.6, 1.6, BONE, bevel=0.6,
            decals=[dots([(6.6, 0.4)], 0.7)])
    return m, [0, 90, 0]


def membrane():
    """Um pano da asa: pele fina e clara, com as veias e as fibras que a seguram, presa ao dedo que a abre."""
    m = mesh("membrane")
    skin = Mat((206, 146, 112), wear=12, blotch=16, grain=4)

    def veins(q):
        a, b = q.p[..., 2], q.p[..., 1]
        for k in range(7):
            ray = np.abs((a + 7.2) * math.sin(0.12 + k * 0.2) - (14.4 - b) * math.cos(0.12 + k * 0.2))
            q.c[ray < 0.16] *= 0.62
        q.c[np.abs((np.hypot(a + 7.2, 14.4 - b) % 3.4) - 1.7) < 0.12] *= 0.8

    m.prism("all", [(-7.2, 14.2), (7.4, 11.6), (5.0, 9.4), (5.6, 5.8), (2.0, 5.4), (1.0, 1.8), (-2.6, 3.0), (-6.0, 0.2)],
            -0.25, 0.25, skin, bevel=0.0, decals=[veins])
    m.prism("all", ribbon([(-7.4, 14.6), (-1.0, 14.2), (3.4, 13.1), (8.0, 11.3)], [2.1, 1.3, 1.5, 0.6]), -0.7, 0.7, BONE, bevel=0.25)
    m.prism("all", ribbon([(-7.0, 14.8), (-6.8, 7.0), (-6.2, -0.2)], [1.8, 1.2, 0.7]), -0.6, 0.6, BONE, bevel=0.2)
    return m, [0, 90, 0]


def gland():
    """A glândula: dois lóbulos úmidos num saco de vasos, com o duto cortado."""
    m = mesh("gland")
    wet = Mat((148, 66, 58), wear=34, blotch=22, grain=5, gloss=44)

    def vessels(q):
        wave = np.sin(q.p[..., 1] * 1.9 + np.sin(q.p[..., 0] * 1.3) * 1.6 + q.p[..., 2])
        q.c[np.abs(wave) < 0.13] = q.c[np.abs(wave) < 0.13] * 0.5 + np.array((60, 40, 90))

    m.lathe("all", (-1.8, 0), [(0.6, 1.4), (1.8, 3.2), (4.4, 4.2), (7.0, 3.6), (9.2, 1.9)], wet, sides=9, axis="y", decals=[vessels])
    m.lathe("all", (3.0, 0.6), [(1.8, 1.2), (3.0, 2.7), (5.2, 3.9), (8.4, 3.4), (10.6, 1.5)], wet, sides=9, axis="y", decals=[vessels])
    m.lathe("all", (0.2, 0), [(7.4, 2.4), (9.8, 1.9), (12.2, 1.5), (12.9, 1.9)], Mat((222, 156, 140), wear=20, gloss=20), sides=7,
            axis="y", cap_mat=Mat((92, 26, 34)))
    return m, [10, 22, 14]


def polymer():
    """Placa de polímero saída da prensa: escura, lisa, com as nervuras da forma."""
    m = mesh("polymer", density=4.0)
    plastic = Mat((58, 74, 78), wear=30, blotch=4, grain=2, gloss=46)
    for k, y in enumerate((0.0, 3.4, 6.8)):
        z = (0.5, -0.6, 0.2)[k]
        m.box("all", (-6.4, y, -4.4 + z), (6.4, y + 2.8, 4.4 + z), plastic, bevel=0.45,
              decals=[ridges(-5.2, 5.2, -3.0 + z, 3.0 + z, 1.7, side=UP), line(-5.6, y + 1.4, 5.6, y + 1.4, side=FRONT, width=0.25)])
    return m, [26, 214, 0]


def bone_alloy():
    """Lingote de osso e metal: a trama do osso ficou no aço."""
    m = mesh("bone_alloy", density=4.0)
    metal = Mat((186, 184, 170), wear=34, blotch=8, gloss=30)

    def lattice(q):
        a, b = q.p[..., 2] / 1.5, (q.p[..., 0] + q.p[..., 1]) / 1.5
        cell = np.abs((a + b) % 1 - 0.5) + np.abs((a - b) % 1 - 0.5)
        q.c[cell > 0.74] = q.c[cell > 0.74] * 0.55 + np.array((58, 44, 24))

    ingot = [(-3.6, 0), (3.6, 0), (2.7, 3.7), (-2.7, 3.7)]
    m.prism("all", ingot, -6.6, 6.6, metal, bevel=0.4, decals=[lattice])
    m.prism("all", [(x * 0.95, y + 3.75) for x, y in ingot], -5.6, 5.2, metal, bevel=0.4, decals=[lattice])
    return m, [28, 146, 0]


def circuit():
    """Placa de circuito dos militares: trilhas de cobre, chip, contatos de ouro e a luz de prova."""
    m = mesh("circuit", density=5.0)
    board = Mat((26, 96, 66), wear=16, blotch=6, grain=3)
    track = (206, 142, 72)
    traces = [fill(a0, b0, a1, b1, track, side=FRONT) for a0, b0, a1, b1 in (
        (-5.6, 11.4, -1.2, 11.8), (-5.6, 3.0, -5.2, 11.8), (-5.6, 3.0, -2.6, 3.4), (2.6, 9.6, 5.4, 10.0), (5.0, 4.4, 5.4, 10.0),
        (2.6, 4.4, 5.4, 4.8), (-3.8, 8.6, -2.6, 9.0), (-3.8, 1.4, -3.4, 9.0), (0.9, 9.4, 1.3, 13.0), (0.9, 12.6, 4.8, 13.0))]
    m.prism("all", [(-0.4, 1.2), (0.4, 1.2), (0.4, 14.0), (-0.4, 14.0)], -6.4, 6.4, board, bevel=0.15,
            decals=[*traces, dots([(-5.6, 13.2), (5.6, 13.2), (5.6, 2.2)], 0.45, side=FRONT, color=(226, 196, 110))])
    chip = Mat((40, 43, 47), wear=20, gloss=20)
    m.box("all", (-2.7, 4.2, -1.3), (2.7, 9.6, -0.3), chip, bevel=0.2,
          decals=[text("EP", 0.0, 6.9, FRONT, (186, 192, 188), pixel=0.42), dots([(-2.0, 8.9)], 0.3, side=FRONT, color=(120, 126, 128))])
    for y in (4.8, 6.0, 7.2, 8.4):
        for x in (-3.5, 2.7):
            m.box("all", (x, y, -0.9), (x + 0.8, y + 0.5, -0.3), STEEL)
    for k in range(7):
        m.box("all", (-5.4 + k * 1.6, 0.0, -0.45), (-4.4 + k * 1.6, 1.9, 0.45), GOLD)
    m.lathe("all", (4.0, -0.6), [(10.8, 0.75), (12.2, 0.75)], Mat((78, 98, 170), wear=20), sides=8, axis="y")
    m.box("all", (-3.6, 12.4, -1.0), (-2.4, 13.4, -0.3), Mat((255, 86, 60), glow=True))
    return m, [8, 160, -14]


def serrated_rounds():
    """Três balas com a ponta aberta em serra."""
    m = mesh("serrated_rounds")
    tip = Mat((228, 220, 196), wear=22, gloss=18)
    for x, z, y in ((-3.6, 0.6, 0.0), (0.0, -0.6, 0.6), (3.6, 0.6, 0.0)):
        m.lathe("all", (x, z), [(y, 1.55), (y + 0.7, 1.55), (y + 0.9, 1.3), (y + 1.2, 1.3), (y + 1.4, 1.5), (y + 8.4, 1.5), (y + 9.0, 1.25)],
                GOLD, sides=10, axis="y", decals=[ridges(-9, 9, y, y + 0.7, 0.8, side=BOTH)])
        m.lathe("all", (x, z), [(y + 9.0, 1.2), (y + 10.0, 1.2), (y + 12.4, 0.35)], COPPER, sides=10, axis="y")
        for k in range(4):
            a = k * math.pi / 2 + 0.4
            c, s = math.cos(a), math.sin(a)
            m.box("all", (x + c * 1.0 - 0.32, y + 9.4, z + s * 1.0 - 0.32), (x + c * 1.0 + 0.32, y + 12.0, z + s * 1.0 + 0.32), tip)
    return m, [10, 0, -26]


def claw_knife():
    """A faca: a garra em foice presa num cabo de couro com pino de aço."""
    m = mesh("claw_knife")
    horn = Mat((226, 214, 188), wear=34, blotch=10, gloss=30)

    def edge(q):
        r = np.hypot(q.p[..., 2] + 3.4, q.p[..., 1] - 8.0)
        q.c[r < 6.0] = q.c[r < 6.0] * 0.5 + np.array((120, 120, 118))
        q.c[np.abs(r - 7.0) < 0.2] *= 0.6

    path = arc(-3.4, 8.0, 7.0, -8, 116, 13)
    m.prism("all", ribbon(path, [3.6, 3.8, 3.7, 3.5, 3.3, 3.0, 2.7, 2.4, 2.0, 1.6, 1.2, 0.8, 0.2]), -0.6, 0.6, horn, bevel=0.3, decals=[edge])
    m.box("all", (-1.1, 4.8, 1.0), (1.1, 6.8, 6.4), STEEL, bevel=0.3, decals=[screws([(3.6, 5.8)], r=0.4)])
    m.prism("all", [(2.0, 5.0), (5.6, 5.0), (5.0, 1.0), (4.4, -3.0), (4.8, -5.2), (1.4, -5.2), (1.4, -2.0), (1.9, 1.6)], -0.95, 0.95,
            Mat((104, 72, 46), wear=26, grain=7), bevel=0.4, decals=[ridges(1.0, 6.0, -5.0, 5.0, 1.1, slant=0.5, along=1)])
    return m, [0, 90, -8]


def silencer():
    """O abafador de boca: tubo preto, serrilha, furos e a rosca de aço."""
    m = mesh("silencer")
    black = Mat((48, 52, 56), wear=44, gloss=26)

    def rings(q):
        z = q.p[..., 2]
        for at in (-5.2, -4.4, -3.6, 4.0, 4.8):
            q.c[np.abs(z - at) < 0.16] *= 0.42
        q.c[np.abs(z + 1.6) < 0.35] = (150, 96, 40)

    m.lathe("all", (0, 0), [(-7.6, 1.5), (-7.2, 2.3), (6.2, 2.3), (6.6, 1.9)], black, sides=12, decals=[rings], cap_mat=Mat((14, 15, 16)))
    m.lathe("all", (0, 0), [(6.6, 1.3), (8.6, 1.3)], STEEL, sides=12, decals=[ridges(6.6, 8.6, -2, 2, 0.45, side=BOTH)])
    return m, [20, 126, 28]


ICONS = {f.__name__: f for f in (biological_sample, bandage, med_kit, plant_fiber, resin, tendon, thick_hide, bone_plate,
                                 curved_claw, membrane, gland, polymer, bone_alloy, circuit, serrated_rounds, claw_knife,
                                 silencer)}


def bleeding():
    """O ícone 18×18 do efeito Sangramento: a gota que escorre e a que já caiu."""
    out = np.zeros((18, 18, 4), np.uint8)
    y, x = np.mgrid[0:18, 0:18] + 0.5
    for cx, cy, r, tip in ((7.5, 10.0, 4.2, 1.0), (13.6, 14.2, 2.2, 9.4)):
        body = np.hypot(x - cx, y - cy) <= r
        neck = (y < cy) & (y > tip) & (np.abs(x - cx) < r * np.clip((y - tip) / (cy - tip), 0, 1) ** 1.35)
        inside = body | neck
        shade = np.clip(1.05 - np.hypot(x - cx + r * 0.35, y - cy + r * 0.3) / (r * 2.1), 0.35, 1)
        color = np.stack([206 * shade + 28, 22 * shade, 30 * shade], -1)
        out[inside, :3] = color[inside]
        out[inside, 3] = 255
        out[int(cy - 0.5), int(cx - r * 0.55)] = (255, 170, 160, 255)
    return Image.fromarray(out, "RGBA")


def draw(name):
    model, turn = ICONS[name]()
    tex, glow = model.textures()
    return gun_icon(model, None, tex, glow, turn)


def main():
    icons = {name: draw(name) for name in ICONS}
    if len(sys.argv) > 2 and sys.argv[1] == "--preview":
        sheet = Image.new("RGB", (1200, 200 * -(-len(icons) // 6)), (52, 58, 66))
        for k, image in enumerate(icons.values()):
            big = image.resize((192, 192), Image.NEAREST)
            sheet.paste(big, (200 * (k % 6) + 4, 200 * (k // 6) + 4), big)
        sheet.save(sys.argv[2])
        return
    for name, image in icons.items():
        image.save(ASSETS / "textures" / "item" / f"{name}.png")
        path = ASSETS / "models" / "item" / f"{name}.json"
        path.write_text(json.dumps({"parent": "minecraft:item/generated",
                                    "textures": {"layer0": f"iceagesurvival:item/{name}"}}, indent=2) + "\n", encoding="utf-8")
    bleeding().save(ASSETS / "textures" / "mob_effect" / "bleeding.png")
    print(f"{len(icons)} ícones")


if __name__ == "__main__":
    main()
