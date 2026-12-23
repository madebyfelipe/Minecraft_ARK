#!/usr/bin/env python3
"""As caixas das partes do corpo (data/.../hitboxes/<especie>.json), medidas no modelo que o jogo desenha.

A biblioteca (More Hitboxes) usa os números do JSON como estão: a escala do modelo (assets/.../creature_models) não entra
na conta. Por isso as caixas saem daqui, já em tamanho de jogo, e devem ser refeitas quando a escala ou o modelo mudar.

Só medidas: nada do Revival ou do Jurassic Reborn é copiado. Os modelos são lidos do jar que o Gradle baixou.

  python3 tools/gen_hitboxes.py            escreve os JSON
  python3 tools/gen_hitboxes.py --draw X   também desenha as silhuetas com as caixas em X.png
"""
import io
import json
import math
import re
import sys
import zipfile
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
OUT = RES / "data/iceagesurvival/hitboxes"
REVIVAL, REBORN = "fossils-and-archeology-revival-*-forge.jar", "jurassic-reborn-*.jar"
# Espécie: o modelo que ela usa (CreatureAppearance). Sem linha aqui, o acerto na cabeça é pela altura dos olhos.
MODELS = {"tyrannosaurus": "tyrannosaurus", "titanovenator": "tyrannosaurus", "velociraptor": None, "utahraptor": "deinonychus",
          "spinosaurus": "spinosaurus", "allosaurus": "allosaurus", "brontosaurus": "diplodocus", "stegosaurus": "stegosaurus",
          "gallimimus": "gallimimus", "triceratops": "triceratops", "ornitholestes": "ornitholestes", "pteranodon": "pteranodon",
          "quetzalcoatlus": "quetzalcoatlus", "oviraptor": "citipati", "ankylosaurus": "ankylosaurus",
          "inostrancevia": "smilodon", "baryonyx": "baryonyx", "giganotosaurus": "giganotosaurus"}
TABULA = {"baryonyx", "giganotosaurus"}
# A asa fechada fica rente ao corpo; o que vale é a aberta, do voo, e no cliente ela segue o osso.
WINGS = {"pteranodon": [{"name": "left_wing", "pos": [-23, 8, -1], "width": 29, "height": 5, "ref": "WingL1Child"},
                        {"name": "right_wing", "pos": [23, 8, -1], "width": 29, "height": 5, "ref": "WingR1Child"}]}
KINDS = (("head", r"head|jaw|skull|snout|beak|crest|horn|frill|teeth|eye|tongue|mouth"), ("neck", r"neck|throat"),
         ("tail", r"tail|club|thagom"), ("wing", r"wing|finger"), ("leg", r"leg|foot|feet|toe|thigh|shin|arm|hand|claw|paw"))


def rot(axis, degrees):
    a = math.radians(degrees)
    c, s = math.cos(a), math.sin(a)
    m = np.eye(3)
    i, j = {0: (1, 2), 1: (2, 0), 2: (0, 1)}[axis]
    m[i, i], m[i, j], m[j, i], m[j, j] = c, -s, s, c
    return m


def turn(pivot, r):
    """Gira em torno do pivô, no sentido do Bedrock (X e Y invertidos), na ordem Z·Y·X."""
    m = rot(2, r[2]) @ rot(1, -r[1]) @ rot(0, -r[0])
    p = np.array(pivot, float)
    return m, p - m @ p


def kind(name):
    for k, pattern in KINDS:
        if re.search(pattern, name.lower()):
            return k
    return None


def jar(name):
    return next(Path.home().glob(".gradle/caches/modules-2/files-2.1/maven.modrinth/*/*/*/" + name))


def lattice(lo, hi):
    """Pontos por todo o cubo, não só os cantos, para fatiar pescoço e cauda."""
    grid = np.linspace(0, 1, 5)
    unit = np.stack(np.meshgrid(grid, grid, grid, indexing="ij"), -1).reshape(-1, 3)
    return np.array(lo) + unit * (np.array(hi) - np.array(lo))


def inherited(name, parent):
    """Chifre na cabeça é cabeça; a garra da asa é asa."""
    return parent if parent in ("head", "tail", "wing", "leg") else kind(name) or parent


