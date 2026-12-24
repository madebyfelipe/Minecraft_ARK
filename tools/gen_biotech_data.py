#!/usr/bin/env python3
"""Os dados da biotecnologia (seção 3 do plano): o que cada corpo rende, os projetos, as receitas, as tags e os textos.

Tudo sai das tabelas deste arquivo; rodar de novo dá o mesmo resultado. Mexe em:

* `species/*.json`: o bloco `harvest` (amostras);
* `loot_tables/entities/*.json`: os materiais do corpo, depois da carne que já estava lá;
* `project/*.json`, `recipes/bench/*/*.json`, `recipes/*.json` e as tags;
* `lang/pt_br.json` e `lang/en_us.json`: os nomes e as explicações (as outras chaves ficam como estão).
"""

import json
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "src" / "main" / "resources"
DATA = RES / "data" / "iceagesurvival"
LANG = RES / "assets" / "iceagesurvival" / "lang"
MOD = "iceagesurvival:"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
    if not path.exists() or path.read_text(encoding="utf-8") != text:
        path.write_text(text, encoding="utf-8")


def item_id(name):
    return name if ":" in name else MOD + name


# ---------------------------------------------------------------- o que cada corpo rende

# espécie: (amostras, {material: (mínimo, máximo)})
BODIES = {
    "compsognathus": (1, {"gland": (0, 1)}),
    "ornitholestes": (1, {"gland": (1, 1)}),
    "velociraptor": (3, {"curved_claw": (1, 2), "gland": (0, 1)}),
    "oviraptor": (3, {"tendon": (0, 1)}),
    "pteranodon": (3, {"membrane": (1, 2)}),
    "gallimimus": (3, {"tendon": (2, 4)}),
    "utahraptor": (8, {"curved_claw": (2, 3), "tendon": (1, 1)}),
    "baryonyx": (8, {"curved_claw": (1, 2)}),
    "inostrancevia": (8, {"thick_hide": (1, 2), "gland": (1, 1)}),
    "quetzalcoatlus": (8, {"membrane": (3, 5)}),
    "triceratops": (5, {"thick_hide": (2, 4), "bone_plate": (1, 2)}),
    "stegosaurus": (5, {"bone_plate": (3, 5), "thick_hide": (1, 2)}),
    "ankylosaurus": (5, {"bone_plate": (4, 6), "thick_hide": (1, 2)}),
    "brontosaurus": (5, {"thick_hide": (4, 6), "tendon": (3, 5)}),
    "allosaurus": (25, {"serrated_tooth": (1, 3), "tendon": (1, 2)}),
    "spinosaurus": (25, {"thick_hide": (2, 3)}),
    "tyrannosaurus": (60, {"serrated_tooth": (1, 3), "thick_hide": (2, 4)}),
    "giganotosaurus": (60, {"serrated_tooth": (1, 3), "thick_hide": (2, 3)}),
}
MATERIALS = {"gland", "curved_claw", "tendon", "membrane", "thick_hide", "bone_plate", "serrated_tooth"}


def bodies():
    for species, (samples, loot) in BODIES.items():
        path = DATA / "iceagesurvival" / "species" / f"{species}.json"
        data = read(path)
        data["harvest"] = {"samples": samples}
        write(path, data)

        path = DATA / "loot_tables" / "entities" / f"{species}.json"
        table = read(path)
        names = {item_id(m) for m in MATERIALS}
        table["pools"] = [p for p in table["pools"] if p["entries"][0].get("name") not in names]
        for material, (low, high) in loot.items():
            entry = {"type": "minecraft:item", "name": item_id(material)}
            entry["functions"] = [{"function": "minecraft:set_count",
                                   "count": {"type": "minecraft:uniform", "min": low, "max": high}}]
            table["pools"].append({"rolls": 1, "entries": [entry]})
        write(path, table)


# ---------------------------------------------------------------- receitas de bancada

ANY = {"iron": "#forge:ingots/iron", "gold": "#forge:ingots/gold", "copper": "#forge:ingots/copper",
       "redstone": "#forge:dusts/redstone", "planks": "#minecraft:planks", "leaves": "#minecraft:leaves",
       "glass": "#forge:glass", "glass_pane": "#forge:glass_panes", "gold_nugget": "#forge:nuggets/gold",
       "carrion": "#iceagesurvival:carrion"}

