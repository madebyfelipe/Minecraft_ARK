#!/usr/bin/env python3
"""Gera o mundo do Cretáceo: os biomas, o que cresce neles, onde cada um fica e onde cada espécie nasce.

Escreve em `src/main/resources/data/`:

    iceagesurvival/worldgen/{biome,configured_feature,placed_feature,world_preset}/
    iceagesurvival/tags/worldgen/biome/      (casa de cada espécie, postos militares, árvore de fruta-negra)
    iceagesurvival/forge/biome_modifier/spawn_*.json
    minecraft/worldgen/world_preset/normal.json   (o mundo novo de sempre passa a ser a selva)
    minecraft/tags/worldgen/{biome,world_preset}/

O relevo é o `minecraft:overworld` do vanilla; o chão próprio de cada bioma vem da feature `iceagesurvival:ground`
(`world/gen/GroundFeature`). O mundo do vanilla continua disponível como `iceagesurvival:present_day`.

Nossos biomas não têm monstro nem bicho do vanilla: quem anda pela selva é dinossauro.

Rodar de novo SOBRESCREVE. Uso: python3 tools/gen_world.py
"""

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / 'src/main/resources/data'
OURS = DATA / 'iceagesurvival'
NS = 'iceagesurvival:'


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + '\n')


# ---- Blocos e provedores ----

def state(name, **props):
    out = {'Name': name if ':' in name else f'minecraft:{name}'}
    if props:
        out['Properties'] = {k: str(v).lower() for k, v in props.items()}
    return out


def simple(name, **props):
    return {'type': 'minecraft:simple_state_provider', 'state': state(name, **props)}


def weighted(*entries):
    return {'type': 'minecraft:weighted_state_provider',
            'entries': [{'data': e if isinstance(e, dict) else state(e), 'weight': w} for e, w in entries]}


# ---- O que cresce ----

def patch(provider, tries=64, spread=7):
    return {'type': 'minecraft:random_patch', 'config': {
        'feature': {'feature': {'type': 'minecraft:simple_block', 'config': {'to_place': provider}},
                    'placement': [{'type': 'minecraft:block_predicate_filter', 'predicate': {
                        'type': 'minecraft:matching_blocks', 'blocks': 'minecraft:air'}}]},
        'tries': tries, 'xz_spread': spread, 'y_spread': 3}}


def selector(default, *features):
    return {'type': 'minecraft:random_selector', 'config': {
        'default': default, 'features': [{'chance': c, 'feature': f} for f, c in features]}}


def placed(feature, count=None, rarity=None, heightmap='OCEAN_FLOOR', water=0, noise=None, extra=()):
    steps = []
    if noise:
        below, above = noise
        steps.append({'type': 'minecraft:noise_threshold_count', 'noise_level': -0.35,
                      'below_noise': below, 'above_noise': above})
    if count is not None:
        steps.append({'type': 'minecraft:count', 'count': count})
    if rarity:
        steps.append({'type': 'minecraft:rarity_filter', 'chance': rarity})
    steps.append({'type': 'minecraft:in_square'})
    if water is not None:
        steps.append({'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': water})
    steps.append({'type': 'minecraft:heightmap', 'heightmap': heightmap})
    steps.extend(extra)
    steps.append({'type': 'minecraft:biome'})
    return {'feature': feature, 'placement': steps}


def ground(biomes, top, patch_, under, depth, threshold=0.35, pools=False):
    return {'type': NS + 'ground', 'config': {
        'biomes': [NS + b for b in biomes], 'top': top, 'patch': patch_, 'under': under, 'depth': depth,
        'patch_threshold': threshold, 'pools': pools}}


def fallen(log, cover, low, high, chance=0.45):
    return {'type': NS + 'fallen_log', 'config': {
        'log': simple(log, axis='x'), 'cover': cover,
        'length': {'type': 'minecraft:uniform', 'value': {'min_inclusive': low, 'max_inclusive': high}},
        'cover_chance': chance}}


