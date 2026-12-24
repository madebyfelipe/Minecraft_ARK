#!/usr/bin/env python3
"""As seis armas de fogo (D58), modeladas em malha com `gunkit.py`, e as animações delas.

O desenho é autoral: equipamento militar de um 2009 que não houve, do Projeto Limiar ("PL"). As formas seguem armas de
verdade — onde fica o ferrolho, por onde entra a munição, o que se mexe no tiro — para a recarga fazer sentido, com as
mãos indo aonde a mão iria.

Ossos que o jogo usa pelo nome: `flash` (clarão), `sight` (a linha da mira, que vai para o centro da tela ao mirar),
`hand_right` e `hand_left` (onde ficam os punhos na primeira pessoa; o braço sai para +Z do osso).
"""

import math

import geckoitem as gi
import gunkit as gk
from geckoitem import Animation
from gunkit import BACK, BOTH, DOWN, EAST, FRONT, UP, WEST, Mat, Mesh, chamfered, ngon, thick

# ---------------------------------------------------------------- paleta

STEEL = Mat((138, 144, 152), grain=3, wear=34, scratches=0.10)
STEEL_DARK = Mat((92, 97, 105), grain=3, wear=34, scratches=0.08)
GUNMETAL = Mat((64, 69, 76), grain=2.6, wear=36, scratches=0.07)
BLACK = Mat((44, 47, 52), grain=2.4, wear=30, scratches=0.04)
POLYMER = Mat((43, 45, 49), grain=2.8, wear=16, blotch=3)
RUBBER = Mat((30, 31, 33), grain=2.4, wear=9, blotch=2)
OLIVE = Mat((88, 93, 62), grain=3.2, wear=30, blotch=7, scratches=0.05)
OLIVE_DARK = Mat((62, 67, 45), grain=3, wear=22, blotch=5)
TAN = Mat((160, 139, 103), grain=3.4, wear=24, blotch=7, scratches=0.03)
ARMOR = Mat((196, 200, 201), grain=3, wear=24, blotch=6, scratches=0.06)
ORANGE = Mat((214, 112, 30), grain=3.4, wear=30, blotch=6, scratches=0.05)
BRASS = Mat((196, 152, 72), grain=4, wear=44)
COPPER = Mat((178, 104, 62), grain=4, wear=36)
SHELL_RED = Mat((158, 36, 30), grain=4, wear=26)
BORE = Mat((13, 13, 15), grain=1, wear=0, blotch=0, gloss=0)
TRITIUM = Mat((120, 255, 150), grain=0, wear=0, glow=True)
FIBER = Mat((255, 92, 44), grain=0, wear=0, glow=True)
RED_DOT = Mat((255, 40, 30), grain=0, wear=0, glow=True)
CYAN = Mat((92, 238, 232), grain=7, wear=30, glow=True)
CYAN_DEEP = Mat((30, 138, 150), grain=6, wear=60, glow=True)
FLASH = Mat((255, 214, 130), grain=0, wear=0, glow=True)
LENS = Mat((38, 66, 92), grain=2, wear=0, gloss=0)

STAMP = (150, 156, 164)
STAMP_DARK = (30, 32, 36)


# ---------------------------------------------------------------- peças comuns

def muzzle_flash(m, parent, x, y, z, size):
    """O clarão: três estrelas acesas, de frente e cruzadas, à frente da boca."""
    m.bone("flash", parent, pivot=(x, y, z))
    m.card("flash", (x, y, z - size * 0.25), (size, 0, 0), (0, size, 0), FLASH, alpha=gk.star(7, 3))
    m.card("flash", (x, y, z - size * 0.9), (0, 0, size * 1.25), (0, size * 0.62, 0), FLASH, alpha=gk.star(6, 8))
    m.card("flash", (x, y, z - size * 0.9), (0, 0, size * 1.25), (size * 0.62, 0, 0), FLASH, alpha=gk.star(6, 5))


def bore(m, bone, x, y, z, outer, inner, mat, sides=10, depth=0.9):
    """A boca do cano: a borda e o furo de verdade, fundo e escuro."""
    m.lathe(bone, (x, y), [(z, inner), (z + depth, inner)], BORE, sides, caps=(False, False), inside=True)
    m.lathe(bone, (x, y), [(z + depth, inner), (z + depth + 0.02, inner)], BORE, sides, caps=(True, False))
    o, i = ngon(x, y, outer, sides), ngon(x, y, inner, sides)
    for k in range(sides):
        j = (k + 1) % sides
        m.add(bone, [[(*o[k], z), (*o[j], z), (*i[j], z), (*i[k], z)]], (0, 0, -1), mat, (1, 0, 0), (0, 1, 0), edge=True)


def trigger(m, bone, z, y, mat=STEEL, height=1.15):
    m.prism(bone, [(z - 0.12, y), (z + 0.3, y), (z + 0.22, y - height * 0.5), (z - 0.08, y - height),
                   (z - 0.34, y - height), (z - 0.1, y - height * 0.5)], -0.15, 0.15, mat, bevel=0.05)


def hands(m, right, left, parent="body"):
    """Os punhos: (ponto, rotação) de cada um; o braço sai do ponto para +Z e a rotação o deita."""
    m.bone("hand_right", parent, pivot=right[0], rotation=right[1])
    m.bone("hand_left", parent, pivot=left[0], rotation=left[1])


def base(name, density, seed, pivot):
    m = Mesh(name, density=density, seed=seed)
    m.bone("root", pivot=(0, 0, 0))
    m.bone("body", "root", pivot=pivot)
    return m


# ---------------------------------------------------------------- movimentos comuns

def idle_hiding(*names, extra=None):
    idle = Animation(2.0, loop=True)
    for name in ("flash",) + names:
        idle.bone(name).size(0.0, gi.HIDDEN).size(2.0, gi.HIDDEN)
    if extra:
        extra(idle)
    return idle


def silencer(m, parent, y, z, length, radius):
    """O silenciador rosqueado na boca do cano: o jogo só o mostra na arma que tem um (FirearmRenderer)."""
    m.bone("silencer", parent, pivot=(0, y, z))
    rings = [(z + 0.35, radius * 0.72), (z, radius * 0.72), (z - 0.05, radius), (z - length + 0.18, radius), (z - length, radius * 0.88)]
    grooves = [gk.ridges(z - length + 0.6, z - length * 0.7, y - radius, y + radius, 0.34, side=BOTH, along=0, dark=0.8)]
    m.lathe("silencer", (0, y), rings, BLACK, sides=10, decals=grooves,
            cap_decals=[gk.dots([(0, y)], 0.34, FRONT, (6, 6, 7))])
    for ring in (0.30, 0.62):
        at = z - length * ring
        m.lathe("silencer", (0, y), [(at - 0.12, radius * 1.035), (at + 0.12, radius * 1.035)], STEEL_DARK, sides=10, caps=(False, False))


def flash_on(anim, duration=0.07):
    anim.bone("flash").size(0.0, gi.SHOWN).size(duration, gi.SHOWN).size(duration + 0.01, gi.HIDDEN)


def cycle(anim, bone, travel, back, forth, start=0.0):
    """Uma peça que recua e volta no tiro."""
    anim.bone(bone).move(0.0, (0, 0, 0)).move(start, (0, 0, 0)) \
        .tween("move", start, start + back, (0, 0, 0), travel, gi.ease_out, 2) \
        .tween("move", start + back, start + back + forth, travel, (0, 0, 0), gi.ease_in_out, 3)


def swap_part(anim, bone, out, t_out0, t_out1, t_in0, t_in1):
    """A peça sai até `out`, some, reaparece lá e volta ao lugar."""
    anim.bone(bone).move(0.0, (0, 0, 0)).move(t_out0, (0, 0, 0)) \
        .tween("move", t_out0, t_out1, (0, 0, 0), out, gi.ease_in_out, 5) \
        .size(0.0, gi.SHOWN).size(t_out1, gi.SHOWN).size(t_out1 + 0.01, gi.HIDDEN) \
        .size(t_in0 - 0.01, gi.HIDDEN).size(t_in0, gi.SHOWN) \
        .tween("move", t_in0, t_in1, out, (0, 0, 0), gi.ease_out, 5)


def route(anim, bone, *stops):
    """A mão percorre pontos: (instante, deslocamento a partir do repouso)."""
    track = anim.bone(bone)
    t0, p0 = 0.0, (0, 0, 0)
    track.move(0.0, p0)
    for t, p in stops:
        if t > t0 + 1e-6:
            track.tween("move", t0, t, p0, p, gi.ease_in_out, 4)
        t0, p0 = t, p
    return track


def reloading(length, *hidden):
    reload = Animation(length)
    for name in ("flash",) + hidden:
        reload.bone(name).size(0.0, gi.HIDDEN)
    return reload


def tilt(anim, length, roll=-14, pitch=6, up=0.25, down=0.3):
    anim.bone("body").tween("turn", 0.0, up, (0, 0, 0), (pitch, 0, roll), gi.ease_in_out, 4) \
        .turn(length - down - 0.05, (pitch, 0, roll)) \
        .tween("turn", length - down - 0.05, length - 0.02, (pitch, 0, roll), (0, 0, 0), gi.ease_in_out, 4)


def bump(anim, *hits):
    """O tranco no corpo da arma quando o pente encaixa ou o ferrolho bate: (instante, deslocamento)."""
    body = anim.bone("body").move(0.0, (0, 0, 0))
    for t, push in hits:
        body.move(t - 0.03, (0, 0, 0)).move(t + 0.02, push).move(t + 0.08, tuple(-v * 0.3 for v in push)).move(t + 0.16, (0, 0, 0))


# ---------------------------------------------------------------- pistola

