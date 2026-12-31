"""Edificios de Superb Warfare. Uso: python guerra.py DIR_NBT (no toca las demás estructuras).

Puerta y plataforma al sur. La plataforma queda despejada: ahí aparecen los vehículos.
Solo usa bloques de Minecraft, así las estructuras cargan con o sin Superb Warfare.
"""
import os
import sys

from estructuras import AMBER_GLASS, AMBER_LIGHT, S, cage_lamp, door
from cuadricula import infectar

M = 15
WET = {"waterlogged": "false"}
NONE = {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"}


def base(size, height, ground="smooth_stone"):
    s = S(size, height, size)
    s.fill(0, 0, 0, size - 1, 0, size - 1, ground)
    return s


def apron(s, x1, z1, x2, z2, color="gray_concrete", edge="yellow_concrete"):
    s.fill(x1, 0, z1, x2, 0, z2, color)
    for x in range(x1, x2 + 1):
        s.set(x, 0, z1, edge if x % 2 else "black_concrete")
    for x in (x1, x2):
        for z in range(z1, z2 + 1, 4):
            s.set(x, 0, z, AMBER_LIGHT)


def hangar(s, x1, z1, x2, z2, h, wall="light_gray_concrete", trim="gray_concrete"):
    """Nave abierta hacia el sur."""
    s.fill(x1, 0, z1, x2, 0, z2, "polished_andesite")
    s.fill(x1, 1, z1, x2, h, z1, wall)
    for x in (x1, x2):
        s.fill(x, 1, z1, x, h, z2, wall)
        for z in range(z1, z2 + 1, 4):
            s.fill(x, 1, z, x, h, z, trim)
    s.fill(x1, h + 1, z1, x2, h + 1, z2, trim)
    s.fill(x1, h, z2, x2, h, z2, trim)
    for x in range(x1 + 3, x2 - 1, 5):
        for z in range(z1 + 3, z2, 5):
            s.set(x, h + 1, z, AMBER_LIGHT)


def block(s, x1, z1, x2, z2, h, wall="white_concrete", trim="gray_concrete"):
    """Volumen cerrado con ventanas corridas y puerta al sur."""
    s.fill(x1, 0, z1, x2, 0, z2, "smooth_stone")
    for y in range(1, h + 1):
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if x not in (x1, x2) and z not in (z1, z2):
                    continue
                corner = x in (x1, x2) and z in (z1, z2)
                window = y % 4 == 2 and not corner and (x + z) % 4 != 0
                s.set(x, y, z, AMBER_GLASS if window else wall)
    s.fill(x1, h + 1, z1, x2, h + 1, z2, trim)
    for x in range(x1 + 2, x2, 4):
        for z in range(z1 + 2, z2, 4):
            s.set(x, h + 1, z, AMBER_LIGHT)
    cx = (x1 + x2) // 2
    door(s, cx, z2)
    for dz, side in ((1, "south"), (-1, "north")):
        s.set(cx + 1, 2, z2 + dz, "stone_button", face="wall", facing=side, powered="false")


def crates(s, x, z, n):
    for i in range(n):
        s.set(x, 1 + i // 2, z + i % 2, "barrel", facing="up", open="false")


def lab_guerra(level):
    s = base(2 * M, 24)
    h = 3 + level * 4
    block(s, 3, 3, 26, 17, h, trim="cyan_concrete")
    for x in range(7, 24, 4):
        s.set(x, 1, 7, "brewing_stand", has_bottle_0="true", has_bottle_1="false", has_bottle_2="true")
        s.set(x, 1, 10, "cartography_table")
        s.set(x, 1, 13, "lectern", facing="north", has_book="false", powered="false")
    s.fill(14, h + 2, 9, 15, h + 3 + level, 10, "iron_block")  # antena y radar
    s.fill(12, h + 4 + level, 9, 17, h + 4 + level, 10, "white_concrete")
    s.set(14, h + 5 + level, 9, "redstone_lamp", lit="true")
    apron(s, 2, 20, 27, 28, color="light_gray_concrete", edge="cyan_concrete")
    for x in range(5, 26, 5):
        s.set(x, 1, 19, "iron_bars", **NONE)
    return s


def arsenal(level):
    s = base(M, 14, "gravel")
    block(s, 2, 2, 12, 9, 2 + level, wall="stone_bricks", trim="polished_andesite")
    for i in range(level + 1):
        s.set(3 + i * 2, 1, 3, "smithing_table")
        crates(s, 3 + i * 3, 11, 2 + level)
    s.set(10, 1, 3, "anvil", facing="east")
    return s


def garaje(level):
    s = base(2 * M, 16)
    hangar(s, 2, 1, 27, 11, 3 + level)
    for x in (10, 19):
        s.fill(x, 1, 2, x, 1, 6, "yellow_concrete")
    for i in range(level):
        crates(s, 3 + i * 2, 2, 4)
    s.set(25, 1, 2, "smithing_table")
    s.set(24, 1, 2, "crafting_table")
    apron(s, 1, 13, 28, 28)
    return s


def blindados(level):
    s = base(2 * M, 20)
    hangar(s, 1, 1, 28, 12, 4 + level, wall="gray_concrete", trim="black_concrete")
    for x in (4, 25):  # grúas puente
        s.fill(x, 4 + level, 2, x, 4 + level, 11, "iron_block")
    s.set(3, 1, 2, "blast_furnace", facing="south", lit="true")
    s.set(4, 1, 2, "blast_furnace", facing="south", lit="true")
    s.set(26, 1, 2, "anvil", facing="east")
    for i in range(level):
        x = 6 + i * 7
        s.fill(x, 5 + level + 1, 2, x + 1, 10 + level, 3, "bricks")
    apron(s, 1, 13, 28, 28, color="brown_concrete")
    return s


def artilleria(level):
    s = base(2 * M, 14, "coarse_dirt")
    block(s, 2, 2, 11, 9, 3 + level, wall="green_terracotta", trim="green_concrete")
    for i in range(level + 2):
        crates(s, 15 + i * 3, 3, 4)
    apron(s, 4, 13, 25, 27, color="light_gray_concrete", edge="green_concrete")
    for x in range(2, 28):  # parapeto de sacos, abierto al sur
        if not 12 <= x <= 17:
            s.set(x, 1, 11, "sandstone_slab", type="bottom", **WET)
    for z in range(12, 28):
        for x in (2, 27):
            s.fill(x, 1, z, x, 1 + (level > 2), z, "sandstone")
    return s


def antiaerea(level):
    s = base(M, 16, "gravel")
    block(s, 1, 1, 6, 4, 2 + level, wall="light_gray_concrete")
    top = 3 + level * 2
    s.fill(11, 1, 2, 11, top, 2, "iron_block")  # radar
    s.fill(9, top + 1, 2, 13, top + 3, 2, "iron_bars", **NONE)
    cage_lamp(s, 11, top + 4, 2)
    apron(s, 2, 6, 12, 13, color="light_gray_concrete", edge="red_concrete")
    return s


def helipuerto(level):
    s = base(2 * M, 18)
    hangar(s, 1, 1, 17, 10, 4 + level)
    block(s, 21, 2, 28, 9, 2 + level * 3, trim="red_concrete")
    apron(s, 3, 12, 26, 28, edge="yellow_concrete")
    for x in range(8, 22):  # círculo y H
        for z in range(13, 29):
            d = (x - 14.5) ** 2 + (z - 20) ** 2
            if 42 <= d <= 58:
                s.set(x, 0, z, "yellow_concrete")
    for x in (12, 17):
        s.fill(x, 0, 17, x, 0, 23, "white_concrete")
    s.fill(13, 0, 20, 16, 0, 20, "white_concrete")
    for x, z in ((4, 13), (25, 13), (4, 27), (25, 27)):
        s.set(x, 1, z, AMBER_LIGHT)
    return s


def aeropuerto(level):
    s = base(3 * M, 30)
    hangar(s, 1, 1, 28, 15, 6 + level)
    top = 9 + level * 4
    block(s, 33, 3, 42, 11, 4, trim="blue_concrete")  # terminal y torre
    s.fill(36, 6, 5, 39, top, 8, "white_concrete")
    s.fill(35, top + 1, 4, 40, top + 1, 9, "gray_concrete")
    for y in (top + 2, top + 3):
        for x in range(35, 41):
            for z in range(4, 10):
                if x in (35, 40) or z in (4, 9):
                    s.set(x, y, z, AMBER_GLASS)
    s.fill(35, top + 4, 4, 40, top + 4, 9, "gray_concrete")
    s.set(37, top + 2, 6, AMBER_LIGHT)
    cage_lamp(s, 37, top + 5, 6)
    apron(s, 1, 18, 43, 43, color="light_gray_concrete")
    for z in range(18, 44):
        if z % 4 < 2:
            for x in (14, 30):
                s.set(x, 0, z, "yellow_concrete")
    return s


def pista(level):
    """Tramo de este a oeste; Colony elige pista_ew o pista_ns según los vecinos."""
    s = base(M, 2, "gray_concrete")
    s.fill(0, 0, 0, 14, 0, 1, "coarse_dirt")
    s.fill(0, 0, 13, 14, 0, 14, "coarse_dirt")
    s.fill(0, 0, 2, 14, 0, 2, "white_concrete")
    s.fill(0, 0, 12, 14, 0, 12, "white_concrete")
    for x in range(15):
        if x % 7 < 4:
            s.set(x, 0, 7, "white_concrete")
    for x in (2, 12):
        for z in (1, 13):
            s.set(x, 0, z, AMBER_LIGHT)
    return s


def astillero(level):
    s = base(M, 16, "spruce_planks")
    block(s, 1, 1, 8, 6, 2 + level, wall="birch_planks", trim="blue_terracotta")
    top = 5 + level * 2
    s.fill(11, 1, 3, 11, top, 3, "stripped_spruce_log", axis="y")  # grúa
    s.fill(6, top, 3, 13, top, 3, "iron_block")
    s.fill(6, top - 2, 3, 6, top - 1, 3, "iron_bars", **NONE)
    for i in range(level + 1):
        crates(s, 11, 7 + i * 2, 1)
    for x in (1, 13):
        for z in (9, 12):
            s.set(x, 1, z, "spruce_fence", **NONE)
    return s


BUILD = {
    "lab_guerra": lab_guerra, "arsenal": arsenal, "garaje": garaje, "blindados": blindados,
    "artilleria": artilleria, "antiaerea": antiaerea, "helipuerto": helipuerto,
    "aeropuerto": aeropuerto, "astillero": astillero,
}


def save(s, out, key):
    s.connect_panes()
    s.save(os.path.join(out, key + ".nbt"))


if __name__ == "__main__":
    out = sys.argv[1]
    total = 0
    for i, (name, make) in enumerate(BUILD.items()):
        for level in (1, 2, 3):
            s = make(level)
            key = "%s_%d" % (name, level)
            save(s, out, key)
            infectar(s, 2000 + i * 3 + level).save(os.path.join(out, key + "_inf.nbt"))
            total += 2
    # La pista no se infecta ni mejora. "ns" es la misma girada.
    ew = pista(1)
    ns = S(M, 2, M)
    for (x, y, z), state in ew.b.items():
        ns.b[z, y, x] = state
    save(ew, out, "pista_ew_1")
    save(ns, out, "pista_ns_1")
    print(total + 2, "estructuras")