FERNS = weighted(('fern', 6), (state('large_fern', half='lower'), 5), ('grass', 3))
CONFIGURED = {
    'jungle_ground': ground(['dense_jungle'], simple('grass_block', snowy=False),
                            weighted(('moss_block', 3), (state('podzol', snowy=False), 4), ('coarse_dirt', 1)),
                            simple('dirt'), 2, 0.45),
    'prairie_ground': ground(['fern_prairie'], simple('grass_block', snowy=False),
                             weighted(('coarse_dirt', 3), (state('grass_block', snowy=False), 2)), simple('dirt'), 2,
                             0.65),
    'marsh_ground': ground(['mist_marsh'], weighted((state('grass_block', snowy=False), 5), ('mud', 3)),
                           weighted(('mud', 6), ('moss_block', 1)), simple('mud'), 3, 0.05, True),
    'woods_ground': ground(['titan_woods'], weighted((state('podzol', snowy=False), 3), (state('grass_block', snowy=False), 2)),
                           weighted(('coarse_dirt', 2), ('moss_block', 2)), simple('dirt'), 2, 0.5),
    'ash_ground': ground(['ash_field'], weighted(('tuff', 5), ('basalt', 3), ('blackstone', 2), ('gravel', 1)),
                         weighted(('basalt', 6), ('magma_block', 1), ('blackstone', 3)),
                         weighted(('basalt', 3), ('tuff', 2)), 5, 0.4),
    'shore_ground': ground(['dark_shore', 'jungle_river'], weighted(('sand', 6), ('gravel', 1)),
                           weighted(('gravel', 2), ('coarse_dirt', 2), ('sand', 1)), simple('sand'), 3, 0.45),
    'fern_carpet': patch(FERNS, 96, 7),
    'prairie_grass': patch(weighted(('grass', 8), (state('tall_grass', half='lower'), 3), ('fern', 5),
                                    (state('large_fern', half='lower'), 3)), 96, 7),
    'marsh_reeds': patch(weighted(('fern', 3), ('grass', 3), (state('large_fern', half='lower'), 4)), 64, 6),
    'canopy': selector('minecraft:jungle_tree', ('minecraft:mega_jungle_tree_checked', 0.38), ('minecraft:jungle_bush', 0.45)),
    'lone_trees': selector('minecraft:jungle_bush', ('minecraft:mega_jungle_tree_checked', 0.12), ('minecraft:acacia_checked', 0.2)),
    'titan_conifers': selector('minecraft:mega_pine_checked', ('minecraft:mega_spruce_checked', 0.45), ('minecraft:pine_checked', 0.2)),
    'jungle_log': fallen('jungle_log', weighted(('moss_carpet', 5), ('brown_mushroom', 1)), 4, 8),
    'conifer_log': fallen('spruce_log', weighted(('moss_carpet', 4), ('brown_mushroom', 1), ('red_mushroom', 1)), 5, 10),
    'charred_log': fallen('stripped_dark_oak_log', simple('air'), 3, 6, 0.0),
    'charred_tree': {'type': 'minecraft:tree', 'config': {
        'ignore_vines': True, 'force_dirt': False, 'dirt_provider': simple('coarse_dirt'),
        'trunk_provider': simple('stripped_dark_oak_log', axis='y'), 'foliage_provider': simple('air'),
        'trunk_placer': {'type': 'minecraft:fancy_trunk_placer', 'base_height': 5, 'height_rand_a': 4,
                         'height_rand_b': 0},
        'foliage_placer': {'type': 'minecraft:blob_foliage_placer', 'radius': 0, 'offset': 0, 'height': 0},
        'minimum_size': {'type': 'minecraft:two_layers_feature_size', 'limit': 0, 'lower_size': 0, 'upper_size': 0},
        'decorators': []}},
    'embers': patch(weighted(('fire', 1), ('dead_bush', 4)), 24, 6),
}
PLACED = {
    # O chão roda uma vez por chunk: sem deslocamento nem filtro de bioma, que ele mesmo faz por coluna.
    **{name: {'feature': NS + name, 'placement': []} for name in CONFIGURED if name.endswith('_ground')},
    'fern_carpet': placed(NS + 'fern_carpet', count=14, heightmap='MOTION_BLOCKING_NO_LEAVES', water=None),
    'prairie_grass': placed(NS + 'prairie_grass', count=16, heightmap='MOTION_BLOCKING_NO_LEAVES', water=None),
    'marsh_reeds': placed(NS + 'marsh_reeds', count=10, heightmap='MOTION_BLOCKING_NO_LEAVES', water=None),
    # Mata fechada com clareiras: o ruído abre lugar para o T-Rex andar e para se ver o bote chegando.
    'canopy': placed(NS + 'canopy', noise=(3, 15)),
    'lone_trees': placed(NS + 'lone_trees', rarity=2),
    'titan_conifers': placed(NS + 'titan_conifers', noise=(2, 7)),
    'marsh_trees': placed('minecraft:mangrove_vegetation', noise=(2, 9), water=4, extra=[
        {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:would_survive', 'state': state(
            'mangrove_propagule', age=0, hanging=False, stage=0, waterlogged=False)}}]),
    'jungle_log': placed(NS + 'jungle_log', rarity=2, heightmap='MOTION_BLOCKING_NO_LEAVES'),
    'conifer_log': placed(NS + 'conifer_log', rarity=2, heightmap='MOTION_BLOCKING_NO_LEAVES'),
    'charred_log': placed(NS + 'charred_log', rarity=2, heightmap='MOTION_BLOCKING_NO_LEAVES'),
    'charred_tree': placed(NS + 'charred_tree', count=2),
    'embers': placed(NS + 'embers', rarity=2, heightmap='MOTION_BLOCKING_NO_LEAVES'),
    'lava_pool': placed('minecraft:lake_lava', rarity=7, heightmap='WORLD_SURFACE_WG', water=None),
}