def build_handgun():
    """PL-9: ferrolho de aço chanfrado com janelas de alívio, cano com compensador, armação de polímero, lanterna."""
    m = base("handgun", 7.0, 11, (0, 3, 1))
    b = "body"
    slide = m.bone("slide", b, pivot=(0, 4.6, 0))
    nose = [(x * 0.86, 3.85 + (y - 3.85) * 0.92) for x, y in chamfered(0.88, 3.72, 5.72, 0.42, 0.12)]
    full = chamfered(0.88, 3.72, 5.72, 0.42, 0.12)
    m.loft(slide, [(-6.7, nose), (-6.15, full), (3.05, full), (3.3, [(x * 0.94, 3.8 + (y - 3.8) * 0.96) for x, y in full])],
           STEEL, edge=0.5, decals=[
               gk.ridges(1.15, 2.95, 3.95, 5.25, 0.42, slant=0.35), gk.ridges(-5.75, -4.4, 3.95, 5.25, 0.42, slant=0.35),
               gk.line(-6.6, 4.02, 3.2, 4.02), gk.line(-4.1, 5.0, -2.1, 5.0), gk.line(-4.1, 5.0, -4.4, 5.3),
               gk.recess(-1.55, 4.75, 0.6, 6.0, EAST), gk.fill(-1.35, 4.9, 0.3, 5.3, (176, 140, 72), EAST),
               gk.recess(-0.2, -1.55, 0.95, 0.6, UP), gk.fill(-0.05, -1.35, 0.9, 0.3, (176, 140, 72), UP),
               gk.recess(-0.34, -5.4, 0.34, -4.5, UP), gk.recess(-0.34, -4.0, 0.34, -3.1, UP),
               gk.recess(-0.34, -2.75, 0.34, -2.2, UP),
               gk.text("PL-9", -1.0, 4.6, WEST, STAMP_DARK),
               gk.dots([(-0.45, 4.9)], 0.16, BACK), gk.fill(-0.35, 4.3, 0.35, 4.6, (52, 55, 60), BACK)])
    # Cano dourado por dentro das janelas, a rosca e o compensador com as saídas de gás.
    m.lathe(b, (0, 4.78), [(-7.35, 0.4), (-6.5, 0.4)], BRASS, 10, caps=(False, False), decals=[gk.ridges(-7.4, -6.5, 0, 9, 0.24, "any")])
    comp = chamfered(0.82, 3.86, 5.66, 0.4, 0.3)
    m.loft(b, [(-9.0, [(x * 0.88, 4.78 + (y - 4.78) * 0.9) for x, y in comp]), (-8.6, comp), (-7.25, comp)], GUNMETAL, edge=0.5,
           caps=(False, True), decals=[gk.recess(-8.55, 4.6, -8.15, 5.3), gk.recess(-7.95, 4.6, -7.55, 5.3),
                                       gk.recess(-0.42, -8.55, 0.42, -8.15, UP), gk.recess(-0.42, -7.95, 0.42, -7.55, UP)])
    front = [(x * 0.88, 4.78 + (y - 4.78) * 0.9) for x, y in comp]
    hole = ngon(0, 4.78, 0.36, 8)
    m.lathe(b, (0, 4.78), [(-8.99, 0.36), (-8.0, 0.36)], BORE, 8, caps=(False, False), inside=True)
    m.lathe(b, (0, 4.78), [(-8.02, 0.36), (-8.0, 0.36)], BORE, 8, caps=(True, False))
    front = gk.ccw(front)
    for k in range(8):
        j = (k + 1) % 8
        m.add(b, [[(*front[k], -9.0), (*front[j], -9.0), (*hole[j], -9.0), (*hole[k], -9.0)]], (0, 0, -1), GUNMETAL,
              (1, 0, 0), (0, 1, 0))
    # Armação: guarda-pó com trilho, emendas, retém e o acento laranja da trava.
    m.prism(b, [(-6.35, 3.7), (-6.35, 2.95), (-6.0, 2.62), (-3.0, 2.62), (-2.7, 2.35), (0.6, 2.35), (1.0, 2.6), (3.0, 2.6),
                (3.6, 2.85), (4.35, 3.1), (4.45, 3.4), (3.4, 3.72)], -0.78, 0.78, POLYMER, bevel=0.2, decals=[
        gk.line(-6.3, 3.35, -2.4, 3.35), gk.line(-2.4, 3.35, -2.1, 3.0), gk.line(-2.1, 3.0, 1.9, 3.0),
        gk.dots([(1.55, 3.2), (-1.55, 2.75)], 0.17, color=(92, 97, 104))])
    m.rail(b, -5.9, -3.1, 2.64, BLACK, width=-0.5, pitch=0.6)
    m.prism(b, [(-2.3, 3.55), (-2.3, 3.2), (0.35, 3.2), (0.9, 3.35), (0.9, 3.62)], 0.74, 0.98, STEEL_DARK, bevel=0.06)
    m.prism(b, [(-2.3, 3.55), (-2.3, 3.2), (-1.4, 3.2), (-1.4, 3.55)], -0.92, -0.74, STEEL_DARK, bevel=0.05)
    m.prism(b, [(0.95, 2.62), (0.95, 2.14), (1.45, 2.14), (1.45, 2.62)], 0.7, 0.94, ORANGE, bevel=0.05)
    m.prism(b, [(2.0, 3.55), (2.0, 3.2), (2.9, 3.3), (2.9, 3.55)], -0.98, 0.98, STEEL_DARK, bevel=0.06)
    # Lanterna sob o trilho.
    light = chamfered(0.56, 1.05, 2.2, 0.3, 0.38)
    m.loft(b, [(-6.55, light), (-6.2, [(x * 1.12, 1.62 + (y - 1.62) * 1.12) for x, y in light]),
               (-5.5, [(x * 1.12, 1.62 + (y - 1.62) * 1.12) for x, y in light]), (-5.3, light), (-3.2, light)], BLACK,
           edge=0.42, cap_decals=[gk.dots([(0, 1.62)], 0.36, FRONT, (222, 236, 246), 30, glow=True)],
           decals=[gk.ridges(-6.2, -5.5, 0.8, 2.3, 0.3), gk.line(-4.6, 1.62, -3.4, 1.62)])
    m.box(b, (-0.32, 2.1, -5.2), (0.32, 2.5, -3.5), BLACK)
    # Guarda-mato e gatilho.
    m.prism(b, thick([(-2.5, 2.55), (-2.62, 1.2), (-2.2, 0.72), (0.35, 0.72), (0.95, 1.1)], 0.34), -0.3, 0.3, POLYMER, bevel=0.1)
    trigger(m, b, -0.75, 2.45, STEEL_DARK, 1.35)
    # Cão.
    m.prism(b, [(3.2, 4.2), (3.75, 4.35), (4.15, 5.0), (3.95, 5.35), (3.6, 5.2), (3.2, 4.75)], -0.22, 0.22, STEEL_DARK,
            bevel=0.08, decals=[gk.dots([(3.72, 4.85)], 0.17)])
    # Empunhadura com a dobra do polegar, os dedos e a textura.
    grip = [(0.7, 2.6), (0.62, 1.95), (0.95, 1.4), (1.05, 0.9), (0.95, 0.5), (1.4, -0.1), (1.42, -0.45), (1.3, -0.8),
            (1.75, -1.4), (1.95, -2.35), (2.0, -3.0), (4.75, -2.75), (4.75, -2.2), (4.6, -0.7), (4.25, 0.7), (3.8, 1.8),
            (3.55, 2.7)]
    m.prism(b, grip, -0.96, 0.96, POLYMER, bevel=0.34, decals=[
        gk.stipple(1.5, 4.4, -2.3, 1.5), gk.outline([(1.35, 1.7), (1.75, -2.45), (4.5, -2.25), (4.0, 1.2), (3.3, 1.75)]),
        gk.dots([(2.75, 0.0)], 0.4, color=(66, 70, 76)), gk.fill(2.6, -0.2, 2.9, 0.2, (150, 156, 162)),
        gk.ridges(-1.0, 1.0, -2.6, 1.2, 0.5, side=BACK, along=1, dark=0.75, light=10)])
    m.prism(b, [(1.85, -2.7), (1.85, -3.12), (4.85, -2.9), (4.85, -2.45)], -1.06, 1.06, POLYMER, bevel=0.16)
    # O pente: corpo de aço com os furos de contagem, a base e o cartucho de cima.
    mag = m.bone("magazine", b, pivot=(0, 0, 2.8))
    m.prism(mag, [(1.35, 2.1), (2.15, -3.0), (4.35, -2.8), (3.4, 2.3)], -0.6, 0.6, STEEL_DARK, bevel=0.12,
            decals=[gk.dots([(2.95 + k * 0.17, 0.9 - k * 0.8) for k in range(5)], 0.13, color=(196, 152, 72))])
    m.prism(mag, [(1.55, -3.1), (1.7, -3.72), (4.7, -3.45), (4.95, -2.9)], -1.0, 1.0, STEEL_DARK, bevel=0.16,
)
    m.prism(mag, [(1.4, 2.1), (1.5, 2.55), (2.9, 2.65), (3.2, 2.2)], -0.38, 0.38, BRASS, bevel=0.14)
    # Miras de trítio.
    m.prism(slide, [(-6.05, 5.7), (-5.85, 6.42), (-5.45, 6.42), (-5.2, 5.7)], -0.2, 0.2, BLACK, bevel=0.03,
            decals=[gk.dots([(0, 6.18)], 0.12, BACK, (120, 255, 150), 0, glow=True)])
    m.prism(slide, [(2.1, 5.7), (2.25, 6.02), (2.95, 6.02), (3.05, 5.7)], -0.66, 0.66, BLACK, bevel=0.06)
    for x0, x1 in ((-0.62, -0.24), (0.24, 0.62)):
        m.prism(slide, [(2.3, 6.0), (2.42, 6.42), (2.9, 6.42), (2.95, 6.0)], x0, x1, BLACK, bevel=0.03,
                decals=[gk.dots([((x0 + x1) / 2, 6.22)], 0.11, BACK, (120, 255, 150), 0, glow=True)])
    muzzle_flash(m, b, 0, 4.78, -9.0, 2.2)
    silencer(m, b, 4.78, -8.6, 5.6, 0.92)
    m.bone("sight", b, pivot=(0, 6.38, 6.6))
    hands(m, ((0.15, -0.4, 2.9), (16, -14, 0)), ((-0.25, -0.9, 2.0), (22, 24, 0)))
    return m


