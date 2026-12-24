#!/usr/bin/env python3
"""O terminal de campo: malha, textura, ícone, estados do bloco e a tabela do que cai.

Uma coluna de aço à beira do caminho, com a tela azul acesa numa caixa cinza e, embaixo dela, o teclado de metal. A malha
usa as formas e a pintura de `gunkit.py` (as das armas) e sai em OBJ, um arquivo por metade do bloco; o que acende (tela,
luzes) vai num material à parte, com brilho próprio. O emblema da tela é nosso: o cometa caindo sobre a curva da Terra.
Arte autoral.

Rodar de novo SOBRESCREVE os arquivos. Prévia: `python3 tools/gen_field_terminal.py --preview <arquivo.png>`.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import geckoitem as gi  # noqa: E402
import gunkit as gk  # noqa: E402
from gen_dc2_weapons import gun_icon  # noqa: E402
from gunkit import BACK, BOTH, FRONT, UP, Mat, Mesh, hazard, line, outline, ridges, screws, text, vents  # noqa: E402

RES = Path(__file__).resolve().parent.parent / "src" / "main" / "resources"
ASSETS = RES / "assets" / "iceagesurvival"
DATA = RES / "data" / "iceagesurvival"

CASE = Mat((132, 137, 138), grain=3.2, wear=30, blotch=9, scratches=0.05)
DARK = Mat((52, 56, 58), grain=3.0, wear=30, blotch=6, scratches=0.04)
KEYS = Mat((158, 164, 168), grain=2.6, wear=40, blotch=6, gloss=18, scratches=0.05)
POST = Mat((88, 97, 90), grain=3.6, wear=32, blotch=12, scratches=0.06)
FOOT = Mat((112, 110, 103), grain=6.0, wear=14, blotch=12)
CABLE = Mat((24, 25, 27), grain=2.0, wear=10, blotch=2)
GLASS = Mat((14, 18, 92), grain=0, wear=0, blotch=0, glow=True)
AMBER = Mat((255, 176, 46), grain=0, wear=0, blotch=0, glow=True)

SCREEN = (-5.25, 19.0, 5.25, 27.0)


def emblem(u, v):
    """O cometa sobre a curva da Terra, de −1 a 1 nos dois eixos (v para cima). Devolve cor e máscara."""
    c = np.zeros(u.shape + (3,))
    inside = (np.abs(u) < 0.98) & (np.abs(v) < 0.98)
    glow = np.clip(1.15 - np.hypot(u * 0.75, v + 0.95) / 1.5, 0, 1)
    c[:] = (46, 24, 122)
    c += glow[..., None] * np.array((150, 40, 60))
    # A Terra: um arco claro na parte de baixo.
    d = np.hypot(u, v + 2.55) - 2.0
    c[d < 0] = (16, 10, 52)
    rim = np.exp(-np.maximum(d, 0) / 0.10) * (d >= 0)
    c += rim[..., None] * np.array((235, 120, 70))
    # O cometa: cai do alto à direita para o centro; a cauda abre e se apaga.
    head = np.array((-0.16, -0.34))
    way = np.array((0.62, 1.0)) / np.hypot(0.62, 1.0)
    along = (u - head[0]) * way[0] + (v - head[1]) * way[1]
    across = -(u - head[0]) * way[1] + (v - head[1]) * way[0]
    width = 0.13 + 0.16 * np.clip(along, 0, 1.4)
    tail = np.clip(1 - np.abs(across) / width, 0, 1) * np.clip(1.25 - along * 0.8, 0, 1) * (along > -0.02)
    core = np.exp(-(np.hypot(u - head[0], v - head[1]) / 0.17) ** 2)
    k = np.clip(tail * 0.95 + core * 1.3, 0, 1)[..., None]
    c = c * (1 - k) + np.array((236, 226, 255)) * k
    return np.clip(c, 0, 255), inside


def crt(q):
    """A tela: fundo azul com linhas de varredura, o emblema no meio e uma linha de letras amarelas em cima."""
    if not gk.facing(q.n, FRONT):
        return
    x0, y0, x1, y1 = SCREEN
    a, b = -q.p[..., 0], q.p[..., 1]
    s, t = (a - x0) / (x1 - x0), (b - y0) / (y1 - y0)
    edge = np.minimum(np.minimum(s, 1 - s) * (x1 - x0), np.minimum(t, 1 - t) * (y1 - y0))
    q.c[:] = np.array((20, 28, 138)) * (0.72 + 0.4 * np.clip(edge / 1.6, 0, 1))[..., None]
    color, inside = emblem(a / 3.0, (b - 22.55) / 3.0)
    q.c[inside] = color[inside]
    rows = np.floor((y1 - b) / q.texel + 1e-6).astype(int)
    columns = np.floor((a - x0) / q.texel + 1e-6).astype(int)
    letters = (rows == 3) & (columns > 9) & (columns < 33) & ((columns * 7 + 3) % 11 > 2)
    q.c[letters] = (238, 206, 72)
    footer = (rows == 29) & (columns > 3) & (columns < 14) & (columns % 5 != 4)
    q.c[footer] = (118, 170, 255)
    q.c[rows % 2 == 1] *= 0.86
    q.g[:] = True


def build(antenna=True):
    m = Mesh("field_terminal", density=4.0, seed=11)
    m.bone("lower")
    m.bone("upper")
    # Pé de concreto com a chapa aparafusada.
    m.lathe("lower", (0, 0), [(0, 6.9), (1.7, 6.9), (2.3, 6.3)], FOOT, sides=8, axis="y")
    m.box("lower", (-4.3, 2.3, -3.6), (4.3, 2.9, 4.4), DARK, bevel=0.15,
          decals=[screws([(-3.6, -2.9), (3.6, -2.9), (-3.6, 3.7), (3.6, 3.7)], r=0.36, side=UP)])
    # A coluna, com a tampa de serviço, as grades e a faixa de perigo.
    m.prism("lower", [(-2.2, 2.9), (4.0, 2.9), (4.0, 16.0), (-1.4, 16.0), (-2.2, 14.6)], -3.6, 3.6, POST, bevel=0.45,
            decals=[outline([(-2.6, 5.4), (2.6, 5.4), (2.6, 9.6), (-2.6, 9.6)], side=FRONT, width=0.3),
                    screws([(-2.1, 5.9), (2.1, 5.9), (-2.1, 9.1), (2.1, 9.1)], r=0.26, side=FRONT),
                    text("CAMPO", 0, 7.7, FRONT, (214, 214, 200), pixel=0.25),
                    hazard(-3.3, 3.3, 3.1, 4.7, side=FRONT, pitch=0.8),
                    vents(0.0, 3.4, 6.2, 1.1, 0.9, 0.42, side=BOTH, rows=5, row_step=0.95, stagger=0.0),
                    hazard(-2.0, 3.8, 3.1, 4.7, side=BOTH, pitch=0.8)])
    # O conduíte que desce do lado e entra no chão.
    m.lathe("lower", (4.35, 1.6), [(0.6, 0.62), (16.0, 0.62)], CABLE, sides=6, axis="y")
    for y in (5.0, 11.5):
        m.box("lower", (3.4, y, 0.7), (5.15, y + 0.8, 2.5), DARK)
    # O teclado de metal, inclinado, embaixo da tela.
    keys = [(-5.5, 10.6), (-3.9, 10.2), (-1.9, 10.6), (-1.4, 16.9), (-3.2, 17.2), (-3.9, 16.7)]
    steel, deep, shine = (150, 157, 162), (58, 62, 66), (214, 220, 224)

    def plates(q):
        if q.n[2] > -0.6:
            return
        a, b = np.abs(q.p[..., 0]), q.p[..., 1]
        # O V do meio e, de cada lado, placas com um degrau, cercadas de sulcos.
        v = a - (b - 10.9) * 0.36
        for lo, hi, y0, y1 in ((0.45, 2.45, 11.6, 16.0), (2.95, 5.2, 14.2, 16.0), (2.95, 5.2, 11.6, 13.7)):
            top = (v > lo) & (a < hi + (b - 10.9) * 0.36) & (a < 5.5) & (b > y0) & (b < y1)
            rim = top & ((v < lo + q.texel) | (b > y1 - q.texel))
            foot = top & ((b < y0 + q.texel) | (a > 5.5 - q.texel))
            q.c[top] = np.array(steel) + q.rng.normal(0, 3, (int(top.sum()), 1))
            q.c[rim] = shine
            q.c[foot] = deep
        well = (v < 0.2) & (b > 11.6) & (b < 16.2)
        q.c[well] = deep
        q.c[(v < 0.2) & (v > -0.1) & (b > 11.6) & (b < 16.2)] = shine
        led = (a < 0.4) & (b > 14.6) & (b < 15.3)
        q.c[led] = (96, 255, 140)
        q.g[led] = True

    m.prism("lower", keys, -6.1, 6.1, KEYS.but(base=(96, 101, 105)), bevel=0.4, decals=[plates])
    # A caixa da tela: moldura funda, capuz contra a chuva e grades atrás.
    body = [(-3.3, 17.2), (4.4, 16.0), (4.9, 16.6), (4.9, 28.6), (4.0, 29.8), (-4.9, 29.8), (-5.3, 29.2), (-5.3, 28.4),
            (-3.9, 27.9), (-3.9, 18.0)]
    m.prism("upper", body, -6.6, 6.6, CASE, bevel=0.55,
            decals=[vents(-0.6, 4.2, 26.6, 1.0, 0.8, 0.4, side=BOTH, rows=3, row_step=-0.9, stagger=0.0),
                    line(-1.4, 16.6, -1.4, 29.6, side=BOTH, width=0.25),
                    hazard(-1.1, 4.7, 17.2, 18.6, side=BOTH, pitch=0.8),
                    screws([(-2.4, 19.2), (-2.4, 28.2), (4.2, 19.6)], r=0.28, side=BOTH),
                    text("EP", 1.7, 21.6, BOTH, (222, 222, 210), pixel=0.5),
                    outline([(-4.6, 18.8), (4.6, 18.8), (4.6, 27.0), (-4.6, 27.0)], side=BACK, width=0.3),
                    screws([(-4.0, 19.4), (4.0, 19.4), (-4.0, 26.4), (4.0, 26.4)], r=0.28, side=BACK),
                    vents(-3.4, 3.4, 22.0, 1.15, 0.95, 0.42, side=BACK, rows=4, row_step=0.95, stagger=0.0),
                    ridges(-5.4, 5.4, -2.5, 3.8, 1.3, side=UP)])
    # A moldura escura e o vidro, recuado nela.
    x0, y0, x1, y1 = SCREEN
    for lo, hi in (((-6.1, y1, -4.35), (6.1, y1 + 0.75, -3.8)), ((-6.1, y0 - 0.8, -4.35), (6.1, y0, -3.8)),
                   ((-6.1, y0, -4.35), (x0, y1, -3.8)), ((x1, y0, -4.35), (6.1, y1, -3.8))):
        m.box("upper", lo, hi, DARK, decals=[screws([(-5.7, 18.6), (5.7, 18.6), (-5.7, 27.4), (5.7, 27.4)], r=0.24, side=FRONT)])
    m.add("upper", [[(x0, y0, -3.95), (x1, y0, -3.95), (x1, y1, -3.95), (x0, y1, -3.95)]], (0, 0, -1), GLASS, (-1, 0, 0),
          (0, -1, 0), decals=[crt])
    # A luz âmbar no alto e a antena.
    m.lathe("upper", (3.9, 1.9), [(29.8, 1.05), (30.2, 1.05)], DARK, sides=8, axis="y")
    m.lathe("upper", (3.9, 1.9), [(30.2, 0.8), (31.3, 0.8), (31.8, 0.4)], AMBER, sides=8, axis="y")
    m.lathe("upper", (-4.6, 3.0), [(29.8, 0.6), (31.0, 0.45)], DARK, sides=6, axis="y")
    if antenna:
        m.lathe("upper", (-4.6, 3.0), [(31.0, 0.16), (41.0, 0.12)], CABLE, sides=4, axis="y")
    return m


def obj(mesh, bone, lift):
    """Um osso em OBJ, em blocos, com a origem no canto do bloco; `lift`: quanto descer, em pontos. O osso acende por face."""
    lines = ["# tools/gen_field_terminal.py", "mtllib field_terminal.mtl"]
    faces = {"case": [], "lit": []}
    count = 0
    normals = 0
    for island in mesh.islands[bone]:
        x, y, w, h = island.rect
        lines.append("vn " + " ".join(f"{v:.4f}" for v in island.normal))
        normals += 1
        for poly in island.polys:
            corners = []
            for p in poly:
                u = min(max((p @ island.u - island.lo[0]) / island.span[0] * w, 0.02), w - 0.02)
                v = min(max((p @ island.v - island.lo[1]) / island.span[1] * h, 0.02), h - 0.02)
                q = (p - np.array((0, lift, 0))) / 16 + np.array((0.5, 0, 0.5))
                lines.append("v " + " ".join(f"{c:.5f}" for c in q))
                lines.append(f"vt {(x + u) / mesh.tex_w:.5f} {1 - (y + v) / mesh.tex_h:.5f}")
                count += 1
                corners.append(f"{count}/{count}/{normals}")
            faces["lit" if island.mat.glow else "case"].append(corners)
    for material, polys in faces.items():
        if polys:
            lines.append(f"usemtl {material}")
            lines += ["f " + " ".join(c) for c in polys]
    return "\n".join(lines) + "\n"


MTL = """# tools/gen_field_terminal.py
newmtl case
Ka 0 0 0
map_Kd #skin
newmtl lit
Ka 1 1 1
map_Kd #skin
"""


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def picture(mesh, tex, glow, size, yaw=28, pitch=14, background=(70, 80, 96), ambient=0.6, supersample=2, height=None):
    height = height or size
    turn = gi.rx(math.radians(pitch)) @ gi.ry(math.radians(180 + yaw))
    quads = mesh.posed()
    cam = np.array([gi.apply4(turn, p) for q in quads for p in q[0]])
    lo, hi = cam.min(axis=0), cam.max(axis=0)
    scale = min(size / (hi[0] - lo[0]), height / (hi[1] - lo[1])) * 0.96
    mid = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
    return gi.rasterize(quads, tex, glow, lambda p: gi.apply4(turn, p), gi.orthographic(size, height, scale, mid),
                        (size, height), background=background, supersample=supersample, ambient=ambient)


def emblem_image(size=64):
    """O emblema para o fundo da tela de compra."""
    axis = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(axis, -axis)
    color, _ = emblem(-u, v)
    return Image.fromarray(color.astype(np.uint8), "RGB")


def main():
    mesh = build()
    tex, glow = mesh.textures()
    if len(sys.argv) > 2 and sys.argv[1] == "--preview":
        sheet = Image.new("RGB", (1500, 900))
        for k, yaw in enumerate((0, 35, 145)):
            sheet.paste(picture(mesh, tex, glow, 500, yaw=yaw, height=900).convert("RGB"), (500 * k, 0))
        sheet.save(sys.argv[2])
        print(f"{sum(len(i.polys) for b in mesh.islands.values() for i in b)} faces, textura {tex.size}")
        return
    models = ASSETS / "models" / "block"
    tex.save(ASSETS / "textures" / "block" / "field_terminal.png")
    (models / "field_terminal.mtl").write_text(MTL, encoding="utf-8")
    for bone, lift in (("lower", 0), ("upper", 16)):
        (models / f"field_terminal_{bone}.obj").write_text(obj(mesh, bone, lift), encoding="utf-8")
        write_json(models / f"field_terminal_{bone}.json", {
            "loader": "forge:obj", "model": f"iceagesurvival:models/block/field_terminal_{bone}.obj", "flip_v": True,
            "automatic_culling": False, "ambientocclusion": False, "render_type": "minecraft:solid",
            "textures": {"skin": "iceagesurvival:block/field_terminal", "particle": "iceagesurvival:block/field_terminal"}})
    turns = {"north": 0, "east": 90, "south": 180, "west": 270}
    write_json(ASSETS / "blockstates" / "field_terminal.json", {"variants": {
        f"facing={side},half={half}": {"model": f"iceagesurvival:block/field_terminal_{half}", **({"y": y} if y else {})}
        for side, y in turns.items() for half in ("lower", "upper")}})
    emblem_image().save(ASSETS / "textures" / "gui" / "terminal_emblem.png")
    small = build(antenna=False)
    gun_icon(small, None, *small.textures(), [14, 212, 0]).save(ASSETS / "textures" / "item" / "field_terminal.png")
    write_json(ASSETS / "models" / "item" / "field_terminal.json",
               {"parent": "minecraft:item/generated", "textures": {"layer0": "iceagesurvival:item/field_terminal"}})
    write_json(DATA / "loot_tables" / "blocks" / "field_terminal.json", {
        "type": "minecraft:block", "pools": [{"rolls": 1, "conditions": [
            {"condition": "minecraft:survives_explosion"},
            {"condition": "minecraft:block_state_property", "block": "iceagesurvival:field_terminal",
             "properties": {"half": "lower", "built": "true"}}],
            "entries": [{"type": "minecraft:item", "name": "iceagesurvival:field_terminal"}]}]})
    print(f"textura {tex.size}, {sum(len(i.polys) for b in mesh.islands.values() for i in b)} faces")


if __name__ == "__main__":
    main()
