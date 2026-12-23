"""Modelagem de criaturas autorais para o GeckoLib: ossos e cubos, pintura em 3D e exportação.

O modelo é descrito no espaço do GeckoLib: Y para cima, a criatura olha para -Z e +X é o lado direito dela. Ângulos em
graus, pela regra da mão direita: girar em X com valor positivo ergue o focinho e leva a perna para a frente. O arquivo
.geo.json guarda X espelhado e os giros de X e Y com sinal trocado; a conversão fica só em `export_geometry` e
`export_animations`.

Como na geometria Bedrock, tudo é descrito "esticado" (tronco, pescoço e cauda numa linha, pernas retas para baixo) e o
giro de cada osso dobra o corpo na pose de repouso. A pintura usa essas coordenadas esticadas: uma listra continua de um
cubo para o outro porque depende de onde o ponto está no corpo, e não na textura.
"""
import json
import math
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/iceagesurvival"
FACES = ("north", "south", "east", "west", "up", "down")


def rotation(angles):
    """Matriz do giro na ordem do GeckoLib: X, depois Y, depois Z."""
    x, y, z = np.radians(angles)
    rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return rz @ ry @ rx


def around(pivot, angles, shift=(0, 0, 0), scale=(1, 1, 1)):
    linear = rotation(angles) @ np.diag(scale)
    matrix = np.eye(4)
    matrix[:3, :3] = linear
    matrix[:3, 3] = np.asarray(pivot, float) - linear @ np.asarray(pivot, float) + np.asarray(shift, float)
    return matrix


@dataclass
class Cube:
    origin: tuple
    size: tuple
    part: str
    rot: tuple = (0, 0, 0)
    pivot: tuple | None = None
    uv: dict = field(default_factory=dict)

    def center(self):
        return tuple(o + s / 2 for o, s in zip(self.origin, self.size))

    def matrix(self):
        return around(self.pivot or self.center(), self.rot)


@dataclass
class Bone:
    name: str
    parent: str | None
    pivot: tuple
    rot: tuple = (0, 0, 0)
    cubes: list = field(default_factory=list)


class Rig:
    def __init__(self, name):
        self.name = name
        self.bones = {}

    def bone(self, name, parent, pivot, rot=(0, 0, 0)):
        self.bones[name] = Bone(name, parent, tuple(map(float, pivot)), tuple(map(float, rot)))
        return self.bones[name]

    def box(self, bone, part, center, size, rot=(0, 0, 0), pivot=None):
        """Cubo pelo centro."""
        origin = tuple(c - s / 2 for c, s in zip(center, size))
        self.bones[bone].cubes.append(Cube(origin, tuple(map(float, size)), part, tuple(map(float, rot)), pivot))

    def barrel(self, bone, part, z0, z1, center_y, width, height, slices=3, slope=0.0, x=0.0):
        """Trecho de corpo de seção arredondada: cubos cruzados, o largo baixo e o alto estreito."""
        shapes = {2: ((1.0, 0.70), (0.68, 1.0)), 3: ((1.0, 0.58), (0.82, 0.82), (0.54, 1.0))}[slices]
        for i, (w, h) in enumerate(shapes):
            # Um tico mais curto a cada camada: as tampas não disputam o mesmo plano.
            inset = i * 0.12
            self.box(bone, part, (x, center_y, (z0 + z1) / 2), (width * w, height * h, abs(z1 - z0) - inset * 2),
                     (slope, 0, 0))

    def mirror(self, suffix_from, suffix_to):
        """Copia os ossos de um lado para o outro, espelhando X."""
        for bone in [b for b in self.bones.values() if b.name.endswith(suffix_from)]:
            def other(name):
                return name[:-len(suffix_from)] + suffix_to if name and name.endswith(suffix_from) else name
            copy = self.bone(other(bone.name), other(bone.parent), (-bone.pivot[0], *bone.pivot[1:]),
                             (bone.rot[0], -bone.rot[1], -bone.rot[2]))
            for cube in bone.cubes:
                pivot = None if cube.pivot is None else (-cube.pivot[0], *cube.pivot[1:])
                copy.cubes.append(Cube((-cube.origin[0] - cube.size[0], *cube.origin[1:]), cube.size, cube.part,
                                       (cube.rot[0], -cube.rot[1], -cube.rot[2]), pivot))

    def matrices(self, pose=None):
        """osso → matriz no mundo do modelo. `pose`: osso → {"rot", "pos"}, somados ao repouso."""
        pose = pose or {}
        out = {}
        for bone in self.bones.values():
            extra = pose.get(bone.name, {})
            angles = np.add(bone.rot, extra.get("rot", (0, 0, 0)))
            local = around(bone.pivot, angles, extra.get("pos", (0, 0, 0)))
            out[bone.name] = (out[bone.parent] if bone.parent else np.eye(4)) @ local
        return out

    # ---- Textura ----

    def pack(self, width):
        """Reserva o retângulo de cada face, em prateleiras; devolve a altura usada."""
        wanted = []
        for bone in self.bones.values():
            for cube in bone.cubes:
                w, h, d = cube.size
                for face, (fw, fh) in {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h),
                                       "up": (w, d), "down": (w, d)}.items():
                    wanted.append((math.ceil(fh - 1e-6), math.ceil(fw - 1e-6), fw, fh, cube, face))
        wanted.sort(key=lambda item: (-item[0], -item[1]))
        x = y = shelf = 0
        for rows, columns, fw, fh, cube, face in wanted:
            rows, columns = max(1, rows), max(1, columns)
            if x + columns > width:
                x, y, shelf = 0, y + shelf, 0
            cube.uv[face] = (x, y, fw, fh)
            x += columns
            shelf = max(shelf, rows)
        return y + shelf

    def texels(self):
        """Todos os pixels da textura, com a posição esticada, a posição e a normal na pose de repouso, e a peça."""
        world = self.matrices()
        rows = []
        for bone in self.bones.values():
            for index, cube in enumerate(bone.cubes):
                local = cube.matrix()
                full = world[bone.name] @ local
                for face in FACES:
                    u, v, fw, fh = cube.uv[face]
                    columns, lines = max(1, math.ceil(fw - 1e-6)), max(1, math.ceil(fh - 1e-6))
                    corner, across, down, normal = face_frame(cube, face)
                    for j in range(lines):
                        for i in range(columns):
                            s = min(1.0, (i + 0.5) / max(fw, 1e-6)) if fw else 0.5
                            t = min(1.0, (j + 0.5) / max(fh, 1e-6)) if fh else 0.5
                            point = corner + across * s + down * t
                            stretched = local @ np.append(point, 1)
                            rows.append((u + i, v + j, cube, bone.name, face, s, t, stretched[:3],
                                         (full @ np.append(point, 1))[:3], full[:3, :3] @ normal,
                                         local[:3, :3] @ normal))
        return rows


