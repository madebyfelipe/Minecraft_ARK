#!/usr/bin/env python3
"""Velociraptor autoral: geometria, pele e animações. 32 unidades = 1 bloco (creature_models/velociraptor.json usa 0.5).

    python3 tools/creatures/velociraptor.py             grava os arquivos do jogo
    python3 tools/creatures/velociraptor.py --previa D  só a prévia, na pasta D
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import rig as kit
from rig import Rig, noise, hash_noise

NAME = "velociraptor"
TEXTURE_WIDTH = 256

# Perna: comprimentos e o giro de cada segmento em repouso, medido da vertical (positivo = para a frente).
THIGH, SHIN, METATARSUS, SOLE = 14.0, 15.5, 11.5, 1.8
REST = (34.0, -40.0, 14.0)
HIP = (4.6, 0.0, 4.0)
HIP_HEIGHT = SOLE + sum(length * math.cos(math.radians(angle))
                        for length, angle in zip((THIGH, SHIN, METATARSUS), REST))


def build():
    r = Rig(NAME)
    hip = HIP_HEIGHT
    spine = hip + 1.0  # eixo do tronco esticado
    r.bone("root", None, (0, 0, 0))
    r.bone("body", "root", (0, hip, 4))

    # Quadril: estreito em cima, com a crista das vértebras.
    r.barrel("body", "body", -4, 12, spine, 10.4, 12.5)
    r.box("body", "body", (0, spine - 5.6, 5.5), (5.6, 5.0, 9.0), (-14, 0, 0))
    r.box("body", "body", (0, spine + 6.0, 4.5), (3.0, 1.6, 15.0))

    # Tronco: peito fundo, ventre recolhido.
    r.bone("torso", "body", (0, spine, -3), (7, 0, 0))
    r.barrel("torso", "body", -12.5, -2, spine - 0.4, 10.6, 12.6)
    r.barrel("torso", "body", -21, -11.5, spine - 1.2, 9.8, 12.8, slope=-4)
    r.box("torso", "body", (0, spine - 6.6, -9.5), (6.4, 3.6, 15.0), (-7, 0, 0))
    r.box("torso", "body", (0, spine - 3.4, -20.6), (7.0, 8.0, 5.0), (-16, 0, 0))
    r.box("torso", "body", (0, spine + 5.7, -10.5), (3.2, 1.8, 18.0), (-2, 0, 0))
    for side in (1, -1):
        r.box("torso", "body", (side * 4.4, spine - 1.6, -17.0), (3.0, 8.4, 7.0), (12, 0, side * 6))

    # Pescoço em S: sobe e volta para a frente.
    r.bone("neck1", "torso", (0, spine + 1.0, -20), (40, 0, 0))
    r.barrel("neck1", "neck", -31, -19, spine + 0.6, 7.4, 9.6)
    r.box("neck1", "neck", (0, spine - 3.0, -24.0), (4.8, 3.6, 11.0), (9, 0, 0))
    r.bone("neck2", "neck1", (0, spine + 1.0, -30), (14, 0, 0))
    r.barrel("neck2", "neck", -40, -29, spine + 0.9, 6.0, 8.0)
    r.box("neck2", "neck", (0, spine + 5.0, -33), (2.2, 1.4, 11.0))

    # Cabeça: o osso "head" segue o olhar (o jogo escreve nele); "skull" é o das animações.
    neck_end = -39.0
    r.bone("head", "neck2", (0, spine + 1.4, neck_end), (-64, 0, 0))
    r.bone("skull", "head", (0, spine + 1.4, neck_end))
    hy, hz = spine + 1.9, neck_end
    r.barrel("skull", "head", hz - 6.6, hz + 1.8, hy + 0.2, 7.2, 7.8)              # crânio
    r.box("skull", "head", (0, hy + 0.6, hz - 9.2), (6.0, 5.6, 6.4), (-5, 0, 0))    # à frente dos olhos
    r.box("skull", "snout", (0, hy + 0.1, hz - 14.0), (4.8, 4.6, 7.4), (-7, 0, 0))  # focinho
    r.box("skull", "snout", (0, hy + 1.6, hz - 13.2), (3.0, 3.0, 9.0), (-9, 0, 0))
    r.box("skull", "snout", (0, hy - 0.5, hz - 18.0), (3.8, 3.8, 2.6), (-7, 0, 0))
    r.box("skull", "nostril", (0, hy + 1.2, hz - 17.6), (3.2, 1.2, 2.0), (-7, 0, 0))
    for side in (1, -1):
        r.box("skull", "brow", (side * 3.1, hy + 3.0, hz - 6.8), (2.0, 1.7, 6.8), (-9, side * 7, side * -16))
        r.box("skull", "eye", (side * 3.05, hy + 1.5, hz - 6.8), (1.4, 2.0, 2.4), (0, side * 6, 0))
        r.box("skull", "head", (side * 3.1, hy - 1.6, hz - 2.6), (1.8, 4.4, 5.0), (6, 0, 0))   # músculo da mandíbula
        r.box("skull", "teeth", (side * 1.95, hy - 2.7, hz - 13.6), (0.02, 1.9, 9.6), (-7, side * 5, 0))
    r.box("skull", "teeth", (0, hy - 3.3, hz - 19.0), (3.2, 1.8, 0.02))
    r.box("skull", "mouth", (0, hy - 2.0, hz - 11.0), (4.2, 0.6, 14.0), (-6, 0, 0))

    r.bone("jaw", "skull", (0, hy - 1.8, hz - 2.4), (-3, 0, 0))
    r.box("jaw", "jaw", (0, hy - 3.6, hz - 5.6), (5.4, 2.4, 7.4), (-4, 0, 0))
    r.box("jaw", "jaw", (0, hy - 3.9, hz - 12.6), (3.8, 1.9, 9.0), (-5, 0, 0))
    r.box("jaw", "jaw", (0, hy - 4.0, hz - 17.0), (2.9, 1.7, 1.8), (-9, 0, 0))
    r.box("jaw", "mouth", (0, hy - 2.7, hz - 10.4), (3.2, 0.5, 11.0), (-5, 0, 0))
    r.box("jaw", "tongue", (0, hy - 2.4, hz - 9.0), (2.0, 0.6, 8.4), (-7, 0, 0))
    for side in (1, -1):
        r.box("jaw", "teeth_low", (side * 1.55, hy - 2.4, hz - 13.0), (0.02, 1.5, 7.6), (-5, side * 4, 0))

    # Cauda: grossa na base, rígida e comprida, com uma curva leve.
    segments = [(10.6, 9.0, 10.6, -6), (11, 7.4, 8.6, 3), (11, 5.8, 6.6, 3), (11, 4.3, 4.8, 3), (11, 3.0, 3.4, 2),
                (10, 1.9, 2.1, 2)]
    z, parent = 11.0, "body"
    for i, (length, width, height, bend) in enumerate(segments, 1):
        name = f"tail{i}"
        y = spine + 0.2 + i * 0.12
        r.bone(name, parent, (0, y, z), (bend, 0, 0))
        r.barrel(name, "tail", z - 1.2, z + length + 0.6, y, width, height, 3 if i < 4 else 2)
        if i < 5:
            r.box(name, "tail", (0, y + height / 2 + 0.2, z + length / 2), (max(1.2, 3.0 - i * 0.4), 1.0, length + 0.6))
        z += length
        parent = name

    # Braço dobrado junto ao peito, mão com três garras.
    r.bone("arm_r", "torso", (4.6, spine - 4.0, -18.5), (-24, 0, 8))
    r.box("arm_r", "arm", (4.9, spine - 7.6, -18.5), (2.9, 8.8, 3.6))
    r.bone("forearm_r", "arm_r", (4.9, spine - 11.4, -18.5), (82, 0, 0))
    r.box("forearm_r", "arm", (4.9, spine - 14.6, -18.4), (2.3, 7.6, 2.7))
    r.bone("hand_r", "forearm_r", (4.9, spine - 18.0, -18.4), (-46, 0, 0))
    r.box("hand_r", "arm", (4.9, spine - 19.4, -18.4), (2.3, 3.0, 2.3))
    for i, (dx, dz, length, spread) in enumerate(((-0.9, -0.7, 3.4, -10), (0.1, 0.0, 5.0, 0), (0.9, 0.8, 4.2, 10))):
        fx, fz, top = 4.9 + dx, -18.4 + dz, spine - 20.6
        finger = f"finger{i + 1}_r"
        r.bone(finger, "hand_r", (fx, top, fz), (0, 0, spread))
        r.box(finger, "arm", (fx, top - length / 2, fz), (1.0, length, 1.1))
        r.box(finger, "claw", (fx, top - length - 0.9, fz + 0.35), (0.6, 2.4, 1.0), (-24, 0, 0))

    # Perna: coxa musculosa, canela em gota, metatarso fino, dois dedos no chão e a garra em foice erguida.
    x, z0 = HIP[0], HIP[2]
    r.bone("thigh_r", "body", (x, hip, z0), (REST[0], 0, 0))
    # A massa da coxa acompanha o tronco (gira menos que o osso), para se fundir ao quadril.
    r.box("thigh_r", "leg", (x - 0.3, hip - 1.6, z0 + 0.8), (5.0, 9.4, 13.0), (-30, 0, 0))
    r.box("thigh_r", "leg", (x + 0.2, hip - 3.0, z0 + 0.4), (5.8, 10.6, 10.2), (-20, 0, 0))
    r.box("thigh_r", "leg", (x + 0.4, hip - 4.0, z0 + 0.2), (6.4, 8.6, 7.4), (-10, 0, 0))
    r.box("thigh_r", "leg", (x, hip - 9.6, z0 + 0.1), (4.9, 9.2, 7.2), (3, 0, 0))
    knee = hip - THIGH
    r.bone("shin_r", "thigh_r", (x, knee, z0), (REST[1] - REST[0], 0, 0))
    r.box("shin_r", "leg", (x, knee - 0.2, z0 - 0.4), (4.0, 4.4, 5.4))
    r.box("shin_r", "leg", (x, knee - 4.6, z0 + 1.0), (4.2, 8.4, 5.6), (-5, 0, 0))
    r.box("shin_r", "leg", (x, knee - 11.0, z0 + 0.2), (2.9, 9.4, 3.4))
    ankle = knee - SHIN
    r.bone("metatarsus_r", "shin_r", (x, ankle, z0), (REST[2] - REST[1], 0, 0))
    r.box("metatarsus_r", "foot", (x, ankle - 0.1, z0 + 0.5), (3.1, 3.4, 3.8))
    r.box("metatarsus_r", "foot", (x, ankle - 6.4, z0), (2.5, 11.2, 2.7))
    toes = ankle - METATARSUS
    r.bone("foot_r", "metatarsus_r", (x, toes, z0), (-REST[2], 0, 0))
    r.box("foot_r", "foot", (x, toes - 0.5, z0 - 0.6), (3.6, 2.4, 3.6))
    for dx, length, turn in ((-0.75, 7.6, 7), (1.25, 6.8, -11)):
        cx = x + dx
        pivot = (cx, toes, z0 - 1)
        r.box("foot_r", "foot", (cx, toes - 0.8, z0 - 1 - length / 2), (1.7, 2.0, length), (0, turn, 0), pivot)
        r.box("foot_r", "claw", (cx, toes - 1.0, z0 - 1 - length - 1.0), (1.0, 1.4, 2.6), (-2, turn, 0), pivot)
    inner = x - 2.0
    r.bone("sickle_r", "foot_r", (inner, toes + 0.2, z0 - 1.0), (0, 0, 0))
    r.box("sickle_r", "foot", (inner, toes + 1.2, z0 - 2.4), (1.3, 1.8, 3.8), (38, 0, 0))
    r.box("sickle_r", "claw", (inner, toes + 3.0, z0 - 4.6), (1.0, 2.0, 3.2), (24, 0, 0))
    r.box("sickle_r", "claw", (inner, toes + 2.6, z0 - 6.5), (0.8, 1.6, 2.6), (-22, 0, 0))
    r.box("sickle_r", "claw", (inner, toes + 1.2, z0 - 7.6), (0.6, 2.4, 1.1), (-14, 0, 0))
    r.mirror("_r", "_l")
    return r


# ---- Pele ----

BACK = np.array([44, 52, 40.0])
FLANK = np.array([104, 108, 66.0])
LOWER = np.array([164, 146, 96.0])
BELLY = np.array([206, 190, 150.0])
STRIPE = np.array([26, 28, 24.0])
RUST = np.array([136, 58, 32.0])
FOOT = np.array([66, 62, 48.0])
CLAW = np.array([38, 34, 32.0])


def smooth(low, high, value):
    t = np.clip((value - low) / (high - low), 0, 1)
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    return a + (b - a) * np.asarray(t)[:, None]


def paint(r):
    height = r.pack(TEXTURE_WIDTH)
    texture_height = 2 ** math.ceil(math.log2(height))
    rows = r.texels()
    part = np.array([row[2].part for row in rows])
    bone = np.array([row[3] for row in rows])
    face = np.array([row[4] for row in rows])
    s, t = np.array([row[5] for row in rows]), np.array([row[6] for row in rows])
    flat = np.array([row[7] for row in rows])       # posição no corpo esticado
    world = np.array([row[8] for row in rows])
    normal = np.array([row[9] for row in rows])
    flat_normal = np.array([row[10] for row in rows])
    x, y, z = flat.T
    spine = HIP_HEIGHT + 1.0

    # Do dorso (1) ao ventre (0): altura dentro da seção do corpo, mais para onde a face aponta.
    half = np.interp(z, [-60, -40, -30, -20, -4, 12, 24, 40, 56, 76], [4, 4, 5, 6.4, 6.3, 6.2, 4.6, 2.8, 1.7, 1.0])
    dorsal = np.clip(0.5 + 0.5 * (y - spine) / half, 0, 1) * 0.72 + (flat_normal[:, 1] * 0.5 + 0.5) * 0.28
    limb = np.isin(part, ["arm", "foot", "claw"]) | (part == "leg")
    outward = np.abs(x)
    # Membros: claros por dentro e embaixo; a coxa escurece para cima até a cor do quadril.
    dorsal = np.where(limb, np.clip(0.50 + (y - (HIP_HEIGHT - 8)) * 0.022
                                    + 0.12 * np.sign(x) * flat_normal[:, 0], 0, 1), dorsal)

    warp = (noise(flat, 5.0, 1) - 0.5) * 0.24
    d = dorsal + warp * 0.7
    color = mix(np.broadcast_to(BELLY, (len(rows), 3)), LOWER, smooth(0.10, 0.30, d))
    color = mix(color, FLANK, smooth(0.28, 0.52, d))
    color = mix(color, BACK, smooth(0.56, 0.86, d))

    # Listras: transversais, que afinam descendo o flanco; na cauda viram anéis.
    phase = z / 7.2 + (noise(flat, 7.0, 2) - 0.5) * 1.1 + (y - spine) * 0.035 * np.where(z < 0, -1, 1)
    band = np.abs((phase % 1.0) - 0.5) * 2
    reach = smooth(0.30, 0.62, d)
    tail = smooth(20, 50, z)
    stripe = smooth(0.50, 0.70, band + (reach - 1) * 0.34 + tail * 0.10) * np.maximum(reach, tail * 0.85)
    leg_phase = y / 5.4 + (noise(flat, 5.0, 4) - 0.5) * 0.9
    leg_band = smooth(0.58, 0.76, np.abs((leg_phase % 1.0) - 0.5) * 2) * np.where(np.sign(x) * flat_normal[:, 0] > -0.5, 0.75, 0.2)
    stripe = np.where(np.isin(part, ["leg", "arm"]), leg_band, stripe)
    stripe = np.where(np.isin(part, ["body", "neck", "tail", "leg", "arm"]), stripe, 0)
    color = mix(color, STRIPE, stripe * 0.82)

    # Ferrugem no flanco, entre as listras: a cor de exibição.
    glow = smooth(0.30, 0.44, d) * (1 - smooth(0.52, 0.68, d)) * (1 - stripe)
    glow = glow * np.where(np.isin(part, ["body", "neck"]), 0.55, 0.0) * smooth(0.35, 0.65, noise(flat, 6.0, 6))
    color = mix(color, RUST, glow)

    # Cabeça: máscara escura do olho ao focinho, ferrugem atrás do olho, lábio claro.
    head = np.isin(part, ["head", "snout", "brow", "nostril"])
    hy, hz = spine + 1.9, -39.0
    up = (y - hy) / 4.0
    mask = smooth(-0.15, 0.55, up + (noise(flat, 3.0, 8) - 0.5) * 0.5)
    face_color = mix(np.broadcast_to(np.array([150, 134, 88.0]), (len(rows), 3)), np.array([66, 72, 48.0]), mask)
    face_color = mix(face_color, np.array([34, 38, 30.0]), smooth(0.45, 0.95, up))
    behind_eye = smooth(hz - 7.5, hz - 4.0, z) * (1 - smooth(hz + 0.5, hz + 3, z)) * smooth(-0.5, -0.1, up) * (1 - smooth(0.4, 0.8, up))
    face_color = mix(face_color, RUST * 1.05, behind_eye * 0.8)
    socket = np.exp(-((z - (hz - 6.8)) ** 2 / 5.0 + (y - (hy + 1.5)) ** 2 / 4.0))
    face_color = mix(face_color, np.array([20, 20, 18.0]), np.clip(socket * 1.15, 0, 1) * (outward > 1.6))
    snout_bands = smooth(0.55, 0.8, np.abs(((z / 4.2) % 1.0) - 0.5) * 2) * smooth(0.1, 0.5, up) * (z < hz - 10)
    face_color = mix(face_color, STRIPE, snout_bands * 0.6)
    color = np.where(head[:, None], face_color, color)
    jaw_color = mix(np.broadcast_to(np.array([190, 172, 130.0]), (len(rows), 3)), np.array([110, 100, 66.0]),
                    smooth(hy - 4.4, hy - 2.8, y + (noise(flat, 3, 9) - 0.5)))
    color = np.where((part == "jaw")[:, None], jaw_color, color)
    nostril = (part == "nostril") & np.isin(face, ["east", "west"]) & (np.abs(s - 0.5) < 0.35)
    color[nostril] = (14, 12, 10)

    # Pés com escudos, garras de chifre.
    foot = part == "foot"
    color = np.where(foot[:, None], mix(np.broadcast_to(FOOT, (len(rows), 3)), np.array([118, 110, 78.0]),
                                        smooth(0.55, 0.9, noise(flat, 2.4, 11))), color)
    scute = foot & ((np.floor(np.where(np.isin(bone, ["foot_r", "foot_l"]), z, y)) % 2) == 0)
    color[scute] *= 0.80
    claw = part == "claw"
    color = np.where(claw[:, None], CLAW * (0.8 + 0.7 * np.clip(normal[:, 1:2] * 0.5 + 0.5, 0, 1)), color)

    # Escamas: grão fino em toda a pele, fileiras maiores no dorso.
    cell = np.floor(flat * np.array([1.0, 1.0, 1.0])).astype(np.int64)
    grain = hash_noise(cell[:, 0], cell[:, 1], cell[:, 2], 21)
    skin = ~np.isin(part, ["eye", "teeth", "teeth_low", "mouth", "tongue", "claw"])
    color = np.where(skin[:, None], color * (0.90 + 0.20 * grain)[:, None], color)
    bumps = (hash_noise(cell[:, 0] // 2, cell[:, 1] // 2, cell[:, 2] // 2, 22) > 0.80) & (dorsal > 0.55) & skin & ~foot
    color[bumps] = color[bumps] * 1.16 + 5

    # Oclusão: vãos entre as peças, ventre e o lado de dentro das pernas escurecem.
    sky = kit.ambient_occlusion(r, world, normal)
    shade = 0.50 + 0.56 * np.clip(sky * 1.12, 0, 1)
    color = color * shade[:, None]

    alpha = np.full(len(rows), 255.0)
    # Boca, língua, dentes e olho não levam a pintura do corpo.
    color[part == "mouth"] = (92, 34, 36)
    color[part == "tongue"] = (150, 70, 70)
    lines = {"teeth": 1.9, "teeth_low": 1.5}
    for key in lines:
        tooth = part == key
        along = np.where(np.isin(face, ["east", "west"]), z, x)
        position = (along / 1.0) % 2.0
        pointed = t if key == "teeth" else 1 - t
        visible = (position < 1.0) | (pointed < 0.45)
        visible &= np.isin(face, ["east", "west", "north", "south"])
        color[tooth] = mix(np.broadcast_to(np.array([226, 214, 178.0]), (len(rows), 3)), np.array([150, 120, 78.0]),
                           1 - pointed)[tooth]
        alpha[tooth & ~visible] = 0
    eye = part == "eye"
    color[eye] = (24, 20, 14)
    iris = eye & np.isin(face, ["east", "west"])
    color[iris] = (224, 158, 34)
    color[iris & (t < 0.34)] = (122, 74, 18)
    pupil = iris & (np.abs(s - 0.5) < 0.2)
    color[pupil] = (10, 8, 6)

    image = np.zeros((texture_height, TEXTURE_WIDTH, 4), np.uint8)
    for row, c, a in zip(rows, np.clip(color, 0, 255), alpha):
        image[row[1], row[0]] = (*c.astype(int), int(a))
    return Image.fromarray(image), texture_height


if __name__ == "__main__":
    from velociraptor_anim import clips
    model = build()
    picture, tall = paint(model)
    cubes = sum(len(b.cubes) for b in model.bones.values())
    print(f"{len(model.bones)} ossos, {cubes} cubos, textura {TEXTURE_WIDTH}x{tall}, quadril a {HIP_HEIGHT:.1f}")
    if "--previa" in sys.argv:
        from preview import sheet
        sheet(model, picture, clips(), Path(sys.argv[sys.argv.index("--previa") + 1]))
    else:
        kit.save(model, picture, clips(), TEXTURE_WIDTH, tall)