def handgun_animations():
    fire = Animation(0.25)
    flash_on(fire)
    cycle(fire, "slide", (0, 0, 2.3), 0.035, 0.11)

    length = 1.5
    reload = reloading(length)
    tilt(reload, length, roll=-20, pitch=10)
    swap_part(reload, "magazine", (0, -7.0, 1.4), 0.12, 0.36, 0.62, 0.92)
    reload.bone("slide").move(0.0, (0, 0, 2.0)).move(1.12, (0, 0, 2.0)) \
        .tween("move", 1.12, 1.18, (0, 0, 2.0), (0, 0, 0), gi.ease_out, 3)
    bump(reload, (0.9, (0, 0.5, 0)), (1.18, (0, 0, -0.5)))
    # A esquerda larga a pistola, busca o pente, empurra e volta.
    route(reload, "hand_left", (0.2, (-0.6, -2.0, 0.5)), (0.5, (0.2, -9.5, 3.0)), (0.62, (0.3, -9.0, 2.4)),
          (0.92, (0.3, -2.4, 1.0)), (1.02, (0.3, -2.4, 1.0)), (1.3, (0, 0, 0)))
    return {"idle": idle_hiding(), "fire": fire, "reload": reload}


# ---------------------------------------------------------------- escopeta

def shell_shape(m, bone, x, y, z, length=1.5, r=0.4):
    """Um cartucho em pé: base de latão embaixo e o corpo vermelho com o fecho em cima."""
    m.lathe(bone, (x, z), [(y, r * 1.06), (y + 0.1, r * 1.06), (y + 0.12, r), (y + 0.5, r)], BRASS, 8, axis="y")
    m.lathe(bone, (x, z), [(y + 0.5, r), (y + length - 0.08, r), (y + length, r * 0.82)], SHELL_RED, 8, axis="y",
            caps=(False, True))


def build_shotgun():
    """PL-12: semiautomática de bomba, escudo térmico vazado, choque de arrombamento e coronha de vergalhão."""
    m = base("shotgun", 6.0, 23, (0, 4, 4))
    b = "body"
    recv = chamfered(1.08, 3.35, 6.25, 0.55, 0.3)
    m.loft(b, [(-2.6, [(x * 0.9, 4.8 + (y - 4.8) * 0.9) for x, y in recv]), (-2.1, recv), (5.4, recv),
               (6.4, [(x * 0.86, 4.9 + (y - 4.9) * 0.72) for x, y in recv])], GUNMETAL, edge=0.7, decals=[
        gk.recess(-1.2, 4.75, 2.0, 5.65, EAST), gk.fill(-0.9, 4.95, 1.7, 5.5, (132, 138, 146), EAST), gk.line(0.4, 5.0, 0.4, 5.5, EAST),
        gk.line(-2.2, 4.0, 5.6, 4.0), gk.line(2.7, 4.0, 2.7, 6.0), gk.screws([(-1.7, 3.68), (2.2, 3.68), (4.7, 3.68), (4.7, 4.5)]),
        gk.text("PL-12", 4.5, 5.4, EAST, STAMP), gk.text("PL-12", 4.5, 5.4, WEST, STAMP)])
    m.box(b, (1.05, 5.05, -0.9), (1.7, 5.4, -0.35), STEEL, bevel=0.1)
    m.rail(b, -1.9, 5.2, 6.2, BLACK)
    # Porta-cartuchos no lado esquerdo, com cinco cartuchos em pé.
    m.prism(b, [(-1.9, 3.75), (3.0, 3.75), (3.0, 5.2), (-1.9, 5.2)], -1.42, -1.05, POLYMER, bevel=0.1)
    for k in range(5):
        shell_shape(m, b, -1.78, 3.85, -1.4 + k * 0.97, 1.75, 0.4)
    m.prism(b, [(-1.95, 4.25), (3.05, 4.25), (3.05, 4.62), (-1.95, 4.62)], -2.24, -1.35, RUBBER, bevel=0.06)
    # Cano, tubo do carregador, abraçadeira e o choque dentado.
    m.lathe(b, (0, 5.35), [(-21.6, 0.55), (-2.4, 0.6)], STEEL_DARK, 10, caps=(False, False))
    m.lathe(b, (0, 3.95), [(-19.6, 0.42), (-19.3, 0.6), (-18.6, 0.6), (-18.5, 0.54), (-2.4, 0.54)], GUNMETAL, 10,
            caps=(True, False), decals=[gk.ridges(-19.3, -18.6, 0, 9, 0.22, "any")])
    m.loft(b, [(-17.3, chamfered(0.72, 3.25, 6.05, 0.4, 0.4)), (-16.3, chamfered(0.72, 3.25, 6.05, 0.4, 0.4))], BLACK,
           decals=[gk.screws([(-16.8, 4.65)], 0.2)])
    m.lathe(b, (0, 5.35), [(-23.6, 0.62), (-23.4, 0.86), (-21.8, 0.86), (-21.5, 0.6)], BLACK, 10, caps=(False, False),
            decals=[gk.ridges(-23.7, -22.9, 0, 9, 0.38, "any", dark=0.35), gk.vents(-22.8, -21.8, 5.35, 0.5, 0.3, 0.3)])
    bore(m, b, 0, 5.35, -23.6, 0.62, 0.44, STEEL_DARK, 10)
    # Escudo térmico.
    shield = [(0.62, 5.25), (0.86, 5.6), (0.86, 5.95), (0.5, 6.35), (-0.5, 6.35), (-0.86, 5.95), (-0.86, 5.6), (-0.62, 5.25)]
    m.loft(b, [(-15.6, [(x * 0.92, 5.3 + (y - 5.3) * 0.9) for x, y in shield]), (-15.2, shield), (-2.5, shield)], GUNMETAL,
           edge=0.5, decals=[gk.vents(-15.0, -3.0, 5.78, 1.2, 0.78, 0.26),
                             gk.dots([(0, z) for z in np_range(-14.4, -3.2, 1.2)], 0.2, UP)])
    # Mira: massa com fibra, e a alça de anel.
    m.prism(b, [(-21.3, 5.85), (-20.9, 6.98), (-20.45, 6.98), (-20.1, 5.85)], -0.18, 0.18, BLACK, bevel=0.03,
            decals=[gk.dots([(0, 6.78)], 0.15, BACK, (255, 92, 44), 0, glow=True)])
    m.box(b, (-0.55, 6.6, 4.3), (0.55, 6.85, 5.0), BLACK)
    m.tube(b, (0, 7.05), 4.35, 4.95, 0.55, 0.36, BLACK, 10, BORE)
    # Bomba, com os frisos em relevo.
    pump = m.bone("pump", b, pivot=(0, 3.9, -9))
    big, small = chamfered(1.22, 2.85, 5.0, 0.35, 0.62), chamfered(1.02, 3.0, 4.9, 0.32, 0.55)
    ribs = [(-13.9, small), (-13.6, big), (-13.0, big)]
    z = -12.8
    while z < -7.6:
        ribs += [(z, small), (z + 0.32, small), (z + 0.42, big), (z + 0.84, big)]
        z += 0.98
    ribs += [(-7.2, big), (-6.6, big), (-6.3, small)]
    m.loft(pump, ribs, OLIVE, edge=0.28)
    # Guarda-mato, gatilho, empunhadura e a coronha.
    m.prism(b, thick([(1.2, 3.5), (1.15, 2.0), (1.6, 1.55), (4.0, 1.55), (4.4, 2.0)], 0.34), -0.3, 0.3, BLACK, bevel=0.1)
    trigger(m, b, 2.75, 3.4)
    m.prism(b, [(4.2, 3.5), (4.05, 2.6), (4.55, 1.8), (4.45, 1.3), (5.05, 0.5), (5.0, 0.0), (5.65, -1.7), (7.9, -1.4),
                (7.6, 0.4), (7.0, 2.0), (6.6, 3.5)], -0.92, 0.92, POLYMER, bevel=0.32,
            decals=[gk.stipple(4.9, 7.4, -1.0, 2.4), gk.outline([(4.8, 2.7), (6.0, -1.1), (7.55, -0.9), (6.5, 2.7)])])
    m.prism(b, thick([(6.0, 5.35), (9.0, 5.2), (14.6, 5.1)], 0.85), -0.42, 0.42, STEEL_DARK, bevel=0.16)
    m.prism(b, thick([(14.6, 0.9), (10.4, 1.9), (7.6, 3.3), (6.2, 4.3)], 0.6), -0.36, 0.36, STEEL_DARK, bevel=0.14)
    m.prism(b, [(8.6, 5.5), (9.2, 6.05), (13.2, 5.95), (13.6, 5.45)], -0.62, 0.62, RUBBER, bevel=0.2)
    m.prism(b, [(14.3, 0.4), (14.3, 5.75), (15.2, 5.6), (15.55, 4.0), (15.5, 2.0), (15.15, 0.35)], -0.85, 0.85, RUBBER, bevel=0.22,
            decals=[gk.ridges(-1, 1, 0.5, 5.5, 0.5, side=BACK, along=1)])
    shell = m.bone("shell", b, pivot=(0, 3.0, 1.0))
    m.lathe(shell, (0, 3.0), [(-1.0, 0.36), (-0.9, 0.44), (0.7, 0.44)], SHELL_RED, 8, caps=(True, False))
    m.lathe(shell, (0, 3.0), [(0.7, 0.44), (1.2, 0.44), (1.25, 0.48), (1.35, 0.48)], BRASS, 8, caps=(False, True))
    muzzle_flash(m, b, 0, 5.35, -23.6, 3.4)
    m.bone("sight", b, pivot=(0, 7.02, 5.0))
    hands(m, ((0.1, 0.9, 5.9), (18, -10, 0)), ((-0.1, 3.2, -9.6), (26, 14, 0)))
    m.by_name["hand_left"].parent = "pump"
    return m


def np_range(a, b, step):
    out = []
    while a < b:
        out.append(a)
        a += step
    return out