def face_frame(cube, face):
    """Canto superior esquerdo da face na textura, os vetores para a direita e para baixo, e a normal (GeckoLib)."""
    x, y, z = cube.origin
    w, h, d = cube.size
    X, Y, Z = x + w, y + h, z + d
    left_top, right_top, left_bottom = {
        "west": ((x, Y, z), (x, Y, Z), (x, y, z)),
        "east": ((X, Y, Z), (X, Y, z), (X, y, Z)),
        "north": ((X, Y, z), (x, Y, z), (X, y, z)),
        "south": ((x, Y, Z), (X, Y, Z), (x, y, Z)),
        "up": ((X, Y, Z), (x, Y, Z), (X, Y, z)),
        "down": ((X, y, z), (x, y, z), (X, y, Z)),
    }[face]
    normal = {"west": (-1, 0, 0), "east": (1, 0, 0), "north": (0, 0, -1), "south": (0, 0, 1), "up": (0, 1, 0),
              "down": (0, -1, 0)}[face]
    corner = np.array(left_top, float)
    return corner, np.array(right_top, float) - corner, np.array(left_bottom, float) - corner, np.array(normal, float)


def ambient_occlusion(rig, points, normals, reach=9.0, rays=28, seed=3):
    """Quanto céu cada ponto vê, de 0 a 1, contra todos os cubos na pose de repouso e o chão."""
    rng = np.random.default_rng(seed)
    world = rig.matrices()
    boxes = []
    for bone in rig.bones.values():
        for cube in bone.cubes:
            inverse = np.linalg.inv(world[bone.name] @ cube.matrix())
            boxes.append((inverse, np.array(cube.origin), np.array(cube.origin) + np.array(cube.size)))
    directions = rng.normal(size=(rays, 3))
    directions /= np.linalg.norm(directions, axis=1, keepdims=True)
    visible = np.zeros(len(points))
    weight = np.zeros(len(points))
    start = points + normals * 0.35
    for direction in directions:
        facing = normals @ direction
        rayward = np.where(facing[:, None] < 0, -direction, direction)
        cosine = np.abs(facing)
        blocked = np.zeros(len(points), bool)
        for inverse, low, high in boxes:
            o = start @ inverse[:3, :3].T + inverse[:3, 3]
            d = rayward @ inverse[:3, :3].T
            with np.errstate(divide="ignore", invalid="ignore"):
                a = (low - o) / d
                b = (high - o) / d
            near = np.nanmax(np.minimum(a, b), axis=1)
            far = np.nanmin(np.maximum(a, b), axis=1)
            blocked |= (far > np.maximum(near, 0.02)) & (near < reach)
        with np.errstate(divide="ignore", invalid="ignore"):
            ground = -start[:, 1] / rayward[:, 1]
        blocked |= (ground > 0) & (ground < reach)
        visible += np.where(blocked, 0.0, cosine)
        weight += cosine
    return visible / np.maximum(weight, 1e-6)


