#!/usr/bin/env python3
"""Os trajes e aparelhos da biotecnologia em 3D: os vestidos (presos aos ossos do corpo), o escudo, o rastreador e a isca.

Medidas em pixels do corpo do jogador, de pé em y = 0: cabeça de 24 a 32, tronco de 12 a 24, braço direito em x de 4 a 8 (o
modelo é visto de frente em −Z). Arte autoral, na malha de `gunkit.py`.

Rodar de novo SOBRESCREVE os arquivos. Prévia num boneco: `python3 tools/gen_biotech_gear.py --preview <pasta>`.
"""
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import geckoitem as gi  # noqa: E402
import gunkit as gk  # noqa: E402
from gen_dc2_weapons import gun_icon, together  # noqa: E402
from gen_field_terminal import MTL, obj  # noqa: E402
from gunkit import BACK, BOTH, FRONT, UP, Mat, Mesh, dots, fill, hazard, line, ridges, screws, text  # noqa: E402

ASSETS = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "iceagesurvival"
DATA = ASSETS.parent.parent / "data" / "iceagesurvival"

STEEL = Mat((142, 150, 154), wear=40, gloss=18)
BLACK = Mat((44, 48, 52), wear=34, gloss=18)
RUBBER = Mat((32, 35, 37), wear=16, blotch=4)
STRAP = Mat((70, 66, 52), wear=16, blotch=7, grain=5)
BONE = Mat((214, 200, 168), wear=20, blotch=14, grain=5)
HIDE = Mat((108, 92, 66), wear=22, blotch=16, grain=6)
PLATE = Mat((146, 142, 122), wear=40, blotch=9, grain=4, gloss=22, scratches=0.10)
PLATE_DARK = Mat((84, 86, 76), wear=34, blotch=8, grain=4, gloss=18)

BODY = {"armorHead": (0, 24, 0), "armorBody": (0, 24, 0), "armorRightArm": (4, 22, 0), "armorLeftArm": (-4, 22, 0),
        "armorRightLeg": (2, 12, 0), "armorLeftLeg": (-2, 12, 0), "armorRightBoot": (2, 12, 0), "armorLeftBoot": (-2, 12, 0)}


def suit(name, density, *bones):
    m = Mesh(name, density=density, seed=11)
    for bone in bones:
        m.bone(bone, pivot=BODY[bone])
    return m


def shell(m, bone, lo, hi, mat, grow=0.35, bevel=0.3, decals=()):
    """Uma caixa do corpo, um pouco maior que ele."""
    m.box(bone, tuple(v - grow for v in lo), tuple(v + grow for v in hi), mat, bevel=bevel, decals=decals)


# ---------------------------------------------------------------- traje de folhagem

def leaf(kind):
    """O recorte de uma folha no cartão: v = 0 no cabo, 1 na ponta."""
    def alpha(u, v, c, rng):
        x = np.abs(u * 2 - 1)
        if kind == "fern":
            tooth = 0.55 + 0.45 * (np.abs((v * 7) % 1 - 0.5) * 2)
            keep = x < (0.16 + 0.84 * np.sin(np.clip(v * 1.05 + 0.04, 0, 1) * math.pi) ** 0.8) * tooth
        elif kind == "strand":
            keep = (np.abs((u * 3) % 1 - 0.5) < 0.30 * (1.25 - v)) & (v < 0.72 + 0.28 * np.cos(np.floor(u * 3) * 2.1))
        else:
            keep = x < np.sin(np.clip(v * 0.94 + 0.08, 0, 1) * math.pi) ** 0.7
        c *= (0.66 + 0.46 * v)[..., None]
        c[(x < 0.13) & (kind != "strand")] *= 1.25
        return keep
    return alpha


GREENS = ((74, 104, 44), (96, 126, 52), (58, 84, 40), (122, 132, 62), (112, 98, 56))


