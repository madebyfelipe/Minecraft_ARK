"""O catálogo da natureza do Cretáceo: famílias de madeira, rochas, solos e plantas, com nomes e texturas.

É a fonte única de `tools/gen_nature.py` (blocos, receitas, saques, textos) e de `tools/gen_world.py` (onde cada um nasce).
Do lado do Java, a lista equivalente está em `nature/NatureBlocks`.
"""

import nature_textures as t
from nature_textures import ramp, rgb

# ---- Madeiras ----
# id: (pt, en, casca, madeira, folhas)
WOODS = {
    'araucaria': {
        'pt': 'araucária', 'en': 'Araucaria',
        'bark': ramp('#231E1A #342D27 #4B4138 #625548 #7A6B5B #94846F'),
        'wood': ramp('#8A6440 #B0875A #C89E70 #D8B284 #E5C79D'),
        'leaves': ramp('#142A1D #1D3D29 #285337 #356B46 #4C8A5B'),
        'twig': rgb('#4A3B2A'), 'shapes': t.LEAF_SPIKE,
    },
    'metasequoia': {
        'pt': 'metassequoia', 'en': 'Metasequoia',
        'bark': ramp('#2C1711 #44241A #5E3324 #7A4631 #965D42 #B07856'),
        'wood': ramp('#4B2117 #6B3123 #853F2E #9C513C #B36A50'),
        'leaves': ramp('#23431A #315C24 #437833 #5B9645 #80B65F'),
        'twig': rgb('#6B4630'), 'shapes': t.LEAF_FEATHER,
    },
    'swamp_cypress': {
        'pt': 'cipreste-do-pântano', 'en': 'Swamp Cypress',
        'bark': ramp('#332E27 #494236 #615848 #7B705C #968A73 #AEA38B'),
        'wood': ramp('#57482F #746140 #8E7851 #A48D65 #B9A47C'),
        'leaves': ramp('#2E3C22 #42552F #5A703F #758B52 #98A96F'),
        'twig': rgb('#6A5A44'), 'shapes': t.LEAF_WISP,
    },
    'ginkgo': {
        'pt': 'ginkgo', 'en': 'Ginkgo',
        'bark': ramp('#4B443A #625A4D #7C7263 #958B7A #ADA391 #C0B7A6'),
        'wood': ramp('#A38C54 #C3AC6F #D7C388 #E6D5A0 #F1E5BA'),
        'leaves': ramp('#84620E #AD8414 #D2A722 #EBC63C #F8E077'),
        'twig': rgb('#7A6B50'), 'shapes': t.LEAF_FAN,
    },
    'sycamore': {
        'pt': 'plátano', 'en': 'Sycamore',
        'bark': ramp('#5C5546 #7C7462 #8E9270 #B0A585 #CFC6A8 #DDD6BE'),
        'wood': ramp('#6A4D3A #8B6A52 #A58268 #BA9A7F #CDB297'),
        'leaves': ramp('#173412 #22491A #316424 #437F31 #5F9E45'),
        'twig': rgb('#5A4B34'), 'shapes': t.LEAF_BROAD,
    },
}
WOOD_BLOCKS = ('log', 'wood', 'stripped_log', 'stripped_wood', 'planks', 'stairs', 'slab', 'fence', 'fence_gate', 'door',
               'trapdoor', 'pressure_plate', 'button', 'leaves', 'sapling')


def wood_id(family, part):
    if part.startswith('stripped_'):
        return f'stripped_{family}_{part[9:]}'
    return f'{family}_{part}'


# ---- Rochas: bloco, polido e tijolo, cada um com escada, laje e muro ----
ROCKS = {
    'river_sandstone': {'pt': 'arenito de rio', 'en': 'River Sandstone',
                        'ramp': ramp('#8C6B42 #A98553 #C09A64 #D0AE78 #DFC290 #EAD3A8')},
    'mudstone': {'pt': 'lamito', 'en': 'Mudstone',
                 'ramp': ramp('#45423C #57534B #69645A #7A756A #8C877A #A09B8D')},
    'chalk': {'pt': 'giz', 'en': 'Chalk',
              'ramp': ramp('#B9B8AC #CBCABF #D9D8CE #E4E3DA #EEEDE6 #F6F5F0')},
}
ROCK_CUTS = ('', 'polished_', '_bricks')


def rock_id(rock, cut):
    return cut + rock if cut.endswith('_') else rock + cut


