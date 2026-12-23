#!/usr/bin/env python3
"""Rede de captura e rede de contenção: ícone 16×16, modelo do item e receitas (com e sem TerraFirmaCraft).

    python3 tools/gen_capture_nets.py
"""
import json
import math
import pathlib

from PIL import Image

RES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = RES / "assets/iceagesurvival"
DATA = RES / "data/iceagesurvival"


def icon(name, rope, shade, weight, weight_dark, strap):
    """Rede embolada: um disco de malha em losangos, com pesos na borda e a alça que a amarra."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    cx, cy, radius = 7.5, 8.5, 6.2
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - cx, y - cy)
            if distance > radius + 0.4:
                continue
            # Fios em diagonal, abrindo do centro para a borda; onde não há fio, o vão deixa ver a camada de trás.
            strand = (x + y) % 3 == 0 or (x - y) % 3 == 0
            light = (cx - x) + (cy - y) > 0
            if strand:
                color = rope if light else shade
            elif distance > radius - 1.0:
                color = shade
            else:
                color = tuple(int(c * 0.45) for c in shade)
            image.putpixel((x, y), color + (255,))
    for degrees in range(20, 380, 60):
        x = round(cx + math.cos(math.radians(degrees)) * radius)
        y = round(cy + math.sin(math.radians(degrees)) * radius)
        for dx, dy, color in ((0, 0, weight), (1, 0, weight_dark), (0, 1, weight_dark)):
            if 0 <= x + dx < 16 and 0 <= y + dy < 16:
                image.putpixel((x + dx, y + dy), color + (255,))
    for x in range(5, 11):
        image.putpixel((x, 1), strap + (255,))
    for y in (2, 3):
        image.putpixel((5, y), strap + (255,))
        image.putpixel((10, y), strap + (255,))
    image.save(ASSETS / f"textures/item/{name}.png")
    write(ASSETS / f"models/item/{name}.json",
          {"parent": "minecraft:item/generated", "textures": {"layer0": f"iceagesurvival:item/{name}"}})


def write(path, data):
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def bench(name, ingredients, count):
    """A receita da bancada e a variante do TerraFirmaCraft, com ferro forjado no lugar do lingote do vanilla."""
    def recipe(iron):
        return {"type": "iceagesurvival:bench", "bench": "armory",
                "ingredients": [{**(iron if item == "iron" else {"item": item}), "count": amount}
                                for item, amount in ingredients],
                "result": {"item": f"iceagesurvival:{name}", "count": count}}
    write(DATA / f"recipes/bench/armory/{name}.json", recipe({"item": "minecraft:iron_ingot"}))
    write(DATA / f"recipes/bench/armory/{name}_tfc.json", {
        "conditions": [{"type": "forge:mod_loaded", "modid": "tfc"}], **recipe({"tag": "forge:ingots/wrought_iron"})})


def main():
    icon("capture_net", (214, 190, 138), (156, 128, 82), (150, 150, 148), (92, 92, 92), (122, 84, 48))
    icon("containment_net", (150, 162, 168), (88, 100, 108), (226, 168, 52), (150, 104, 28), (52, 58, 62))
    write(DATA / "recipes/capture_net.json", {
        "type": "minecraft:crafting_shaped", "category": "equipment",
        "pattern": ["SVS", "VSV", "SVS"],
        "key": {"S": {"item": "minecraft:string"}, "V": {"item": "minecraft:vine"}},
        "result": {"item": "iceagesurvival:capture_net", "count": 4}})
    write(DATA / "recipes/capture_net_from_leather.json", {
        "type": "minecraft:crafting_shaped", "category": "equipment",
        "pattern": ["S S", " L ", "S S"],
        "key": {"S": {"item": "minecraft:string"}, "L": {"item": "minecraft:leather"}},
        "result": {"item": "iceagesurvival:capture_net", "count": 2}})
    bench("containment_net", [("iceagesurvival:capture_net", 1), ("minecraft:chain", 2), ("iron", 1)], 1)


if __name__ == "__main__":
    main()