def tufts(m, bone, lo, hi, count, seed, size=(2.4, 4.4), skip_front=0.0, top=False):
    """Folhas presas à rede, pendendo e abrindo para fora, espalhadas pelos quatro lados da caixa."""
    rng = np.random.default_rng(seed)
    lo, hi = np.array(lo, float), np.array(hi, float)
    sides = [((1, 0, 0), 2), ((-1, 0, 0), 2), ((0, 0, 1), 0), ((0, 0, -1), 0)]
    for k in range(count):
        n, along = sides[k % 4]
        n = np.array(n, float)
        if n[2] < 0 and rng.random() < skip_front:
            continue
        p = lo + (hi - lo) * rng.random(3)
        axis = int(np.argmax(np.abs(n)))
        p[axis] = (hi if n[axis] > 0 else lo)[axis] + n[axis] * 0.35
        p[1] = lo[1] + (hi[1] - lo[1]) * ((k // 4 + rng.random()) / max(1, count / 4))
        out = rng.uniform(0.25, 0.75)
        fall = np.array([rng.uniform(-0.35, 0.35), -1.0, rng.uniform(-0.35, 0.35)]) + n * out
        if top:
            fall = n * 0.9 + np.array([rng.uniform(-0.5, 0.5), rng.uniform(0.1, 0.8), rng.uniform(-0.5, 0.5)])
        fall /= np.linalg.norm(fall)
        side = np.cross(fall, n)
        side /= np.linalg.norm(side)
        long, wide = rng.uniform(*size) / 2, rng.uniform(1.3, 2.3) / 2
        color = np.array(GREENS[rng.integers(len(GREENS))]) + rng.integers(-10, 11)
        kind = ("fern", "leaf", "strand", "fern")[rng.integers(4)]
        m.card(bone, p + fall * long * 0.9, side * wide, -fall * long, Mat(tuple(color), wear=0, blotch=10, grain=7), alpha=leaf(kind))


def foliage_suit():
    m = suit("foliage_suit", 3.0, "armorHead", "armorBody", "armorRightArm", "armorLeftArm", "armorRightLeg", "armorLeftLeg")
    net = Mat((62, 72, 40), wear=6, blotch=22, grain=8)

    def weave(q):
        a = q.p @ np.array((1.0, 1.0, 0.6))
        b = q.p @ np.array((-1.0, 1.0, -0.6))
        q.c[(a % 1.5 < 0.45) | (b % 1.5 < 0.45)] *= 0.62

    # Capuz aberto na frente.
    m.box("armorHead", (-4.6, 31.8, -4.6), (4.6, 32.8, 4.6), net, bevel=0.4, decals=[weave])
    m.box("armorHead", (-4.6, 23.8, 3.8), (4.6, 32.0, 4.7), net, decals=[weave])
    for x in (-4.7, 3.8):
        m.box("armorHead", (x, 23.8, -3.6), (x + 0.9, 32.0, 4.2), net, decals=[weave])
    tufts(m, "armorHead", (-4.4, 26.0, -3.0), (4.4, 32.6, 4.4), 26, 3, skip_front=1.0)
    tufts(m, "armorHead", (-4.0, 32.4, -4.6), (4.0, 32.9, 4.0), 18, 4, size=(2.0, 3.6), top=True)
    shell(m, "armorBody", (-4, 12, -2), (4, 24, 2), net, 0.42, decals=[weave])
    tufts(m, "armorBody", (-4, 13.5, -2.2), (4, 24, 2.2), 64, 5)
    for bone, x in (("armorRightArm", 4), ("armorLeftArm", -8)):
        shell(m, bone, (x, 14, -2), (x + 4, 24, 2), net, 0.38, decals=[weave])
        tufts(m, bone, (x, 15, -2.1), (x + 4, 24.2, 2.1), 34, 60 + x)
    for bone, x in (("armorRightLeg", 0), ("armorLeftLeg", -4)):
        shell(m, bone, (x, 1.5, -2), (x + 4, 12, 2), net, 0.30, decals=[weave])
        tufts(m, bone, (x, 2.5, -2.1), (x + 4, 11.5, 2.1), 30, 20 + x)
    return m


# ---------------------------------------------------------------- óculos noturnos

def night_goggles():
    m = suit("night_goggles", 6.0, "armorHead")
    h = "armorHead"
    for x in (-4.65, 4.2):
        m.box(h, (x, 27.0, -4.2), (x + 0.45, 28.7, 4.6), STRAP, decals=[ridges(-4.2, 4.6, 27.0, 28.7, 0.5, side=BOTH, along=0, dark=0.8)])
    m.box(h, (-4.6, 27.0, 4.2), (4.6, 28.7, 4.65), STRAP)
    m.box(h, (-0.55, 28.6, -4.4), (0.55, 32.6, -4.0), STRAP)
    m.box(h, (-0.55, 32.2, -4.3), (0.55, 32.65, 4.5), STRAP)
    m.box(h, (-0.55, 28.6, 4.1), (0.55, 32.6, 4.6), STRAP)
    m.prism(h, [(-4.9, 26.2), (-4.0, 26.0), (-4.0, 29.6), (-4.9, 29.3)], -4.3, 4.3, BLACK, bevel=0.35,
            decals=[screws([(-3.7, 28.8), (3.7, 28.8)], r=0.22, side=FRONT), line(-1.4, 26.4, -1.4, 29.2, side=FRONT, width=0.14)])
    glass = Mat((96, 255, 128), glow=True, grain=0, blotch=0, wear=0)

    def lens(cx, cy):
        def draw(q):
            d = np.hypot(q.p[..., 0] - cx, q.p[..., 1] - cy)
            q.c[:] = np.array((30, 120, 52)) + (np.array((150, 255, 170)) - np.array((30, 120, 52))) * np.clip(1.1 - d / 1.25, 0, 1)[..., None]
            q.c[np.hypot(q.p[..., 0] - cx + 0.45, q.p[..., 1] - cy - 0.45) < 0.28] = (235, 255, 238)
            q.g[:] = True
        return draw

    for x in (-1.95, 1.95):
        m.lathe(h, (x, 27.7), [(-8.2, 1.55), (-7.7, 1.75), (-6.6, 1.75), (-6.3, 1.45), (-4.8, 1.45)], BLACK, sides=10, caps=(False, False),
                decals=[lambda q: q.c.__setitem__(np.abs(q.p[..., 2] + 7.1) < 0.16, (188, 140, 52))])
        m.lathe(h, (x, 27.7), [(-7.9, 1.32), (-7.85, 1.30)], glass, sides=10, caps=(True, False), cap_decals=[lens(x, 27.7)])
        m.lathe(h, (x, 27.7), [(-8.2, 1.55), (-7.85, 1.3)], RUBBER, sides=10, caps=(False, False), inside=True)
    m.box(h, (-0.6, 27.0, -6.9), (0.6, 28.4, -4.8), PLATE_DARK, bevel=0.2)
    m.box(h, (2.9, 29.4, -5.3), (3.9, 30.6, -4.2), BLACK, bevel=0.2)
    m.box(h, (3.2, 30.5, -5.0), (3.5, 30.8, -4.7), Mat((255, 80, 50), glow=True))
    # A bateria atrás, para equilibrar o peso.
    m.box(h, (-2.0, 26.3, 4.6), (2.0, 29.2, 5.9), PLATE_DARK, bevel=0.35,
          decals=[text("EP", 0.0, 27.8, BACK, (196, 186, 140), pixel=0.3), screws([(-1.5, 28.7), (1.5, 26.8)], r=0.2, side=BACK)])
    return m


# ---------------------------------------------------------------- botas de corrida

def runner_boots():
    m = suit("runner_boots", 5.0, "armorRightBoot", "armorLeftBoot")
    skin = Mat((58, 62, 58), wear=26, blotch=10, grain=5)
    tendon = Mat((206, 158, 132), wear=22, blotch=12, grain=6)

    def fibre(q):
        q.c[(q.p[..., 0] % 0.7) < 0.24] *= 0.78

    for bone, x in (("armorRightBoot", 0), ("armorLeftBoot", -4)):
        mid = x + 2
        foot = (x + 0.45, x + 4.3) if x == 0 else (x - 0.3, x + 3.55)
        shell(m, bone, (x, 0.9, -2), (x + 4, 6.6, 2), skin, 0.42, decals=[
            line(x, 4.6, x + 4, 4.6, side=FRONT, width=0.22), ridges(-1.6, 1.6, 1.6, 4.2, 0.9, side=BOTH)])
        m.prism(bone, [(-3.6, 0.9), (-2.2, 0.9), (-2.2, 3.0), (-3.0, 2.6), (-3.6, 1.9)], *foot, skin, bevel=0.35)
        m.box(bone, (x - 0.5, 5.6, -2.55), (x + 4.5, 7.2, 2.55), HIDE, bevel=0.35)
        # A mola: a lâmina que toca o chão atrás e na frente, e o tendão que a puxa.
        blade = [(3.4, 0.0), (4.0, 0.5), (3.0, 1.0), (-1.4, 0.95), (-3.9, 0.95), (-4.4, 0.45), (-3.8, 0.0)]
        m.prism(bone, blade, *foot, BLACK, bevel=0.2, decals=[ridges(-4, 4, 0.0, 1.0, 0.8, side=BOTH)])
        m.prism(bone, [(2.6, 6.4), (3.3, 6.2), (4.2, 3.4), (4.0, 0.7), (3.4, 0.7), (3.3, 3.2)], mid - 0.75, mid + 0.75, tendon, bevel=0.2,
                decals=[fibre])
        m.box(bone, (mid - 1.0, 5.7, 2.3), (mid + 1.0, 7.0, 3.5), STEEL, bevel=0.25)
        m.lathe(bone, (mid, 1.2), [(3.2, 0.7), (4.4, 0.7)], STEEL, sides=8)
        for side in (x - 0.62, x + 4.4):
            m.box(bone, (side, 2.4, -0.7), (side + 0.22, 5.2, 0.7), PLATE_DARK)
        m.box(bone, (mid - 1.4, 3.0, -2.75), (mid + 1.4, 3.7, -2.3), STRAP)
        m.box(bone, (mid - 1.4, 4.4, -2.75), (mid + 1.4, 5.1, -2.3), STRAP)
    return m


# ---------------------------------------------------------------- planador

def glider():
    m = suit("glider", 3.0, "armorBody")
    b = "armorBody"
    skin = Mat((196, 138, 104), wear=8, blotch=18, grain=4)
    for x in (-3.3, 1.9):
        m.box(b, (x, 12.6, -2.45), (x + 1.4, 24.3, -2.05), STRAP, decals=[line(x + 0.2, 12.6, x + 0.2, 24.3, side=FRONT, width=0.12)])
        m.box(b, (x, 24.0, -2.4), (x + 1.4, 24.45, 2.4), STRAP)
    m.box(b, (-4.4, 14.0, -2.5), (4.4, 15.4, -2.05), STRAP)
    m.box(b, (-0.9, 13.8, -2.8), (0.9, 15.6, -2.4), STEEL, bevel=0.2)
    m.box(b, (-4.4, 14.0, 2.05), (4.4, 15.4, 2.5), STRAP)
    m.prism(b, [(2.1, 14.6), (3.5, 15.4), (3.9, 18.0), (3.9, 22.4), (3.2, 24.2), (2.1, 24.2)], -2.1, 2.1, PLATE_DARK, bevel=0.35,
            decals=[line(-1.6, 17.2, 1.6, 17.2, side=BACK, width=0.2), line(-1.6, 21.6, 1.6, 21.6, side=BACK, width=0.2),
                    text("EP", 0.0, 19.5, BACK, (212, 200, 150), pixel=0.36)])
    for side, name in ((1, "right"), (-1, "left")):
        root = m.bone(f"wing_{name}", b, pivot=(side * 2.0, 22.6, 3.1))
        tip = m.bone(f"tip_{name}", root, pivot=(side * 14.4, 24.4, 3.1))

        def veins(q, s=side):
            a, y = q.p[..., 0] * s - 2.0, 23.6 - q.p[..., 1]
            for k in range(6):
                t = 0.10 + k * 0.19
                q.c[np.abs(a * math.sin(t) - y * math.cos(t)) < 0.17] *= 0.66
            q.c[(np.abs((np.hypot(a, y) % 3.8) - 1.9) < 0.14)] *= 0.84

        def sheet(bone, points):
            # Duas faces: o recorte não tem lado de dentro.
            pts = [(side * x, y) for x, y in points]
            tris = gk.ear_clip(gk.ccw(pts))
            pts = gk.ccw(pts)
            for z, n in ((3.02, -1), (3.2, 1)):
                m.add(bone, [[(pts[i][0], pts[i][1], z) for i in t] for t in tris], (0, 0, n), skin, (1, 0, 0), (0, -1, 0), decals=[veins])

        sheet(root, [(2.0, 22.8), (14.4, 24.5), (14.0, 14.6), (10.6, 12.4), (7.0, 12.6), (4.6, 10.4), (2.0, 11.6)])
        sheet(tip, [(14.4, 24.5), (29.4, 20.8), (24.6, 20.0), (21.6, 17.0), (18.4, 17.0), (14.0, 14.6)])

        def spar(bone, a, bb, r0, r1, mat=BONE):
            (xa, ya), (xb, yb) = a, bb
            d = np.array((xb - xa, yb - ya), float)
            d /= np.linalg.norm(d)
            n = np.array((-d[1], d[0]))
            ring = []
            for (cx, cy), r in ((a, r0), (bb, r1)):
                c = np.array((cx, cy), float)
                ring.append([(side * (c + n * r)[0], (c + n * r)[1], 3.11 - r), (side * (c + n * r)[0], (c + n * r)[1], 3.11 + r),
                             (side * (c - n * r)[0], (c - n * r)[1], 3.11 + r), (side * (c - n * r)[0], (c - n * r)[1], 3.11 - r)])
            for i in range(4):
                j = (i + 1) % 4
                quad = [ring[0][i], ring[0][j], ring[1][j], ring[1][i]]
                center = np.mean(quad, axis=0) - np.mean(ring[0] + ring[1], axis=0)
                m.add(bone, [quad], center, mat, (side * d[0], d[1], 0), np.cross(center, (side * d[0], d[1], 0)))
        spar(root, (2.0, 22.8), (14.4, 24.5), 0.62, 0.46)
        spar(root, (2.0, 22.4), (10.6, 12.4), 0.36, 0.16)
        spar(root, (2.0, 22.4), (4.6, 10.4), 0.32, 0.16)
        spar(tip, (14.4, 24.5), (29.4, 20.8), 0.46, 0.14)
        spar(tip, (14.6, 24.2), (21.6, 17.0), 0.26, 0.12)
        m.lathe(root, (side * 14.4, 24.4), [(2.5, 0.8), (3.7, 0.8)], STEEL, sides=8)
        m.lathe(root, (side * 2.3, 22.6), [(2.6, 0.9), (4.2, 0.9)], STEEL, sides=8)
    return m


def glider_animations():
    folded, opening, fly = gi.Animation(1.0, loop=True), gi.Animation(0.45), gi.Animation(2.4, loop=True)
    for side, name in ((1, "right"), (-1, "left")):
        # Dobrada: a asa desce rente às costas e a ponta some atrás dela.
        down, tuck = (0, 0, side * -78), (0, 0, side * -150)
        slim, tiny = (0.86, 0.30, 1), (0.42, 0.55, 1.0)
        folded.bone(f"wing_{name}").turn(0, down).size(0, slim)
        folded.bone(f"tip_{name}").turn(0, tuck).size(0, tiny)
        w, t = opening.bone(f"wing_{name}"), opening.bone(f"tip_{name}")
        w.tween("turn", 0, 0.34, down, (0, 0, side * 7), gi.ease_out)
        w.tween("turn", 0.34, 0.45, (0, 0, side * 7), (0, 0, 0), gi.ease_in_out, steps=3)
        w.tween("size", 0, 0.30, slim, (1, 1, 1), gi.ease_out)
        t.tween("turn", 0.04, 0.45, tuck, (0, 0, 0), gi.ease_out)
        t.tween("size", 0.04, 0.32, tiny, (1, 1, 1), gi.ease_out)
        w, t = fly.bone(f"wing_{name}"), fly.bone(f"tip_{name}")
        for k in range(13):
            at = 2.4 * k / 12
            wave = math.sin(2 * math.pi * k / 12)
            lag = math.sin(2 * math.pi * k / 12 - 0.9)
            w.turn(at, (0, side * (3.5 * wave - 6), 0))
            t.turn(at, (0, side * (5.5 * lag - 9), 0))
    return {"folded": folded, "open": opening, "fly": fly}


# ---------------------------------------------------------------- placa composta

def studs(points, side):
    return screws(points, r=0.26, side=side, color=(150, 146, 128))


def plate_helmet():
    m = suit("plate_helmet", 5.0, "armorHead")
    h = "armorHead"
    dome = [(-4.9, 28.4), (-4.9, 30.6), (-3.6, 32.9), (-0.6, 33.5), (2.6, 33.2), (4.6, 31.4), (4.9, 28.0), (4.9, 25.2), (3.4, 24.8),
            (2.4, 27.2), (-1.2, 27.8)]
    m.prism(h, dome, -4.75, 4.75, PLATE, bevel=0.9, decals=[
        line(-3.0, 28.8, 4.2, 28.8, side=BOTH, width=0.22), studs([(-3.9, 29.6), (3.7, 26.4), (3.9, 31.0)], BOTH),
        hazard(-4.2, -2.4, 31.0, 31.9, side=BOTH, pitch=0.6)])
    m.prism(h, [(-3.4, 32.8), (-2.6, 34.1), (1.6, 34.3), (3.6, 33.0), (4.9, 30.4), (4.3, 30.4)], -0.8, 0.8, BONE, bevel=0.25)
    m.prism(h, [(-5.7, 28.2), (-4.4, 28.2), (-4.4, 30.2), (-5.2, 29.8)], -4.6, 4.6, PLATE_DARK, bevel=0.4)
    for x in (-5.1, 4.2):
        m.prism(h, [(-4.3, 23.9), (-1.0, 23.9), (0.8, 25.4), (0.8, 28.0), (-2.6, 28.0), (-4.3, 26.6)], x, x + 0.9, PLATE, bevel=0.3,
                decals=[studs([(-0.4, 26.8)], BOTH), line(-3.6, 25.2, -0.6, 25.2, side=BOTH, width=0.18)])
    m.box(h, (-4.4, 23.7, 3.9), (4.4, 25.4, 5.0), HIDE, bevel=0.3)
    m.prism(h, [(-5.0, 23.6), (-4.1, 23.5), (-4.1, 25.4), (-4.9, 25.2)], -3.0, 3.0, PLATE_DARK, bevel=0.3,
            decals=[ridges(-2.2, 2.2, 23.9, 25.0, 0.9, side=FRONT)])
    return m


def plate_chest():
    m = suit("plate_chest", 4.0, "armorBody", "armorRightArm", "armorLeftArm")
    b = "armorBody"
    shell(m, b, (-4, 12, -2), (4, 24, 2), HIDE, 0.28, bevel=0.25)
    front = [(-2.3, 15.4), (-3.3, 15.8), (-3.9, 18.8), (-3.7, 21.6), (-2.9, 23.6), (-2.3, 23.6)]
    m.prism(b, front, -4.0, 4.0, PLATE, bevel=0.8, decals=[
        line(0, 16.0, 0, 23.0, side=FRONT, width=0.24), line(-3.4, 19.2, 3.4, 19.2, side=FRONT, width=0.24),
        studs([(-3.0, 22.6), (3.0, 22.6), (-3.0, 16.6), (3.0, 16.6)], FRONT), text("EP", -1.9, 21.6, FRONT, (52, 50, 42), pixel=0.26)])
    for k, y in enumerate((14.0, 12.4)):
        m.prism(b, [(-2.3, y), (-3.0 + k * 0.15, y + 0.2), (-3.1 + k * 0.15, y + 1.5), (-2.3, y + 1.7)], -3.6 + k * 0.3, 3.6 - k * 0.3, PLATE_DARK,
                bevel=0.35)
    back = [(2.3, 13.6), (3.1, 14.0), (3.6, 18.4), (3.4, 22.6), (2.6, 23.9), (2.3, 23.9)]
    m.prism(b, back, -3.9, 3.9, PLATE, bevel=0.7, decals=[line(-3.2, 18.6, 3.2, 18.6, side=BACK, width=0.24),
                                                          studs([(-3.0, 22.4), (3.0, 22.4), (-3.0, 15.0), (3.0, 15.0)], BACK)])
    # A quilha de osso nas costas, como a do bicho.
    for y in (15.2, 17.6, 20.0, 22.4):
        m.prism(b, [(3.2, y - 0.9), (4.7, y + 0.1), (3.2, y + 1.0)], -0.6, 0.6, BONE, bevel=0.2)
    m.box(b, (-4.6, 11.6, -2.6), (4.6, 12.9, 2.6), STRAP, bevel=0.2)
    m.box(b, (-1.0, 11.4, -3.0), (1.0, 13.1, -2.5), STEEL, bevel=0.25)
    for x in (-4.3, 2.7):
        m.box(b, (x, 10.9, -3.4), (x + 1.7, 13.0, -2.4), HIDE, bevel=0.25)
    for bone, s in (("armorRightArm", 1), ("armorLeftArm", -1)):
        lo, hi = sorted((s * 3.8, s * 8.0))
        shell(m, bone, (lo + 0.1, 13.4, -2), (hi, 24, 2), HIDE, 0.24, bevel=0.2)
        # Ombreira em três lâminas sobrepostas.
        for k, (y, grow) in enumerate(((21.8, 0.95), (20.2, 0.75), (18.8, 0.55))):
            x0, x1 = sorted((s * 4.6, s * (8.0 + grow)))
            m.prism(bone, [(-2.0 - grow, y), (2.0 + grow, y), (2.0 + grow * 0.7, y + 2.0), (1.2, y + 2.9 - k * 0.5), (-1.2, y + 2.9 - k * 0.5),
                           (-2.0 - grow * 0.7, y + 2.0)], x0, x1, PLATE if k != 1 else PLATE_DARK, bevel=0.4,
                    decals=[studs([(-1.7, y + 0.6), (1.7, y + 0.6)], BOTH)] if k == 0 else [])
        x0, x1 = sorted((s * 5.4, s * 8.75))
        m.prism(bone, [(-2.6, 13.2), (2.6, 13.2), (2.8, 17.2), (-2.8, 17.2)], x0, x1, PLATE, bevel=0.45,
                decals=[line(-2.0, 15.2, 2.0, 15.2, side=BOTH, width=0.2), studs([(-1.8, 14.0), (1.8, 14.0)], BOTH)])
    return m


def plate_legs():
    m = suit("plate_legs", 4.0, "armorRightLeg", "armorLeftLeg")
    for bone, s in (("armorRightLeg", 1), ("armorLeftLeg", -1)):
        lo, hi = sorted((0.0, s * 4.0))
        shell(m, bone, (lo + (0.05 if s < 0 else 0.0), 2.6, -2), (hi, 12, 2), HIDE, 0.22, bevel=0.2)
        x0, x1 = sorted((s * 0.5, s * 4.7))
        m.prism(bone, [(-2.3, 7.8), (-3.0, 8.2), (-3.0, 11.0), (-2.3, 11.8)], x0, x1, PLATE, bevel=0.5,
                decals=[line(x0, 9.6, x1, 9.6, side=FRONT, width=0.2)])
        a, b = sorted((s * 4.0, s * 4.9))
        m.prism(bone, [(-2.0, 7.2), (2.2, 7.2), (2.4, 11.4), (-2.0, 11.6)], a, b, PLATE, bevel=0.3,
                decals=[studs([(-1.3, 10.8), (1.5, 10.8), (0.0, 8.0)], BOTH)])
        m.prism(bone, [(-2.2, 5.2), (-3.3, 5.7), (-3.6, 6.6), (-3.1, 7.6), (-2.2, 7.9)], s * 2 - 1.7, s * 2 + 1.7, BONE, bevel=0.5)
        m.prism(bone, [(-2.2, 1.6), (-3.0, 1.9), (-3.0, 4.6), (-2.2, 5.3)], s * 2 - 1.9, s * 2 + 1.9, PLATE_DARK, bevel=0.5,
                decals=[line(s * 2, 2.0, s * 2, 5.0, side=FRONT, width=0.2)])
        m.prism(bone, [(2.2, 2.0), (2.8, 2.4), (2.8, 5.6), (2.2, 6.2)], s * 2 - 1.8, s * 2 + 1.8, PLATE_DARK, bevel=0.4)
    return m


# ---------------------------------------------------------------- escudo e rastreador

SHIELD_AT = np.array((-8.0, -8.0, -8.0))


def bone_shield():
    """A gola, com as pontas da borda, o couro por cima do osso e a cinta de ferro. Centro onde fica o do Minecraft."""
    m = Mesh("bone_shield", density=4.0, seed=23)
    b = m.bone("shield")

    def rim(scale, wave, n=26):
        pts = []
        for k in range(n):
            t = 2 * math.pi * k / n
            up = math.cos(t)
            r = (9.6 if up > 0 else 11.4 + 1.6 * -up) * scale + (wave * (1 if k % 2 == 0 else 0) if up > -0.35 else 0)
            pts.append((r * math.sin(t) * (0.82 if up > 0 else 0.62) + SHIELD_AT[0], r * up + SHIELD_AT[1]))
        return pts

    z = SHIELD_AT[2]

    def hide_marks(q):
        x, y = q.p[..., 0] - SHIELD_AT[0], q.p[..., 1] - SHIELD_AT[1]
        for s in (-1, 1):
            d = np.hypot((x - s * 3.6) / 1.0, (y - 3.4) / 1.6)
            q.c[d < 2.1] = q.c[d < 2.1] * 0.55 + np.array((66, 34, 18))
            q.c[np.abs(d - 2.3) < 0.2] *= 0.7
        q.c[(np.abs(x) < 0.5) & (y > -7)] *= 1.16
        q.c[np.abs(((np.hypot(x, y + 5) * 0.9) % 2.4) - 1.2) < 0.16] *= 0.84

    m.loft(b, [(z + 0.6, rim(0.96, 0.9)), (z + 1.4, rim(1.0, 1.1)), (z + 1.9, rim(0.95, 0.9))], BONE)
    m.loft(b, [(z + 1.9, rim(0.86, 0)), (z + 2.5, rim(0.80, 0)), (z + 3.1, rim(0.52, 0))], Mat((132, 100, 66), wear=24, blotch=18, grain=6),
           decals=[hide_marks])
    for y, w in ((5.4, 6.3), (-4.6, 5.9)):
        m.box(b, (SHIELD_AT[0] - w, SHIELD_AT[1] + y - 0.7, z + 2.2), (SHIELD_AT[0] + w, SHIELD_AT[1] + y + 0.7, z + 3.25), STEEL, bevel=0.2,
              decals=[screws([(SHIELD_AT[0] + k * w * 0.8, SHIELD_AT[1] + y) for k in (-1, 0, 1)], r=0.4, side=BACK)])
    # A alça, do lado de quem segura.
    m.box(b, (-9.0, -11.0, z - 5.0), (-7.0, -5.0, z - 3.6), STRAP, bevel=0.3)
    for y in (-11.4, -5.6):
        m.box(b, (-9.0, y, z - 5.0), (-7.0, y + 1.0, z + 0.8), STEEL, bevel=0.2)
    return m


def motion_tracker():
    """Aparelho de duas mãos: a tela verde virada para quem segura, o cabo e a membrana que sente o ar na frente."""
    m = Mesh("motion_tracker", density=6.0, seed=31)
    b = m.bone("body")
    case = Mat((92, 98, 82), wear=36, blotch=9, grain=4, gloss=18)
    m.prism(b, [(1.2, 0.6), (1.6, 0.0), (1.6, 6.6), (0.9, 7.4), (-3.2, 7.4), (-4.0, 6.4), (-4.0, 1.4), (-3.0, 0.0), (0.8, 0.0)], -3.5, 3.5, case,
            bevel=0.45, decals=[ridges(-3.2, -0.4, 1.2, 5.2, 0.9, side=BOTH, slant=0.3), screws([(0.8, 6.6), (0.8, 0.9)], side=BOTH),
                                fill(-3.0, -0.0, 3.0, 0.0, (0, 0, 0))])
    # Moldura funda em volta do vidro: a tela vai de y = 1,6 a 5,6 e de −2,5 a 2,5.
    glass = Mat((8, 34, 16), grain=2, wear=0, blotch=3, gloss=0)
    m.add(b, [[(-2.5, 1.6, 1.62), (2.5, 1.6, 1.62), (2.5, 5.6, 1.62), (-2.5, 5.6, 1.62)]], (0, 0, 1), glass, (1, 0, 0), (0, -1, 0))
    for lo, hi in (((-3.1, 1.0, 1.4), (3.1, 1.6, 2.1)), ((-3.1, 5.6, 1.4), (3.1, 6.2, 2.3)), ((-3.1, 1.6, 1.4), (-2.5, 5.6, 2.1)),
                   ((2.5, 1.6, 1.4), (3.1, 5.6, 2.1))):
        m.box(b, lo, hi, RUBBER)
    for k, color in enumerate(((255, 86, 50), (246, 186, 60), (90, 235, 120))):
        m.box(b, (-2.4 + k * 1.0, 0.25, 1.5), (-1.8 + k * 1.0, 0.75, 1.9), Mat(color, glow=k == 2))
    m.lathe(b, (2.2, 0.5), [(1.5, 0.42), (2.1, 0.36)], STEEL, sides=8)
    m.box(b, (-1.1, -6.6, -2.2), (1.1, 0.2, 0.4), RUBBER, bevel=0.45, decals=[ridges(-2.0, 0.2, -6.2, -0.6, 0.8, side=BOTH, along=1)])
    m.box(b, (-0.5, -1.7, -3.2), (0.5, -0.4, -2.1), STEEL, bevel=0.2)
    # O prato: anel de aço e a pele esticada.
    m.lathe(b, (0, 4.0), [(-5.2, 3.3), (-4.9, 3.6), (-4.2, 3.6), (-3.9, 2.8)], STEEL, sides=12, caps=(False, False))
    skin = Mat((204, 146, 110), wear=6, blotch=16, grain=4)
    m.lathe(b, (0, 4.0), [(-5.0, 3.25), (-4.95, 3.2)], skin, sides=12, caps=(True, False),
            cap_decals=[lambda q: q.c.__setitem__(np.abs(np.arctan2(q.p[..., 1] - 4.0, q.p[..., 0]) * 12 / (2 * np.pi) % 1 - 0.5) > 0.42,
                                                  (150, 92, 66))])
    m.lathe(b, (0, 4.0), [(-5.7, 0.5), (-4.9, 0.7)], BLACK, sides=8)
    m.lathe(b, (2.6, -1.2), [(7.0, 0.36), (12.0, 0.2)], BLACK, sides=6, axis="y")
    m.box(b, (2.35, 11.8, -1.45), (2.85, 12.4, -0.95), Mat((255, 80, 50), glow=True))
    m.bone("screen", b, pivot=(0, 1.6, 1.62))
    return m


# ---------------------------------------------------------------- isca

def bait(bites, drugged):
    """Carne podre e glândula em cima de folhas; cada bocada tira um pedaço."""
    m = Mesh("bait", density=3.0, seed=41 + bites)
    b = m.bone("bait")
    meat = Mat((126, 40, 38), wear=26, blotch=26, grain=8, gloss=26)
    fat = Mat((206, 176, 150), wear=20, blotch=14, grain=6)
    bruise = Mat((88, 52, 116) if drugged else (142, 58, 70), wear=24, blotch=20, grain=6, gloss=30, glow=False)
    rng = np.random.default_rng(9)
    for k in range(7):
        a = k * 2 * math.pi / 7 + 0.3
        d = np.array((math.cos(a), 0.10, math.sin(a)))
        s = np.array((-math.sin(a), 0, math.cos(a)))
        color = np.array(GREENS[k % 3]) + rng.integers(-8, 9)
        for up in (1, -1):
            c = d * 3.6 + np.array((0, 0.35 + 0.05 * (k % 3), 0))
            m.add(b, [[c - s * 1.7 - d * 3.2, c + s * 1.7 - d * 3.2, c + s * 1.7 + d * 3.2, c - s * 1.7 + d * 3.2]], (0, up, 0),
                  Mat(tuple(color), wear=0, blotch=10, grain=7), s, d, alpha=leaf("leaf"))
    lumps = [((0.2, 0.3), 3.6, 3.7, meat), ((-2.6, 1.6), 2.3, 2.6, bruise), ((2.5, -1.7), 2.4, 3.0, meat), ((1.6, 2.4), 1.8, 2.0, fat)]
    for center, r, tall, mat in lumps[:4 - bites] if bites else lumps:
        m.lathe(b, center, [(0.2, r * 0.8), (tall * 0.35, r), (tall * 0.75, r * 0.78), (tall, r * 0.3)], mat, sides=8, axis="y",
                decals=[lambda q: q.c.__setitem__(np.abs(np.sin(q.p @ np.array((1.7, 2.3, 1.1)))) < 0.10, (206, 176, 150))] if mat is meat else [])
    m.prism(b, [(-3.6, 2.2), (-3.0, 1.6), (3.0, 2.8), (3.7, 2.4), (3.9, 3.4), (3.2, 3.7), (-3.0, 2.5), (-3.6, 3.0)], -0.45, 0.45, BONE, bevel=0.15)
    if drugged:
        for x, y, zz in ((0.8, 3.7, 0.4), (-2.4, 2.6, 1.2), (2.2, 3.0, -1.4)):
            m.box(b, (x - 0.3, y - 0.2, zz - 0.3), (x + 0.3, y + 0.25, zz + 0.3), Mat((190, 110, 255), glow=True))
    return m


# ---------------------------------------------------------------- saída

WORN = {f.__name__: f for f in (foliage_suit, night_goggles, runner_boots, glider, plate_helmet, plate_chest, plate_legs)}
HELD = {f.__name__: f for f in (bone_shield, motion_tracker)}
ICON_TURN = {"foliage_suit": [10, 205, 0], "night_goggles": [14, 212, 0], "runner_boots": [16, 214, 0], "glider": [0, 24, 0],
             "plate_helmet": [12, 214, 0], "plate_chest": [8, 205, 0], "plate_legs": [8, 208, 0], "bone_shield": [0, 14, -12],
             "motion_tracker": [10, 32, -10]}

SHIELD_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [10, 6, -4], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [10, 6, 12], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 180, 5], "translation": [-10, 2, -10], "scale": [1.25, 1.25, 1.25]},
    "firstperson_lefthand": {"rotation": [0, 180, 5], "translation": [10, 0, -10], "scale": [1.25, 1.25, 1.25]},
    "fixed": {"rotation": [0, 180, 0], "translation": [-4.5, 4.5, -5], "scale": [0.55, 0.55, 0.55]},
    "ground": {"rotation": [0, 0, 0], "translation": [2, 4, 2], "scale": [0.25, 0.25, 0.25]}}
