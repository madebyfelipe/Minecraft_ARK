#!/usr/bin/env python3
"""Escreve os blocos `combat` e `taming.capture` de cada espécie (golpes com preparo e captura em combate).

Os números ficam aqui, numa tabela só, para dar para comparar uma espécie com a outra. Rodar de novo é seguro:
    python3 tools/set_combat.py
"""
import json
import pathlib

SPECIES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data/iceagesurvival/iceagesurvival/species"


def bite(reach, windup, recovery, damage=1.0, cooldown=4, knockback=0.0, knockdown=False, move="bite", arc=100):
    return move_of(move, "bite", reach, windup, 2, recovery, cooldown, arc=arc, damage=damage, knockback=knockback,
                   knockdown=knockdown)


def lunge(near, far, windup, recovery, speed, lift, damage=1.4, cooldown=80, active=12, weight=2.0, move="lunge"):
    return move_of(move, "lunge", far, windup, active, recovery, cooldown, min_range=near, damage=damage, speed=speed,
                   lift=lift, knockback=0.35, knockdown=True, weight=weight)


def sweep(reach, windup, recovery, knockback, damage=0.8, cooldown=60, arc=360, weight=0.6, knockdown=True, move="tail"):
    return move_of(move, "sweep", reach, windup, 3, recovery, cooldown, arc=arc, damage=damage, knockback=knockback,
                   knockdown=knockdown, weight=weight)


def move_of(name, shape, reach, windup, active, recovery, cooldown, min_range=0.0, arc=100, weight=1.0, **impact):
    out = {"id": name, "shape": shape}
    if min_range:
        out["min_range"] = min_range
    out["reach"] = reach
    if shape != "lunge" and arc != 100:
        out["arc"] = arc
    out.update(windup=windup, active=active, recovery=recovery, cooldown=cooldown)
    plain = {"damage": 1.0, "speed": 0.0, "lift": 0.0, "knockback": 0.0, "knockdown": False}
    impact = {key: value for key, value in impact.items() if value != plain[key]}
    if impact:
        out["impact"] = impact
    if weight != 1.0:
        out["weight"] = weight
    return out


def combat(moves, flinch, attackers=1, ring=6.0, on_sight=False):
    out = {}
    if on_sight:
        out["attacks_on_sight"] = True
    out.update(flinch=flinch, attackers=attackers, ring=ring, moves=moves)
    return out


# Raptores: bote de longe, dois investem e o resto cerca. Os gigantes avisam mais e erram feio; a cauda limpa os lados.
COMBAT = {
    "velociraptor": combat([bite(1.3, 8, 9), lunge(2.5, 8.0, 13, 14, 1.15, 0.38)], 0.12, 2, 5.5, True),
    "utahraptor": combat([bite(1.6, 9, 9), lunge(3.0, 9.0, 13, 14, 1.25, 0.4)], 0.14, 2, 6.5, True),
    "ornitholestes": combat([bite(1.1, 6, 8)], 0.12),
    "allosaurus": combat([bite(2.0, 11, 11, knockback=0.4), lunge(4.0, 10.0, 17, 18, 1.3, 0.28, damage=1.3, cooldown=120),
                          sweep(2.4, 13, 14, 1.1)], 0.2, 1, 9.0),
    "tyrannosaurus": combat([bite(2.6, 14, 14, knockback=0.6, knockdown=True),
                             lunge(5.0, 11.0, 20, 24, 0.55, 0.0, damage=1.25, cooldown=160, active=20, weight=1.5, move="charge"),
                             sweep(3.0, 16, 16, 1.5)], 0.3),
    "giganotosaurus": combat([bite(2.6, 13, 13, knockback=0.5, knockdown=True),
                              lunge(5.0, 11.0, 19, 24, 0.55, 0.0, damage=1.2, cooldown=160, active=20, weight=1.5, move="charge"),
                              sweep(3.0, 16, 16, 1.4)], 0.3),
    "spinosaurus": combat([bite(2.8, 13, 13, knockback=0.4), bite(2.2, 10, 14, damage=1.2, cooldown=50, knockback=0.9,
                                                               knockdown=True, move="claw", arc=150),
                           sweep(3.0, 16, 16, 1.4)], 0.3),
    "baryonyx": combat([bite(2.0, 10, 11), bite(1.6, 9, 12, damage=1.2, cooldown=50, knockback=0.6, move="claw", arc=140)], 0.2),
    "megalania": combat([bite(1.6, 10, 10)], 0.18),
    "kelenken": combat([bite(1.8, 11, 8)], 0.18),
    "smilodon": combat([bite(1.4, 8, 9), lunge(3.0, 8.0, 13, 15, 1.2, 0.36)], 0.16),
    "direbear": combat([bite(1.7, 11, 11, knockback=0.7, move="swipe", arc=140), bite(1.6, 10, 10)], 0.22),
    "dire_wolf": combat([bite(1.2, 7, 8), lunge(2.5, 6.0, 11, 12, 1.0, 0.34)], 0.12, 2, 5.0),
    "mammoth": combat([bite(2.2, 13, 13, knockback=1.2, knockdown=True, move="gore", arc=140)], 0.3),
    "elasmotherium": combat([bite(1.8, 11, 12, knockback=1.0, move="gore")], 0.22),
    "triceratops": combat([bite(2.2, 12, 13, knockback=1.4, knockdown=True, move="gore")], 0.3),
    "stegosaurus": combat([sweep(2.8, 13, 14, 1.3, damage=1.0, cooldown=8, weight=1.0)], 0.3),
    "brontosaurus": combat([sweep(3.4, 17, 18, 1.8, damage=1.0, cooldown=10, weight=1.0)], 0.0),
}

# segundos para prender no nível 1 com a vida cheia, segundos no chão sem rede, e a menor rede que segura
CAPTURE = {
    "test_creature": (6, 12, "light"), "dodo": (3, 16, "light"), "ornitholestes": (4, 14, "light"),
    "velociraptor": (7, 14, "light"), "dire_wolf": (7, 14, "light"), "gallimimus": (8, 14, "light"),
    "pteranodon": (8, 14, "light"), "utahraptor": (11, 13, "light"), "smilodon": (11, 13, "light"),
    "elasmotherium": (14, 14, "heavy"), "kelenken": (14, 13, "heavy"), "megalania": (14, 13, "heavy"),
    "quetzalcoatlus": (16, 13, "heavy"), "baryonyx": (18, 12, "heavy"), "direbear": (18, 12, "heavy"),
    "allosaurus": (20, 12, "heavy"), "stegosaurus": (22, 13, "heavy"), "ankylosaurus": (22, 13, "heavy"),
    "mammoth": (22, 13, "heavy"), "triceratops": (24, 13, "heavy"), "giganotosaurus": (30, 11, "heavy"),
    "spinosaurus": (30, 11, "heavy"), "tyrannosaurus": (30, 11, "heavy"), "brontosaurus": (36, 18, "heavy"),
}
RETIRED = ("torpor_decay_per_second", "required_food", "required_food_per_level", "feed_interval_seconds")


def main():
    for path in sorted(SPECIES.glob("*.json")):
        data = json.loads(path.read_text(encoding="utf-8"))
        name = path.stem
        if name in COMBAT:
            data["combat"] = COMBAT[name]
        taming = data.get("taming")
        if taming:
            for key in RETIRED:
                taming.pop(key, None)
            seconds, window, net = CAPTURE[name]
            foods = taming.pop("foods")
            taming["capture"] = {"seconds": seconds, "window_seconds": window, "net": net}
            taming["foods"] = foods
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
