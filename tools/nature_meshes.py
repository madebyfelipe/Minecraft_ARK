#!/usr/bin/env python3
"""As plantas do Cretáceo em malha: frondes que saem do pé, arqueiam e caem, no lugar das duas folhas cruzadas de sempre.

Cada planta vira um `.obj` (o Forge lê com `forge:obj`), em blocos, com o chão em y = 0 e o meio em (0,5; 0,5). As folhas
têm os dois lados. `render` desenha a planta de lado, para o ícone do item e para a prova:

    python3 tools/nature_meshes.py /caminho/prova.png
"""

import math
import sys

import numpy as np
from PIL import Image


class Mesh:
    def __init__(self):
        self.vertices, self.uvs, self.faces = [], [], []

    def quad(self, material, corners, uvs, double=True):
        start = len(self.vertices)
        self.vertices.extend(corners)
        self.uvs.extend(uvs)
        self.faces.append((material, [start, start + 1, start + 2, start + 3]))
        if double:
            self.faces.append((material, [start + 3, start + 2, start + 1, start]))

    def frond(self, azimuth, rise, fall, length, width, at=(0.5, 0.0, 0.5), steps=5, fold=0.0, away=0.0, material='leaf',
              twist=0.0, half=None):
        """Sai de `at` para `azimuth` (graus), subindo a `rise` graus e terminando a `fall`; `fold` dobra em V na nervura.
        `half`: qual das duas folhas do arquivo usar (0 ou 1)."""
        u0, u1 = (0.0, 1.0) if half is None else (0.5 * half, 0.5 * half + 0.5)
        um = (u0 + u1) / 2
        a = math.radians(azimuth)
        out = np.array((math.sin(a), 0, math.cos(a)))
        side = np.array((math.cos(a), 0, -math.sin(a)))
        up = np.array((0, 1.0, 0))
        spine = [np.array(at, float) + out * away]
        directions = []
        for k in range(steps):
            t = (k + 0.5) / steps
            angle = math.radians(rise + (fall - rise) * t ** 1.25)
            direction = out * math.cos(angle) + up * math.sin(angle)
            directions.append(direction)
            spine.append(spine[-1] + direction * length / steps)
        lift = []
        for k in range(steps + 1):
            direction = directions[min(k, steps - 1)]
            lift.append(np.cross(side, direction) * -1)
        roll = math.radians(twist)
        rows = []
        for k, point in enumerate(spine):
            across = side * math.cos(roll) + lift[k] * math.sin(roll)
            edge = lift[k] * fold * width
            rows.append((point - across * width / 2 + edge, point, point + across * width / 2 + edge))
        for k in range(steps):
            v0, v1 = 1 - k / steps, 1 - (k + 1) / steps
            low, high = rows[k], rows[k + 1]
            if fold:
                self.quad(material, [low[0], low[1], high[1], high[0]], [(u0, v0), (um, v0), (um, v1), (u0, v1)])
                self.quad(material, [low[1], low[2], high[2], high[1]], [(um, v0), (u1, v0), (u1, v1), (um, v1)])
            else:
                self.quad(material, [low[0], low[2], high[2], high[0]], [(u0, v0), (u1, v0), (u1, v1), (u0, v1)])

    def prism(self, rings, sides=8, at=(0.5, 0.5), material='bark', turn=0.0, scale=1.0, cap=True):
        """Tronco: `rings` é [(altura, raio), …] de baixo para cima."""
        def point(ring, k):
            y, radius = ring
            angle = math.tau * k / sides + turn
            return np.array((at[0] + radius * math.sin(angle), y, at[1] + radius * math.cos(angle)))
        for low, high in zip(rings, rings[1:]):
            for k in range(sides):
                u0, u1 = k * scale * 2 / sides % 1.0, (k * scale * 2 / sides % 1.0) + scale * 2 / sides
                v0, v1 = 1 - low[0] % 1.0001, 1 - (low[0] % 1.0001 + high[0] - low[0])
                self.quad(material, [point(low, k), point(low, k + 1), point(high, k + 1), point(high, k)],
                          [(u0, v0), (u1, v0), (u1, max(0, v1)), (u0, max(0, v1))], double=False)
        if cap:
            y, radius = rings[-1]
            for k in range(0, sides, 2):
                a, b, c = point(rings[-1], k), point(rings[-1], k + 1), point(rings[-1], k + 2)
                self.quad(material, [np.array((at[0], y, at[1])), a, b, c], [(0.5, 0.5), (0.2, 0.2), (0.5, 0.1), (0.8, 0.2)],
                          double=False)

    def obj(self, library='nature.mtl'):
        lines = ['# tools/nature_meshes.py', f'mtllib {library}', 'vn 0 1 0']
        lines += ['v ' + ' '.join(f'{c:.4f}'.rstrip('0').rstrip('.') for c in v) for v in self.vertices]
        lines += ['vt ' + ' '.join(f'{c:.4f}'.rstrip('0').rstrip('.') for c in (u, 1 - v)) for u, v in self.uvs]
        current = None
        for material, corners in sorted(self.faces, key=lambda f: f[0]):
            if material != current:
                lines += [f'g {material}', f'usemtl {material}']
                current = material
            lines.append('f ' + ' '.join(f'{c + 1}/{c + 1}/1' for c in corners))
        return '\n'.join(lines) + '\n'