# ---- Biomas ----

COMMON = [
    [], ['lake_lava_underground'], ['amethyst_geode'], ['monster_room', 'monster_room_deep'], [], [],
    ['ore_dirt', 'ore_gravel', 'ore_granite_upper', 'ore_granite_lower', 'ore_diorite_upper', 'ore_diorite_lower',
     'ore_andesite_upper', 'ore_andesite_lower', 'ore_tuff', 'ore_coal_upper', 'ore_coal_lower', 'ore_iron_upper',
     'ore_iron_middle', 'ore_iron_small', 'ore_gold', 'ore_gold_lower', 'ore_redstone', 'ore_redstone_lower',
     'ore_diamond', 'ore_diamond_large', 'ore_diamond_buried', 'ore_lapis', 'ore_lapis_buried', 'ore_copper',
     'underwater_magma'],
    [], ['spring_water', 'spring_lava'], ['glow_lichen'], [],
]
# A ordem das plantas é a mesma em todo bioma: o Minecraft recusa o mundo se dois biomas discordarem dela.
PLANT_ORDER = [NS + 'titan_conifers', NS + 'canopy', NS + 'marsh_trees', NS + 'lone_trees', NS + 'charred_tree',
               'minecraft:bamboo_light', NS + 'jungle_log', NS + 'conifer_log', NS + 'charred_log',
               'minecraft:flower_warm', NS + 'fern_carpet', NS + 'marsh_reeds', NS + 'prairie_grass', NS + 'embers',
               'minecraft:patch_waterlily', 'minecraft:brown_mushroom_old_growth', 'minecraft:red_mushroom_old_growth',
               'minecraft:patch_sugar_cane', 'minecraft:vines', 'minecraft:patch_melon', 'minecraft:seagrass_swamp',
               'minecraft:seagrass_river', 'minecraft:warm_ocean_vegetation', 'minecraft:seagrass_warm',
               'minecraft:sea_pickle', 'minecraft:patch_tall_grass_2', 'minecraft:lush_caves_ceiling_vegetation',
               'minecraft:cave_vines', 'minecraft:lush_caves_clay', 'minecraft:lush_caves_vegetation',
               'minecraft:rooted_azalea_tree', 'minecraft:spore_blossom', 'minecraft:classic_vines_cave_feature']


def color(hexa):
    return int(hexa.lstrip('#'), 16)