# ---- Camadas de barranco: solos antigos, um por cima do outro ----
STRATA = {
    'red_paleosol': ('paleossolo vermelho', 'Red Paleosol', ramp('#5E2B20 #7A3A2A #934A35 #A85C43 #BC7257')),
    'ochre_paleosol': ('paleossolo ocre', 'Ochre Paleosol', ramp('#7E5526 #9A6C32 #B38341 #C79A56 #D8B072')),
    'purple_paleosol': ('paleossolo roxo', 'Purple Paleosol', ramp('#46303A #5B404B #6F505C #83626E #987883')),
    'gley': ('gleissolo', 'Gley', ramp('#5B675C #677466 #738174 #808E80 #909D8E')),
    'bentonite': ('bentonita', 'Bentonite', ramp('#A89F88 #BDB49C #CFC7B0 #DDD6C2 #E9E4D3')),
}

SOIL = ramp('#33271D #45362A #574537 #6A5545 #7D6755')
BURNT = ramp('#0F0D0D #1B1817 #282322 #37302D #4A413D')
FERN = ramp('#5E5E5E #787878 #949494 #B2B2B2 #D0D0D0')
FERN_TINTED = (118, 118, 118)
TREE_FERN = ramp('#1C3B17 #29521F #3A6D2B #4F893A #6FA950')
CYCAD = ramp('#1D3B2C #2A523A #3A6B4A #4F865C #73A677')
TRUNK = ramp('#1C130C #2C1E13 #3F2C1C #554029 #6D553A #86704F')
SHRUB = ramp('#1B3A18 #285222 #3A6E2E #508A3D #71A858')
EQUISETUM = ramp('#2A4A28 #3C6636 #528247 #6D9C5A #93B878')
LICHEN = ramp('#5E6E56 #75866A #8E9E80 #A9B799 #C3CEB4')
LIGNITE = ramp('#17130F #231C16 #32281F #43362A #574738')
AMBER = ramp('#8A4208 #B8610D #DE8A1B #F2B23C #FBDB7C')


