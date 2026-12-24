#!/usr/bin/env python3
"""Os dados do terminal de campo (D66, D67 e D75): o que ele vende e por quanto, o saque dos lugares militares e os textos.

Arma de fogo só sai do terminal: aqui também se apagam as receitas dela e se troca a arma do saque por munição, amostras e
peças. Rodar de novo SOBRESCREVE os arquivos; nos de texto, só as chaves daqui.
"""
import json
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "src" / "main" / "resources"
DATA = RES / "data" / "iceagesurvival"
LANG = RES / "assets" / "iceagesurvival" / "lang"

# nome: (prateleira, item, quantidade, preço em amostras, NBT)
OFFERS = {
    "handgun": ("weapon", "handgun", 1, 12, '{Rounds:15}'),
    "shotgun": ("weapon", "shotgun", 1, 40, '{Rounds:8}'),
    "tranq_rifle": ("weapon", "tranq_rifle", 1, 45, None),
    "submachine_gun": ("weapon", "submachine_gun", 1, 90, '{Rounds:36}'),
    "heavy_machine_gun": ("weapon", "heavy_machine_gun", 1, 220, '{Rounds:100}'),
    "solid_cannon": ("weapon", "solid_cannon", 1, 260, '{Rounds:6}'),
    "anti_tank_rifle": ("weapon", "anti_tank_rifle", 1, 340, '{Rounds:5}'),
    "light_rounds": ("ammo", "light_rounds", 32, 4, None),
    "shotgun_shells": ("ammo", "shotgun_shells", 8, 5, None),
    "tranq_dart": ("ammo", "tranq_dart", 8, 4, None),
    "solid_cell": ("ammo", "solid_cell", 2, 8, None),
    "heavy_rounds": ("ammo", "heavy_rounds", 5, 12, None),
    "bandage": ("field", "bandage", 2, 3, None),
    "med_kit": ("field", "med_kit", 1, 6, None),
    "capture_net": ("field", "capture_net", 1, 3, None),
    "containment_net": ("field", "containment_net", 1, 15, None),
}

GUN_RECIPES = ("handgun", "shotgun", "submachine_gun", "tranq_rifle")


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def offers():
    folder = DATA / "iceagesurvival" / "offer"
    for old in folder.glob("*.json"):
        old.unlink()
    for order, (name, (shelf, item, count, price, tag)) in enumerate(OFFERS.items()):
        data = {"shelf": shelf, "item": f"iceagesurvival:{item}", "count": count, "price": price, "order": order}
        if tag:
            key, value = tag.strip("{}").split(":")
            data["tag"] = {key: int(value)}
        write(folder / f"{name}.json", data)
    for name in GUN_RECIPES:
        (DATA / "recipes" / "bench" / "armory" / f"{name}.json").unlink(missing_ok=True)


# ---- saque

def entry(item, least=1, most=1, weight=None):
    out = {"type": "minecraft:item", "name": item if ":" in item else f"iceagesurvival:{item}"}
    if weight:
        out["weight"] = weight
    if most > 1:
        out["functions"] = [{"function": "minecraft:set_count",
                             "count": {"type": "minecraft:uniform", "min": least, "max": most}}]
    return out