def biome(ground_=None, plants=(), rock=(), temperature=0.95, downfall=0.9, rain=True, fog='#A9B58C', sky='#8FB0A0',
          water='#4F6B42', water_fog='#1E2A14', grass='#5B8C33', foliage='#4A7E28', particle=None, sound=None,
          additions=None, water_ambient=(), lakes=()):
    features = [list(step) for step in COMMON]
    features = [[f'minecraft:{f}' for f in step] for step in features]
    if ground_:
        features[0].append(NS + ground_)
    features[1].extend(lakes)
    features[2].extend(rock)
    for plant in plants:
        assert plant in PLANT_ORDER, plant
    features[9].extend(p for p in PLANT_ORDER if p in plants)
    effects = {'fog_color': color(fog), 'sky_color': color(sky), 'water_color': color(water),
               'water_fog_color': color(water_fog), 'grass_color': color(grass), 'foliage_color': color(foliage),
               'mood_sound': {'sound': 'minecraft:ambient.cave', 'tick_delay': 6000, 'block_search_extent': 8,
                              'offset': 2.0}}
    if particle:
        effects['particle'] = {'options': {'type': f'minecraft:{particle[0]}'}, 'probability': particle[1]}
    if sound:
        effects['ambient_sound'] = NS + sound
    if additions:
        effects['additions_sound'] = {'sound': NS + additions[0], 'tick_chance': additions[1]}
    spawners = {c: [] for c in ('monster', 'creature', 'ambient', 'axolotls', 'underground_water_creature',
                                'water_creature', 'water_ambient', 'misc')}
    spawners['monster'] = [{'type': f'minecraft:{t}', 'weight': w, 'minCount': low, 'maxCount': high}
                           for t, w, low, high in MONSTERS]
    spawners['ambient'] = [{'type': 'minecraft:bat', 'weight': 10, 'minCount': 8, 'maxCount': 8}]
    spawners['underground_water_creature'] = [{'type': 'minecraft:glow_squid', 'weight': 10, 'minCount': 4,
                                               'maxCount': 6}]
    spawners['water_ambient'] = [{'type': f'minecraft:{t}', 'weight': w, 'minCount': 3, 'maxCount': 6}
                                 for t, w in water_ambient]
    return {'has_precipitation': rain, 'temperature': temperature, 'downfall': downfall, 'effects': effects,
            'spawners': spawners, 'spawn_costs': {},
            'carvers': {'air': ['minecraft:cave', 'minecraft:cave_extra_underground', 'minecraft:canyon']},
            'features': features}


CALL = ('ambient.distant_call', 0.0009)
# Embaixo da terra é o Minecraft de sempre (os pesos do vanilla); a superfície é dos dinossauros (world/CaveMonsters).
MONSTERS = (('spider', 100, 4, 4), ('zombie', 95, 4, 4), ('zombie_villager', 5, 1, 1), ('skeleton', 100, 4, 4),
            ('creeper', 100, 4, 4), ('slime', 100, 4, 4), ('enderman', 10, 1, 4), ('witch', 5, 1, 1))