def shotgun_animations():
    fire = Animation(0.6)
    flash_on(fire, 0.06)
    cycle(fire, "pump", (0, 0, 3.0), 0.11, 0.13, start=0.16)
    fire.bone("shell").size(0.0, gi.HIDDEN)

    # A recarga em três pedaços: abre, um cartucho (que se repete quantas vezes faltarem) e fecha na bomba. O jogo os
    # emenda; os tempos são os de Firearm.SHOTGUN (8, 9 e 9 ticks).
    held, below = (14, 0, -34), (0.3, -4.6, 13.0)
    opening = Animation(0.4)
    opening.bone("body").tween("turn", 0.0, 0.36, (0, 0, 0), held, gi.ease_in_out, 5)
    route(opening, "hand_left", (0.4, below))

    one = Animation(0.45)
    one.bone("body").turn(0.0, held).turn(0.36, held).turn(0.39, (15.5, 0, -33)).turn(0.45, held)
    one.bone("shell").move(0.0, (0, -4.4, 3.4)).size(0.0, gi.HIDDEN).size(0.05, gi.HIDDEN).size(0.06, gi.SHOWN) \
        .move(0.06, (0, -4.4, 3.4)).tween("move", 0.06, 0.26, (0, -4.4, 3.4), (0, -0.3, 0.6), gi.ease_in_out, 4) \
        .tween("move", 0.26, 0.38, (0, -0.3, 0.6), (0, 0.7, -2.4), gi.ease_out, 3) \
        .size(0.38, gi.SHOWN).size(0.39, gi.HIDDEN)
    one.bone("hand_left").move(0.0, below).tween("move", 0.0, 0.06, below, (0.2, -4.9, 13.4), gi.ease_in_out, 2) \
        .tween("move", 0.06, 0.26, (0.2, -4.9, 13.4), (0.2, -0.9, 10.8), gi.ease_in_out, 4) \
        .tween("move", 0.26, 0.38, (0.2, -0.9, 10.8), (0.2, -0.4, 8.6), gi.ease_out, 3) \
        .tween("move", 0.38, 0.45, (0.2, -0.4, 8.6), below, gi.ease_in_out, 3)

    closing = Animation(0.45)
    closing.bone("body").turn(0.0, held).tween("turn", 0.1, 0.42, held, (0, 0, 0), gi.ease_in_out, 5)
    cycle(closing, "pump", (0, 0, 3.0), 0.1, 0.1, start=0.18)
    closing.bone("hand_left").move(0.0, below).tween("move", 0.0, 0.17, below, (0, 0, 0), gi.ease_in_out, 4)
    for anim in (opening, one, closing):
        anim.bone("flash").size(0.0, gi.HIDDEN)
    for anim in (opening, closing):
        anim.bone("shell").size(0.0, gi.HIDDEN)
    return {"idle": idle_hiding("shell"), "fire": fire, "reload_open": opening, "reload_shell": one, "reload_close": closing}


# ---------------------------------------------------------------- submetralhadora

def build_submachine_gun():
    """PL-5: arma curta de defesa, corpo em cunha com painéis oliva, mira holográfica aberta e coronha recolhida."""
    m = base("submachine_gun", 7.0, 37, (0, 4, 2))
    b = "body"
    upper = [(-6.9, 4.35), (-7.3, 4.8), (-7.0, 6.0), (-6.4, 6.42), (4.7, 6.42), (5.35, 6.0), (5.35, 4.7), (4.8, 4.2)]
    m.prism(b, upper, -0.98, 0.98, POLYMER, bevel=0.36, decals=[
        gk.recess(-2.1, 5.0, 0.7, 5.75, EAST), gk.fill(-1.9, 5.15, 0.45, 5.6, (128, 134, 142), EAST),
        gk.line(-6.6, 4.9, 4.9, 4.9), gk.line(-3.0, 4.9, -3.6, 6.2), gk.line(2.0, 4.9, 2.6, 6.2), gk.line(-0.4, 5.15, -0.4, 5.6, EAST),
        gk.text("PL-5", 3.55, 5.55, EAST, STAMP, pixel=0.17), gk.text("PL-5", 0.6, 5.55, WEST, STAMP, pixel=0.17),
        gk.fill(-3.5, 5.35, -3.2, 5.95, (214, 112, 30)), gk.screws([(-6.2, 4.62), (4.4, 4.62), (1.4, 4.62)], 0.18)])
    lower = [(-5.9, 4.3), (-5.7, 3.35), (-3.9, 3.1), (-3.7, 2.2), (-1.3, 2.2), (-1.1, 3.1), (4.2, 3.1), (4.9, 3.7), (4.7, 4.3)]
    m.prism(b, lower, -0.9, 0.9, OLIVE, bevel=0.24, decals=[
        gk.line(-5.6, 3.75, 4.6, 3.75), gk.line(-3.9, 3.1, -3.9, 4.3), gk.line(-1.0, 3.1, -1.0, 4.3),
        gk.vents(-5.5, -4.1, 4.02, 0.7, 0.44, 0.2), gk.ridges(-3.6, -1.4, 2.35, 3.0, 0.34, slant=0.3),
        gk.dots([(-0.4, 3.45), (3.9, 3.45)], 0.2, color=(92, 97, 104)), gk.dots([(1.9, 3.5)], 0.26, color=(206, 60, 40)),
        gk.fill(1.15, 3.42, 1.4, 3.58, (220, 224, 226))])
    m.rail(b, -6.2, 4.6, 6.38, BLACK, width=0.52)
    # Guarda-mão sextavado vazado, cano e o quebra-chamas.
    hexa = [(0.86, 5.2), (0.52, 5.98), (-0.52, 5.98), (-0.86, 5.2), (-0.52, 4.42), (0.52, 4.42)]
    m.loft(b, [(-10.4, [(x * 0.84, 5.2 + (y - 5.2) * 0.84) for x, y in hexa]), (-10.0, hexa), (-6.8, hexa)], GUNMETAL, edge=0.3,
           decals=[gk.vents(-9.9, -7.0, 5.55, 0.95, 0.66, 0.26, "any", slant=0.3), gk.vents(-9.9, -7.0, 4.85, 0.95, 0.66, 0.26, "any", slant=0.3)])
    m.lathe(b, (0, 5.2), [(-13.2, 0.42), (-13.0, 0.6), (-11.4, 0.6), (-11.3, 0.4), (-10.3, 0.4)], BLACK, 10, caps=(False, False),
            decals=[gk.vents(-12.9, -11.5, 5.2, 0.48, 0.3, 0.42, BOTH), gk.ridges(-13.1, -12.9, 0, 9, 0.2, "any")])
    bore(m, b, 0, 5.2, -13.2, 0.42, 0.26, BLACK, 10)
    # Mira holográfica: base, moldura aberta e o ponto aceso no meio.
    m.prism(b, [(-2.3, 6.85), (-2.3, 7.3), (1.6, 7.3), (1.9, 6.85)], -0.66, 0.66, BLACK, bevel=0.12,
            decals=[gk.dots([(0.9, 7.08)], 0.16, color=(206, 60, 40))])
    for x0, x1 in ((-0.8, -0.62), (0.62, 0.8)):
        m.prism(b, [(-2.0, 7.1), (-1.7, 8.75), (0.5, 8.75), (1.2, 7.1)], x0, x1, GUNMETAL, bevel=0.05)
    m.loft(b, [(-1.75, chamfered(0.8, 8.62, 8.88, 0.16, 0.0)), (0.55, chamfered(0.8, 8.62, 8.88, 0.16, 0.0))], GUNMETAL, edge=0.2)
    m.card(b, (0, 8.0, -1.0), (0.06, 0, 0), (0, 0.06, 0), RED_DOT)
    for a in range(12):
        c, s = math.cos(a * math.pi / 6), math.sin(a * math.pi / 6)
        if a % 3:
            m.card(b, (0.3 * c, 8.0 + 0.3 * s, -1.0), (0.035, 0, 0), (0, 0.035, 0), RED_DOT)
    # Punho dianteiro inclinado, guarda-mato, gatilho e a empunhadura.
    m.prism(b, [(-6.0, 3.4), (-6.5, 1.1), (-5.9, 0.75), (-4.9, 0.9), (-4.4, 3.2)], -0.62, 0.62, POLYMER, bevel=0.24,
            decals=[gk.ridges(-7, -4, 1.1, 2.9, 0.42, along=1)])
    m.prism(b, thick([(-1.0, 2.9), (-0.9, 1.9), (-0.5, 1.6), (1.9, 1.6), (2.4, 2.0)], 0.3), -0.27, 0.27, POLYMER, bevel=0.09)
    trigger(m, b, 0.75, 3.15, STEEL, 1.1)
    m.prism(b, [(2.2, 3.2), (2.0, 2.4), (2.4, 1.7), (2.35, 1.3), (2.85, 0.6), (2.85, 0.2), (3.35, -1.2), (5.5, -0.95),
                (5.2, 0.6), (4.75, 2.0), (4.6, 3.3)], -0.86, 0.86, POLYMER, bevel=0.3,
            decals=[gk.stipple(2.7, 5.2, -0.6, 2.2), gk.outline([(2.6, 2.5), (3.6, -0.7), (5.1, -0.55), (4.5, 2.5)])])
    # Pente comprido, levemente curvo, com a janela de contagem.
    mag = m.bone("magazine", b, pivot=(0, 3.2, -2.5))
    m.prism(mag, [(-3.4, 3.6), (-3.55, 1.0), (-3.95, -1.4), (-4.6, -3.5), (-2.75, -3.9), (-2.1, -1.8), (-1.7, 0.8), (-1.6, 3.6)],
            -0.52, 0.52, GUNMETAL, bevel=0.12, decals=[
                gk.dots([(-2.62 - 0.05 * k * k, 1.4 - k * 0.85) for k in range(6)], 0.18, color=(196, 152, 72)),
                gk.line(-3.2, 1.6, -4.2, -3.2), gk.line(-2.0, 1.6, -2.6, -3.2)])
    m.prism(mag, [(-4.85, -3.4), (-5.0, -4.05), (-2.7, -4.45), (-2.55, -3.85)], -0.66, 0.66, POLYMER, bevel=0.14)
    m.prism(mag, [(-3.3, 3.6), (-3.2, 3.95), (-1.9, 3.95), (-1.65, 3.6)], -0.32, 0.32, BRASS, bevel=0.1)
    handle = m.bone("charging", b, pivot=(0, 6.0, -4.0))
    m.prism(handle, [(-4.8, 5.45), (-4.6, 6.05), (-3.9, 6.05), (-3.9, 5.45)], -1.75, -0.95, STEEL_DARK, bevel=0.14)
    # Coronha recolhida: duas hastes e a soleira.
    for x in (-0.86, 0.62):
        m.box(b, (x, 4.55, 5.0), (x + 0.24, 4.95, 8.4), STEEL_DARK, bevel=0.05)
        m.box(b, (x, 5.75, 5.0), (x + 0.24, 6.15, 8.4), STEEL_DARK, bevel=0.05)
    m.prism(b, [(8.2, 3.3), (8.2, 6.5), (8.75, 6.65), (9.15, 5.6), (9.15, 4.1), (8.8, 3.2)], -0.98, 0.98, RUBBER, bevel=0.2,
            decals=[gk.ridges(-1, 1, 3.3, 6.5, 0.45, side=BACK, along=1)])
    muzzle_flash(m, b, 0, 5.2, -13.2, 2.4)
    silencer(m, b, 5.2, -12.6, 6.4, 1.05)
    m.bone("sight", b, pivot=(0, 8.0, 1.0))
    hands(m, ((0.1, 0.9, 3.7), (18, -12, 0)), ((-0.1, 2.0, -5.4), (24, 18, 0)))
    return m


