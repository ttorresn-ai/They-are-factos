#!/usr/bin/env python3
"""Edificios militares avanzados (steampunk). Uso desde tools/: python3 avanzado.py DIR_NBT [VISTA_PNG_DIR]"""
import math
import os
import sys

from estructuras import S, door, bed, render, solid
from cuadricula import infectar

H = {"hanging": "true", "waterlogged": "false"}
UP = {"facing": "up", "waterlogged": "false"}
BRICK, DARK, TRIM = "bricks", "deepslate_bricks", "polished_deepslate"
COPPER, OLD, BRASS = "waxed_cut_copper", "waxed_oxidized_cut_copper", "waxed_copper_block"


def base(size, h):
    s = S(size, h, size)
    s.fill(0, 0, 0, size - 1, 0, size - 1, "smooth_stone")
    for i in range(size):  # borde de adoquín y avenida de entrada
        for x, z in ((i, 0), (0, i), (size - 1, i), (i, size - 1)):
            s.set(x, 0, z, TRIM)
    s.fill(size // 2 - 2, 0, size - 4, size // 2 + 1, 0, size - 1, "polished_andesite")
    return s


def hang(s, x, y, z, chain=0):
    for i in range(chain):
        s.set(x, y - i, z, "chain", axis="y", waterlogged="false")
    s.set(x, y - chain, z, "lantern", **H)


def room(s, x1, z1, x2, z2, y, h=4, wall=BRICK, floor="spruce_planks", front=True):
    """Sala con zócalo, pilares, ventanas enrejadas, cornisa de cobre y puerta al sur."""
    s.fill(x1, y, z1, x2, y, z2, floor)
    for yy in range(y + 1, y + h + 1):
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if x not in (x1, x2) and z not in (z1, z2):
                    continue
                post = (x in (x1, x2) and z in (z1, z2)) or (z in (z1, z2) and (x - x1) % 4 == 0) \
                    or (x in (x1, x2) and (z - z1) % 4 == 0)
                if post:
                    s.set(x, yy, z, TRIM)
                elif yy == y + h:
                    s.set(x, yy, z, COPPER)
                elif yy == y + 1:
                    s.set(x, yy, z, DARK)
                else:
                    s.set(x, yy, z, "iron_bars" if yy <= y + 3 and (x + z) % 4 == 2 else wall)
    s.fill(x1, y + h + 1, z1, x2, y + h + 1, z2, "dark_oak_planks")
    for x in range(x1, x2 + 1):
        s.set(x, y + h + 1, z1, OLD)
        s.set(x, y + h + 1, z2, OLD)
    for z in range(z1, z2 + 1):
        s.set(x1, y + h + 1, z, OLD)
        s.set(x2, y + h + 1, z, OLD)
    for x in range(x1 + 3, x2 - 1, 5):
        for z in range(z1 + 3, z2 - 1, 5):
            hang(s, x, y + h, z)
    if front and y == 0:
        cx = (x1 + x2) // 2
        s.fill(cx - 2, 1, z2, cx + 2, 3, z2, TRIM)
        door(s, cx, z2)
        for dz, side in ((1, "south"), (-1, "north")):
            s.set(cx + 1, 2, z2 + dz, "stone_button", face="wall", facing=side, powered="false")
        hang(s, cx - 2, 3, z2 + 1)
        hang(s, cx + 2, 3, z2 + 1)


def ladder(s, x, z, y1, y2):
    """Escala apoyada en un pilar al oeste; atraviesa los suelos."""
    for y in range(y1, y2 + 1):
        s.set(x - 1, y, z, TRIM)
        s.set(x, y, z, "ladder", facing="east", waterlogged="false")


def stack(s, x, z, y1, y2):
    """Chimenea de cobre con anillos y boca humeante."""
    for y in range(y1, y2 + 1):
        s.set(x, y, z, OLD if (y - y1) % 4 == 3 else BRICK)
    s.set(x, y2 + 1, z, "campfire", facing="north", lit="true", signal_fire="true", waterlogged="false")


def pipe(s, x, z, y1, y2):
    for y in range(y1, y2 + 1):
        s.set(x, y, z, "lightning_rod", facing="up", powered="false", waterlogged="false")


def workshop(s, x, z, level):
    """Rincón de armero contra el muro norte."""
    items = [("smithing_table", {}), ("anvil", {"facing": "east"}), ("barrel", {"facing": "up", "open": "false"}),
             ("blast_furnace", {"facing": "south", "lit": "false"}), ("crafting_table", {}),
             ("barrel", {"facing": "south", "open": "false"})]
    for i, (n, p) in enumerate(items[:2 + level * 2 - (level == 3)]):
        s.set(x + i, 1, z, n, **p)


def control(s, x, z):
    """Mesa de mando: mapas, atril y banco."""
    s.set(x, 1, z, "cartography_table")
    s.set(x + 1, 1, z, "lectern", facing="south", has_book="false", powered="false")
    s.set(x + 2, 1, z, "cartography_table")
    s.set(x + 1, 1, z + 2, "dark_oak_stairs", facing="south", half="bottom", shape="straight", waterlogged="false")


def nido(level):
    s = base(15, 16)
    room(s, 3, 2, 11, 10, 0)
    workshop(s, 4, 3, level)
    bed(s, 10, 3, "green")
    ladder(s, 5, 8, 1, 6)
    for x in range(3, 12):  # sacos en la azotea y en la calle
        for z in (2, 10):
            if x % 4 != 1 or level > 1:
                s.set(x, 6, z, "sandstone_wall", up="true", north="none", south="none", east="low", west="low",
                      waterlogged="false")
    for x in (3, 11):
        for z in range(3, 10):
            s.set(x, 6, z, "sandstone_slab", type="bottom", waterlogged="false")
    s.fill(6, 6, 5, 8, 6 + level // 2, 7, TRIM)
    top = 7 + level // 2
    s.set(7, top, 6, BRASS)
    s.set(7, top + 1, 6, "dispenser", facing="south", triggered="false")
    for dz in (1, 2):
        s.set(7, top + 1, 6 + dz, "iron_bars")
    for x in (2, 3, 4, 10, 11, 12):
        s.set(x, 1, 12, "sandstone_slab", type="top" if level > 2 else "bottom", waterlogged="false")
    if level > 1:
        stack(s, 12, 3, 1, 6 + level)
    return s


def silo(level):
    s = base(30, 30)
    cx, cz = 20, 11
    for y in range(0, 11 + level):  # brocal blindado del silo
        for x in range(cx - 6, cx + 7):
            for z in range(cz - 6, cz + 7):
                r = math.hypot(x - cx, z - cz)
                if 4.5 < r <= 5.6:
                    s.set(x, y, z, OLD if y % 4 == 3 else (DARK if y else TRIM))
                elif r <= 4.5 and y == 0:
                    s.set(x, y, z, "magma_block" if r < 2 else "iron_block")
    s.fill(cx - 1, 1, cz + 5, cx, 3, cz + 6, "air")  # acceso de mantenimiento
    body = 9 + level
    for y in range(1, body):  # el misil
        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            s.set(cx + dx, y, cz + dz, "red_concrete" if y in (body - 2, 3) else "iron_block")
    for y, n in ((body, "iron_block"), (body + 1, "red_concrete"), (body + 2, "red_concrete")):
        s.set(cx, y, cz, n)
    pipe(s, cx, cz, body + 3, body + 3)
    for dx, dz in ((2, 0), (-2, 0), (0, -2)):
        s.fill(cx + dx, 1, cz + dz, cx + dx, 2, cz + dz, "iron_block")
    for y in (5, 9):  # brazos de sujeción
        for dx in (2, 3, 4):
            s.set(cx + dx, y, cz, "iron_bars")
            s.set(cx - dx, y, cz, "iron_bars")
    room(s, 2, 12, 12, 25, 0)  # búnker de lanzamiento
    control(s, 5, 14)
    workshop(s, 3, 13, 1)
    for z in (17, 19, 21)[:level]:
        bed(s, 3, z, "red")
    for z in range(16, 22, 2):
        s.set(11, 1, z, "barrel", facing="west", open="false")
        s.set(11, 2, z, "redstone_lamp", lit="true")
    s.set(10, 1, 13, "bell", attachment="floor", facing="south", powered="false")
    for x, z in ((27, 3), (27, 20))[:max(1, level - 1)]:
        stack(s, x, z, 1, 12 + level)
    for x in range(15, 26, 2):  # depósito de cabezas de guerra
        s.set(x, 1, 22, "barrel", facing="up", open="false")
        s.set(x, 1, 23, "tnt", unstable="false") if level > 1 and x % 4 == 3 else None
    return s


def dirigible(level):
    s = base(30, 40)
    room(s, 4, 3, 17, 14, 0, h=5)  # hangar y taller
    control(s, 6, 5)
    workshop(s, 11, 4, level)
    for z in (7, 9, 11)[:level]:
        s.fill(16, 1, z, 16, 2, z, "barrel", facing="west", open="false")
    for y in range(1, 23):  # mástil de amarre en celosía
        for x, z in ((21, 7), (25, 7), (21, 11), (25, 11)):
            s.set(x, y, z, TRIM if y % 6 == 0 else "iron_bars")
        if y % 6 == 0:
            s.fill(21, y, 7, 25, y, 11, "spruce_slab", type="top", waterlogged="false")
    ladder(s, 23, 9, 1, 23)
    s.fill(20, 23, 6, 26, 23, 12, COPPER)
    s.set(23, 23, 9, "ladder", facing="east", waterlogged="false")
    for x in range(20, 27):
        for z in (6, 12):
            s.set(x, 24, z, "iron_bars")
    ex, ey, ez = 13, 30, 11  # la envoltura del dirigible
    rx, ry = 9 + level, 3.2 + level * 0.4
    for x in range(30):
        for y in range(ey - 6, ey + 7):
            for z in range(30):
                q = ((x - ex) / rx) ** 2 + ((y - ey) / ry) ** 2 + ((z - ez) / ry) ** 2
                if q <= 1:
                    s.set(x, y, z, BRASS if x % 5 == 0 else ("brown_wool" if y >= ey else "white_wool"))
    s.fill(ex - 3, 23, ez - 1, ex + 3, 23, ez + 1, "dark_oak_planks")  # góndola
    for x in range(ex - 3, ex + 4):
        for z in (ez - 1, ez + 1):
            s.set(x, 24, z, "dark_oak_fence", north="false", south="false", east="true", west="true",
                  waterlogged="false")
    for x in (ex - 3, ex + 3):
        for y in range(24, int(ey - ry) + 1):
            s.set(x, y, ez, "chain", axis="y", waterlogged="false")
    s.set(ex, 24, ez, "barrel", facing="up", open="false")
    s.fill(ex + 4, 23, ez, 20, 23, ez, "spruce_slab", type="top", waterlogged="false")  # pasarela
    for x in range(4, 27, 3):
        s.set(x, 1, 21, "barrel", facing="up", open="false")
        if level > 1:
            s.set(x, 1, 22, "tnt", unstable="false")
    return s


def aguja(level):
    s = base(30, 42)
    room(s, 6, 6, 23, 22, 0, h=5, wall=DARK, floor="polished_blackstone")
    for x, z in ((9, 9), (20, 9), (9, 18), (20, 18))[:1 + level]:  # condensadores
        s.set(x, 1, z, BRASS)
        s.set(x, 2, z, "tinted_glass")
        s.set(x, 3, z, "sea_lantern")
        s.set(x, 4, z, BRASS)
    control(s, 8, 12)
    for x in range(12, 18, 2):
        s.set(x, 1, 7, "brewing_stand", has_bottle_0="false", has_bottle_1="false", has_bottle_2="false")
    for z in range(10, 19, 2):
        s.set(22, 1, z, "bookshelf")
        if level > 2:
            s.set(22, 2, z, "bookshelf")
    s.fill(14, 1, 13, 15, 5, 14, BRASS)  # núcleo del reactor
    s.fill(14, 2, 13, 15, 4, 14, "sea_lantern")
    top = 24 + level * 2
    for y in range(7, top):
        half = 3 if y < 13 else (2 if y < 21 else 1)
        for x in range(15 - half, 15 + half):
            for z in range(14 - half, 14 + half):
                edge = x in (15 - half, 14 + half) or z in (14 - half, 13 + half)
                if y % 5 == 0:
                    s.set(x, y, z, BRASS)
                elif edge:
                    s.set(x, y, z, OLD if half > 1 else COPPER)
    for y in (13, 21, top):  # anillos de inducción
        r = 6 if y == 13 else 4
        for a in range(0, 360, 6):
            s.set(round(14.5 + r * math.cos(math.radians(a))), y, round(13.5 + r * math.sin(math.radians(a))), COPPER)
        for d in range(1, r):
            for x, z in ((15 + d, 14), (14 - d, 13), (14, 14 + d), (15, 13 - d)):
                if s.get(x, y, z) == "air":
                    s.set(x, y, z, "iron_bars")
    s.fill(14, top, 13, 15, top + 2, 14, "sea_lantern")
    pipe(s, 14, 13, top + 3, top + 6)
    for x, z in ((3, 3), (26, 3), (3, 25), (26, 25)):
        for y in range(1, 6 + level):
            s.set(x, y, z, TRIM)
        s.set(x, 6 + level, z, "sea_lantern")
        pipe(s, x, z, 7 + level, 8 + level)
    return s


BUILD = {"nido": nido, "silo": silo, "dirigible": dirigible, "aguja": aguja}

if __name__ == "__main__":
    out = sys.argv[1]
    for i, (name, make) in enumerate(BUILD.items()):
        for level in (1, 2, 3):
            s = make(level)
            s.connect_panes()
            key = "%s_%d" % (name, level)
            s.save(os.path.join(out, key + ".nbt"))
            infectar(s, 4000 + i * 3 + level).save(os.path.join(out, key + "_inf.nbt"))
        if len(sys.argv) > 2:
            render(solid(make(3)), os.path.join(sys.argv[2], name + ".png"), name)
    print(len(BUILD) * 6, "estructuras")