RIVER_FISH = (('salmon', 5), ('cod', 5))
BIOMES = {
    'dense_jungle': biome('jungle_ground', [NS + 'canopy', 'minecraft:bamboo_light', NS + 'jungle_log',
                                            'minecraft:flower_warm', NS + 'fern_carpet', 'minecraft:patch_sugar_cane',
                                            'minecraft:vines', 'minecraft:patch_melon'],
                          sound='ambient.jungle', additions=CALL),
    'fern_prairie': biome('prairie_ground', [NS + 'lone_trees', 'minecraft:flower_warm', NS + 'prairie_grass',
                                             'minecraft:patch_sugar_cane'],
                          fog='#C9C9A2', sky='#93B7BE', grass='#7F9A3C', foliage='#6C8A2E', downfall=0.5,
                          sound='ambient.prairie', additions=CALL),
    'mist_marsh': biome('marsh_ground', [NS + 'marsh_trees', NS + 'marsh_reeds', 'minecraft:patch_waterlily',
                                         'minecraft:brown_mushroom_old_growth', 'minecraft:patch_sugar_cane',
                                         'minecraft:vines', 'minecraft:seagrass_swamp'],
                        fog='#8E9B7C', sky='#7E9486', water='#4A5433', water_fog='#1A1F10', grass='#5C6B33',
                        foliage='#50622B', sound='ambient.marsh', additions=CALL, water_ambient=RIVER_FISH),
    'titan_woods': biome('woods_ground', [NS + 'titan_conifers', NS + 'conifer_log', NS + 'fern_carpet',
                                          'minecraft:brown_mushroom_old_growth', 'minecraft:red_mushroom_old_growth'],
                         rock=['minecraft:forest_rock'], temperature=0.7, downfall=0.8, fog='#A4B3A6', sky='#86A6AC',
                         water='#43614C', grass='#5F8245', foliage='#4C7038', sound='ambient.jungle', additions=CALL),
    'ash_field': biome('ash_ground', [NS + 'charred_tree', NS + 'charred_log', NS + 'embers'],
                       temperature=2.0, downfall=0.0, rain=False, fog='#6B5148', sky='#7A5F58', water='#5B4A3A',
                       water_fog='#241A12', grass='#6E6A48', foliage='#5F5A3A', particle=('white_ash', 0.03),
                       sound='ambient.volcano', additions=('ambient.eruption', 0.0006),
                       lakes=[NS + 'lava_pool']),
    'jungle_river': biome('shore_ground', [NS + 'jungle_log', NS + 'marsh_reeds', 'minecraft:patch_sugar_cane',
                                           'minecraft:seagrass_river'],
                          sound='ambient.jungle', additions=CALL, water_ambient=RIVER_FISH),
    'dark_shore': biome('shore_ground', [NS + 'marsh_reeds'], downfall=0.6, fog='#B9C2AC', sky='#8FB3BB',
                        water='#3F7A70', water_fog='#12302C', sound='ambient.shore'),
    'tropic_sea': biome(None, ['minecraft:warm_ocean_vegetation', 'minecraft:seagrass_warm', 'minecraft:sea_pickle'],
                        downfall=0.6, fog='#A9C0B4', sky='#8DB4BC', water='#2F8577', water_fog='#0E3A35',
                        water_ambient=(('tropical_fish', 20), ('cod', 8), ('pufferfish', 3))),
    'deep_sea': biome(None, ['minecraft:seagrass_warm'], downfall=0.6, fog='#93AFA8', sky='#86ABB4', water='#23655E',
                      water_fog='#082420', water_ambient=(('tropical_fish', 10), ('cod', 10), ('salmon', 5))),
    'fern_caverns': biome(None, ['minecraft:patch_tall_grass_2', 'minecraft:lush_caves_ceiling_vegetation',
                                 'minecraft:cave_vines', 'minecraft:lush_caves_clay', 'minecraft:lush_caves_vegetation',
                                 'minecraft:rooted_azalea_tree', 'minecraft:spore_blossom',
                                 'minecraft:classic_vines_cave_feature'],
                          water_ambient=(('tropical_fish', 10),)),
}

# ---- Onde fica cada bioma ----

FULL = [-1.0, 1.0]
VALLEY = [-0.05, 0.05]
SLOPES = ([-1.0, -0.05], [0.05, 1.0])