BLOCKING = {
    "thirdperson_righthand": {"rotation": [45, 135, 0], "translation": [3.51, 11, -2], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [45, 135, 0], "translation": [13.51, 3, 5], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 180, -5], "translation": [-15, 5, -11], "scale": [1.25, 1.25, 1.25]},
    "firstperson_lefthand": {"rotation": [0, 180, -5], "translation": [5, 5, -11], "scale": [1.25, 1.25, 1.25]}}
TRACKER_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2.5, 1], "scale": [0.55, 0.55, 0.55]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 2.5, 1], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [-6, 10, 0], "translation": [-2.2, 3.6, -1.4], "scale": [0.62, 0.62, 0.62]},
    "firstperson_lefthand": {"rotation": [-6, -10, 0], "translation": [-2.2, 3.6, -1.4], "scale": [0.62, 0.62, 0.62]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, -1, 0], "scale": [0.9, 0.9, 0.9]}}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8")


def icon(name, mesh, tex, glow):
    idle = None
    if name == "glider":
        idle = glider_animations()["fly"]
    if name == "bone_shield":
        return gun_icon(mesh, None, tex, glow, ICON_TURN[name])
    return gun_icon(mesh, idle, tex, glow, ICON_TURN[name])


def export(name):
    """Um item: modelo, textura (com a camada que acende), animações, ícone e o JSON do item."""
    worn = name in WORN
    mesh = (WORN if worn else HELD)[name]()
    tex, glow = mesh.textures()
    folder, suffix = ("gear", "") if worn else ("item", "_3d")
    textures = ASSETS / "textures" / folder
    textures.mkdir(parents=True, exist_ok=True)
    tex.save(textures / f"{name}{suffix}.png")
    mask = textures / f"{name}{suffix}_glowmask.png"
    mask.unlink(missing_ok=True)
    if glow.getchannel("A").getbbox():  # máscara sem nenhum pixel derruba o jogo ao vestir (GeckoLib)
        glow.save(mask)
    write_json(ASSETS / "geo" / folder / f"{name}.geo.json", mesh.geometry())
    animations = glider_animations() if name == "glider" else {}
    write_json(ASSETS / "animations" / folder / f"{name}.animation.json", {"format_version": "1.8.0", "animations": {
        f"animation.{name}.{key}": a.export() for key, a in animations.items()}})
    icon(name, mesh, tex, glow).save(ASSETS / "textures" / "item" / f"{name}.png")
    models = ASSETS / "models" / "item"
    flat = {"loader": "forge:item_layers", "textures": {"layer0": f"iceagesurvival:item/{name}", "particle": f"iceagesurvival:item/{name}"}}
    if worn:
        write_json(models / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"iceagesurvival:item/{name}"}})
    else:
        def held(display):
            return {"loader": "forge:separate_transforms", "gui_light": "front",
                    "textures": {"particle": f"iceagesurvival:item/{name}"},
                    "base": {"parent": "builtin/entity", "display": display}, "perspectives": {"gui": flat}}
        if name == "bone_shield":
            write_json(models / f"{name}.json", {**held(SHIELD_DISPLAY), "overrides": [
                {"predicate": {"minecraft:blocking": 1}, "model": "iceagesurvival:item/bone_shield_blocking"}]})
            write_json(models / f"{name}_blocking.json", held({**SHIELD_DISPLAY, **BLOCKING}))
        else:
            write_json(models / f"{name}.json", held(TRACKER_DISPLAY))
    return f"{name}: {sum(len(i.polys) for b in mesh.islands.values() for i in b)} faces, textura {tex.size}"