MTL = '''# tools/nature_meshes.py
newmtl leaf
map_Kd #leaf
newmtl tinted
map_Kd #leaf
forge_TintIndex 0
newmtl bark
map_Kd #bark
newmtl petal
map_Kd #petal
'''


def around(count, start=0.0, jitter=0.0, seed=1):
    r = np.random.default_rng(seed)
    return [(start + 360 * k / count + r.uniform(-jitter, jitter), r.random()) for k in range(count)]


def prairie_fern(seed):
    mesh = Mesh()
    for angle, chance in around(6, 10 * seed, 16, seed):
        mesh.frond(angle, 72 + 8 * chance, -18 - 25 * chance, 0.62 + 0.22 * chance, 0.40, steps=3, material='tinted', half=int(chance * 8) % 2)
    return mesh


def tall_prairie_fern(seed):
    mesh = Mesh()
    for angle, chance in around(8, 7 * seed, 14, 20 + seed):
        mesh.frond(angle, 86 - 6 * chance, -5 - 30 * chance, 1.70 + 0.35 * chance, 0.58, steps=5, material='tinted', half=int(chance * 8) % 2)
    for angle, chance in around(5, 33, 14, 30 + seed):
        mesh.frond(angle, 60, -30, 0.9 + 0.2 * chance, 0.45, steps=3, material='tinted', half=int(chance * 8) % 2)
    return mesh


def royal_fern(seed):
    mesh = Mesh()
    for angle, chance in around(9, 5 * seed, 12, 40 + seed):
        mesh.frond(angle, 74 - 10 * chance, -42, 1.55 + 0.4 * chance, 0.72, steps=5, fold=0.14, material='tinted')
    for angle, chance in around(4, 50, 20, 50 + seed):
        mesh.frond(angle, 88, 35, 0.95 + 0.3 * chance, 0.45, steps=3, material='tinted')
    return mesh


def broadleaf_shrub(seed):
    mesh = Mesh()
    for angle, chance in around(7, 9 * seed, 14, 60 + seed):
        mesh.frond(angle, 58 - 10 * chance, -30, 0.95 + 0.25 * chance, 0.55, steps=4, fold=0.18, half=int(chance * 8) % 2)
    for angle, chance in around(5, 30, 14, 70 + seed):
        mesh.frond(angle, 82, 5, 1.05 + 0.25 * chance, 0.48, steps=4, fold=0.18, half=int(chance * 8) % 2)
    return mesh