# (bancada, resultado, quantos, projeto, {ingrediente: quantos})
BENCH = [
    ("armory", "circuit", 2, None, {"copper": 2, "gold": 1, "redstone": 2}),
    ("armory", "bone_alloy", 2, None, {"bone_plate": 1, "iron": 2}),
    # Nível I: ferro e cobre.
    ("armory", "claw_knife", 1, "claw_knife", {"curved_claw": 1, "plant_fiber": 2, "iron": 1}),
    ("construction", "bait", 2, "bait", {"carrion": 3, "gland": 1, "plant_fiber": 2}),
    ("construction", "foliage_suit", 1, "foliage_suit", {"plant_fiber": 12, "leaves": 8, "resin": 2}),
    ("armory", "bone_shield", 1, "bone_shield", {"bone_plate": 2, "thick_hide": 1, "iron": 2}),
    ("construction", "incubator", 1, "incubator", {"glass": 3, "plant_fiber": 4, "minecraft:furnace": 1, "iron": 3}),
    ("construction", "spike_trap", 2, "spike_trap", {"iron": 2, "planks": 2, "resin": 1}),
    # Nível II: ouro e redstone.
    ("armory", "containment_net", 1, "containment_net", {"capture_net": 1, "minecraft:chain": 2, "tendon": 2}),
    ("armory", "silencer", 1, "silencer", {"polymer": 2, "iron": 2, "plant_fiber": 2}),
    ("armory", "serrated_rounds", 16, "serrated_rounds", {"light_rounds": 16, "serrated_tooth": 1, "gold_nugget": 2}),
    ("armory", "motion_tracker", 1, "motion_tracker", {"circuit": 2, "polymer": 2, "membrane": 1, "glass_pane": 1}),
    ("armory", "night_goggles", 1, "night_goggles", {"circuit": 1, "polymer": 2, "gland": 1, "glass": 2}),
    ("armory", "runner_boots", 1, "runner_boots", {"tendon": 4, "thick_hide": 2, "polymer": 1}),
    ("armory", "glider", 1, "glider", {"membrane": 4, "tendon": 2, "polymer": 2}),
    ("armory", "plate_helmet", 1, "plate_armor", {"bone_alloy": 3, "thick_hide": 1}),
    ("armory", "plate_chest", 1, "plate_armor", {"bone_alloy": 6, "thick_hide": 2}),
    ("armory", "plate_legs", 1, "plate_armor", {"bone_alloy": 5, "thick_hide": 2}),
    # Nível III: diamante.
    ("construction", "field_terminal", 1, "field_terminal",
     {"circuit": 4, "polymer": 4, "minecraft:diamond": 2, "minecraft:iron_block": 2, "glass_pane": 2}),
]


def ingredient(name, count):
    full = ANY.get(name, name)
    key, value = ("tag", full[1:]) if full.startswith("#") else ("item", item_id(full))
    return {key: value, "count": count}


def recipes():
    for bench, result, count, project, costs in BENCH:
        data = {"type": MOD + "bench", "bench": bench}
        if project:
            data["project"] = MOD + project
        data["ingredients"] = [ingredient(name, n) for name, n in costs.items()]
        data["result"] = {"item": item_id(result), "count": count}
        write(DATA / "recipes" / "bench" / bench / f"{result}.json", data)
    # A chocadeira passou da mesa de trabalho para a bancada, com o que o Oviraptor ensina.
    (DATA / "recipes" / "incubator.json").unlink(missing_ok=True)

    # O que a mata e o corpo dão também serve ao resto do Minecraft.
    fiber, resin, hide, tendon = (item_id(n) for n in ("plant_fiber", "resin", "thick_hide", "tendon"))
    simple = {
        "string_from_fiber": ("misc", [fiber] * 3, "minecraft:string", 1),
        "string_from_tendon": ("misc", [tendon], "minecraft:string", 3),
        "torch_from_resin": ("misc", [resin, "minecraft:stick"], "minecraft:torch", 3),
        "leather_from_hide": ("misc", [hide], "minecraft:leather", 2),
        "slime_ball_from_resin": ("misc", [resin, resin], "minecraft:slime_ball", 1),
    }
    for name, (category, items, result, count) in simple.items():
        write(DATA / "recipes" / f"{name}.json", {
            "type": "minecraft:crafting_shapeless", "category": category,
            "ingredients": [{"item": i} for i in items], "result": {"item": result, "count": count}})
    write(DATA / "recipes" / "capture_net_from_fiber.json", {
        "type": "minecraft:crafting_shaped", "category": "equipment", "pattern": ["FVF", "VFV", "FVF"],
        "key": {"F": {"item": fiber}, "V": {"item": "minecraft:vine"}}, "result": {"item": item_id("capture_net"), "count": 4}})


