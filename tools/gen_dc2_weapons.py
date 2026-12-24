#!/usr/bin/env python3
"""Gera a arte das armas de fogo no estilo do Dino Crisis 2 (D58): malha GeckoLib (`poly_mesh`), textura, glowmask e
animações de tiro e recarga, o modelo de item com as transformações de exibição e os ícones das munições.

O desenho de cada arma está em `guns.py`; as formas e a pintura, em `gunkit.py`. Aqui ficam a posição na tela, a prévia
e a escrita dos arquivos: `geo/item/<arma>.geo.json`, `textures/item/<arma>_3d.png` (+ `_glowmask`),
`animations/item/<arma>.animation.json` (`idle`, `fire`, `reload`; na escopeta, `reload_open`, `reload_shell` e
`reload_close`) e `models/item/<arma>.json`; os ícones 16x16 das munições em `textures/item/` com os modelos
`item/generated`; as partículas dos estojos e a imagem da luneta (`textures/gui/scope.png`).

Prévia (não vai para o jar): `python3 tools/gen_dc2_weapons.py --preview <pasta> [arma...]`.
Rodar de novo SOBRESCREVE edições feitas à mão.
"""

import math
import sys
from multiprocessing import Pool
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
import geckoitem as gi  # noqa: E402
import guns  # noqa: E402
from geckoitem import Material, Model  # noqa: E402

# ---------------------------------------------------------------- exibição

# Onde a mão da primeira pessoa fica no espaço da câmera (o vanilla, sem balanço), em px.
FP_HAND = (0.56 * 16, -0.52 * 16, -0.72 * 16)
# Terceira pessoa: a origem da exibição fica na face de cima da mão (o braço erguido na mira) e na ponta dela; o ponto
# da empunhadura desce 0,6 px para dentro do punho e recua 1,8 px, e o resto da arma fica por cima da mão.
TP_FIST = (0.0, -0.6, 1.8)
# Tamanho do braço na primeira pessoa, em relação ao do jogador (igual ao de FirearmRenderer).
ARM_SCALE = 0.72
# Mirando, a que distância do olho fica o osso `sight` (igual ao de FirearmClientExtensions).
SIGHT_DISTANCE = 0.36


def bounds(model):
    """A caixa do modelo em repouso (px), sem o clarão e o cartucho da recarga, que ficam escondidos."""
    if not model.tex_w:
        model.pack()
    pts = np.vstack([q[0] for q in model.posed(hidden=("flash", "shell", "silencer"))]) * 16 - np.array([0, 0.16, 0])
    return pts.min(axis=0), pts.max(axis=0)


def centered(model, rotation, scale):
    lo, hi = bounds(model)
    return gi.anchored(rotation, scale, (lo + hi) / 2, (0, 0, 0))


def display(model, cfg):
    """As transformações de exibição: primeira e terceira pessoa ancoradas na empunhadura; GUI, chão, moldura e
    cabeça centradas na caixa do modelo."""
    grip = cfg["grip"]
    fp_rot, fp_scale = cfg["fp_rotation"], cfg["fp_scale"]
    fp_target = [cfg["fp_at"][i] - FP_HAND[i] for i in range(3)]
    tp_rot, tp_scale = cfg.get("tp_rotation", [0, 0, 0]), cfg["tp_scale"]
    gui_rot, gui_scale = cfg.get("gui_rotation", [0, -90, 0]), cfg["gui_scale"]
    d = {
        "firstperson_righthand": {"rotation": fp_rot, "translation": gi.anchored(fp_rot, fp_scale, grip, fp_target),
                                  "scale": [fp_scale] * 3},
        "thirdperson_righthand": {"rotation": tp_rot, "translation": gi.anchored(tp_rot, tp_scale, grip, TP_FIST),
                                  "scale": [tp_scale] * 3},
        "gui": {"rotation": gui_rot, "translation": centered(model, gui_rot, gui_scale), "scale": [gui_scale] * 3},
        "ground": {"rotation": [0, 0, 0], "translation": centered(model, [0, 0, 0], cfg["ground_scale"]),
                   "scale": [cfg["ground_scale"]] * 3},
        "fixed": {"rotation": gui_rot, "translation": centered(model, gui_rot, gui_scale * 1.1),
                  "scale": [round(gui_scale * 1.1, 3)] * 3},
        "head": {"rotation": [0, 0, 0], "translation": centered(model, [0, 0, 0], 0.8), "scale": [0.8] * 3},
    }
    # No chão o ItemEntityRenderer ergue o ponto de apoio 0,25 bloco e o balanço vai até 0,2: desce até o pé tocar.
    lo, hi = bounds(model)
    d["ground"]["translation"][1] -= (hi[1] - lo[1]) / 2 * cfg["ground_scale"] - 1.0
    d["head"]["translation"][1] += 14
    for entry in d.values():
        entry["translation"] = [round(v, 2) for v in entry["translation"]]
    return d