def submachine_gun_animations():
    fire = Animation(0.1)
    flash_on(fire, 0.04)
    cycle(fire, "charging", (0, 0, 1.2), 0.03, 0.05)

    length = 2.25
    reload = reloading(length)
    tilt(reload, length, roll=-20, pitch=10)
    swap_part(reload, "magazine", (0, -8.0, -1.4), 0.3, 0.6, 0.95, 1.3)
    cycle(reload, "charging", (0, 0, 2.4), 0.14, 0.07, start=1.62)
    bump(reload, (1.28, (0, 0.5, 0)), (1.82, (0, 0, -0.5)))
    route(reload, "hand_left", (0.28, (0.2, -4.4, 2.6)), (0.6, (0.2, -12.0, 1.4)), (0.95, (0.2, -12.0, 1.4)), (1.3, (0.2, -4.4, 2.6)),
          (1.4, (0.2, -4.4, 2.6)), (1.62, (-1.4, 3.6, 1.0)), (1.76, (-1.4, 3.6, 3.4)), (1.86, (-1.6, 3.4, 3.4)), (2.15, (0, 0, 0)))
    return {"idle": idle_hiding(), "fire": fire, "reload": reload}


# ---------------------------------------------------------------- metralhadora pesada

def build_heavy_machine_gun():
    """PL-60: metralhadora de fita, cano aletado, alça, bipé recolhido e a caixa de munição pendurada."""
    m = base("heavy_machine_gun", 5.0, 41, (0, 4, 6))
    b = "body"
    recv = chamfered(1.35, 3.0, 6.7, 0.35, 0.45)
    m.loft(b, [(-4.8, [(x * 0.92, 4.9 + (y - 4.9) * 0.9) for x, y in recv]), (-4.2, recv), (8.6, recv),
               (9.2, [(x * 0.9, 4.9 + (y - 4.9) * 0.86) for x, y in recv])], GUNMETAL, edge=0.7, decals=[
        gk.recess(-1.8, 4.6, 1.8, 5.5, EAST), gk.fill(-1.4, 4.85, 1.2, 5.3, (124, 130, 138), EAST), gk.line(-4.4, 4.05, 8.8, 4.05),
        gk.line(3.4, 4.05, 3.4, 6.5), gk.line(3.4, 5.4, 8.6, 5.4), gk.screws([(-3.7, 3.55), (0.4, 3.55), (4.4, 3.55), (8.0, 3.55), (7.8, 6.0), (4.2, 6.0)], 0.27),
        gk.text("PL-60", 6.0, 4.72, EAST, STAMP, pixel=0.25), gk.text("PL-60", 6.0, 4.72, WEST, STAMP, pixel=0.25)])
    m.prism(b, [(5.6, 5.9), (5.6, 6.35), (7.1, 6.35), (7.3, 5.9)], 1.3, 2.1, STEEL_DARK, bevel=0.14)
    # Tampa de alimentação (abre na recarga), com o trilho e a alça de mira.
    cover = m.bone("cover", b, pivot=(0, 6.7, 5.6))
    m.prism(cover, [(-4.0, 6.65), (-4.0, 7.2), (-3.3, 7.85), (4.6, 7.85), (5.7, 7.3), (5.7, 6.65)], -1.3, 1.3, OLIVE, bevel=0.32,
            decals=[gk.ridges(-2.8, 4.2, 6.95, 7.3, 0.5), gk.fill(-0.9, 2.2, 0.9, 3.2, (206, 170, 44), UP),
                    gk.text("PL", 0, 2.7, UP, (40, 42, 34), pixel=0.25)])
    m.rail(cover, -3.0, 3.6, 7.82, BLACK, width=0.6, pitch=0.8)
    m.box(cover, (-0.7, 7.8, 4.2), (0.7, 8.3, 5.0), BLACK, bevel=0.1)
    for x0, x1 in ((-0.62, -0.22), (0.22, 0.62)):
        m.prism(cover, [(4.3, 8.2), (4.4, 9.0), (4.9, 9.0), (4.95, 8.2)], x0, x1, BLACK, bevel=0.04)
    # Cano com aletas junto à culatra, tubo de gás, quebra-chamas e massa de mira.
    fins = [(-26.0, 0.62), (-11.9, 0.7)]
    z = -11.8
    while z < -4.9:
        fins += [(z, 0.7), (z + 0.02, 1.12), (z + 0.36, 1.12), (z + 0.38, 0.72), (z + 0.74, 0.72)]
        z += 0.76
    m.lathe(b, (0, 5.05), fins, STEEL_DARK, 10, caps=(False, False))
    m.lathe(b, (0, 3.5), [(-19.4, 0.3), (-19.2, 0.45), (-4.6, 0.45)], GUNMETAL, 8, caps=(True, False))
    m.loft(b, [(-19.9, chamfered(0.75, 3.0, 5.95, 0.3, 0.3)), (-18.6, chamfered(0.75, 3.0, 5.95, 0.3, 0.3))], GUNMETAL,
           decals=[gk.screws([(-19.25, 4.4)], 0.24)])
    m.lathe(b, (0, 5.05), [(-28.8, 0.62), (-28.5, 0.92), (-26.4, 0.82), (-26.0, 0.64)], BLACK, 10, caps=(False, False),
            decals=[gk.vents(-28.3, -26.5, 5.05, 0.62, 0.36, 0.7, BOTH), gk.vents(-28.3, -26.5, 5.6, 0.62, 0.36, 0.4, "any")])
    bore(m, b, 0, 5.05, -28.8, 0.62, 0.4, BLACK, 10)
    m.prism(b, [(-19.7, 5.8), (-19.5, 8.62), (-19.0, 8.62), (-18.8, 5.8)], -0.17, 0.17, BLACK, bevel=0.03,
            decals=[gk.dots([(0, 8.36)], 0.17, BACK, (120, 255, 150), 0, glow=True)])
    for x0, x1 in ((-0.8, -0.6), (0.6, 0.8)):
        m.prism(b, [(-19.8, 5.8), (-19.6, 8.7), (-18.9, 8.7), (-18.7, 5.8)], x0, x1, BLACK, bevel=0.05)
    # Protetor de mãos vazado sob o cano e a alça de transporte.
    guard = [(1.1, 3.4), (1.1, 4.4), (0.75, 4.75), (-0.75, 4.75), (-1.1, 4.4), (-1.1, 3.4), (-0.6, 2.6), (0.6, 2.6)]
    m.loft(b, [(-15.4, [(x * 0.86, 3.6 + (y - 3.6) * 0.86) for x, y in guard]), (-14.9, guard), (-4.6, guard)], OLIVE, edge=0.55,
           decals=[gk.vents(-14.6, -5.0, 3.9, 1.5, 1.0, 0.36), gk.line(-14.9, 4.35, -4.8, 4.35)])
    m.prism(b, thick([(-9.6, 5.6), (-9.6, 8.4), (-9.2, 8.9), (-5.9, 8.9), (-5.5, 8.4)], 0.5), -1.75, -1.3, STEEL_DARK, bevel=0.12)
    m.prism(b, [(-9.4, 8.45), (-9.4, 9.35), (-5.9, 9.35), (-5.9, 8.45)], -1.95, -1.1, OLIVE_DARK, bevel=0.26)
    # Bipé recolhido.
    for x in (-0.95, 0.95):
        m.prism(b, thick([(-19.0, 3.05), (-9.2, 2.55)], 0.42), x - 0.2, x + 0.2, STEEL_DARK, bevel=0.1)
        m.prism(b, [(-9.4, 2.2), (-9.4, 2.95), (-8.3, 2.8), (-8.5, 2.1)], x - 0.34, x + 0.34, RUBBER, bevel=0.12)
    m.box(b, (-1.2, 2.75, -19.6), (1.2, 3.35, -18.8), BLACK, bevel=0.14)
    # Punho dianteiro, guarda-mato, gatilho e empunhadura.
    m.prism(b, [(-12.6, 2.7), (-12.8, 1.4), (-12.4, -0.6), (-10.9, -0.6), (-10.7, 1.4), (-10.9, 2.7)], -0.66, 0.66, POLYMER, bevel=0.28,
            decals=[gk.ridges(-13, -10, -0.3, 2.0, 0.5, along=1)])
    m.prism(b, thick([(2.8, 3.1), (2.8, 1.5), (3.3, 1.0), (5.9, 1.0), (6.5, 1.5)], 0.4), -0.32, 0.32, BLACK, bevel=0.1)
    trigger(m, b, 4.4, 3.05, STEEL, 1.35)
    m.prism(b, [(6.0, 3.1), (5.9, 2.2), (6.4, 1.3), (6.3, 0.8), (6.9, 0.0), (7.5, -2.1), (9.9, -1.8), (9.5, 0.4), (8.9, 2.0),
                (8.6, 3.2)], -0.98, 0.98, POLYMER, bevel=0.34, decals=[gk.stipple(6.8, 9.4, -1.5, 2.0)])
    # Coronha cheia, com a soleira e o apoio de ombro.
    m.prism(b, [(8.9, 3.0), (8.9, 6.5), (12.6, 6.5), (13.4, 6.9), (18.4, 6.5), (18.4, 1.4), (17.0, 0.9), (13.0, 2.6)], -1.12, 1.12,
            OLIVE, bevel=0.36, decals=[gk.line(9.6, 4.0, 13.2, 4.0), gk.line(13.2, 4.0, 17.6, 2.4), gk.recess(14.6, 3.6, 17.2, 4.5),
                                       gk.screws([(10.0, 5.6), (17.6, 5.8)], 0.27), gk.text("PL", 16.0, 5.45, BOTH, (48, 52, 34), pixel=0.2)])
    m.prism(b, [(18.3, 0.9), (18.3, 6.9), (19.2, 6.7), (19.6, 4.0), (19.2, 0.9)], -1.24, 1.24, RUBBER, bevel=0.28,
            decals=[gk.ridges(-1.3, 1.3, 1.0, 6.8, 0.6, side=BACK, along=1)])
    # Caixa de munição e a fita.
    box = m.bone("ammo_box", b, pivot=(0, 1.5, -1.0))
    m.prism(box, [(-4.2, 2.9), (-4.2, -1.3), (-3.8, -1.8), (1.4, -1.8), (1.8, -1.3), (1.8, 2.9)], -1.75, 1.15, OLIVE, bevel=0.28,
            decals=[gk.line(-4.0, 1.9, 1.7, 1.9), gk.text("PL-60", -1.2, 0.9, BOTH, (40, 44, 28), pixel=0.27),
                    gk.fill(-3.9, -0.7, 1.5, -0.35, (206, 170, 44)), gk.text("100", -1.2, -1.15, BOTH, (40, 44, 28), pixel=0.2)])
    m.box(box, (-1.9, 2.5, -2.0), (-1.7, 3.3, -0.4), STEEL_DARK)
    belt = m.bone("belt", b, pivot=(-1.6, 4.0, -1.0))
    for k in range(7):
        t = k / 6
        x, y = -1.6 - 0.75 * math.sin(math.pi * min(1.0, t * 1.15)), 2.7 + 3.1 * t
        m.lathe(belt, (x, y), [(-2.7, 0.06), (-2.2, 0.2), (-1.9, 0.24)], COPPER, 6, caps=(False, False))
        m.lathe(belt, (x, y), [(-1.9, 0.26), (0.5, 0.26)], BRASS, 6, caps=(False, True))
        m.lathe(belt, (x, y), [(-1.5, 0.31), (-1.1, 0.31)], STEEL_DARK, 6, caps=(True, True))
        m.lathe(belt, (x, y), [(-0.4, 0.31), (0.0, 0.31)], STEEL_DARK, 6, caps=(True, True))
    muzzle_flash(m, b, 0, 5.05, -28.8, 3.2)
    m.bone("sight", b, pivot=(0, 8.85, 4.9))
    hands(m, ((0.1, 0.4, 7.9), (18, -10, 0)), ((-0.1, 0.8, -11.7), (24, 14, 0)))
    return m