def export_bait():
    models, variants = ASSETS / "models" / "block", {}
    for drugged in (False, True):
        for bites in range(3):
            name = f"bait_{bites}" + ("_drugged" if drugged else "")
            mesh = bait(bites, drugged)
            tex, _ = mesh.textures()
            tex.save(ASSETS / "textures" / "block" / f"{name}.png")
            (models / f"{name}.obj").write_text(obj(mesh, "bait", 0), encoding="utf-8")
            write_json(models / f"{name}.json", {
                "loader": "forge:obj", "model": f"iceagesurvival:models/block/{name}.obj", "flip_v": True, "automatic_culling": False,
                "ambientocclusion": False, "render_type": "minecraft:cutout",
                "textures": {"skin": f"iceagesurvival:block/{name}", "particle": f"iceagesurvival:block/{name}"}})
            variants[f"bitten={bites},drugged={str(drugged).lower()}"] = [
                {"model": f"iceagesurvival:block/{name}", **({"y": y} if y else {})} for y in (0, 90, 180, 270)]
    (models / "field_terminal.mtl").write_text(MTL, encoding="utf-8")
    write_json(ASSETS / "blockstates" / "bait.json", {"variants": variants})
    whole = bait(0, False)
    gun_icon(whole, None, *whole.textures(), [34, 30, 0]).save(ASSETS / "textures" / "item" / "bait.png")
    write_json(ASSETS / "models" / "item" / "bait.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "iceagesurvival:item/bait"}})
    write_json(DATA / "loot_tables" / "blocks" / "bait.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}, {
            "condition": "minecraft:block_state_property", "block": "iceagesurvival:bait", "properties": {"bitten": "0", "drugged": "false"}}],
        "entries": [{"type": "minecraft:item", "name": "iceagesurvival:bait"}]}]})
    return "isca: 6 estados"