# ---------------------------------------------------------------- projetos

HUNT, HIDE, TAME, WEAR, BASE = "hunt", "hide", "tame", "wear", "base"

# nome: (espécie, estudo, nível, linha, ícone, a ciência sustenta?, nomes, textos)
PROJECTS = {
    "claw_knife": ("velociraptor", 2, 1, HUNT, "claw_knife", True, ("Faca de garra", "Claw Knife"), (
        "A garra em foice do pé não cortava: enganchava e prendia a presa no chão, como a da águia. Um fóssil da "
        "Mongólia guarda o golpe no meio da luta. Montada num cabo, ela abre couro que o ferro só risca.",
        "The sickle claw on the foot did not slash: it hooked prey and pinned it down, as an eagle's does. A Mongolian "
        "fossil preserves the strike mid-fight. On a handle it opens hide that iron only scratches.")),
    "bait": ("compsognathus", 2, 1, HUNT, "bait", False, ("Isca de cheiro", "Scent Bait"), (
        "O bando pequeno chega primeiro a tudo o que morre: segue o cheiro contra o vento. A isca junta carne podre e "
        "glândula numa mancha que se sente de longe. Ponha a barlavento de quem você quer chamar.",
        "The small flock is first to anything that dies: it follows the smell upwind. The bait packs rotten meat and "
        "gland into a reek that carries far. Set it upwind of whatever you want to call.")),
    "foliage_suit": ("utahraptor", 1, 1, HIDE, "foliage_suit", False, ("Traje de folhagem", "Foliage Suit"), (
        "Meia tonelada que ninguém vê até ser tarde: ele fica parado na sombra e deixa o mato quebrar o contorno. O "
        "traje faz o mesmo com o seu. Vale parado ou agachado, no meio do verde; o cheiro continua saindo.",
        "Half a ton nobody sees until too late: it holds still in the shade and lets the brush break its outline. The "
        "suit does the same for yours. It works crouched or still, among the green; your scent still carries.")),
    "bone_shield": ("triceratops", 1, 1, WEAR, "bone_shield", True, ("Escudo de osso", "Bone Shield"), (
        "As golas têm marcas de chifre cicatrizadas: eles brigavam entre si e a gola aguentava. Osso maciço por baixo, "
        "couro por cima, ferro na borda. Para o bote de um raptor e segura parte da mordida dos grandes.",
        "The frills carry healed horn wounds: they fought each other and the frill held. Solid bone underneath, hide on "
        "top, iron at the rim. It stops a raptor's pounce and takes part of a big one's bite.")),
    "incubator": ("oviraptor", 1, 1, TAME, "incubator", True, ("Chocadeira", "Incubator"), (
        "Chamaram-no de ladrão de ovos, até acharem um deitado em cima do próprio ninho, com os braços em volta. Os ovos "
        "ficavam em anel, com espaço no meio para o peso dele. Calor parelho e nada por cima: é o que a chocadeira copia.",
        "They called it an egg thief until one was found lying on its own nest, arms around it. The eggs sat in a ring, "
        "leaving room for its weight. Even heat and nothing pressing down: that is what the incubator copies.")),
    "spike_trap": ("stegosaurus", 1, 1, BASE, "spike_trap", True, ("Armadilha de espetos", "Spike Trap"), (
        "Há uma vértebra de Allosaurus com um furo que casa com o espinho da cauda. Ele não corria atrás de ninguém: "
        "esperava e furava fundo. Enterre os espetos onde o bando passa.",
        "There is an Allosaurus vertebra with a hole that fits the tail spike. It chased no one: it waited and stabbed "
        "deep. Bury the spikes where the pack walks.")),
    "containment_net": ("gallimimus", 2, 2, TAME, "containment_net", False, ("Rede de contenção", "Containment Net"), (
        "O tendão da perna estica sem romper e devolve o puxão. Trançado com corrente, vira a única rede que cede em "
        "vez de arrebentar quando o preso pesa toneladas.",
        "The leg tendon stretches without snapping and gives the pull back. Braided with chain it makes the only net "
        "that yields instead of bursting when what is inside weighs tons.")),
    "silencer": ("utahraptor", 3, 2, HIDE, "silencer", False, ("Silenciador", "Silencer"), (
        "Ele chega perto porque não se ouve: almofada no pé, pena que abafa o ar. O tiro não fica mudo, mas quem dorme a "
        "vinte metros continua dormindo. Encaixa na pistola e na submetralhadora: solte por cima da arma, na mochila.",
        "It gets close because it cannot be heard: padded feet, feathers that smother the air. The shot is not mute, but "
        "whatever sleeps twenty metres off keeps sleeping. Fits the handgun and the submachine gun: drop it on the gun "
        "in your inventory.")),
    "serrated_rounds": ("allosaurus", 1, 2, HUNT, "serrated_rounds", True, ("Balas serrilhadas", "Serrated Rounds"), (
        "Dente com serra na frente e atrás, em ossos finos demais para esmagar. Ele mordia, puxava e soltava: a ferida "
        "fazia o resto. A bala com ponta de dente rasga em vez de só furar, e o sangue deixa rastro.",
        "Teeth serrated front and back, in bones too light to crush. It bit, pulled and let go: the wound did the rest. "
        "A round tipped with tooth tears instead of just piercing, and the blood leaves a trail.")),
    "motion_tracker": ("spinosaurus", 1, 2, HIDE, "motion_tracker", True, ("Rastreador de movimento", "Motion Tracker"), (
        "O focinho tem furos como os do crocodilo, por onde passavam nervos que sentiam a água mexer. O aparelho estica "
        "uma membrana e faz igual com o ar: mostra o que se mexe à frente, a até quarenta metros. O que para, some.",
        "The snout has pits like a crocodile's, for nerves that felt the water move. The device stretches a membrane and "
        "does the same with air: it shows what moves ahead, up to forty metres. What stops, vanishes.")),
    "night_goggles": ("ornitholestes", 2, 2, HIDE, "night_goggles", False, ("Óculos noturnos", "Night Goggles"), (
        "O olho é enorme para a cabeça, e supõe-se que ele caçasse no escuro. Uma lente grande junta o pouco que há de "
        "luz e o circuito aumenta. Sem tocha na mão, você enxerga e continua sem ser visto.",
        "The eye is huge for the skull, and it is thought to have hunted in the dark. A big lens gathers what little "
        "light there is and the circuit amplifies it. No torch in hand: you see, and stay unseen.")),
    "runner_boots": ("gallimimus", 3, 2, WEAR, "runner_boots", True, ("Botas de corrida", "Runner Boots"), (
        "Perna comprida abaixo do joelho e tendão de mola: as proporções do avestruz, em meia tonelada. As botas guardam "
        "a força da pisada e devolvem na seguinte. Só correndo; e a queda dói menos.",
        "Long below the knee, with a spring for a tendon: an ostrich's proportions at half a ton. The boots store the "
        "force of one step and return it in the next. Only while sprinting; and falls hurt less.")),
    "glider": ("pteranodon", 2, 2, WEAR, "glider", True, ("Planador", "Glider"), (
        "A asa é uma pele só, esticada por fibras, do quarto dedo até a perna. Não precisa bater: precisa de altura. "
        "Pule de um lugar alto e abra no ar. Desce mais depressa que um élitro e não acelera tanto.",
        "The wing is a single skin stiffened by fibres, from the fourth finger to the leg. It need not flap: it needs "
        "height. Jump from somewhere high and open it in the air. It sinks faster than an elytra and never gets as fast.")),
    "plate_armor": ("ankylosaurus", 1, 2, WEAR, "plate_chest", True, ("Placa composta", "Composite Plate"), (
        "O osso cresce dentro da pele, com fibras cruzadas em camadas: a mesma ideia do colete à prova de bala. Fundido "
        "com ferro, segura mordida como placa de aço e pesa menos. Ainda assim pesa: você anda um pouco mais devagar.",
        "The bone grows inside the skin, its fibres crossed in layers: the same idea as a bulletproof vest. Fused with "
        "iron it holds a bite like steel plate and weighs less. It still weighs: you walk a little slower.")),
    # Nenhum bicho ensina isto: quem ensina são os papéis dos postos.
    "field_terminal": (None, 6, 3, BASE, "field_terminal", False, ("Terminal próprio", "Own Terminal"), (
        "Os registros dos postos trazem, aos pedaços, a frequência do terminal e o arco que segura quem volta. Com um "
        "desses na base você ressurge em casa, e compra e se trata sem atravessar a mata. O pulso ainda espanta os bichos "
        "de perto dele, e só dele.",
        "The outposts' records hold, in pieces, the terminal's frequency and the arc that catches whoever comes back. With "
        "one of these at base you return at home, and shop and heal without crossing the jungle. Its pulse still drives "
        "animals off, right around it and no further.")),
}