def climate():
    points = []

    def add(name, temperature=FULL, humidity=FULL, continentalness=(-0.11, 1.0), erosion=FULL, weirdness=FULL,
            depths=(0.0, 1.0), offset=0.0):
        for depth in depths:
            points.append({'biome': NS + name, 'parameters': {
                'temperature': list(temperature), 'humidity': list(humidity),
                'continentalness': list(continentalness), 'erosion': list(erosion),
                'weirdness': list(weirdness), 'depth': depth if isinstance(depth, list) else [depth, depth],
                'offset': offset}})

    add('deep_sea', continentalness=(-1.2, -0.455))
    add('tropic_sea', continentalness=(-0.455, -0.19))
    # Costa: praia onde o relevo é manso; onde é falésia, a mata chega à beira.
    for side in SLOPES:
        add('dark_shore', continentalness=(-0.19, -0.11), erosion=(-0.2225, 1.0), weirdness=side)
        add('dense_jungle', continentalness=(-0.19, -0.11), erosion=(-1.0, -0.2225), weirdness=side)
    add('jungle_river', continentalness=(-0.19, 0.03), weirdness=VALLEY)
    add('jungle_river', continentalness=(0.03, 1.0), erosion=(-0.375, 0.55), weirdness=VALLEY)
    # Vale alto entre montanhas não é rio: segue o bioma das encostas.
    inland = [(side, (-1.0, 0.55), (-0.11, 1.0)) for side in SLOPES]
    inland.append((VALLEY, (-1.0, -0.375), (0.03, 1.0)))
    for side, erosion, land in inland:
        add('titan_woods', (-1.0, -0.45), (-0.45, 1.0), land, erosion, side)
        add('fern_prairie', (-1.0, 0.55), (-1.0, -0.45), land, erosion, side)
        add('dense_jungle', (-0.45, 1.0), (-0.45, 1.0), land, erosion, side)
        add('ash_field', (0.55, 1.0), (-1.0, -0.3), land, erosion, side)
        # Serra seca é vulcão, em qualquer temperatura.
        add('ash_field', FULL, (-1.0, -0.1), (0.3, 1.0), (-1.0, -0.78), side)
    # Baixada plana e molhada, longe da costa.
    add('mist_marsh', continentalness=(-0.11, 1.0), erosion=(0.55, 1.0), weirdness=(-1.0, 1.0))
    add('fern_caverns', humidity=(0.3, 1.0), continentalness=(-0.19, 1.0), depths=([0.2, 0.9],))
    return points


def nether_and_end():
    return {
        'minecraft:the_nether': {'type': 'minecraft:the_nether', 'generator': {
            'type': 'minecraft:noise', 'settings': 'minecraft:nether',
            'biome_source': {'type': 'minecraft:multi_noise', 'preset': 'minecraft:nether'}}},
        'minecraft:the_end': {'type': 'minecraft:the_end', 'generator': {
            'type': 'minecraft:noise', 'settings': 'minecraft:end', 'biome_source': {'type': 'minecraft:the_end'}}},
    }


def preset(biome_source):
    return {'dimensions': {'minecraft:overworld': {'type': 'minecraft:overworld', 'generator': {
        'type': 'minecraft:noise', 'settings': 'minecraft:overworld', 'biome_source': biome_source}},
        **nether_and_end()}}


# ---- Casa de cada espécie: o peso triplica nela (D56) ----

LAND = ['dense_jungle', 'fern_prairie', 'mist_marsh', 'titan_woods', 'ash_field', 'jungle_river', 'dark_shore']
# Primeiro os biomas do Cretáceo; depois os equivalentes do mundo de hoje (`present_day`).
HOME = {
    'velociraptor': (['dense_jungle'], ['jungle', 'sparse_jungle', 'bamboo_jungle', 'savanna']),
    'utahraptor': (['titan_woods'], ['taiga', 'old_growth_pine_taiga', 'old_growth_spruce_taiga', 'forest']),
    'compsognathus': (['dense_jungle', 'dark_shore', 'mist_marsh'], ['jungle', 'sparse_jungle', 'beach', 'forest']),
    'oviraptor': (['fern_prairie', 'mist_marsh'], ['savanna', 'savanna_plateau', 'swamp']),
    'inostrancevia': (['ash_field', 'titan_woods'], ['badlands', 'wooded_badlands', 'windswept_savanna', 'taiga']),
    'allosaurus': (['dense_jungle', 'fern_prairie'], ['savanna', 'plains', 'jungle']),
    'tyrannosaurus': (['dense_jungle', 'fern_prairie'], ['forest', 'plains', 'jungle']),
    'giganotosaurus': (['ash_field', 'fern_prairie'], ['badlands', 'savanna']),
    'spinosaurus': (['mist_marsh', 'jungle_river', 'dark_shore'], ['river', 'swamp', 'mangrove_swamp', 'beach']),
    'baryonyx': (['mist_marsh', 'jungle_river', 'dark_shore'], ['river', 'swamp', 'beach']),
    'ornitholestes': (['titan_woods', 'dense_jungle'], ['forest', 'birch_forest', 'taiga']),
    'triceratops': (['fern_prairie', 'dense_jungle'], ['plains', 'sunflower_plains', 'meadow', 'savanna']),
    'stegosaurus': (['fern_prairie', 'titan_woods'], ['plains', 'forest', 'savanna']),
    'ankylosaurus': (['fern_prairie', 'ash_field'], ['plains', 'taiga', 'badlands']),
    'brontosaurus': (['fern_prairie', 'mist_marsh'], ['plains', 'savanna', 'meadow']),
    'gallimimus': (['fern_prairie'], ['plains', 'savanna']),
    'quetzalcoatlus': (['fern_prairie', 'ash_field', 'jungle_river'], ['plains', 'savanna', 'river']),
    'pteranodon': None,
}