# ---------------------------------------------------------------- prévia

def mannequin():
    m = Mesh("mannequin", density=2.0)
    skin, cloth, trousers = Mat((176, 134, 104)), Mat((92, 104, 110)), Mat((64, 66, 78))
    for bone, lo, hi, mat in (("h", (-4, 24, -4), (4, 32, 4), skin), ("b", (-4, 12, -2), (4, 24, 2), cloth),
                              ("ra", (4, 12, -2), (8, 24, 2), skin), ("la", (-8, 12, -2), (-4, 24, 2), skin),
                              ("rl", (0, 0, -2), (4, 12, 2), trousers), ("ll", (-4, 0, -2), (0, 12, 2), trousers)):
        m.bone(bone)
        m.box(bone, lo, hi, mat)
    return m


def picture(quads, tex, glow, size, yaw, pitch):
    turn = gi.rx(math.radians(pitch)) @ gi.ry(math.radians(yaw))
    pts = np.vstack([q[0] for q in quads])
    cam = np.array([gi.apply4(turn, p) for p in pts])
    lo, hi = cam.min(axis=0), cam.max(axis=0)
    scale = 0.92 * min(size[0] / (hi[0] - lo[0]), size[1] / (hi[1] - lo[1]))
    return gi.rasterize(quads, tex, glow, lambda p: gi.apply4(turn, p),
                        gi.orthographic(*size, scale, ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)), size, background=(92, 100, 96),
                        supersample=2, ambient=0.6).convert("RGB")


