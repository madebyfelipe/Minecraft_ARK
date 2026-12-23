"""Prévia dos modelos de tools/creatures sem abrir o jogo: z-buffer em NumPy, mesma geometria, textura e pose."""
import math

import numpy as np
from PIL import Image

from rig import FACES, face_frame


def quads(rig, pose=None):
    world = rig.matrices(pose)
    out = []
    for bone in rig.bones.values():
        for cube in bone.cubes:
            matrix = world[bone.name] @ cube.matrix()
            for face in FACES:
                corner, across, down, normal = face_frame(cube, face)
                points = np.array([corner, corner + across, corner + across + down, corner + down])
                u, v, w, h = cube.uv[face]
                out.append((points @ matrix[:3, :3].T + matrix[:3, 3], matrix[:3, :3] @ normal,
                            np.array([[u, v], [u + w, v], [u + w, v + h], [u, v + h]], float)))
    return out


def render(rig, texture, pose=None, yaw=35, pitch=12, size=(960, 640), focus=(0, 26, 4), distance=190, lens=2.1,
           background=((38, 46, 42), (92, 104, 88)), supersample=2, ground=True):
    """`yaw` 0 olha a criatura de frente; 90, pelo lado direito dela."""
    width, height = size[0] * supersample, size[1] * supersample
    yaw_r, pitch_r = math.radians(yaw), math.radians(pitch)
    forward = -np.array([math.sin(yaw_r) * math.cos(pitch_r), math.sin(pitch_r), -math.cos(yaw_r) * math.cos(pitch_r)])
    eye = np.array(focus, float) - forward * distance
    right = np.cross(forward, [0, 1, 0]); right /= np.linalg.norm(right)
    up = np.cross(right, forward)
    basis = np.array([right, up, -forward])
    ramp = np.linspace(0, 1, height)[:, None, None]
    canvas = np.broadcast_to(np.array(background[0]) * (1 - ramp) + np.array(background[1]) * ramp,
                             (height, width, 3)).astype(float).copy()
    depth = np.full((height, width), -np.inf)
    pixels = np.asarray(texture.convert("RGBA")).astype(float)
    key = np.array([0.45, 0.8, -0.45]); key /= np.linalg.norm(key)
    rim = np.array([-0.6, 0.35, 0.7]); rim /= np.linalg.norm(rim)
    focal = lens * width / 2

    def project(points):
        q = (points - eye) @ basis.T
        z = -q[:, 2]
        return np.column_stack((q[:, 0] / z * focal + width / 2, height / 2 - q[:, 1] / z * focal, 1.0 / z))

    faces = quads(rig, pose)
    if ground:
        shadow(canvas, project, faces, width, height)
    for points, normal, uv in faces:
        screen = project(points)
        light = 0.52 + 0.50 * max(0.0, normal @ key) + 0.16 * max(0.0, normal @ rim) + 0.08 * normal[1]
        for ids in ((0, 1, 2), (0, 2, 3)):
            triangle(canvas, depth, pixels, screen[list(ids)], uv[list(ids)], light, width, height)
    image = Image.fromarray(np.clip(canvas, 0, 255).astype("uint8"))
    return image.resize(size, Image.LANCZOS)


def weights(t, xx, yy):
    a, b, c = t
    den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
    if abs(den) < 1e-9:
        return None
    w0 = ((b[1] - c[1]) * (xx - c[0]) + (c[0] - b[0]) * (yy - c[1])) / den
    w1 = ((c[1] - a[1]) * (xx - c[0]) + (a[0] - c[0]) * (yy - c[1])) / den
    return w0, w1, 1 - w0 - w1


def bounds(t, width, height):
    x0, x1 = max(0, math.floor(t[:, 0].min())), min(width - 1, math.ceil(t[:, 0].max()))
    y0, y1 = max(0, math.floor(t[:, 1].min())), min(height - 1, math.ceil(t[:, 1].max()))
    return (x0, x1, y0, y1) if x0 <= x1 and y0 <= y1 else None


def triangle(canvas, depth, pixels, t, tc, light, width, height):
    box = bounds(t, width, height)
    if box is None:
        return
    x0, x1, y0, y1 = box
    xx, yy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
    w = weights(t, xx, yy)
    if w is None:
        return
    inverse = w[0] * t[0, 2] + w[1] * t[1, 2] + w[2] * t[2, 2]
    with np.errstate(divide="ignore", invalid="ignore"):
        u = sum(w[i] * t[i, 2] * tc[i, 0] for i in range(3)) / inverse
        v = sum(w[i] * t[i, 2] * tc[i, 1] for i in range(3)) / inverse
    ui = np.clip(np.nan_to_num(u).astype(int), 0, pixels.shape[1] - 1)
    vi = np.clip(np.nan_to_num(v).astype(int), 0, pixels.shape[0] - 1)
    color = pixels[vi, ui]
    region = depth[y0:y1 + 1, x0:x1 + 1]
    mask = (w[0] >= -1e-7) & (w[1] >= -1e-7) & (w[2] >= -1e-7) & (inverse > region) & (color[:, :, 3] > 30)
    canvas[y0:y1 + 1, x0:x1 + 1][mask] = (color[:, :, :3] * light)[mask]
    region[mask] = inverse[mask]


def shadow(canvas, project, faces, width, height):
    """Sombra de contato: o corpo achatado no chão, borrado."""
    from PIL import ImageDraw, ImageFilter
    mask = Image.new("L", (width, height), 0)
    draw = ImageDraw.Draw(mask)
    for points, _, _ in faces:
        flat = points.copy()
        flat[:, 0] -= flat[:, 1] * 0.25
        flat[:, 2] += flat[:, 1] * 0.25
        flat[:, 1] = 0
        draw.polygon([tuple(p) for p in project(flat)[:, :2]], fill=150)
    alpha = np.asarray(mask.filter(ImageFilter.GaussianBlur(width / 160)), float)[:, :, None] / 255
    canvas *= 1 - alpha * 0.75
