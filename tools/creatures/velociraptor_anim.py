"""Animações do Velociraptor autoral, calculadas quadro a quadro.

As pernas são resolvidas por cinemática inversa: o que se descreve é o caminho do pé e o do quadril, e os ângulos saem
da conta. Assim o pé apoiado fica no chão. Os tempos dos golpes batem com os do bloco `combat` da espécie
(tools/set_combat.py): preparo, golpe e recuperação.
"""
import math

import numpy as np

from velociraptor import HIP, HIP_HEIGHT, METATARSUS, REST, SHIN, SOLE, THIGH

TICK = 1 / 20


def wave(t, phase=0.0):
    return math.sin(2 * math.pi * (t + phase))


def ease(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def track(t, *keys):
    """Valor em `t` de uma lista de (tempo, valor), com entrada e saída suaves."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (t0, a), (t1, b) in zip(keys, keys[1:]):
        if t <= t1:
            return a + (b - a) * ease((t - t0) / (t1 - t0))
    return keys[-1][1]


def add(pose, bone, rot=(0, 0, 0), pos=(0, 0, 0)):
    entry = pose.setdefault(bone, {"rot": (0, 0, 0), "pos": (0, 0, 0)})
    entry["rot"] = tuple(a + b for a, b in zip(entry["rot"], rot))
    entry["pos"] = tuple(a + b for a, b in zip(entry["pos"], pos))


def leg(pose, side, foot_y, foot_z, foot_pitch=0.0, shank=14.0):
    """Põe a sola em (foot_y, foot_z): altura do chão e avanço em relação ao repouso (negativo = à frente)."""
    body = pose.get("body", {"rot": (0, 0, 0), "pos": (0, 0, 0)})
    lean = body["rot"][0]
    # O osso do corpo gira em torno do próprio quadril, então o quadril só se desloca com a posição.
    hip_y, hip_z = HIP_HEIGHT + body["pos"][1], HIP[2] + body["pos"][2]
    rest_z = HIP[2] - sum(length * math.sin(math.radians(a)) for length, a in zip((THIGH, SHIN, METATARSUS), REST))
    toe_y, toe_z = SOLE + foot_y, rest_z + foot_z
    angle = math.radians(shank)
    ankle_y, ankle_z = toe_y + METATARSUS * math.cos(angle), toe_z + METATARSUS * math.sin(angle)
    dy, dz = hip_y - ankle_y, hip_z - ankle_z
    reach = min(THIGH + SHIN - 0.05, max(abs(SHIN - THIGH) + 0.05, math.hypot(dy, dz)))
    line = math.atan2(dz, dy)
    at_hip = math.acos((THIGH ** 2 + reach ** 2 - SHIN ** 2) / (2 * THIGH * reach))
    thigh = line + at_hip
    knee_y, knee_z = hip_y - THIGH * math.cos(thigh), hip_z - THIGH * math.sin(thigh)
    shin = math.atan2(knee_z - ankle_z, knee_y - ankle_y)
    thigh, shin = math.degrees(thigh), math.degrees(shin)
    add(pose, f"thigh_{side}", (thigh - REST[0] - lean, 0, 0))
    add(pose, f"shin_{side}", (shin - thigh - (REST[1] - REST[0]), 0, 0))
    add(pose, f"metatarsus_{side}", (shank - shin - (REST[2] - REST[1]), 0, 0))
    add(pose, f"foot_{side}", (-shank + foot_pitch + REST[2], 0, 0))


def stand(pose, spread=0.0):
    for side, offset in (("r", spread), ("l", -spread)):
        leg(pose, side, 0, offset)


def tail(pose, pitch=0.0, yaw=0.0, curl=0.0):
    for i in range(1, 7):
        weight = 0.5 + i * 0.16
        add(pose, f"tail{i}", (pitch / 6 + curl * weight / 6, yaw / 6 * weight, 0))


def neck(pose, pitch, level=1.0, yaw=0.0):
    """Ergue (positivo) ou abaixa o pescoço; `level` desconta o giro no crânio para o olhar ficar no lugar."""
    add(pose, "neck1", (pitch * 0.55, yaw * 0.4, 0))
    add(pose, "neck2", (pitch * 0.45, yaw * 0.4, 0))
    add(pose, "skull", (-pitch * level, yaw * 0.2, 0))


def frames(length, function, count):
    return [(length * i / count, function(i / count)) for i in range(count + 1)]


# ---- Ciclos ----

def idle(t):
    pose = {}
    breath = wave(t * 2)
    add(pose, "body", (0.5 * wave(t), 0, 0.6 * wave(t)), (0.35 * wave(t), 0.35 * breath - 0.4, 0))
    add(pose, "torso", (0.9 * breath, 1.2 * wave(t, 0.1), 0))
    neck(pose, 3.0 * wave(t, 0.2) + 1.5 * breath, yaw=7 * wave(t, 0.05))
    # De tempos em tempos vira a cabeça de estalo, como ave.
    snap = track(t, (0.52, 0), (0.55, 1), (0.72, 1), (0.76, 0))
    add(pose, "skull", (3 * snap, 0, 13 * snap))
    add(pose, "jaw", (-3 - 2 * breath, 0, 0))
    tail(pose, 2 * breath, 13 * wave(t, 0.25))
    for side, sign in (("r", 1), ("l", -1)):
        add(pose, f"arm_{side}", (3 * breath, 0, 0))
        add(pose, f"hand_{side}", (5 * wave(t * 2, 0.15 * sign), 0, 0))
        tap = track((t * 3 + (0.0 if sign > 0 else 0.5)) % 1.0, (0.0, 0), (0.06, 1), (0.13, 0), (0.2, 1), (0.28, 0))
        add(pose, f"sickle_{side}", (-26 * tap * (0.35 < t < 0.95), 0, 0))
    stand(pose, 1.6)
    return pose


def gait(stride, lift, duty, bounce, lean, sway, arms, head):
    """Ciclo de passada: `duty` é a fração do ciclo com o pé no chão."""
    def pose_at(t):
        pose = {}
        add(pose, "body", (lean + 1.2 * wave(t * 2, 0.1), 3.0 * sway * wave(t), 1.6 * sway * wave(t, 0.25)),
            (0.6 * sway * wave(t, 0.25), bounce * wave(t * 2, 0.32) - bounce * 0.9, 0))
        add(pose, "torso", (-lean * 0.35 + 1.0 * wave(t * 2, 0.35), -4.0 * sway * wave(t), 0))
        # A cabeça vai e volta contra o passo, como a de galinha, e se mantém nivelada.
        neck(pose, head + 5.0 * wave(t * 2, 0.45), yaw=1.5 * wave(t))
        add(pose, "skull", (-lean * 0.65, 0, 0))
        add(pose, "jaw", (-4, 0, 0))
        tail(pose, -lean * 0.8 + 4 * wave(t * 2, 0.5), 15 * sway * wave(t, 0.55))
        for side, shift in (("r", 0.0), ("l", 0.5)):
            phase = (t + shift) % 1.0
            if phase < duty:
                k = phase / duty
                y, z = 0.0, -stride / 2 + stride * k
                shank = 6 + 44 * ease((k - 0.45) / 0.55) + 6 * (1 - ease(k * 3))
                heel = -34 * ease((k - 0.62) / 0.38)
                y += 3.0 * ease((k - 0.62) / 0.38) ** 2
            else:
                k = (phase - duty) / (1 - duty)
                z = stride / 2 - stride * ease(k)
                y = 3.0 * (1 - ease(k * 2)) + lift * math.sin(math.pi * k) ** 0.9
                shank = 50 - 44 * ease(k) + 26 * math.sin(math.pi * min(1, k * 1.25)) * (k < 0.8)
                heel = -34 - 26 * math.sin(math.pi * k) + 34 * ease(k)
                if k > 0.6:
                    heel += 14 * math.sin(math.pi * (k - 0.6) / 0.4)
            leg(pose, side, y, z, heel, shank)
            add(pose, f"arm_{side}", (arms * wave(t + shift, 0.1) - arms * 0.6, 0, 0))
            add(pose, f"forearm_{side}", (arms * 0.6, 0, 0))
        return pose
    return pose_at


# ---- Golpes: preparo, golpe e recuperação, em ticks ----

def bite(t):
    """8 de preparo, 2 de golpe, 9 de recuperação."""
    pose = {}
    k = t * 19
    back = track(k, (0, 0), (6, 1), (8, 0.9), (9.5, 0))
    thrust = track(k, (7, 0), (9.5, 1), (12, 0.8), (19, 0))
    add(pose, "body", (4 * back - 7 * thrust, 0, 0), (0, -2.2 * back - 1.4 * thrust, 3.0 * back - 4.6 * thrust))
    add(pose, "torso", (6 * back - 9 * thrust, 0, 0))
    neck(pose, 26 * back - 44 * thrust, 0.9)
    shake = thrust * wave((k - 10) / 4) * (k > 10)
    add(pose, "skull", (8 * back - 4 * thrust, 5 * shake, 14 * shake))
    add(pose, "jaw", (track(k, (0, 0), (5, -16), (8, -40), (9.6, -2), (19, 0)), 0, 0))
    tail(pose, -10 * back + 14 * thrust, 8 * shake)
    for side, sign in (("r", 1), ("l", -1)):
        add(pose, f"arm_{side}", (-22 * back + 30 * thrust, 0, sign * 8 * thrust))
        add(pose, f"hand_{side}", (24 * thrust, 0, 0))
    leg(pose, "r", 0, -3.5 * thrust)
    leg(pose, "l", 0, 2.5 * thrust, -10 * thrust, 14 + 14 * thrust)
    return pose


def lunge(t):
    """13 agachada, 12 no ar, 14 de recuperação."""
    pose = {}
    k = t * 39
    crouch = track(k, (0, 0), (5, 0.75), (11, 1), (14, 0))
    air = track(k, (12, 0), (15, 1), (23, 1), (26, 0))
    land = track(k, (23, 0), (26, 1), (30, 0.7), (39, 0))
    quiver = 0.5 * wave(k / 3) * crouch * (5 < k < 12)
    add(pose, "body", (-6 * crouch + 26 * air - 9 * land, 0, quiver),
        (quiver * 0.4, -9.5 * crouch + 2.0 * air - 6.5 * land, 3.6 * crouch - 1.0 * land))
    add(pose, "torso", (5 * crouch - 4 * air - 5 * land, 0, 0))
    neck(pose, -34 * crouch + 8 * air - 24 * land, 0.75)
    add(pose, "skull", (-14 * air, 0, 0))
    add(pose, "jaw", (track(k, (0, 0), (9, -10), (13, -46), (22, -44), (26, -8), (39, 0)), 0, 0))
    tail(pose, -8 * crouch - 26 * air + 14 * land, 10 * wave(k / 13) * crouch)
    for side, sign in (("r", 1), ("l", -1)):
        add(pose, f"arm_{side}", (-26 * crouch + 74 * air + 12 * land, 0, sign * (4 * crouch + 20 * air)))
        add(pose, f"forearm_{side}", (-42 * air, 0, 0))
        add(pose, f"hand_{side}", (30 * crouch + 34 * air, 0, 0))
        for finger in (1, 2, 3):
            add(pose, f"finger{finger}_{side}", (12 * air, 0, sign * (finger - 2) * 10 * air))
        add(pose, f"sickle_{side}", (34 * air - 10 * crouch, 0, 0))
        # No ar os dois pés vêm à frente, garras abertas; fora dele, estão no chão.
        reach = 0.0 if side == "r" else 1.0
        leg(pose, side, air * (15 + 3 * reach), -air * (17 - 4 * reach) + (2.4 * sign) * (crouch + land),
            air * 38, 14 + 16 * crouch - 34 * air + 10 * land)
    return pose


def stagger(t):
    pose = {}
    hit = track(t, (0, 0), (0.12, 1), (0.45, 0.55), (1, 0))
    add(pose, "body", (9 * hit, 6 * hit, 9 * hit), (1.6 * hit, -3.4 * hit, 5.0 * hit))
    add(pose, "torso", (7 * hit, 12 * hit, 0))
    neck(pose, 18 * hit, 0.3, 26 * hit)
    add(pose, "skull", (14 * hit, 0, 20 * hit))
    add(pose, "jaw", (-30 * hit, 0, 0))
    tail(pose, -8 * hit, -40 * hit)
    for side, sign in (("r", 1), ("l", -1)):
        add(pose, f"arm_{side}", (24 * hit, 0, sign * 16 * hit))
    leg(pose, "r", 2.5 * math.sin(math.pi * min(1, t * 3)), 7 * hit, 0, 14 + 10 * hit)
    leg(pose, "l", 0, -1.5 * hit)
    return pose


def roar(t):
    pose = {}
    draw = track(t, (0, 0), (0.18, 1), (0.30, 0))
    call = track(t, (0.18, 0), (0.32, 1), (0.74, 1), (1, 0))
    tremble = wave(t * 13) * call
    add(pose, "body", (-3 * draw + 7 * call, 0, 0.4 * tremble), (0, -2.6 * draw - 1.4 * call, 1.5 * draw - 2.0 * call))
    add(pose, "torso", (4 * draw + 5 * call, 0, 0))
    neck(pose, 14 * draw - 12 * call, 0.6)
    add(pose, "skull", (20 * call + 0.9 * tremble, 1.6 * tremble, 0))
    add(pose, "jaw", (-8 * draw - 44 * call + 1.5 * tremble, 0, 0))
    tail(pose, -12 * call, 9 * wave(t * 2) * call)
    for side, sign in (("r", 1), ("l", -1)):
        add(pose, f"arm_{side}", (-10 * draw + 24 * call, 0, sign * 22 * call))
        add(pose, f"hand_{side}", (18 * call, 0, 0))
    stand(pose, 3.0 * max(draw, call))
    return pose


def eat(t):
    pose = {}
    down = track(t, (0, 0), (0.2, 1), (0.8, 1), (1, 0))
    tug = down * wave(t * 5) * (0.2 < t < 0.8)
    add(pose, "body", (-15 * down, 0, 0), (0, -6.0 * down, 2.5 * down))
    add(pose, "torso", (-13 * down + 2.0 * tug, 0, 0))
    add(pose, "neck1", (-46 * down + 5 * tug, 0, 0))
    add(pose, "neck2", (-20 * down, 5 * tug, 0))
    add(pose, "skull", (34 * down - 7 * tug, 0, 11 * tug))
    add(pose, "jaw", (-18 * down + 14 * down * wave(t * 5, 0.25), 0, 0))
    tail(pose, 14 * down, 6 * tug)
    stand(pose, 2.0 * down)
    return pose


# ---- Caída ----

def downed(breath=0.0, twitch=0.0):
    """Deitada sobre o lado direito, pernas soltas."""
    pose = {}
    add(pose, "root", (0, 0, -86), (0, 7.4, 0))
    add(pose, "body", (0, 0, 0), (0, -HIP_HEIGHT * 0.42, 0))
    add(pose, "torso", (-6 + 1.4 * breath, 0, 0))
    add(pose, "neck1", (-20, -7, 0))
    add(pose, "neck2", (-10, -5, 0))
    add(pose, "skull", (16, -3, 0))
    add(pose, "jaw", (-11 - 1.5 * breath, 0, 0))
    for i in range(1, 7):
        add(pose, f"tail{i}", (-3 + twitch * 3, 1.6 if i < 4 else 0.4, 0))
    for side, fold in (("r", 0), ("l", 1)):
        add(pose, f"thigh_{side}", (-4 + 18 * fold + 9 * twitch * fold, 0, -6 * fold))
        add(pose, f"shin_{side}", (10 - 20 * fold - 14 * twitch * fold, 0, 0))
        add(pose, f"metatarsus_{side}", (8, 0, 0))
        add(pose, f"foot_{side}", (-26, 0, 0))
        add(pose, f"arm_{side}", (10 * fold + 5 * twitch, 0, 0))
    return pose


def sleep(t):
    return downed(wave(t * 2), track(t, (0.60, 0), (0.64, 1), (0.70, 0)))


def struggle(t):
    """O repelão contra a rede: o corpo se contorce e as pernas escoiceiam."""
    pose = downed()
    force = math.sin(math.pi * t) ** 0.7
    kick = force * wave(t * 3)
    add(pose, "root", (0, 0, 9 * kick), (0, 1.8 * force, 0))
    add(pose, "torso", (12 * kick, 10 * force, 0))
    add(pose, "neck1", (22 * force, 20 * kick, 0))
    add(pose, "neck2", (14 * force, 12 * kick, 0))
    add(pose, "jaw", (-32 * force, 0, 0))
    for i in range(1, 7):
        add(pose, f"tail{i}", (0, 7 * kick, 0))
    for side, shift in (("r", 0.0), ("l", 0.5)):
        swing = force * wave(t * 3, shift)
        add(pose, f"thigh_{side}", (34 * swing, 0, 0))
        add(pose, f"shin_{side}", (-30 * swing, 0, 0))
        add(pose, f"arm_{side}", (24 * swing, 0, 0))
    return pose


def clips():
    walk = gait(stride=21, lift=6.5, duty=0.60, bounce=0.8, lean=0, sway=1.0, arms=7, head=0)
    run = gait(stride=34, lift=11, duty=0.42, bounce=2.0, lean=-7, sway=0.55, arms=-10, head=-14)
    swift = lambda function, length, count: {"length": length, "loop": False, "frames": frames(length, function, count)}
    cycle = lambda function, length, count: {"length": length, "loop": True, "frames": frames(length, function, count)}
    return {
        "idle": cycle(idle, 6.0, 60),
        "walk": cycle(walk, 0.95, 24),
        "run": cycle(run, 0.52, 20),
        "bite": swift(bite, 19 * TICK, 19),
        "attack": swift(bite, 19 * TICK, 19),
        "lunge": swift(lunge, 39 * TICK, 39),
        "stagger": swift(stagger, 0.8, 16),
        "roar": swift(roar, 1.9, 38),
        "speak": swift(roar, 1.9, 38),
        "call": swift(roar, 1.9, 38),
        "eat": swift(eat, 2.4, 40),
        "sleep": cycle(sleep, 5.0, 50),
        "struggle": swift(struggle, 0.7, 14),
    }