def tree_fern_crown(seed):
    mesh = Mesh()
    mesh.prism([(0, 0.30), (0.35, 0.26), (0.55, 0.16)], material='bark')
    for angle, chance in around(11, 6 * seed, 8, 80 + seed):
        mesh.frond(angle, 46 - 14 * chance, -58 - 10 * chance, 3.15 + 0.5 * chance, 0.95, (0.5, 0.35, 0.5), 6, 0.10, 0.12)
    for angle, chance in around(6, 25, 10, 90 + seed):
        mesh.frond(angle, 76, -28, 2.35 + 0.5 * chance, 0.85, (0.5, 0.45, 0.5), 5, 0.12, 0.06)
    return mesh


def cycad_crown(seed):
    mesh = Mesh()
    mesh.prism([(0, 0.27), (0.18, 0.25), (0.34, 0.14)], material='bark')
    for angle, chance in around(11, 4 * seed, 7, 100 + seed):
        mesh.frond(angle, 38 - 10 * chance, -34, 1.65 + 0.25 * chance, 0.46, (0.5, 0.16, 0.5), 4, 0.24, 0.10, half=int(chance * 8) % 2)
    for angle, chance in around(9, 18, 7, 110 + seed):
        mesh.frond(angle, 74, 6, 1.45 + 0.25 * chance, 0.42, (0.5, 0.24, 0.5), 4, 0.24, 0.05, half=int(chance * 8) % 2)
    return mesh


def bennettite(seed):
    """Cycadeoidea: um barril de cicatrizes, com as flores presas no próprio tronco."""
    mesh = Mesh()
    mesh.prism([(0, 0.30), (0.22, 0.40), (0.48, 0.38), (0.64, 0.22)], sides=8)
    for angle, chance in around(5, 20, 10, 120 + seed):
        a = math.radians(angle)
        at = (0.5 + 0.37 * math.sin(a), 0.22 + 0.16 * chance, 0.5 + 0.37 * math.cos(a))
        for turn in range(5):
            b = math.radians(turn * 72)
            tilt = 0.14
            x, z, sx, sz = math.sin(a), math.cos(a), math.cos(a), -math.sin(a)
            direction = np.array((sx * math.cos(b) * tilt + x * 0.05, math.sin(b) * tilt, sz * math.cos(b) * tilt + z * 0.05))
            side = np.array((-sx * math.sin(b) * 0.05, math.cos(b) * 0.05, -sz * math.sin(b) * 0.05))
            base = np.array(at)
            mesh.quad('petal', [base - side, base + side, base + side + direction, base - side + direction],
                      [(0.1, 1), (0.9, 1), (0.9, 0), (0.1, 0)])
    for angle, chance in around(10, 3, 9, 130 + seed):
        mesh.frond(angle, 66 - 16 * chance, -14, 1.05 + 0.25 * chance, 0.34, (0.5, 0.58, 0.5), 3, 0.2, 0.10, half=int(chance * 8) % 2)
    return mesh


def nymphaea(seed):
    mesh = Mesh()
    mesh.quad('leaf', [np.array(p, float) for p in ((0, 0.016, 0), (0, 0.016, 1), (1, 0.016, 1), (1, 0.016, 0))],
              [(0, 0), (0, 1), (1, 1), (1, 0)])
    if seed == 0:
        for count, rise, size, start in ((7, 22, 0.30, 0), (6, 48, 0.27, 25), (4, 74, 0.22, 10)):
            for angle, _ in around(count, start):
                mesh.frond(angle, rise, rise + 18, size, 0.17, (0.42, 0.03, 0.58), 1, 0.12, 0.02, 'petal')
    return mesh


MESHES = {
    'prairie_fern_0': lambda: prairie_fern(1), 'prairie_fern_1': lambda: prairie_fern(2),
    'tall_prairie_fern_0': lambda: tall_prairie_fern(1), 'tall_prairie_fern_1': lambda: tall_prairie_fern(2),
    'royal_fern_0': lambda: royal_fern(1), 'royal_fern_1': lambda: royal_fern(2),
    'broadleaf_shrub_0': lambda: broadleaf_shrub(1), 'broadleaf_shrub_1': lambda: broadleaf_shrub(2),
    'tree_fern_crown_0': lambda: tree_fern_crown(1), 'tree_fern_crown_1': lambda: tree_fern_crown(2),
    'cycad_crown_0': lambda: cycad_crown(1), 'cycad_crown_1': lambda: cycad_crown(2),
    'bennettite_0': lambda: bennettite(1), 'bennettite_1': lambda: bennettite(2),
    'nymphaea_0': lambda: nymphaea(0), 'nymphaea_1': lambda: nymphaea(1),
}