def tabula(species):
    """A pose parada do modelo Tabula, na conta do ModelPart: Y para baixo, o chão em 24, giro Z·Y·X."""
    base = f"assets/jurassicreborn/models/entities/{species}/adult/{species}_adult"
    with zipfile.ZipFile(jar(REBORN)) as z:
        pose = json.loads(z.read(base + ".json"))["poses"]["IDLE"][0]["pose"]
        with zipfile.ZipFile(io.BytesIO(z.read(f"{base.rsplit('/', 1)[0]}/{pose}.tbl"))) as t:
            cubes = json.loads(t.read("model.json").decode("utf-8", "replace"))["cubes"]
    out = []

    def walk(cube, m, at, parent):
        k = inherited(cube["name"], parent)
        at = at + m @ np.array(cube["position"], float)
        rx, ry, rz = cube["rotation"]
        m = m @ rot(2, rz) @ rot(1, ry) @ rot(0, rx)
        lo = np.array(cube["offset"], float)
        for q in lattice(lo, lo + np.array(cube["dimensions"], float)) @ m.T + at:
            out.append((k or "body", q[0], 24 - q[1], -q[2]))
        for child in cube.get("children", ()):
            walk(child, m, at, k)

    for cube in cubes:
        walk(cube, np.eye(3), np.zeros(3), None)
    return out


def geometry(species):
    if MODELS[species] is None:
        return json.loads((RES / f"assets/iceagesurvival/geo/entity/{species}.geo.json").read_text()), None
    with zipfile.ZipFile(jar(REVIVAL)) as z:
        model = MODELS[species]
        anim = json.loads(z.read(f"assets/fossil/animations/entity/{model}.animation.json"))
        return json.loads(z.read(f"assets/fossil/geo/entity/{model}.geo.json")), anim


def first_pose(anim):
    """A pose do primeiro quadro da animação parada, só com os canais de número."""
    if not anim:
        return {}
    name = next((n for n in anim["animations"] if n.split(".")[-1] == "idle"), None)
    pose = {}
    for bone, channels in (anim["animations"][name].get("bones", {}) if name else {}).items():
        v = channels.get("rotation")
        if isinstance(v, dict):
            v = v.get("vector") or next(iter(v.values()))
        if isinstance(v, dict):
            v = v.get("post", v.get("vector", v))
            v = v.get("vector") if isinstance(v, dict) else v
        if isinstance(v, (int, float)):
            v = [v] * 3
        if isinstance(v, list):
            pose[bone] = [x if isinstance(x, (int, float)) else 0.0 for x in v]
    return pose


def points(species):
    """Todos os vértices, com a parte do corpo de cada um: +Z é a frente, Y o chão em 0, em pixels do mundo."""
    scale = json.loads((RES / f"assets/iceagesurvival/creature_models/{species}.json").read_text())["scale"]
    out = tabula(species) if species in TABULA else bedrock(species)
    return np.array([p[0] for p in out]), np.array([p[1:] for p in out]) * scale


def bedrock(species):
    geo, anim = geometry(species)
    pose = first_pose(anim)
    bones = {b["name"]: b for b in geo["minecraft:geometry"][0]["bones"]}
    done = {}

    def frame(name):
        if name in done:
            return done[name]
        b = bones[name]
        m, t = turn(b.get("pivot", (0, 0, 0)), np.array(b.get("rotation", (0, 0, 0)), float) + pose.get(name, (0, 0, 0)))
        k = kind(name)
        if b.get("parent") in bones:
            pm, pt, pk = frame(b["parent"])
            m, t, k = pm @ m, pm @ t + pt, inherited(name, pk)
        done[name] = m, t, k
        return done[name]

    out = []
    for name, b in bones.items():
        m, t, k = frame(name)
        for cube in b.get("cubes", ()):
            o, s, g = np.array(cube["origin"], float), np.array(cube["size"], float), cube.get("inflate", 0.0)
            q = lattice(o - g, o + s + g)
            if "rotation" in cube:
                cm, ct = turn(cube.get("pivot", o + s / 2), cube["rotation"])
                q = q @ cm.T + ct
            for x, y, z in q @ m.T + t:
                out.append((k or "body", x, y, -z))
    return out


def box(name, q, trim=2.0, long=1.6):
    """A caixa que segura os pontos, sem as pontas finas (dente, espinho, garra): do percentil `trim` ao oposto."""
    lo, hi = np.percentile(q, trim, axis=0), np.percentile(q, 100 - trim, axis=0)
    size = hi - lo
    # A caixa é quadrada no chão: entre a largura e o comprimento da parte.
    width = max(size[0], min(size[2], size[0] * long), 3.0)
    return {"name": name, "pos": [0.0, round(float(lo[1]), 1), round(float((lo[2] + hi[2]) / 2), 1)],
            "width": round(float(width), 1), "height": round(float(max(size[1], 3.0)), 1)}


def slices(name, q, count):
    """Fatias iguais ao longo do comprimento, da mais perto do corpo para a ponta."""
    along = q[:, 2] if np.ptp(q[:, 2]) > np.ptp(q[:, 1]) else q[:, 1]
    edges = np.linspace(along.min(), along.max(), count + 1)
    parts = [q[(along >= a - 1e-6) & (along <= b + 1e-6)] for a, b in zip(edges, edges[1:])]
    parts = [p for p in parts if len(p) > 8]
    parts.sort(key=lambda p: abs(p[:, 2].mean()))
    return [box(name if len(parts) == 1 else f"{name}_{i + 1}", p, 1.0) for i, p in enumerate(parts)]