def heavy_machine_gun_animations():
    fire = Animation(0.15)
    flash_on(fire, 0.05)
    fire.bone("belt").tween("move", 0.0, 0.05, (0, 0, 0), (0.12, 0.5, 0), gi.ease_out, 1).move(0.07, (0, 0, 0))

    length = 4.0
    reload = reloading(length)
    tilt(reload, length, roll=-16, pitch=8)
    # A tampa abre para trás, a caixa e a fita saem, a nova entra, a fita se deita e a tampa bate.
    reload.bone("cover").tween("turn", 0.3, 0.6, (0, 0, 0), (62, 0, 0), gi.ease_out, 4).turn(3.05, (62, 0, 0)) \
        .tween("turn", 3.05, 3.25, (62, 0, 0), (0, 0, 0), gi.ease_in_out, 4)
    swap_part(reload, "ammo_box", (-1.5, -9.5, 0), 0.85, 1.3, 1.85, 2.4)
    swap_part(reload, "belt", (-1.5, -6.0, 0), 0.8, 1.15, 2.45, 2.9)
    bump(reload, (0.6, (0, -0.3, 0.3)), (2.38, (0, 0.6, 0)), (3.25, (0, -0.7, 0)))
    route(reload, "hand_left", (0.3, (1.2, 6.6, 9.0)), (0.6, (1.0, 8.6, 13.0)), (0.85, (-0.8, -1.4, 9.5)), (1.3, (-1.6, -11.0, 9.5)),
          (1.85, (-1.6, -11.0, 9.5)), (2.4, (-0.8, -1.4, 9.5)), (2.55, (-1.4, 3.0, 9.0)), (2.9, (-0.4, 6.0, 9.0)),
          (3.05, (1.0, 8.8, 12.5)), (3.25, (1.0, 6.4, 9.5)), (3.75, (0, 0, 0)))
    return {"idle": idle_hiding(), "fire": fire, "reload": reload}


# ---------------------------------------------------------------- canhão sólido

def build_solid_cannon():
    """PL-SC: carcaça branca blindada, núcleo de vibração entre três anéis que giram, célula de energia no berço."""
    m = base("solid_cannon", 5.0, 53, (0, 4, 4))
    b = "body"
    hull = [(-6.8, 3.2), (-6.8, 6.4), (-5.4, 7.7), (5.6, 7.7), (8.8, 6.6), (9.2, 5.4), (9.2, 3.6), (7.6, 2.3), (-5.6, 2.3)]
    m.prism(b, hull, -2.1, 2.1, ARMOR, bevel=0.6, rim=ARMOR, decals=[
        gk.fill(-6.6, 4.35, 9.0, 4.75, (214, 112, 30)), gk.line(-6.6, 5.2, 8.9, 5.2), gk.line(-2.6, 5.2, -3.6, 7.3), gk.line(4.0, 2.6, 4.0, 5.2),
        gk.vents(4.6, 8.4, 3.0, 0.72, 0.4, 0.3, rows=3, row_step=0.48, stagger=0.0), gk.hazard(-6.2, -3.9, 6.1, 6.6),
        gk.text("PL-SC", 0.6, 6.25, BOTH, (74, 80, 86), pixel=0.2), gk.text("04", 7.0, 6.0, BOTH, (128, 134, 138), pixel=0.2),
        gk.screws([(-6.0, 3.1), (-3.2, 2.9), (3.4, 2.9), (8.5, 5.7), (3.4, 7.1), (-2.2, 7.1)], 0.27),
        gk.recess(-1.1, -4.6, 1.1, -3.2, UP), gk.fill(-0.8, -4.4, 0.8, -3.4, (92, 238, 232), UP, glow=True)])
    # Painel de trás, com o mostrador e as luzes.
    m.loft(b, [(8.9, chamfered(1.7, 3.5, 6.2, 0.3, 0.3)), (9.9, chamfered(1.5, 3.7, 6.0, 0.3, 0.3))], GUNMETAL, edge=0.5, cap_decals=[
        gk.recess(-1.1, 4.7, 1.1, 5.7, BACK, (10, 26, 30)), gk.fill(-0.9, 4.95, 0.35, 5.15, (92, 238, 232), BACK, glow=True),
        gk.fill(-0.9, 5.3, 0.7, 5.5, (92, 238, 232), BACK, glow=True), gk.dots([(-0.8, 4.25), (0.0, 4.25)], 0.16, BACK, (92, 238, 232), 0, glow=True),
        gk.dots([(0.8, 4.25)], 0.16, BACK, (255, 120, 40), 0, glow=True)])
    # Quilha escura com os cabos.
    m.prism(b, [(-6.0, 2.4), (-5.4, 1.5), (6.6, 1.5), (7.4, 2.4)], -1.45, 1.45, BLACK, bevel=0.26, decals=[gk.ridges(-5, 6, 1.6, 2.2, 0.6)])
    for x in (-2.15, 2.15):
        m.prism(b, thick([(-6.6, 3.4), (-4.4, 2.7), (-1.0, 2.55), (1.6, 3.2), (2.6, 4.0)], 0.5), x - 0.24, x + 0.24, RUBBER, bevel=0.12)
    # Núcleo aceso, travessas e o emissor em boca de sino.
    m.lathe(b, (0, 5.0), [(-17.6, 0.62), (-6.4, 0.62)], CYAN, 10, caps=(False, False),
            decals=[gk.ridges(-18, -6, 0, 9, 1.1, "any", slant=0.5, dark=0.72, light=0)])
    for x, y in ((-1.62, 6.62), (1.62, 6.62), (-1.62, 3.38), (1.62, 3.38)):
        m.box(b, (x - 0.24, y - 0.24, -17.4), (x + 0.24, y + 0.24, -6.4), GUNMETAL, bevel=0.1)
    m.lathe(b, (0, 5.0), [(-7.6, 1.5), (-7.2, 2.3), (-6.6, 2.3)], GUNMETAL, 10, caps=(True, False), decals=[gk.ridges(-7.2, -6.6, 0, 9, 0.3, "any")])
    m.lathe(b, (0, 5.0), [(-20.2, 2.35), (-19.7, 2.5), (-18.6, 2.3), (-17.4, 1.95)], ARMOR, 12, caps=(False, True),
            decals=[gk.fill(-19.5, 0, -19.1, 9, (214, 112, 30), "any")])
    m.lathe(b, (0, 5.0), [(-20.2, 2.05), (-18.6, 1.0)], CYAN_DEEP, 12, caps=(False, False), inside=True)
    m.lathe(b, (0, 5.0), [(-18.65, 1.02), (-18.6, 1.02)], CYAN, 12, caps=(True, False),
            cap_decals=[gk.dots([(0, 5.0)], 0.5, FRONT, (236, 255, 254), 0, glow=True)])
    o, i = ngon(0, 5.0, 2.35, 12), ngon(0, 5.0, 2.05, 12)
    for k in range(12):
        j = (k + 1) % 12
        m.add(b, [[(*o[k], -20.2), (*o[j], -20.2), (*i[j], -20.2), (*i[k], -20.2)]], (0, 0, -1), ARMOR, (1, 0, 0), (0, 1, 0), edge=True)
    # Os três anéis que giram, cada um com um dente aceso.
    coils = m.bone("coils", b, pivot=(0, 5.0, -12.0))
    for z in (-9.4, -12.2, -15.0):
        m.tube(coils, (0, 5.0), z - 0.85, z + 0.0, 1.62, 1.05, ORANGE, 12, CYAN_DEEP,
               decals=[gk.line(z - 0.42, -9, z - 0.42, 19, "any"), gk.ridges(z - 0.7, z - 0.15, 4.4, 5.6, 0.3, BOTH)])
        m.box(coils, (-0.3, 6.35, z - 0.7), (0.3, 6.9, z - 0.15), CYAN, bevel=0.08)
    # Berço da célula.
    for z in (-0.6, 5.2):
        m.prism(b, [(z, 7.5), (z + 0.15, 9.9), (z + 0.85, 9.9), (z + 1.0, 7.5)], -1.3, -0.95, GUNMETAL, bevel=0.1)
        m.prism(b, [(z, 7.5), (z + 0.15, 9.9), (z + 0.85, 9.9), (z + 1.0, 7.5)], 0.95, 1.3, GUNMETAL, bevel=0.1)
    m.prism(b, [(-0.9, 9.75), (-0.5, 10.5), (6.0, 10.5), (6.4, 9.75)], -1.3, 1.3, ARMOR, bevel=0.3, decals=[
        gk.fill(-0.5, -9, 0.5, 9, (214, 112, 30), UP), gk.ridges(-0.2, 5.6, 9.9, 10.2, 0.5)])
    cell = m.bone("cell", b, pivot=(0, 8.65, 2.8))
    m.lathe(cell, (0, 8.65), [(0.6, 0.74), (5.0, 0.74)], CYAN, 10, caps=(False, False), decals=[gk.ridges(0.6, 5.0, 0, 19, 0.9, "any", dark=0.8, light=0)])
    for z in (-0.1, 4.8):
        m.lathe(cell, (0, 8.65), [(z, 0.7), (z + 0.15, 0.9), (z + 0.75, 0.9), (z + 0.9, 0.7)], GUNMETAL, 10,
                decals=[gk.ridges(z + 0.15, z + 0.75, 0, 19, 0.3, "any")])
    # Punho dianteiro, guarda-mato, gatilho e empunhadura.
    m.prism(b, [(-5.0, 1.7), (-5.3, 0.4), (-4.8, -1.7), (-3.2, -1.7), (-2.9, 0.4), (-3.1, 1.7)], -0.68, 0.68, POLYMER, bevel=0.28,
            decals=[gk.ridges(-6, -2, -1.4, 1.1, 0.5, along=1)])
    m.prism(b, thick([(1.6, 1.6), (1.6, 0.2), (2.1, -0.3), (4.8, -0.3), (5.4, 0.2)], 0.42), -0.32, 0.32, BLACK, bevel=0.1)
    trigger(m, b, 3.2, 1.6, ORANGE, 1.35)
    m.prism(b, [(4.9, 1.7), (4.8, 0.9), (5.3, 0.0), (5.2, -0.5), (5.8, -1.3), (6.3, -3.3), (8.6, -3.0), (8.2, -0.9), (7.6, 0.7),
                (7.3, 1.8)], -0.96, 0.96, POLYMER, bevel=0.34, decals=[gk.stipple(5.7, 8.2, -2.7, 0.8)])
    m.box(b, (-0.2, 7.7, -6.2), (0.2, 8.5, -5.8), BLACK)
    muzzle_flash(m, b, 0, 5.0, -20.2, 3.6)
    m.bone("sight", b, pivot=(0, 11.2, 6.0))
    m.box(b, (-0.16, 10.4, -0.4), (0.16, 11.15, -0.1), BLACK, decals=[gk.fill(-1, 10.9, 1, 12, (255, 92, 44), BACK, glow=True)])
    for x0, x1 in ((-0.6, -0.26), (0.26, 0.6)):
        m.box(b, (x0, 10.4, 5.4), (x1, 11.15, 5.8), BLACK)
    hands(m, ((0.1, -0.9, 6.9), (18, -10, 0)), ((-0.1, 0.0, -4.0), (24, 16, 0)))
    return m