def textures():
    """Nome do arquivo em `textures/block/` → imagem."""
    out = {}
    for seed, (name, wood) in enumerate(WOODS.items()):
        seed = 100 + seed * 20
        bark, grain = wood['bark'], wood['wood']
        out[f'{name}_log'] = {
            'araucaria': lambda: t.bark_plates(seed, bark), 'ginkgo': lambda: t.bark_corky(seed, bark),
            'metasequoia': lambda: t.bark_fibrous(seed, bark, 0.34, 7),
            'swamp_cypress': lambda: t.bark_fibrous(seed, bark, 0.26, 9),
            'sycamore': lambda: t.bark_mottled(seed, [rgb('#DAD3BA'), rgb('#A9A47F'), rgb('#C2B694'), rgb('#8C8670')],
                                               rgb('#6E6653'))}[name]()
        out[f'{name}_log_top'] = t.log_top(bark, grain, seed)
        out[f'stripped_{name}_log'] = t.stripped(seed + 1, grain)
        out[f'stripped_{name}_log_top'] = t.stripped_top(grain, seed)
        planks = {
            'araucaria': lambda: t.boards(seed + 2, grain, (5, 6, 5), (11, 4, 14), 0.9, knots=((3, 1), (10, 7), (6, 13))),
            'metasequoia': lambda: t.boards(seed + 2, grain, joints=(7, 15, 4, 11), grain=1.25),
            'swamp_cypress': lambda: t.boards(seed + 2, grain, (4, 4, 4, 4), (3, 11, 3, 11), 1.1, nails=True),
            'ginkgo': lambda: t.parquet(seed + 2, grain),
            'sycamore': lambda: t.boards(seed + 2, grain, (4, 4, 4, 4), (13, 6, 1, 9), 0.7, flecks=22)}[name]()
        out[f'{name}_planks'] = planks
        out[f'{name}_door_top'], out[f'{name}_door_bottom'] = t.door(planks, grain, seed, name)
        out[f'{name}_trapdoor'] = t.trapdoor(planks, grain, name)
        green, shapes = wood['leaves'], wood['shapes']
        out[f'{name}_leaves'] = t.leaves(seed + 3, green, shapes, 34)
        out[f'{name}_leaves_tuft'] = t.tuft(seed + 4, green, shapes, wood['twig'])
        out[f'{name}_sapling'] = t.sapling(seed + 5, green, shapes, wood['twig'])

    for seed, (name, rock) in enumerate(ROCKS.items()):
        seed, colors = 300 + seed * 10, rock['ramp']
        base = {'river_sandstone': lambda: t.crossbedded(seed, colors), 'mudstone': lambda: t.bedded(seed, colors, 6),
                'chalk': lambda: t.chalk(seed, colors)}[name]()
        out[name] = base
        out[f'polished_{name}'] = t.polished(base, colors, seed)
        out[f'{name}_bricks'] = t.bricks(base, colors)
    out['flint_chalk'] = t.chalk(320, ROCKS['chalk']['ramp'], 4)
    for seed, (name, (_, _, colors)) in enumerate(STRATA.items()):
        out[name] = t.bedded(340 + seed * 3, colors, (4, 5, 4, 3, 3)[seed], 0.55)
    out['lignite'] = t.bedded(360, LIGNITE, 8, 0.7)
    out['amber_lignite'] = t.seam(out['lignite'], 361, AMBER, 5)
    out['amber_block'] = t.glassy(362, AMBER)
    out['scoria'] = t.scoria(363, ramp('#2A1713 #41231C #5A3127 #744235 #8F5646'))
    out['black_sand'] = t.soil(364, ramp('#1F1F23 #2A2A2F #35353B #42424A #54545D'), [rgb('#7C7F78'), rgb('#6B6E8A')], 0.9)
    out['volcanic_ash'] = t.soil(365, ramp('#5B5753 #69655F #78736C #87827A #97928A'), [], 0.55)

    out['alluvium'] = t.soil(380, SOIL, [rgb('#8A7A66'), rgb('#9A8E7C'), rgb('#7A6A58'), rgb('#2A2019')])
    out['fern_turf_top'] = t.turf(381)
    out['fern_turf_side'] = out['alluvium']
    out['fern_turf_side_overlay'] = t.turf_side(out['alluvium'], 381)
    needles = [rgb(c) for c in ('#7A4E2A', '#94632F', '#5E3B20', '#A87B3E', '#4C3A22', '#6E5A2C')]
    out['forest_litter_top'] = t.litter(382, out['alluvium'], needles)
    out['forest_litter_side'] = t.litter_side(out['alluvium'], out['forest_litter_top'])
    out['ginkgo_litter'] = t.leaves(383, WOODS['ginkgo']['leaves'], t.LEAF_FAN, 26, 0.0)

    out['charred_log'] = t.bark_burnt(390, BURNT)
    out['charred_log_top'] = t.log_top(BURNT, ramp('#14100E #221B18 #2E2521 #3D322C #51443C'), 390)
    out['xaxim'] = t.bark_scarred(391, TRUNK, rgb('#1E140C'))
    out['xaxim_top'] = t.log_top(TRUNK, ramp('#22170E #3A2919 #4D3822 #6A5233 #8A7049'), 391)
    out['cycad_stem'] = t.bark_scarred(394, ramp('#3A3327 #4C4334 #5F5543 #736854 #8A7F68 #A3987F'), rgb('#362E23'))

    out['prairie_fern'] = t.pair(lambda k: t.frond(400 + k, FERN, FERN_TINTED, 8, 16, 7, 0.95, 0.35, 1.5))
    out['tall_prairie_fern'] = t.pair(lambda k: t.frond(410 + k, FERN, FERN_TINTED, 8, 32, 13, 1.0, 0.45, 1.4))
    out['royal_fern'] = t.frond(402, FERN, FERN_TINTED, 16, 32, 9, 1.0, 0.25, 1.7)
    out['tree_fern_frond'] = t.frond(403, TREE_FERN, rgb('#4A3A20'), 16, 48, 19, 1.0, 0.35, 1.9)
    out['cycad_frond'] = t.pair(lambda k: t.frond(420 + k, CYCAD, rgb('#6F7A45'), 8, 32, 16, 1.0, 0.6, 3.2))
    out['shrub_leaf'] = t.pair(lambda k: t.broad_leaf(430 + k, SHRUB, rgb('#79AD58'), 8, 16))
    out['horsetail'] = t.horsetail(406, EQUISETUM, rgb('#2B2A1E'), False)
    out['horsetail_top'] = t.horsetail(406, EQUISETUM, rgb('#2B2A1E'), True)
    out['beard_lichen'] = t.lichen(407, LICHEN, 0)
    out['beard_lichen_tip'] = t.lichen(408, LICHEN, 1)
    out['archaeanthus'] = t.flower(409, ramp('#B98A6E #D9B08C #EBD0A8 #F5E6C6 #FFF7E2'), rgb('#C24E3A'), rgb('#4C6B34'), SHRUB)
    out['nymphaea_petal'] = t.petal(411, ramp('#D9A7B4 #EBC6CE #F6E2E3 #FFF6F2'), rgb('#E9C65A'))
    out['nymphaea'] = t.pad(410, ramp('#1F3D1E #2C5528 #3E6E35 #548846 #7BA562'))
    return out
