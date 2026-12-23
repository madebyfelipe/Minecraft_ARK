"""Pranchas de prévia de um modelo de tools/creatures: vistas e poses, sem abrir o jogo."""
from concurrent.futures import ProcessPoolExecutor

from PIL import Image

from render import render


def _one(job):
    rig, texture, options = job
    return render(rig, texture, **options)


def grid(rig, texture, shots, columns, size):
    jobs = [(rig, texture, {"size": size, **shot}) for shot in shots]
    with ProcessPoolExecutor(4) as pool:
        images = list(pool.map(_one, jobs))
    out = Image.new("RGB", (columns * size[0], -(-len(images) // columns) * size[1]))
    for i, image in enumerate(images):
        out.paste(image, ((i % columns) * size[0], (i // columns) * size[1]))
    return out


def pose_at(clips, name, fraction):
    frames = clips[name]["frames"]
    return frames[int(fraction * (len(frames) - 1))][1]


def sheet(rig, texture, clips, folder):
    folder.mkdir(parents=True, exist_ok=True)
    texture.resize((texture.width * 4, texture.height * 4), Image.NEAREST).save(folder / f"{rig.name}-textura.png")
    grid(rig, texture, [
        {"yaw": 90, "pitch": 5, "distance": 185, "focus": (0, 28, 4), "pose": pose_at(clips, "idle", 0.1)},
        {"yaw": 38, "pitch": 10, "distance": 150, "focus": (0, 32, -8), "pose": pose_at(clips, "roar", 0.5)},
        {"yaw": 62, "pitch": 6, "distance": 175, "focus": (0, 36, -4), "pose": pose_at(clips, "lunge", 0.46)},
        {"yaw": 145, "pitch": 20, "distance": 185, "focus": (0, 26, 6), "pose": pose_at(clips, "walk", 0.1)},
    ], 2, (960, 620)).save(folder / f"{rig.name}.png")