def tag(*values):
    return {'replace': False, 'values': list(values)}


def spawns():
    tags = OURS / 'tags/worldgen/biome'
    write(tags / 'spawn_anywhere.json', tag('#minecraft:is_overworld'))
    for species, home in HOME.items():
        write(tags / f'spawns_{species}.json', tag('#' + NS + 'spawn_anywhere'))
        write(tags / f'ideal_{species}.json', tag('#' + NS + 'spawn_anywhere') if home is None else tag(
            *[NS + b for b in home[0]], *[f'minecraft:{b}' for b in home[1]]))
        base = OURS / f'forge/biome_modifier/spawn_{species}.json'
        modifier = json.loads(base.read_text())
        spawner = modifier['spawners'][0]
        write(OURS / f'forge/biome_modifier/spawn_{species}_ideal.json', {
            'type': 'forge:add_spawns', 'biomes': f'#{NS}ideal_{species}',
            'spawners': [{**spawner, 'weight': 2 * spawner['weight']}]})


def main():
    world = OURS / 'worldgen'
    for name, value in CONFIGURED.items():
        write(world / f'configured_feature/{name}.json', value)
    for name, value in PLACED.items():
        write(world / f'placed_feature/{name}.json', value)
    for name, value in BIOMES.items():
        write(world / f'biome/{name}.json', value)
    cretaceous = preset({'type': 'minecraft:multi_noise', 'biomes': climate()})
    write(world / 'world_preset/cretaceous.json', cretaceous)
    write(DATA / 'minecraft/worldgen/world_preset/normal.json', cretaceous)
    write(world / 'world_preset/present_day.json', preset({'type': 'minecraft:multi_noise',
                                                          'preset': 'minecraft:overworld'}))
    write(DATA / 'minecraft/tags/worldgen/world_preset/normal.json', {
        **tag(NS + 'present_day'), 'remove': [{'id': 'prehistoricfauna:prehistoric', 'required': False}]})
    tags = DATA / 'minecraft/tags/worldgen/biome'
    write(tags / 'is_overworld.json', tag(*[NS + b for b in BIOMES]))
    # As galerias dos furos de sondagem e os portais em ruína do Minecraft também existem aqui.
    write(tags / 'has_structure' / 'mineshaft.json', tag(*[NS + b for b in BIOMES]))
    write(tags / 'has_structure' / 'ruined_portal_jungle.json',
          tag(*[NS + b for b in ('dense_jungle', 'titan_woods', 'fern_prairie', 'jungle_river')]))
    write(tags / 'is_river.json', tag(NS + 'jungle_river'))
    write(tags / 'is_ocean.json', tag(NS + 'tropic_sea', NS + 'deep_sea'))
    write(tags / 'is_beach.json', tag(NS + 'dark_shore'))
    ours = OURS / 'tags/worldgen/biome'
    write(ours / 'cretaceous.json', tag(*[NS + b for b in BIOMES]))
    write(ours / 'has_black_fruit_tree.json', tag(
        NS + 'dense_jungle', NS + 'fern_prairie', NS + 'titan_woods', NS + 'mist_marsh', 'minecraft:jungle',
        'minecraft:forest', 'minecraft:taiga', 'minecraft:old_growth_pine_taiga', 'minecraft:old_growth_spruce_taiga'))
    write(ours / 'has_military_outpost.json', tag('#minecraft:is_overworld'))
    spawns()
    print(f'{len(BIOMES)} biomas, {len(CONFIGURED)} features, {len(cretaceous["dimensions"])} dimensões, '
          f'{len(climate())} pontos de clima')


if __name__ == '__main__':
    main()