def measure(species):
    kinds, q = points(species)
    parts = []
    trunk = q[kinds == "body"]
    legs = q[kinds == "leg"]
    body = box("body", np.concatenate([trunk, legs]) if len(legs) else trunk)
    body["width"] = round(float(max(np.ptp(np.percentile(trunk, (2, 98), axis=0), axis=0)[0],
                                    0.62 * np.ptp(np.percentile(trunk, (2, 98), axis=0), axis=0)[2])), 1)
    body["pos"][2] = round(float(np.percentile(trunk, (2, 98), axis=0)[:, 2].mean()), 1)
    body["height"] = round(body["height"] + body["pos"][1], 1)
    body["pos"][1] = 0.0
    parts.append(body)
    for name in ("neck", "tail"):
        p = q[kinds == name]
        if len(p):
            p = p[abs(p[:, 0]) <= body["width"] / 2]  # espinho e placa para fora não alargam a cauda
            girth = max(np.ptp(np.percentile(p, (10, 90), axis=0), axis=0)[0], 2.0)
            length = max(np.ptp(p[:, 2]), np.ptp(p[:, 1]))
            parts += slices(name, p, int(np.clip(round(length / (girth * 1.7)), 1, 4)))
    if (kinds == "head").any():
        parts.append(box("head", q[kinds == "head"], long=1.9))
    return parts + WINGS.get(species, []), kinds, q


def main():
    drawn = {}
    for species in MODELS:
        parts, kinds, q = measure(species)
        drawn[species] = parts, kinds, q
        print(species, *(f"{p['name']}{tuple(p['pos'])}{p['width']}x{p['height']}" for p in parts))
        (OUT / f"{species}.json").write_text('{\n  "elements": [\n' + ",\n".join("    " + json.dumps(p) for p in parts) + "\n  ]\n}\n")
    if "--draw" in sys.argv:
        draw(drawn, sys.argv[sys.argv.index("--draw") + 1])


def draw(drawn, out):
    """De lado: o modelo em cinza, as partes em cor, a caixa da entidade em branco. Um quadrado = um bloco."""
    from PIL import Image, ImageDraw
    source = (ROOT / "src/main/java/dev/madebyfelipe/iceagesurvival/registry/ModEntities.java").read_text()
    sizes = {m[0]: (float(m[1]), float(m[2])) for m in re.findall(r'"(\w+)",\s*([\d.]+)F,\s*([\d.]+)F', source)}
    colors = {"body": (90, 170, 255), "head": (255, 80, 70), "neck": (255, 190, 60), "tail": (110, 230, 120), "left": (220, 120, 255),
              "right": (220, 120, 255)}
    W, H, cols = 460, 330, 4
    sheet = Image.new("RGB", (W * cols, H * -(-len(drawn) // cols)), (20, 24, 28))
    d = ImageDraw.Draw(sheet)
    for n, (species, (parts, kinds, q)) in enumerate(drawn.items()):
        ox, oy = n % cols * W, n // cols * H
        w, h = sizes.get(species, (0, 0))
        span = max(np.ptp(q[:, 2]) * 1.08, max(q[:, 1].max(), h * 16) * 1.1 * W / (H - 30))
        s, mid = W / span, (q[:, 2].min() + q[:, 2].max()) / 2
        at = lambda z, y: (ox + W / 2 + (z - mid) * s, oy + H - 8 - y * s)
        for z in range(int((mid - span / 2) // 16), int((mid + span / 2) // 16) + 1):
            x = at(z * 16, 0)[0]
            if ox <= x < ox + W:
                d.line([(x, oy + 22), (x, oy + H - 8)], fill=(34, 40, 46))
        for k, p in zip(kinds, q):
            x, y = at(p[2], p[1])
            c = colors.get(k, (150, 150, 150)) if k != "wing" else colors["left"]
            sheet.putpixel((int(min(max(x, 0), sheet.width - 1)), int(min(max(y, 0), sheet.height - 1))), tuple(v * 2 // 3 for v in c))
        a, b = at(-w * 8, h * 16), at(w * 8, 0)
        d.rectangle([*a, *b], outline=(235, 235, 235))
        for part in parts:
            c = colors[part["name"].split("_")[0]]
            x, y, z = part["pos"]
            d.rectangle([*at(z - part["width"] / 2, y + part["height"]), *at(z + part["width"] / 2, y)], outline=c, width=2)
        d.text((ox + 8, oy + 6), f"{species}  caixa {w} x {h}", fill=(235, 235, 235))
    sheet.save(out)


if __name__ == "__main__":
    main()