def item_model(name, display_entries):
    # 3D na mão, no chão e na moldura; no inventário, o ícone: ali a arma de metal escuro sumia no fundo escuro.
    return {
        "parent": "forge:item/default",
        "loader": "forge:separate_transforms",
        "gui_light": "front",
        "textures": {"particle": f"iceagesurvival:item/{name}_3d"},
        "base": {"parent": "builtin/entity", "gui_light": "side",
                 "textures": {"particle": f"iceagesurvival:item/{name}_3d"}, "display": display_entries},
        "perspectives": {"gui": {"parent": "minecraft:item/generated",
                                 "textures": {"layer0": f"iceagesurvival:item/{name}"}}},
    }


def gun_icon(model, idle, tex, glow, rotation, size=32, big=6):
    """O ícone 32x32 do inventário: a própria arma, clareada, com um fio claro em volta."""
    n = (size - 2) * big
    quads = model.posed(idle, 0, hidden=("flash", "shell", "silencer"))
    R = gi.rx(math.radians(rotation[0])) @ gi.ry(math.radians(rotation[1])) @ gi.rz(math.radians(rotation[2]))
    cam = np.array([gi.apply4(R, p) for q in quads for p in q[0]])
    lo, hi = cam.min(axis=0), cam.max(axis=0)
    scale, mid = n / max(hi[0] - lo[0], hi[1] - lo[1]), ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
    # Sobre preto e sobre branco: a diferença entre os dois é a transparência.
    dark, light = (np.asarray(gi.rasterize(quads, tex, glow, lambda p: gi.apply4(R, p), gi.orthographic(n, n, scale, mid),
                                           (n, n), background=(b, b, b), supersample=1, ambient=0.75).convert("RGB"), float)
                   for b in (0, 255))
    solid = (light - dark).max(axis=2) < 128
    cells = solid.reshape(size - 2, big, size - 2, big)
    cover = cells.mean(axis=(1, 3))
    color = (dark * solid[..., None]).reshape(size - 2, big, size - 2, big, 3).sum(axis=(1, 3)) \
        / np.maximum(cells.sum(axis=(1, 3)), 1)[..., None]
    color = 255 * np.clip(color / 255, 0, 1) ** 0.62
    color = np.clip((color - 110) * 1.35 + 116, 0, 255)
    out = np.zeros((size, size, 4), np.uint8)
    body = np.pad(cover > 0.34, 1)
    out[1:-1, 1:-1, :3] = np.clip(color, 0, 255)
    out[..., 3] = body * 255
    near = np.zeros_like(body)
    for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        near |= np.roll(body, (dy, dx), (0, 1))
    out[near & ~body] = (126, 146, 142, 255)
    return Image.fromarray(out, "RGBA")