def preview(job):
    name, folder = job
    size = (330, 460)
    if name in WORN:
        mesh = WORN[name]()
        tex, glow = mesh.textures()
        doll = mannequin()
        skin, _ = doll.textures()
        anims = glider_animations() if name == "glider" else {}
        shots = [(None, 0, 205, 10), (None, 0, 25, 10)]
        if anims:
            shots = [(anims["folded"], 0, 25, 8), (anims["fly"], 0.6, 25, 8)]
        sheet = Image.new("RGB", (size[0] * 2, size[1]))
        for k, (anim, t, yaw, pitch) in enumerate(shots):
            quads, atlas, lit = together(mesh.posed(anim, t), tex, glow, doll.posed(), skin)
            sheet.paste(picture(quads, atlas, lit, size, yaw, pitch), (size[0] * k, 0))
    else:
        mesh = HELD[name]() if name in HELD else bait(0, name == "bait_drugged")
        tex, glow = mesh.textures()
        sheet = Image.new("RGB", (size[0] * 2, size[1]))
        for k, (yaw, pitch) in enumerate(((20, 20), (205, 14))):
            sheet.paste(picture(mesh.posed(), tex, glow, size, yaw, pitch), (size[0] * k, 0))
    sheet.save(Path(folder) / f"{name}.png")
    return name


def main():
    names = [*WORN, *HELD]
    with ProcessPoolExecutor(3) as pool:
        if len(sys.argv) > 2 and sys.argv[1] == "--preview":
            Path(sys.argv[2]).mkdir(parents=True, exist_ok=True)
            chosen = sys.argv[3].split(",") if len(sys.argv) > 3 else [*names, "bait", "bait_drugged"]
            print(*pool.map(preview, [(n, sys.argv[2]) for n in chosen]))
            return
        for report in pool.map(export, names):
            print(report)
    print(export_bait())


if __name__ == "__main__":
    main()