def solid_cannon_animations():
    def spin(anim, length, turns):
        coils = anim.bone("coils")
        steps = max(4, int(turns * 8))
        for k in range(steps + 1):
            coils.turn(length * k / steps, (0, 0, -360.0 * turns * k / steps))

    idle = idle_hiding(extra=lambda a: spin(a, 2.0, 0.5))
    fire = Animation(0.5)
    flash_on(fire, 0.08)
    spin(fire, 0.5, 1.5)

    length = 2.5
    reload = reloading(length)
    tilt(reload, length, roll=-12, pitch=2)
    # A célula gasta sai pela traseira; a nova corre no berço, trava e as bobinas voltam a girar.
    swap_part(reload, "cell", (0, 0.4, 10.0), 0.35, 0.7, 1.15, 1.65)
    spin(reload, length, 0.75)
    bump(reload, (1.63, (0, -0.2, -0.6)))
    route(reload, "hand_left", (0.35, (-1.0, 9.6, 12.0)), (0.7, (-1.0, 10.0, 21.0)), (0.9, (-1.0, 4.0, 22.0)), (1.15, (-1.0, 10.0, 21.0)),
          (1.65, (-1.0, 9.6, 12.0)), (1.8, (-1.0, 9.6, 12.0)), (2.35, (0, 0, 0)))
    return {"idle": idle, "fire": fire, "reload": reload}


# ---------------------------------------------------------------- rifle antitanque