GUNS = {
    "handgun": {"grip": (0, 0.4, 2.8), "fp_rotation": [0, 5, 0], "fp_scale": 1.05, "fp_at": (6.4, -7.6, -15.0),
                "tp_scale": 0.5, "gui_scale": 0.9, "icon_rotation": [0, -90, 0], "ground_scale": 0.5},
    "shotgun": {"grip": (0, 1.2, 6.0), "fp_rotation": [1, 7, 0], "fp_scale": 0.9, "fp_at": (6.8, -8.8, -13.0),
                "tp_scale": 0.5, "gui_scale": 0.6, "gui_rotation": [90, -65, 90], "ground_scale": 0.45},
    "submachine_gun": {"grip": (0, 1.2, 3.8), "fp_rotation": [1, 6, 0], "fp_scale": 1.0, "fp_at": (6.6, -8.6, -13.6),
                       "tp_scale": 0.5, "gui_scale": 0.68, "icon_rotation": [90, -70, 90], "ground_scale": 0.5},
    "heavy_machine_gun": {"grip": (0, 0.6, 8.0), "fp_rotation": [1, 7, 0], "fp_scale": 0.76, "fp_at": (7.2, -9.2, -12.4),
                          "tp_scale": 0.5, "gui_scale": 0.5, "gui_rotation": [90, -65, 90], "ground_scale": 0.4},
    "solid_cannon": {"grip": (0, -0.8, 6.9), "fp_rotation": [1, 7, 0], "fp_scale": 0.76, "fp_at": (7.4, -10.0, -12.4),
                     "tp_scale": 0.5, "gui_scale": 0.52, "gui_rotation": [90, -70, 90], "ground_scale": 0.42},
    "anti_tank_rifle": {"grip": (0, 1.4, 7.7), "fp_rotation": [1, 6, 0], "fp_scale": 0.72, "fp_at": (7.0, -9.4, -12.4),
                        "tp_scale": 0.45, "gui_scale": 0.38, "gui_rotation": [90, -60, 90], "ground_scale": 0.35},
}


def build(name):
    return getattr(guns, "build_" + name)(), getattr(guns, name + "_animations")()


# ---------------------------------------------------------------- prévia

def arm_model():
    """O braço do jogador (caixa 4x12x4 a partir de -3,-2,-2, com o punho em y = 10)."""
    model = Model("arm", density=2)
    bone = model.bone("arm")
    model.box(bone, (-3, -2, -2), (1, 10, 2), Material((198, 150, 116), noise=4, bevel=10))
    model.box(bone, (-3.2, -2.2, -2.2), (1.2, 6, 2.2), Material((66, 74, 60), noise=6, bevel=10))
    tex, _ = model.textures()
    return gi.posed_quads(model), tex


def held_arms(model, anim, t, fp_scale):
    """Os braços da primeira pessoa nos ossos `hand_right` e `hand_left`, como o FirearmRenderer os põe."""
    quads, tex = arm_model()
    out = []
    for name, (m, off) in model.matrices(anim, t).items():
        if not name.startswith("hand_") or off:
            continue
        pivot = [v / 16 for v in model.by_name[name].pivot]
        s = ARM_SCALE / fp_scale
        place = m @ gi.tr(*pivot) @ gi.sc(s) @ gi.rx(-math.pi / 2) @ gi.tr(1 / 16, -10 / 16, 0)
        out += [(np.array([gi.apply4(place, p) for p in q[0]]), q[1], q[2]) for q in quads]
    return out, tex


def together(quads_a, tex_a, glow_a, quads_b, tex_b):
    """Duas malhas com texturas diferentes na mesma cena: junta as texturas e desloca os UV da segunda."""
    w = tex_a.width
    atlas = Image.new("RGBA", (w + tex_b.width, max(tex_a.height, tex_b.height)), (0, 0, 0, 0))
    atlas.paste(tex_a, (0, 0))
    atlas.paste(tex_b, (w, 0))
    glow = Image.new("RGBA", atlas.size, (0, 0, 0, 0))
    glow.paste(glow_a, (0, 0))
    return quads_a + [(p, [(u + w, v) for u, v in uvs], f) for p, uvs, f in quads_b], atlas, glow


def aim_matrix(model, disp):
    """A arma mirada: a linha da mira no centro da tela, sem giro (o mesmo cálculo de FirearmClientExtensions)."""
    s = disp["firstperson_righthand"]["scale"][0]
    sight = np.array(model.by_name["sight"].pivot, float) / 16 + np.array([0, 0.01, 0])
    return gi.tr(0, 0, -SIGHT_DISTANCE) @ gi.sc(s) @ gi.tr(*(-sight))