def pool(rolls, *entries, chance=None):
    least, most = rolls if isinstance(rolls, tuple) else (rolls, rolls)
    out = {"rolls": least if least == most else {"type": "minecraft:uniform", "min": least, "max": most}}
    if chance:
        out["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
    out["entries"] = list(entries)
    return out


AMMO = (entry("light_rounds", 12, 32, 5), entry("shotgun_shells", 4, 12, 3), entry("solid_cell", 1, 4, 2),
        entry("heavy_rounds", 1, 3, 2))
PARTS = (entry("minecraft:iron_ingot", 2, 5, 4), entry("minecraft:copper_ingot", 2, 6, 3),
         entry("minecraft:redstone", 2, 6, 3), entry("minecraft:gunpowder", 1, 4, 2), entry("circuit", 1, 2, 2))
FOOD = (entry("minecraft:bread", 1, 3, 3), entry("minecraft:string", 2, 5, 2))


def loot():
    tables = {
        "field_post": [pool(1, entry("biological_sample", 2, 6)), pool(1, entry("bandage", 1, 2), chance=0.7),
                       pool(1, entry("light_rounds", 8, 20), chance=0.7), pool((1, 2), *FOOD), pool(1, *PARTS, chance=0.5),
                       pool(1, entry("capture_net", 1, 2), chance=0.3)],
        "military_outpost": [pool(1, entry("biological_sample", 5, 12)), pool(1, entry("tranq_dart", 4, 12), chance=0.6),
                             pool(1, entry("signal_receiver"), chance=0.3), pool((1, 2), *FOOD), pool((1, 2), *PARTS),
                             pool((1, 2), *AMMO), pool(1, entry("bandage", 1, 3, 3), entry("med_kit", weight=2), chance=0.6)],
        "military_outpost_command": [pool(1, entry("biological_sample", 12, 24)), pool(1, entry("signal_receiver")),
                                     pool(1, entry("tranq_dart", 4, 12), chance=0.6), pool((1, 2), *FOOD), pool((2, 3), *PARTS),
                                     pool((2, 4), *AMMO), pool(1, entry("med_kit", 1, 2)),
                                     pool(1, entry("containment_net"), chance=0.35)],
        "military_base": [pool(1, entry("biological_sample", 15, 30)), pool(1, entry("tranq_dart", 6, 16), chance=0.8),
                          pool(1, *FOOD), pool((2, 4), *PARTS), pool((3, 5), *AMMO), pool(1, entry("med_kit", 1, 2)),
                          pool(1, entry("containment_net", 1, 2), chance=0.5)],
    }
    for name, pools in tables.items():
        write(DATA / "loot_tables" / "chests" / f"{name}.json", {"type": "minecraft:chest", "pools": pools})


# ---- estrutura

def structures():
    kinds = {"field_post": 3, "field_post_ruined": 2}
    for name in kinds:
        write(DATA / "worldgen" / "structure" / f"{name}.json", {
            "type": "iceagesurvival:military_outpost", "biomes": "#iceagesurvival:has_military_outpost", "spawn_overrides": {},
            "step": "surface_structures", "terrain_adaptation": "beard_thin", "template": f"iceagesurvival:{name}",
            "search_radius": 1})
    write(DATA / "worldgen" / "structure_set" / "field_posts.json", {
        "structures": [{"structure": f"iceagesurvival:{name}", "weight": weight} for name, weight in kinds.items()],
        "placement": {"type": "minecraft:random_spread", "salt": 51051705, "spacing": 18, "separation": 8}})


# ---- textos: chave → (português, inglês)

TEXTS = {
    "block.iceagesurvival.field_terminal": ("Terminal de Campo", "Field Terminal"),
    "item.iceagesurvival.bandage": ("Atadura", "Bandage"),
    "item.iceagesurvival.bandage.tooltip": ("Estanca o sangramento e recupera 2 corações", "Stops bleeding and restores 2 hearts"),
    "item.iceagesurvival.med_kit": ("Kit Médico", "Med Kit"),
    "item.iceagesurvival.med_kit.tooltip": (
        "Fecha qualquer ferimento, conserta a perna e recupera 7 corações",
        "Closes any wound, sets a broken leg and restores 7 hearts"),
    "item.iceagesurvival.implant.hint": ("Num Terminal de Campo, com amostras, ele volta",
                                         "At a Field Terminal, samples bring it back"),
    "entity.iceagesurvival.fallen_survivor": ("Corpo", "Body"),
    "iceagesurvival.fallen.title": ("Você morreu", "You died"),
    "iceagesurvival.fallen.left": ("%s amostras ficaram no corpo", "%s samples stayed with the body"),
    "iceagesurvival.fallen.return": ("Voltar ao último terminal", "Return to the last terminal"),
    "iceagesurvival.fallen.name": ("Corpo de %s", "Body of %s"),
    "iceagesurvival.fallen.name_samples": ("Corpo de %s: %s amostras", "Body of %s: %s samples"),
    "iceagesurvival.fallen.recovered": ("%s amostras recuperadas", "%s samples recovered"),
    "iceagesurvival.field_terminal.title": ("Terminal de campo", "Field terminal"),
    "iceagesurvival.field_terminal.lost": ("O seu terminal foi arrancado: a volta é no começo do mundo",
                                           "Your terminal was removed: you now return to the world start"),
    "iceagesurvival.field_terminal.samples": ("Amostras", "Samples"),
    "iceagesurvival.field_terminal.tab.weapon": ("Armas", "Weapons"),
    "iceagesurvival.field_terminal.tab.supply": ("Suprimentos", "Supplies"),
    "iceagesurvival.field_terminal.tab.treat": ("Tratamento", "Treatment"),
    "iceagesurvival.field_terminal.tab.revive": ("Recriação", "Regrowth"),
    "iceagesurvival.field_terminal.linked": ("Ponto de retorno gravado neste terminal", "Return point saved to this terminal"),
    "iceagesurvival.field_terminal.known": ("Ponto de retorno: este terminal", "Return point: this terminal"),
    "iceagesurvival.field_terminal.credit": ("Primeiro acesso: %s amostras creditadas", "First access: %s samples credited"),
    "iceagesurvival.field_terminal.body": ("Último corpo: %s m %s, %s amostras", "Last body: %s m %s, %s samples"),
    "iceagesurvival.field_terminal.body.elsewhere": ("Último corpo: fora daqui, %s amostras", "Last body: another place, %s samples"),
    "iceagesurvival.field_terminal.buy": ("Comprar", "Buy"),
    "iceagesurvival.field_terminal.owned": ("Você tem %s", "You have %s"),
    "iceagesurvival.field_terminal.short": ("Faltam %s", "%s short"),
    "iceagesurvival.field_terminal.damage": ("Dano", "Damage"),
    "iceagesurvival.field_terminal.reach": ("Alcance", "Reach"),
    "iceagesurvival.field_terminal.rate": ("Cadência", "Rate"),
    "iceagesurvival.field_terminal.magazine": ("Pente", "Magazine"),
    "iceagesurvival.field_terminal.uses": ("Munição: %s", "Ammo: %s"),
    "iceagesurvival.field_terminal.noise": ("Barulho", "Noise"),
    "iceagesurvival.field_terminal.vitality": ("Vitalidade", "Vitality"),
    "iceagesurvival.field_terminal.healthy": ("Nada a tratar", "Nothing to treat"),
    "iceagesurvival.field_terminal.wound.bleeding": ("Sangramento", "Bleeding"),
    "iceagesurvival.field_terminal.wound.broken_leg": ("Perna quebrada", "Broken leg"),
    "iceagesurvival.field_terminal.wound.poison": ("Veneno", "Poison"),
    "iceagesurvival.field_terminal.wound.wither": ("Necrose", "Necrosis"),
    "iceagesurvival.field_terminal.treat": ("Tratar", "Treat"),
    "iceagesurvival.field_terminal.revive": ("Recriar", "Regrow"),
    "iceagesurvival.field_terminal.level": ("Nível %s", "Level %s"),
    "iceagesurvival.field_terminal.no_implant": ("Nenhum implante com você", "No implant on you"),
    "iceagesurvival.field_terminal.no_implant.hint": (
        "Quando um animal seu morre, o implante fica no corpo dele. Traga o implante para refazer o animal aqui.",
        "When one of your animals dies, its implant stays in the body. Bring it here to grow the animal back."),
    "iceagesurvival.field_terminal.revive.hint": ("Volta com um quarto da vida, com a sela e a memória que tinha",
                                                  "Comes back at a quarter of its health, with its saddle and memory"),
    "iceagesurvival.field_terminal.reply.bought": ("Entregue", "Delivered"),
    "iceagesurvival.field_terminal.reply.treated": ("Tratamento concluído", "Treatment complete"),
    "iceagesurvival.field_terminal.reply.revived": ("Organismo refeito: está aí fora", "Organism regrown: it is outside"),
    "iceagesurvival.field_terminal.reply.too_expensive": ("Amostras insuficientes", "Not enough samples"),
    "iceagesurvival.field_terminal.reply.healthy": ("Nada a tratar", "Nothing to treat"),
    "iceagesurvival.field_terminal.reply.no_room": ("Sem espaço em volta para o corpo dele", "No room around here for its body"),
    "iceagesurvival.field_terminal.reply.failed": ("Pedido recusado", "Request refused"),
    **{f"iceagesurvival.field_terminal.direction.{k}": v for k, v in {
        "n": ("N", "N"), "ne": ("NE", "NE"), "e": ("L", "E"), "se": ("SE", "SE"), "s": ("S", "S"), "sw": ("SO", "SW"),
        "w": ("O", "W"), "nw": ("NO", "NW")}.items()},
    "subtitles.iceagesurvival.terminal.hum": ("Terminal zumbe", "Terminal hums"),
    "subtitles.iceagesurvival.terminal.use": ("Terminal responde", "Terminal responds"),
    "subtitles.iceagesurvival.terminal.revive": ("Terminal refaz um organismo", "Terminal regrows an organism"),
}


def texts():
    for index, name in enumerate(("pt_br", "en_us")):
        path = LANG / f"{name}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        data.update({key: pair[index] for key, pair in TEXTS.items()})
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def tags():
    path = RES / "data" / "minecraft" / "tags" / "blocks" / "mineable" / "pickaxe.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    if "iceagesurvival:field_terminal" not in data["values"]:
        data["values"].append("iceagesurvival:field_terminal")
        write(path, data)


if __name__ == "__main__":
    offers()
    loot()
    structures()
    texts()
    tags()
    print(f"{len(OFFERS)} ofertas, {len(TEXTS)} textos")