def noise(points, scale, seed=0):
    """Ruído de valor em 3D, suave, de 0 a 1."""
    p = np.asarray(points) / scale + 1000.0
    cell = np.floor(p).astype(np.int64)
    f = p - cell
    f = f * f * (3 - 2 * f)
    total = np.zeros(len(p))
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                corner = hash_noise(cell[:, 0] + dx, cell[:, 1] + dy, cell[:, 2] + dz, seed)
                total += corner * np.abs(1 - dx - f[:, 0]) * np.abs(1 - dy - f[:, 1]) * np.abs(1 - dz - f[:, 2])
    return total


def hash_noise(x, y, z, seed=0):
    h = (x * 374761393 + y * 668265263 + z * 2147483647 + seed * 1274126177) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


# ---- Exportação ----

def number(value):
    value = round(float(value), 4)
    return int(value) if value == int(value) else value


def export_geometry(rig, texture_width, texture_height, bounds=(5, 4)):
    bones = []
    for bone in rig.bones.values():
        entry = {"name": bone.name}
        if bone.parent:
            entry["parent"] = bone.parent
        entry["pivot"] = [number(-bone.pivot[0]), number(bone.pivot[1]), number(bone.pivot[2])]
        if any(bone.rot):
            entry["rotation"] = [number(-bone.rot[0]), number(-bone.rot[1]), number(bone.rot[2])]
        cubes = []
        for cube in bone.cubes:
            out = {"origin": [number(-cube.origin[0] - cube.size[0]), number(cube.origin[1]), number(cube.origin[2])],
                   "size": [number(s) for s in cube.size]}
            if any(cube.rot):
                pivot = cube.pivot or cube.center()
                out["pivot"] = [number(-pivot[0]), number(pivot[1]), number(pivot[2])]
                out["rotation"] = [number(-cube.rot[0]), number(-cube.rot[1]), number(cube.rot[2])]
            out["uv"] = {face: {"uv": [u, v], "uv_size": [number(fw), number(fh)]}
                         for face, (u, v, fw, fh) in cube.uv.items()}
            cubes.append(out)
        if cubes:
            entry["cubes"] = cubes
        bones.append(entry)
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.{rig.name}", "texture_width": texture_width,
                        "texture_height": texture_height, "visible_bounds_width": bounds[0],
                        "visible_bounds_height": bounds[1], "visible_bounds_offset": [0, 1, 0]},
        "bones": bones}]}


def export_animations(name, clips):
    """`clips`: nome → {"length", "loop", "frames": [(tempo, pose)]}; a pose é a de `Rig.matrices`."""
    animations = {}
    for clip, data in clips.items():
        bones = {}
        names = {bone for _, pose in data["frames"] for bone in pose}
        for bone in sorted(names):
            tracks = {}
            for channel, key, signs in (("rotation", "rot", (-1, -1, 1)), ("position", "pos", (-1, 1, 1))):
                keys = [(time, pose.get(bone, {}).get(key, (0, 0, 0))) for time, pose in data["frames"]]
                if all(abs(v) < 1e-3 for _, values in keys for v in values):
                    continue
                tracks[channel] = {f"{time:.4g}": [number(round(v * s, 2)) for v, s in zip(values, signs)]
                                   for time, values in thin(keys)}
            if tracks:
                bones[bone] = tracks
        entry = {"animation_length": number(data["length"]), "bones": bones}
        if data.get("loop"):
            entry["loop"] = True
        animations[f"animation.{name}.{clip}"] = entry
    return {"format_version": "1.8.0", "animations": animations}


def thin(keys):
    """Tira os quadros que a interpolação linear já dá."""
    kept = [keys[0]]
    for i in range(1, len(keys) - 1):
        (t0, a), (t1, b), (t2, c) = kept[-1], keys[i], keys[i + 1]
        k = (t1 - t0) / max(1e-9, t2 - t0)
        if any(abs(p + (r - p) * k - q) > 0.12 for p, q, r in zip(a, b, c)):
            kept.append(keys[i])
    kept.append(keys[-1])
    return kept


def save(rig, image, clips, texture_width, texture_height):
    for folder in ("geo/entity", "animations/entity", "textures/entity"):
        (ASSETS / folder).mkdir(parents=True, exist_ok=True)
    compact = {"ensure_ascii": False, "separators": (",", ":")}
    (ASSETS / f"geo/entity/{rig.name}.geo.json").write_text(
        json.dumps(export_geometry(rig, texture_width, texture_height), **compact) + "\n", encoding="utf-8")
    (ASSETS / f"animations/entity/{rig.name}.animation.json").write_text(
        json.dumps(export_animations(rig.name, clips), **compact) + "\n", encoding="utf-8")
    image.save(ASSETS / f"textures/entity/{rig.name}.png")