def preview(job):
    name, out_dir = job
    cfg = GUNS[name]
    model, anims = build(name)
    tex, glow = model.textures()
    disp = display(model, cfg)
    out_dir.mkdir(parents=True, exist_ok=True)
    idle = anims["idle"]

    def view(yaw, pitch, size=(640, 400)):
        quads = model.posed(idle, 0)
        R = gi.rx(math.radians(pitch)) @ gi.ry(math.radians(yaw))
        pts = np.vstack([q[0] for q in quads])
        center = pts.mean(axis=0)
        cam = np.array([gi.apply4(R, p - center) for p in pts])
        lo, hi = cam.min(axis=0), cam.max(axis=0)
        s = 0.9 * min(size[0] / max(1e-6, hi[0] - lo[0]), size[1] / max(1e-6, hi[1] - lo[1]))
        mid = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
        return gi.rasterize(quads, tex, glow, lambda p: gi.apply4(R, p - center), gi.orthographic(size[0], size[1], s, mid),
                            size, supersample=2, background=(92, 100, 112), ambient=0.55)

    views = [view(-90, 0), view(90, 0), view(-40, 22), view(150, 18)]
    W, H = views[0].size
    grid = Image.new("RGB", (W * 2, H * 2))
    for k, img in enumerate(views):
        grid.paste(img, ((k % 2) * W, (k // 2) * H))
    grid.save(out_dir / f"{name}_model.png")

    # Primeira pessoa (câmera na origem olhando −Z, FOV vertical 70): repouso, mirando, tiro e três quadros da recarga.
    W, H = 854, 480
    hip = gi.first_person_chain(disp["firstperson_righthand"])
    if "reload" in anims:
        length = anims["reload"].length
        reloads = [(anims["reload"], length * f, hip) for f in (0.25, 0.5, 0.72)]
    else:
        reloads = [(anims["reload_open"], 0.3, hip), (anims["reload_shell"], 0.24, hip), (anims["reload_close"], 0.28, hip)]
    frames = []
    for anim, t, chain in ((idle, 0.0, hip), (idle, 0.0, aim_matrix(model, disp)), (anims["fire"], 0.03, hip),
                           *reloads):
        arms, arm_tex = held_arms(model, anim, t, cfg["fp_scale"])
        quads, atlas, lit = together(model.posed(anim, t), tex, glow, arms, arm_tex)
        img = gi.rasterize(quads, atlas, lit, lambda p: gi.apply4(chain, p), gi.perspective(W, H), (W, H),
                           background=(132, 150, 128), supersample=1, ambient=0.6)
        d = ImageDraw.Draw(img)
        d.line((W / 2 - 6, H / 2, W / 2 + 6, H / 2), fill=(255, 255, 255))
        d.line((W / 2, H / 2 - 6, W / 2, H / 2 + 6), fill=(255, 255, 255))
        frames.append(img)
    grid = Image.new("RGB", (W * 3, H * 2))
    for k, img in enumerate(frames):
        grid.paste(img, ((k % 3) * W, (k // 3) * H))
    grid.save(out_dir / f"{name}_firstperson.png")

    # GUI: o item no quadrado de 16 px (ampliado 4x).
    gui = gi.display_matrix(disp["gui"])
    img = gi.rasterize(model.posed(idle, 0), tex, glow, lambda p: gi.apply4(gui, p), gi.orthographic(64, 64, 64), (64, 64),
                       background=(60, 70, 74), supersample=4)
    img.resize((192, 192), Image.NEAREST).save(out_dir / f"{name}_gui.png")
    tex.resize((tex.width * 3, tex.height * 3), Image.NEAREST).save(out_dir / f"{name}_texture.png")
    return f"prévias de {name} em {out_dir}"


# ---------------------------------------------------------------- ícones das munições (16x16, item/generated)

AMMO_PALETTE = {
    ".": None,
    "o": (24, 22, 20),      # contorno
    "b": (150, 108, 40),    # latão escuro
    "B": (206, 160, 70),    # latão
    "Y": (246, 214, 130),   # brilho do latão
    "c": (150, 82, 46),     # cobre
    "C": (200, 120, 70),    # ponta de cobre
    "r": (110, 26, 22),     # cartucho vermelho escuro
    "R": (178, 46, 36),     # cartucho
    "P": (222, 96, 80),     # brilho do cartucho
    "g": (44, 48, 54),      # metal escuro
    "m": (98, 104, 112),    # metal
    "M": (160, 166, 174),   # brilho do metal
    "t": (36, 120, 122),    # célula funda
    "T": (86, 236, 230),    # célula
    "W": (214, 255, 252),   # miolo aceso
    "k": (30, 32, 34),      # ponta preta
    "y": (226, 186, 40),    # faixa amarela
}

AMMO_ICONS = {
    # Três balas em pé, de latão com ponta de cobre, na bandeja de metal.
    "light_rounds": [
        "................",
        "....o...o...o...",
        "...oCo.oCo.oCo..",
        "...oCo.oCo.oCo..",
        "..ocCCocCCocCCo.",
        "..oBYBoBYBoBYBo.",
        "..oBYBoBYBoBYBo.",
        "..oBYBoBYBoBYBo.",
        "..obYBobYBobYBo.",
        "..obBBobBBobBBo.",
        "..obBBobBBobBBo.",
        "..obBBobBBobBBo.",
        "..ooooooooooooo.",
        ".oMMMMMMMMMMMMMo",
        ".ommmmmmmmmmmmmo",
        "..ooooooooooooo.",
    ],
    # Dois cartuchos vermelhos deitados, com a base de latão à esquerda e o fecho estrelado à direita.
    "shotgun_shells": [
        "................",
        "................",
        "...oooooooooooo.",
        "..oYBoPPPPPPPPro",
        "..oBBoRRRRRRRRro",
        "..oBBoRRRRRRRRro",
        "..obboRrrrrrrrro",
        "...oooooooooooo.",
        ".oooooooooooo...",
        "oYBoPPPPPPPPro..",
        "oBBoRRRRRRRRro..",
        "oBBoRRRRRRRRro..",
        "obboRrrrrrrrro..",
        ".oooooooooooo...",
        "................",
        "................",
    ],
    # A célula do canhão: cápsula ciano acesa com as tampas de metal.
    "solid_cell": [
        "................",
        "......oooo......",
        ".....oMmmgo.....",
        ".....oggggo.....",
        "......otto......",
        ".....otTTto.....",
        ".....otWTto.....",
        ".....otWTto.....",
        ".....otWTto.....",
        ".....otTTto.....",
        ".....otTTto.....",
        "......otto......",
        ".....oMmmgo.....",
        ".....oggggo.....",
        "......oooo......",
        "................",
    ],
    # O projétil antitanque: latão grosso com a ponta preta e a faixa amarela, na diagonal.
    "heavy_rounds": [
        "................",
        "............oo..",
        "...........okko.",
        "..........okkko.",
        ".........okkkko.",
        "........oyyyko..",
        ".......oBYyyo...",
        "......oBYBBo....",
        ".....oBYBBo.....",
        "....oBYBBo......",
        "...obYBBo.......",
        "..obbBBo........",
        "..ogbbo.........",
        "..oggo..........",
        "...oo...........",
        "................",
    ],
}


def ammo_icon(grid):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        assert len(row) == 16, row
        for x, key in enumerate(row):
            if AMMO_PALETTE[key] is not None:
                img.putpixel((x, y), AMMO_PALETTE[key] + (255,))
    return img


# ---------------------------------------------------------------- saída

# ---------------------------------------------------------------- estojos e luneta

BRASS = ((112, 78, 30), (196, 150, 66), (246, 214, 134))
RED = ((104, 22, 18), (176, 40, 30), (220, 84, 62))


def casing(size, length, radius, tones, base=None):
    """Um estojo deitado na diagonal, com a luz por cima; `base` pinta o fundo de latão do cartucho."""
    big = 8
    img = Image.new("RGBA", (size * big, size * big), (0, 0, 0, 0))
    px = img.load()
    c, half = size * big / 2, length * big / 2
    for y in range(size * big):
        for x in range(size * big):
            along = ((x - c) + (c - y)) / math.sqrt(2)
            across = ((x - c) - (c - y)) / math.sqrt(2)
            if abs(along) > half or abs(across) > radius * big:
                continue
            shade = 2 if across < -radius * big * 0.35 else 0 if across > radius * big * 0.35 else 1
            colors = base if base and along < -half + big * 1.6 else tones
            px[x, y] = colors[shade] + (255,)
    small = img.resize((size, size), Image.BOX)
    return Image.fromarray(np.dstack([np.asarray(small.convert("RGB")),
                                      np.where(np.asarray(small)[..., 3] > 100, 255, 0).astype(np.uint8)]))


def casings():
    """As partículas dos estojos: latão curto, latão comprido do antitanque e o cartucho plástico da escopeta."""
    folder = gi.ASSETS / "textures" / "particle"
    for name, img in (("casing", casing(8, 6, 1.2, BRASS)), ("long_casing", casing(16, 15, 1.8, BRASS)),
                      ("hull", casing(8, 7, 1.7, RED, BRASS))):
        img.save(folder / f"{name}.png")
        gi.write_json(gi.ASSETS / "particles" / f"{name}.json", {"textures": [f"iceagesurvival:{name}"]})


def scope(size=512):
    """O que se vê pela luneta: o aro preto, a borda do vidro escurecendo e o retículo com os pontos de queda."""
    big = 2
    n = size * big
    y, x = np.mgrid[0:n, 0:n]
    distance = np.hypot(x - n / 2 + 0.5, y - n / 2 + 0.5) / (n / 2)
    alpha = np.clip((distance - 0.72) / 0.22, 0, 1) ** 2 * 0.75
    alpha = np.where(distance > 0.94, 1.0, alpha)
    rgb = np.zeros((n, n, 3))
    # Um fio de reflexo azulado na borda da lente.
    rim = np.exp(-((distance - 0.925) / 0.012) ** 2) * np.clip((n * 0.55 - y) / (n * 0.5), 0, 1)
    rgb += rim[..., None] * np.array([70, 105, 120])
    alpha = np.maximum(alpha, rim * 0.6)
    img = Image.fromarray(np.dstack([rgb, alpha * 255]).astype(np.uint8), "RGBA")
    draw = ImageDraw.Draw(img)
    c, ink = n // 2, (8, 10, 10, 235)

    def line(x0, y0, x1, y1, w):
        draw.rectangle((min(x0, x1) - w, min(y0, y1) - w, max(x0, x1) + w, max(y0, y1) + w), fill=ink)

    gap, thin, thick = int(n * 0.012), 1, int(n * 0.0045)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        line(c + dx * gap, c + dy * gap, c + dx * int(n * 0.30), c + dy * int(n * 0.30), thin)
        if dy != -1:
            line(c + dx * int(n * 0.30), c + dy * int(n * 0.30), c + dx * int(n * 0.47), c + dy * int(n * 0.47), thick)
        for k in range(1, 6):
            d = int(n * 0.05 * k)
            if dy == 1:                                    # a queda do tiro: traços cada vez mais curtos
                line(c - int(n * (0.022 - 0.003 * k)), c + d, c + int(n * (0.022 - 0.003 * k)), c + d, thin)
            elif dy == 0:
                draw.ellipse((c + dx * d - 4, c - 4, c + dx * d + 4, c + 4), fill=ink)
    draw.ellipse((c - 3, c - 3, c + 3, c + 3), fill=(232, 70, 30, 255))
    return img.resize((size, size), Image.LANCZOS)


def write(name):
    model, anims = build(name)
    tex, glow = model.textures()
    gi.TEXTURES.mkdir(parents=True, exist_ok=True)
    tex.save(gi.TEXTURES / f"{name}_3d.png")
    glow.save(gi.TEXTURES / f"{name}_3d_glowmask.png")
    gun_icon(model, anims["idle"], tex, glow, GUNS[name].get("icon_rotation", [90, -45, 90])).save(gi.TEXTURES / f"{name}.png")
    gi.write_compact(gi.GEO / f"{name}.geo.json", model.geometry())
    gi.write_animations(name, anims)
    gi.write_json(gi.MODELS / f"{name}.json", item_model(name, display(model, GUNS[name])))
    return f"{name}: textura {model.tex_w}x{model.tex_h}, {sum(len(model.quads(b.name)) for b in model.bones)} faces"


def main():
    args = sys.argv[1:]
    with Pool(4) as pool:
        if args and args[0] == "--preview":
            out = Path(args[1])
            for line in pool.imap(preview, [(name, out) for name in args[2:] or GUNS]):
                print(line)
            return
        for line in pool.imap(write, GUNS):
            print(line)
    for name, grid in AMMO_ICONS.items():
        ammo_icon(grid).save(gi.TEXTURES / f"{name}.png")
        gi.write_json(gi.MODELS / f"{name}.json", {"parent": "minecraft:item/generated",
                                                    "textures": {"layer0": f"iceagesurvival:item/{name}"}})
    casings()
    gui = gi.ASSETS / "textures" / "gui"
    gui.mkdir(parents=True, exist_ok=True)
    scope().save(gui / "scope.png")
    print("ícones das munições, estojos e luneta escritos")


if __name__ == "__main__":
    main()