def projects():
    folder = DATA / "iceagesurvival" / "project"
    for name, (species, study, level, line, icon, known, _, _) in PROJECTS.items():
        teacher = {"species": item_id(species)} if species else {}
        write(folder / f"{name}.json", {**teacher, "study": study, "level": level, "line": line, "icon": item_id(icon),
                                        "known": known})
    for old in folder.glob("*.json"):
        if old.stem not in PROJECTS:
            old.unlink()


# ---------------------------------------------------------------- tags e o que a mata dá

def tags():
    write(DATA / "tags" / "items" / "blades.json", {"replace": False, "values": [
        "#minecraft:swords", "#minecraft:axes", item_id("claw_knife")]})
    write(DATA / "tags" / "blocks" / "fibrous.json", {"replace": False, "values": [
        "minecraft:grass", "minecraft:tall_grass", "minecraft:fern", "minecraft:large_fern", "minecraft:vine",
        "minecraft:dead_bush", "minecraft:hanging_roots", "minecraft:cave_vines_plant", "minecraft:cave_vines"]})
    write(DATA / "loot_modifiers" / "fiber.json", {"type": MOD + "fibrous", "conditions": [], "chance": 0.35})
    write(RES / "data" / "forge" / "loot_modifiers" / "global_loot_modifiers.json",
          {"replace": False, "entries": [MOD + "fiber"]})


