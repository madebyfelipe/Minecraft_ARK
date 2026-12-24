#!/usr/bin/env python3
"""Escreve o roteiro do vídeo das animações: cada espécie andando, correndo e golpeando, um clipe por cena.

    python3 tools/gen_film_scene.py tools/scenes/animacoes.txt [clipe…]     (sem clipe, todos)
    tools/run_scene.sh tools/scenes/animacoes.txt -Ptamanho=1280x720
    python3 tools/film.py run/cenas/filme /caminho/video.mp4
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SPECIES = ROOT / 'src/main/resources/data/iceagesurvival/iceagesurvival/species'
FLOOR = -60
# espécie: (nome, distância da câmera, presa, golpes)
CAST = {
    'tyrannosaurus': ('Tyrannosaurus', 15.5, 'gallimimus', ('bite', 'tail')),
    'giganotosaurus': ('Giganotosaurus', 15, 'gallimimus', ('bite',)),
    'spinosaurus': ('Spinosaurus', 15.5, 'gallimimus', ('bite', 'claw')),
    'allosaurus': ('Allosaurus', 10.5, 'gallimimus', ('bite', 'lunge')),
    'baryonyx': ('Baryonyx', 10, 'gallimimus', ('claw',)),
    'utahraptor': ('Utahraptor', 6.5, 'gallimimus', ('bite', 'lunge')),
    'inostrancevia': ('Inostrancevia', 5.5, 'gallimimus', ('bite', 'lunge')),
    'ornitholestes': ('Ornitholestes', 4.2, 'compsognathus', ('bite',)),
    'oviraptor': ('Oviraptor', 5, 'compsognathus', ('bite',)),
    'compsognathus': ('Compsognathus', 3, None, ()),
    'gallimimus': ('Gallimimus', 6.5, None, ()),
    'triceratops': ('Triceratops', 13.5, 'gallimimus', ('gore',)),
    'stegosaurus': ('Stegosaurus', 13, None, ()),
    'ankylosaurus': ('Ankylosaurus', 9.5, None, ()),
    'brontosaurus': ('Brontosaurus', 25, 'gallimimus', ('tail',)),
    'pteranodon': ('Pteranodon', 6.5, None, ()),
    'quetzalcoatlus': ('Quetzalcoatlus', 11, None, ()),
}
# Largura de cada corpo (`registry/ModEntities`): os golpes medem o alcance a partir dela.
WIDTH = {'velociraptor': 0.9, 'inostrancevia': 1.5, 'tyrannosaurus': 2.7, 'utahraptor': 1.2, 'spinosaurus': 2.7,
         'allosaurus': 1.8, 'brontosaurus': 4.0, 'compsognathus': 0.5, 'gallimimus': 1.2, 'triceratops': 5.2,
         'ornitholestes': 0.7, 'baryonyx': 1.8, 'oviraptor': 0.9, 'giganotosaurus': 3.0}
STRIKES = {'bite': 'mordida', 'lunge': 'bote', 'tail': 'golpe de cauda', 'claw': 'garra', 'gore': 'chifrada',
           'charge': 'investida'}


def gait(species):
    return json.loads((SPECIES / f'{species}.json').read_text())['gait']


def striking_distance(species, prey, move):
    """Do meio de um ao meio do outro, no alcance em que ele golpeia no jogo."""
    moves = json.loads((SPECIES / f'{species}.json').read_text())['combat']['moves']
    reach = next(m for m in moves if m['id'] == move)
    gap = 0.6 * reach['reach'] if move == 'lunge' else 0.85 * reach['reach']
    return round((WIDTH[species] + WIDTH[prey]) / 2 + gap, 2)


def number(value):
    return f'{value:g}'.replace('.', ',')


class Scene:
    def __init__(self, wanted):
        self.wanted, self.lines, self.count = wanted, [], 0

    def add(self, *lines):
        self.lines.extend(lines)

    def summon(self, species, name, x, z, yaw, extra=''):
        self.add(f'cmd summon iceagesurvival:{species} {x} {FLOOR} {z} '
                 f'{{Rotation:[{yaw}f,0f],CustomName:\'"{name}"\',PersistenceRequired:1b{extra}}}')

    def clip(self, name, caption, setup, action, camera, ticks, warm=14):
        self.count += 1
        if self.wanted and not any(name.startswith(w) for w in self.wanted):
            return
        self.add('', f'# {caption}', 'camera off', 'cmd kill @e[type=!player]', 'wait 22')
        setup()
        self.add('wait 3', 'still ator', f'camera ator {camera}', f'wait {warm}')
        self.add(f'film filme/{self.count:02d}-{name}', f'caption {caption}')
        action()
        self.add(f'wait {ticks}', 'film off')


def raptor(scene):
    pace = gait('velociraptor')
    own = 'Velociraptor · '

    def alone():
        scene.summon('velociraptor', 'ator', -8, 0, -90)

    def hunting(gap):
        def setup():
            scene.summon('velociraptor', 'ator', 0, 0, -90)
            scene.summon('gallimimus', 'presa', gap, 0, 150, ',NoAI:1b,Health:900f')
        return setup

    def strike(move):
        def action():
            scene.add('target ator presa', 'wait 6', f'cmd ias strike {move} @e[name=ator]')
        return action

    def animation(name):
        return lambda: scene.add('wait 5', f'anim ator {name}')

    def walk(speed):
        return lambda: scene.add(f'walk ator 60 {FLOOR} 0 {speed}')

    scene.clip('raptor-parado', own + 'parado, respirando', alone, lambda: None, '240 3.9 0.4 -18', 84)
    scene.clip('raptor-andando', own + f'andando · {number(pace["walk"])} m/s', alone, walk(pace['walk']), '195 3.6 0.3', 84)
    scene.clip('raptor-correndo', own + f'correndo · {number(pace["run"])} m/s', alone, walk(pace['run']), '200 4.6 0.5 6', 66)
    scene.clip('raptor-mordida', own + 'mordida', hunting(striking_distance('velociraptor', 'gallimimus', 'bite')), strike('bite'), '158 4.4 0.6', 34)
    scene.clip('raptor-bote', own + 'bote', hunting(striking_distance('velociraptor', 'gallimimus', 'lunge')), strike('lunge'), '168 6.4 0.8', 52)
    scene.clip('raptor-rugido', own + 'rugido', alone, animation('roar'), '228 4 0.2', 48)
    scene.clip('raptor-comendo', own + 'comendo', alone, animation('eat'), '215 3.6 0.4', 54)
    scene.clip('raptor-cambaleando', own + 'cambaleia com o golpe', alone, animation('stagger'), '210 3.4 0.4', 24)
    scene.clip('raptor-rede', own + 'preso na rede de captura', alone,
               lambda: scene.add('wait 4', 'cmd ias net @e[name=ator]'), '218 3.4 0.8', 60)
    scene.clip('raptor-dormindo', own + 'desacordado', alone, lambda: scene.add('cmd ias knockout @e[name=ator]'),
               '215 3.4 0.9', 60)


def others(scene):
    for species, (label, away, prey, moves) in CAST.items():
        pace = gait(species)

        def alone(species=species, away=away):
            scene.summon(species, 'ator', -8, 0, -90)

        scene.clip(f'{species}-andando', f'{label} · andando · {number(pace["walk"])} m/s', alone,
                   lambda pace=pace: scene.add(f'walk ator 60 {FLOOR} 0 {pace["walk"]}'),
                   f'200 {away} {away * 0.08:.2f}', 56, 20)
        if species in ('tyrannosaurus', 'gallimimus', 'compsognathus', 'triceratops', 'allosaurus'):
            scene.clip(f'{species}-correndo', f'{label} · correndo · {number(pace["run"])} m/s', alone,
                       lambda pace=pace: scene.add(f'walk ator 90 {FLOOR} 0 {pace["run"]}'),
                       f'204 {away * 1.1:.1f} {away * 0.1:.2f} 5', 50, 20)
        for move in moves:
            far = striking_distance(species, prey, move)

            def fight(species=species, prey=prey, far=far):
                scene.summon(species, 'ator', 0, 0, -90)
                scene.summon(prey, 'presa', far, 0, 150, ',NoAI:1b,Health:900f')

            scene.clip(f'{species}-{move}', f'{label} · {STRIKES[move]}', fight,
                       lambda move=move: scene.add('target ator presa', 'wait 5', f'cmd ias strike {move} @e[name=ator]'),
                       f'164 {away * 1.1:.1f} {away * 0.1:.2f}', 50 if move in ('lunge', 'tail') else 40, 20)


def main():
    scene = Scene(sys.argv[2:])
    scene.add('# Gerado por tools/gen_film_scene.py: as animações dos dinossauros, um vídeo por clipe em run/cenas/filme.',
              'world minecraft:flat 7 8', 'wait 30', 'hud off', 'fov 50', 'cmd time set 3200', 'cmd weather clear',
              *(f'cmd gamerule {rule} false' for rule in ('doMobSpawning', 'doMobLoot', 'doDaylightCycle', 'doWeatherCycle',
                                                          'sendCommandFeedback', 'mobGriefing')),
              'cmd gamemode spectator @s', f'cmd tp @s 0 {FLOOR + 3} -8 0 10', 'wait 20',
              # O palco: uma trilha de terra na beira da mata.
              f'cmd fill -30 {FLOOR - 1} -3 90 {FLOOR - 1} 4 minecraft:podzol')
    for index, x in enumerate(range(-34, 100, 9)):
        kind = 'mega_jungle_tree' if index % 3 != 1 else 'jungle_tree'
        scene.add(f'cmd place feature minecraft:{kind} {x} {FLOOR} {17 + index * 7 % 9}')
    for index, x in enumerate(range(-30, 92, 4)):
        scene.add(f'cmd setblock {x + index % 3} {FLOOR} {6 + index * 5 % 7} '
                  f'minecraft:{("fern", "large_fern", "jungle_leaves[persistent=true]")[index % 3]}')
    scene.add('wait 40', 'terrain')
    raptor(scene)
    others(scene)
    scene.add('quit')
    Path(sys.argv[1]).write_text('\n'.join(scene.lines) + '\n')
    print(sum(line.startswith('film filme') for line in scene.lines), 'clipes')


if __name__ == '__main__':
    main()