def build_anti_tank_rifle():
    """PL-AT: cano pesado com sulcos, freio de boca em seta, luneta oca (dá para olhar por dentro), coronha areia."""
    m = base("anti_tank_rifle", 5.0, 67, (0, 5, 6))
    b = "body"
    recv = chamfered(1.3, 3.8, 7.1, 0.4, 0.5)
    m.loft(b, [(-7.0, [(x * 0.92, 5.45 + (y - 5.45) * 0.9) for x, y in recv]), (-6.4, recv), (8.0, recv),
               (8.7, [(x * 0.88, 5.45 + (y - 5.45) * 0.84) for x, y in recv])], GUNMETAL, edge=0.75, decals=[
        gk.recess(-1.6, 5.4, 3.4, 6.5, EAST), gk.fill(-1.2, 5.6, 2.9, 6.3, (134, 140, 148), EAST), gk.line(0.9, 5.6, 0.9, 6.3, EAST),
        gk.line(-6.6, 4.85, 8.3, 4.85), gk.line(4.6, 4.85, 4.6, 6.9), gk.screws([(-5.8, 4.4), (-1.0, 4.4), (3.6, 4.4), (7.4, 4.4), (-5.6, 6.4)], 0.27),
        gk.text("PL-AT", -3.7, 5.9, EAST, STAMP, pixel=0.25), gk.text("PL-AT", -3.4, 5.9, WEST, STAMP, pixel=0.25),
        gk.text("14.5", 2.6, 5.9, WEST, STAMP, pixel=0.22), gk.fill(-6.2, 6.75, 8.0, 6.95, (160, 139, 103))])
    m.rail(b, -6.0, 7.2, 7.05, BLACK, width=0.62, pitch=0.8)
    barrel = m.bone("barrel", b, pivot=(0, 5.5, -6.5))
    m.lathe(barrel, (0, 5.5), [(-38.2, 0.7), (-14.0, 0.86), (-13.6, 1.18), (-6.8, 1.24)], STEEL_DARK, 12, caps=(False, False),
            decals=[gk.vents(-36.5, -15.0, 5.5, 5.6, 4.8, 0.26, BOTH, color=(48, 52, 58)),
                    gk.ridges(-13.4, -7.2, 0, 19, 0.7, "any"), gk.fill(-30.2, 0, -28.6, 19, (206, 170, 44), "any"),
                    gk.fill(-29.6, 0, -29.2, 19, (30, 30, 30), "any")])
    # Freio de boca em seta: duas câmaras abertas de cada lado.
    def brake(w, h):
        return [(w, 5.5 - h * 0.6), (w, 5.5 + h * 0.6), (w * 0.6, 5.5 + h), (-w * 0.6, 5.5 + h), (-w, 5.5 + h * 0.6), (-w, 5.5 - h * 0.6),
                (-w * 0.6, 5.5 - h), (w * 0.6, 5.5 - h)]
    m.loft(barrel, [(-43.6, brake(0.95, 1.0)), (-43.1, brake(1.35, 1.25)), (-41.6, brake(1.55, 1.3)), (-41.2, brake(1.2, 1.2)),
                    (-40.6, brake(1.75, 1.35)), (-39.0, brake(1.95, 1.4)), (-38.4, brake(1.15, 1.1)), (-37.6, brake(0.9, 0.95))],
           GUNMETAL, edge=0.55, caps=(False, True), decals=[gk.recess(-42.9, 4.75, -41.9, 6.25), gk.recess(-40.4, 4.75, -39.3, 6.25),
                                                           gk.recess(-0.45, -42.8, 0.45, -42.0, UP), gk.recess(-0.45, -40.3, 0.45, -39.4, UP)])
    m.lathe(barrel, (0, 5.5), [(-43.6, 0.45), (-42.4, 0.45)], BORE, 8, caps=(False, False), inside=True)
    m.lathe(barrel, (0, 5.5), [(-42.42, 0.45), (-42.4, 0.45)], BORE, 8, caps=(True, False))
    out, hole = gk.ccw(brake(0.95, 1.0)), ngon(0, 5.5, 0.45, 8)
    start = min(range(8), key=lambda k: math.dist(hole[k], out[0]))
    hole = hole[start:] + hole[:start]
    for k in range(8):
        j = (k + 1) % 8
        m.add(barrel, [[(*out[k], -43.6), (*out[j], -43.6), (*hole[j], -43.6), (*hole[k], -43.6)]], (0, 0, -1), GUNMETAL,
              (1, 0, 0), (0, 1, 0))
    # Bipé recolhido.
    m.box(barrel, (-1.25, 3.7, -17.0), (1.25, 4.8, -15.6), BLACK, bevel=0.2)
    for x in (-0.95, 0.95):
        m.prism(barrel, thick([(-16.4, 4.1), (-26.4, 3.9)], 0.46), x - 0.22, x + 0.22, STEEL_DARK, bevel=0.1,
                decals=[gk.ridges(-25.5, -21.5, 0, 9, 0.5)])
        m.prism(barrel, [(-26.2, 3.5), (-26.2, 4.35), (-27.6, 4.5), (-27.8, 3.2)], x - 0.36, x + 0.36, RUBBER, bevel=0.12)
    # Guarda-mão areia.
    fore = [(1.3, 4.5), (1.3, 5.4), (1.05, 5.8), (-1.05, 5.8), (-1.3, 5.4), (-1.3, 4.5), (-0.7, 3.6), (0.7, 3.6)]
    m.loft(b, [(-14.2, [(x * 0.88, 4.8 + (y - 4.8) * 0.88) for x, y in fore]), (-13.6, fore), (-6.8, fore)], TAN, edge=0.6,
           decals=[gk.vents(-13.2, -7.2, 4.95, 1.5, 1.0, 0.36), gk.line(-13.6, 4.45, -7.0, 4.45)])
    # Luneta oca: tubo, objetiva, ocular, torres, anéis e o retículo.
    c = (0, 9.7)
    m.tube(b, c, -5.4, 5.2, 0.88, 0.72, BLACK, 12, BORE)
    m.lathe(b, c, [(-9.6, 1.42), (-7.4, 1.42), (-5.6, 0.9), (-5.3, 0.88)], BLACK, 12, caps=(False, False),
            decals=[gk.ridges(-9.5, -8.9, 0, 19, 0.24, "any")])
    m.lathe(b, c, [(-9.6, 1.24), (-5.4, 0.72)], BORE, 12, caps=(False, False), inside=True)
    m.lathe(b, c, [(5.1, 0.88), (5.7, 1.16), (8.4, 1.16)], BLACK, 12, caps=(False, False), decals=[gk.ridges(7.2, 8.2, 0, 19, 0.24, "any")])
    m.lathe(b, c, [(5.1, 0.72), (8.4, 1.02)], BORE, 12, caps=(False, False), inside=True)
    for z, ro, ri, sign in ((-9.6, 1.42, 1.24, -1), (8.4, 1.16, 1.02, 1)):
        o, i = ngon(*c, ro, 12), ngon(*c, ri, 12)
        for k in range(12):
            j = (k + 1) % 12
            m.add(b, [[(*o[k], z), (*o[j], z), (*i[j], z), (*i[k], z)]], (0, 0, sign), BLACK, (1, 0, 0), (0, 1, 0), edge=True)
    for half, vertical in ((0.72, False), (0.72, True)):
        u, v = ((0.018, 0, 0), (0, half, 0)) if vertical else ((half, 0, 0), (0, 0.018, 0))
        m.card(b, (0, 9.7, 5.0), u, v, Mat((20, 20, 22), grain=0, wear=0, blotch=0, gloss=0))
    m.card(b, (0, 9.7, 5.02), (0.045, 0, 0), (0, 0.045, 0), RED_DOT)
    m.lathe(b, (0, -0.4), [(10.4, 0.5), (11.35, 0.5), (11.45, 0.42)], GUNMETAL, 10, axis="y", decals=[gk.ridges(-2, 2, 10.6, 11.2, 0.22, "any")])
    m.box(b, (0.8, 9.25, -0.85), (1.65, 10.15, 0.05), GUNMETAL, bevel=0.16)
    for z in (-3.9, 2.7):
        m.loft(b, [(z, chamfered(0.98, 7.5, 10.75, 0.5, 0.1)), (z + 0.12, chamfered(1.04, 7.5, 10.8, 0.5, 0.1)),
                   (z + 0.9, chamfered(1.04, 7.5, 10.8, 0.5, 0.1)), (z + 1.0, chamfered(0.98, 7.5, 10.75, 0.5, 0.1))], GUNMETAL,
               caps=(False, False), edge=0.4, decals=[gk.screws([(z + 0.5, 8.1), (z + 0.5, 10.2)], 0.2)])
    # Ferrolho de alavanca.
    bolt = m.bone("bolt", b, pivot=(1.3, 6.1, 4.4))
    m.prism(bolt, [(4.0, 5.75), (4.0, 6.35), (4.7, 6.35), (4.7, 5.75)], 1.2, 2.7, STEEL, bevel=0.14)
    m.prism(bolt, [(3.75, 5.5), (3.75, 6.6), (4.95, 6.6), (4.95, 5.5)], 2.5, 3.5, POLYMER, bevel=0.3)
    m.lathe(bolt, (0.62, 6.1), [(-1.0, 0.42), (3.6, 0.42)], STEEL, 8)
    # Carregador, com a ponta do projétil de cima.
    mag = m.bone("magazine", b, pivot=(0, 2.0, -1.0))
    m.prism(mag, [(-3.8, 3.9), (-3.6, -0.3), (-3.2, -0.7), (1.0, -0.3), (1.6, 3.9)], -1.02, 1.02, GUNMETAL, bevel=0.2,
            decals=[gk.fill(-4, 3.0, 2, 3.4, (206, 170, 44)), gk.ridges(-3.2, 1.0, 0.2, 2.5, 0.7), gk.text("5", 0.4, 1.4, BOTH, STAMP, pixel=0.25)])
    m.lathe(mag, (0, 4.1), [(-3.5, 0.08), (-2.2, 0.42), (-1.9, 0.46)], Mat((36, 37, 40)), 8, caps=(False, False))
    m.lathe(mag, (0, 4.1), [(-1.9, 0.5), (1.2, 0.56)], BRASS, 8, caps=(False, True))
    # Guarda-mato, gatilho e empunhadura.
    m.prism(b, thick([(2.4, 3.9), (2.4, 2.2), (2.9, 1.7), (5.6, 1.7), (6.2, 2.2)], 0.42), -0.32, 0.32, BLACK, bevel=0.1)
    trigger(m, b, 4.0, 3.85, STEEL, 1.35)
    m.prism(b, [(5.7, 3.9), (5.6, 2.9), (6.1, 2.0), (6.0, 1.5), (6.6, 0.7), (7.2, -1.4), (9.6, -1.1), (9.2, 1.0), (8.6, 2.8),
                (8.3, 3.9)], -0.98, 0.98, POLYMER, bevel=0.34, decals=[gk.stipple(6.5, 9.1, -0.8, 2.6)])
    # Coronha areia vazada, com o apoio de rosto, a soleira e o monopé.
    m.prism(b, [(8.4, 4.4), (8.4, 6.9), (10.0, 7.2), (18.6, 7.2), (18.6, 5.3), (11.0, 5.0)], -1.08, 1.08, TAN, bevel=0.34,
            decals=[gk.line(9.2, 6.2, 18.2, 6.2), gk.screws([(9.6, 5.6), (17.6, 6.7)], 0.27), gk.text("PL", 13.0, 5.6, BOTH, (106, 90, 62), pixel=0.2)])
    m.prism(b, [(10.8, 7.1), (11.4, 8.1), (16.2, 8.1), (16.8, 7.1)], -0.86, 0.86, POLYMER, bevel=0.3, decals=[gk.dots([(12.4, 7.5), (15.2, 7.5)], 0.2)])
    m.prism(b, thick([(18.4, 1.7), (13.6, 2.4), (9.6, 4.6)], 0.9), -0.7, 0.7, TAN, bevel=0.26)
    m.prism(b, [(18.4, 0.9), (18.4, 7.6), (19.5, 7.4), (20.0, 4.6), (19.5, 0.9)], -1.24, 1.24, RUBBER, bevel=0.3,
            decals=[gk.ridges(-1.3, 1.3, 1.0, 7.4, 0.6, side=BACK, along=1)])
    m.lathe(b, (0, 16.4), [(-0.9, 0.42), (-0.6, 0.42), (-0.55, 0.24), (1.9, 0.24)], STEEL_DARK, 8, axis="y")
    muzzle_flash(m, "barrel", 0, 5.5, -43.6, 5.0)
    m.bone("sight", b, pivot=(0, 9.7, 5.4))
    hands(m, ((0.1, 1.2, 7.6), (18, -10, 0)), ((-0.1, 3.9, -10.6), (24, 14, 0)))
    return m


def anti_tank_rifle_animations():
    fire = Animation(0.8)
    flash_on(fire, 0.08)
    cycle(fire, "barrel", (0, 0, 2.4), 0.04, 0.28)

    length = 3.0
    reload = reloading(length)
    tilt(reload, length, roll=-14, pitch=8)
    # A alavanca sobe e recua, o carregador sai e o novo entra, a alavanca volta e desce.
    reload.bone("bolt").tween("turn", 0.15, 0.32, (0, 0, 0), (0, 0, 62), gi.ease_out, 3) \
        .move(0.0, (0, 0, 0)).move(0.32, (0, 0, 0)) \
        .tween("move", 0.32, 0.5, (0, 0, 0), (0, 0, 3.0), gi.ease_out, 3).move(2.25, (0, 0, 3.0)) \
        .tween("move", 2.25, 2.42, (0, 0, 3.0), (0, 0, 0), gi.ease_in_out, 3).turn(2.42, (0, 0, 62)) \
        .tween("turn", 2.42, 2.56, (0, 0, 62), (0, 0, 0), gi.ease_out, 3)
    swap_part(reload, "magazine", (0, -8.0, 0.6), 0.75, 1.1, 1.5, 1.95)
    bump(reload, (0.5, (0, 0, 0.5)), (1.93, (0, 0.6, 0)), (2.42, (0, 0, -0.6)))
    route(reload, "hand_left", (0.7, (0.1, -3.4, 9.8)), (1.1, (0.1, -12.0, 10.4)), (1.5, (0.1, -12.0, 10.4)), (1.95, (0.1, -3.4, 9.8)),
          (2.1, (0.1, -3.4, 9.8)), (2.75, (0, 0, 0)))
    return {"idle": idle_hiding(), "fire": fire, "reload": reload}