# ---- Desenho de lado, para ícone e prova ----

def render(mesh, textures, size=32, tint=None, pitch=22, yaw=30, margin=1):
    """`textures`: material → imagem. Projeção sem perspectiva, por pontos."""
    a, b = math.radians(yaw), math.radians(pitch)
    turn = np.array(((math.cos(a), 0, math.sin(a)), (0, 1, 0), (-math.sin(a), 0, math.cos(a))))
    tilt = np.array(((1, 0, 0), (0, math.cos(b), -math.sin(b)), (0, math.sin(b), math.cos(b))))
    points = (tilt @ turn @ np.array(mesh.vertices).T).T
    low, high = points[:, :2].min(0), points[:, :2].max(0)
    scale = (size - 2 * margin) / max(high - low)
    shift = (size - (high - low) * scale) / 2
    out = np.zeros((size, size, 4), np.uint8)
    depth = np.full((size, size), -1e9)
    done = set()
    for material, corners in mesh.faces:
        key = tuple(sorted(corners))
        if key in done:
            continue
        done.add(key)
        image = textures[material]
        h, w = image.shape[:2]
        p = points[corners]
        uv = np.array(mesh.uvs)[corners]
        span = max(np.linalg.norm(p[0] - p[1]), np.linalg.norm(p[1] - p[2]), np.linalg.norm(p[2] - p[3])) * scale
        steps = max(4, int(span * 2.2))
        for i in range(steps):
            for j in range(steps):
                s, q = (i + 0.5) / steps, (j + 0.5) / steps
                weights = ((1 - s) * (1 - q), s * (1 - q), s * q, (1 - s) * q)
                x, y, z = sum(k * c for k, c in zip(weights, p))
                u, v = sum(k * c for k, c in zip(weights, uv))
                color = image[min(h - 1, max(0, int(v * h))), min(w - 1, max(0, int(u * w)))]
                if color[3] < 128:
                    continue
                px, py = int((x - low[0]) * scale + shift[0]), size - 1 - int((y - low[1]) * scale + shift[1])
                if 0 <= px < size and 0 <= py < size and z > depth[py, px]:
                    depth[py, px] = z
                    rgb = color[:3].astype(float)
                    if tint is not None and material == 'tinted':
                        rgb = rgb * np.array(tint) / 255
                    out[py, px] = (*rgb.astype(int), 255)
    return out


SKIN = {'prairie_fern': 'prairie_fern', 'tall_prairie_fern': 'tall_prairie_fern', 'royal_fern': 'royal_fern',
        'broadleaf_shrub': 'shrub_leaf', 'tree_fern_crown': 'tree_fern_frond', 'cycad_crown': 'cycad_frond',
        'bennettite': 'cycad_frond', 'nymphaea': 'nymphaea'}
BARK = {'tree_fern_crown': 'xaxim', 'cycad_crown': 'cycad_stem', 'bennettite': 'cycad_stem'}
TINT = (122, 160, 72)


def skins(name, textures):
    leaf = textures[SKIN[name]]
    return {'leaf': leaf, 'tinted': leaf, 'bark': textures[BARK.get(name, 'cycad_stem')], 'petal': textures['nymphaea_petal']}


if __name__ == '__main__':
    import nature

    textures = nature.textures()
    size = 230
    canvas = Image.new('RGB', (size * 8, size * 2), (96, 98, 116))
    for index, (name, build) in enumerate(MESHES.items()):
        mesh = build()
        kind = name.rsplit('_', 1)[0]
        image = Image.fromarray(render(mesh, skins(kind, textures), size, TINT), 'RGBA')
        canvas.paste(image, ((index // 2) * size, (index % 2) * size), image)
        print(name, len(mesh.faces), 'faces')
    canvas.save(sys.argv[1])