# ---------------------------------------------------------------- textos

TEXTS = {
    # materiais
    "item.iceagesurvival.biological_sample": ("Amostra Biológica", "Biological Sample"),
    "item.iceagesurvival.plant_fiber": ("Fibra Vegetal", "Plant Fiber"),
    "item.iceagesurvival.resin": ("Resina", "Resin"),
    "item.iceagesurvival.tendon": ("Tendão", "Tendon"),
    "item.iceagesurvival.thick_hide": ("Couro Grosso", "Thick Hide"),
    "item.iceagesurvival.bone_plate": ("Placa Óssea", "Bone Plate"),
    "item.iceagesurvival.curved_claw": ("Garra Curva", "Curved Claw"),
    "item.iceagesurvival.membrane": ("Membrana", "Membrane"),
    "item.iceagesurvival.gland": ("Glândula", "Gland"),
    "item.iceagesurvival.polymer": ("Polímero", "Polymer"),
    "item.iceagesurvival.bone_alloy": ("Liga Óssea", "Bone Alloy"),
    "item.iceagesurvival.circuit": ("Circuito", "Circuit"),
    # equipamentos
    "item.iceagesurvival.claw_knife": ("Faca de Garra", "Claw Knife"),
    "item.iceagesurvival.claw_knife.tooltip": ("O corte sangra. Carneia mais depressa.", "Cuts bleed. Butchers faster."),
    "block.iceagesurvival.bait": ("Isca de Cheiro", "Scent Bait"),
    "block.iceagesurvival.bait.tooltip": (
        "Chama o predador com fome que estiver a favor do vento. Clique com narcótico para sedar quem comer.",
        "Calls any hungry predator downwind. Use a narcotic on it to sedate whatever eats."),
    "item.iceagesurvival.silencer": ("Silenciador", "Silencer"),
    "item.iceagesurvival.silencer.tooltip": ("Para pistola e submetralhadora.", "For the handgun and the submachine gun."),
    "item.iceagesurvival.silencer.tooltip.how": (
        "Solte em cima da arma, na mochila. Clique direito na arma para tirar.",
        "Drop it on the gun in your inventory. Right-click the gun to take it off."),
    "item.iceagesurvival.serrated_rounds": ("Bala Serrilhada", "Serrated Round"),
    "item.iceagesurvival.serrated_rounds.tooltip": (
        "Vale como munição leve e entra antes dela no pente. O ferimento sangra.",
        "Loads as light ammunition, before the plain kind. The wound bleeds."),
    "item.iceagesurvival.motion_tracker": ("Rastreador de Movimento", "Motion Tracker"),
    "item.iceagesurvival.motion_tracker.tooltip": (
        "Na mão, mostra o que se mexe à frente. O que para, some.",
        "In hand, shows what moves ahead. What stops, vanishes."),
    "item.iceagesurvival.bone_shield": ("Escudo de Osso", "Bone Shield"),
    "item.iceagesurvival.bone_shield.tooltip": (
        "Para a mordida de um raptor inteira e boa parte da dos grandes.",
        "Stops a raptor's bite whole and a good part of a big one's."),
    "item.iceagesurvival.foliage_suit": ("Traje de Folhagem", "Foliage Suit"),
    "item.iceagesurvival.foliage_suit.tooltip": (
        "Parado ou agachado no mato, quase não se vê. O cheiro continua.",
        "Still or crouched in the brush, you hardly show. Your scent still does."),
    "item.iceagesurvival.night_goggles": ("Óculos Noturnos", "Night Goggles"),
    "item.iceagesurvival.night_goggles.tooltip": ("Ligam sozinhos no escuro.", "Switch on by themselves in the dark."),
    "item.iceagesurvival.runner_boots": ("Botas de Corrida", "Runner Boots"),
    "item.iceagesurvival.runner_boots.tooltip": (
        "Correm mais e amortecem a queda.", "Sprint faster and land softer."),
    "item.iceagesurvival.glider": ("Planador", "Glider"),
    "item.iceagesurvival.glider.tooltip": (
        "Pule no ar para abrir. Só desce, mas devagar.", "Jump in mid-air to open. It only sinks, but slowly."),
    "item.iceagesurvival.plate_helmet": ("Capacete Composto", "Composite Helmet"),
    "item.iceagesurvival.plate_chest": ("Colete Composto", "Composite Vest"),
    "item.iceagesurvival.plate_legs": ("Perneiras Compostas", "Composite Leggings"),
    "item.iceagesurvival.firearm.serrated": ("Serrilhadas no pente: %s", "Serrated in the magazine: %s"),
    "item.iceagesurvival.firearm.silenced": ("Com silenciador", "Silenced"),
    # colheita e estudo
    "iceagesurvival.harvest.hold": ("Segure %s: %s", "Hold %s: %s"),
    "iceagesurvival.harvest.sample": ("tirar amostra", "take sample"),
    "iceagesurvival.harvest.cut": ("carnear", "butcher"),
    "iceagesurvival.harvest.needs_blade": ("Precisa de uma lâmina para carnear", "You need a blade to butcher"),
    "iceagesurvival.harvest.hands_full": ("Guarde a arma para colher", "Put the gun away to harvest"),
    "iceagesurvival.harvest.on_foot": ("Desça para colher", "Dismount to harvest"),
    # o poder faz barulho
    "iceagesurvival.hunted.answered": (
        "Algo grande ouviu você. Arma pesada e bicho grande chamam coisa maior.",
        "Something big heard you. Heavy guns and big animals call bigger things."),
    "iceagesurvival.study.heading": ("Estudo: %s", "Study: %s"),
    "iceagesurvival.study.sample": ("%s amostra", "%s sample"),
    "iceagesurvival.study.samples": ("%s amostras", "%s samples"),
    "iceagesurvival.study.opened": ("Projeto aberto", "Project opened"),
    # a tela dos projetos
    "iceagesurvival.analyzer.tab.projects": ("Projetos", "Projects"),
    "iceagesurvival.project.count": ("ABERTOS %s/%s", "OPEN %s/%s"),
    "iceagesurvival.project.level": ("Nível %s", "Tier %s"),
    "iceagesurvival.project.level.1": ("Nível I: ferro e cobre", "Tier I: iron and copper"),
    "iceagesurvival.project.level.2": ("Nível II: ouro e redstone", "Tier II: gold and redstone"),
    "iceagesurvival.project.level.3": ("Nível III: diamante", "Tier III: diamond"),
    "iceagesurvival.project.line.hunt": ("Caçar", "Hunt"),
    "iceagesurvival.project.line.hide": ("Sumir", "Hide"),
    "iceagesurvival.project.line.tame": ("Domar", "Tame"),
    "iceagesurvival.project.line.wear": ("Vestir", "Wear"),
    "iceagesurvival.project.line.base": ("Base", "Base"),
    "iceagesurvival.project.open": ("ABERTO", "OPEN"),
    "iceagesurvival.project.study": ("ESTUDO %s/%s", "STUDY %s/%s"),
    "iceagesurvival.project.unknown": ("Animal desconhecido", "Unknown animal"),
    "iceagesurvival.project.how": (
        "Estude %s: amostra do corpo ou de um exemplar dormindo vale 1, captura vale 2.",
        "Study %s: a sample from a body or a sleeping one counts 1, a capture counts 2."),
    "iceagesurvival.project.how.unknown": (
        "Ensinado por um animal que você ainda não analisou.", "Taught by an animal you have not analysed yet."),
    "iceagesurvival.project.how.posts": (
        "Leia registros nos terminais dos postos militares.", "Read records at the military outposts' terminals."),
    "iceagesurvival.project.known": ("Tem base em fóssil", "Backed by fossils"),
    "iceagesurvival.project.invented": ("Invenção de campo", "Field invention"),
    "iceagesurvival.project.at": ("Fabrica: %s", "Made at: %s"),
    "gui.iceagesurvival.bench.locked": ("Falta estudar: %s (%s/%s)", "Still to study: %s (%s/%s)"),
    "gui.iceagesurvival.bench.locked.posts": ("Faltam registros dos postos (%s/%s)", "Outpost records missing (%s/%s)"),
    "gui.iceagesurvival.bench.locked.unknown": (
        "Projeto fechado. Veja em Projetos, no Analisador.", "Project locked. See Projects in the Analyzer."),
    "subtitles.iceagesurvival.firearm.shot.silenced": ("Tiro abafado", "Muffled shot"),
    "subtitles.iceagesurvival.tracker": ("Rastreador apita", "Tracker beeps"),
}


def texts():
    for index, name in enumerate(("pt_br", "en_us")):
        path = LANG / f"{name}.json"
        lang = read(path)
        for key in [k for k in lang if k.startswith("project.iceagesurvival.")]:
            del lang[key]
        for key, value in TEXTS.items():
            lang[key] = value[index]
        for project, (*_, names, explained) in PROJECTS.items():
            lang[f"project.iceagesurvival.{project}"] = names[index]
            lang[f"project.iceagesurvival.{project}.text"] = explained[index]
        write(path, lang)


def main():
    bodies()
    recipes()
    projects()
    tags()
    texts()
    print(f"{len(BODIES)} corpos, {len(PROJECTS)} projetos, {len(BENCH)} receitas de bancada e {len(TEXTS)} textos")


if __name__ == "__main__":
    main()
