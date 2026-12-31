"""Estructuras de producción. Uso: python produccion.py DIR_NBT (no toca las demás)."""
import os
import sys

from estructuras import AMBER_LIGHT, S, door
from cuadricula import infectar

M = 15
WET = {"waterlogged": "false"}


def base(size, height=14, ground="coarse_dirt"):
    s = S(size, height, size)
    s.fill(0, 0, 0, size - 1, 0, size - 1, ground)
    return s


def hut(s, x1, z1, x2, z2, h, wall, roof, post="oak_log"):
    """Cabaña con puerta al sur."""
    s.fill(x1, 0, z1, x2, 0, z2, "spruce_planks")
    for y in range(1, h + 1):
        for x in range(x1, x2 + 1):
            for z in (z1, z2):
                s.set(x, y, z, wall)
        for z in range(z1, z2 + 1):
            for x in (x1, x2):
                s.set(x, y, z, wall)
        for x in (x1, x2):
            for z in (z1, z2):
                s.set(x, y, z, post, axis="y") if post.endswith("log") else s.set(x, y, z, post)
    s.fill(x1, h + 1, z1, x2, h + 1, z2, roof)
    s.fill(x1 + 1, h + 2, z1 + 1, x2 - 1, h + 2, z2 - 1, roof)
    door(s, (x1 + x2) // 2, z2, kind="spruce_door")
    s.set((x1 + x2) // 2, h, (z1 + z2) // 2, AMBER_LIGHT)


def logs(s, x, z, n):
    for i in range(n):
        s.fill(x, 1 + i // 3, z + i % 3, x + 3, 1 + i // 3, z + i % 3, "oak_log", axis="x")


def tienda(level):
    s = base(M, ground="grass_block")
    for x0 in (2, 8)[:1 + (level > 1)] + ((5,) if level == 3 else ()):
        z0 = 2 if x0 == 5 else 7
        for i in range(3):  # lona a dos aguas
            for x in (x0 + i, x0 + 4 - i):
                s.fill(x, i + 1, z0, x, i + 1, z0 + 4, "white_wool")
        s.fill(x0 + 1, 1, z0, x0 + 3, 1, z0, "white_wool")
    return s


def lenador(level):
    s = base(M)
    hut(s, 2, 2, 8, 8, 2 + level, "oak_planks", "spruce_planks")
    logs(s, 10, 3, 3 * level)
    s.set(10, 1, 11, "oak_log", axis="y")
    s.set(11, 1, 11, "stonecutter", facing="south")
    return s


def cantera(level):
    s = base(M, ground="gravel")
    hut(s, 1, 1, 6, 6, 2 + level, "cobblestone", "stone_bricks", "stone_bricks")
    for x, z, h in ((9, 3, 3), (10, 3, 2), (9, 4, 2), (11, 9, 1 + level), (10, 10, 1)):
        s.fill(x, 1, z, x, h, z, "cobblestone")
    s.fill(3, 1, 10, 3, 3 + level, 10, "oak_fence", north="false", south="false", east="false", west="false", **WET)
    s.fill(3, 4 + level, 10, 7, 4 + level, 10, "oak_planks")  # grúa
    s.fill(7, 3 + level, 10, 7, 3 + level, 10, "iron_bars", north="false", south="false", east="false", west="false", **WET)
    return s


def mina(level):
    s = base(M, ground="gravel")
    hut(s, 1, 8, 6, 13, 3, "spruce_planks", "deepslate_tiles")
    top = 5 + level * 2
    for x in (8, 12):
        for z in (2, 6):
            s.fill(x, 1, z, x, top, z, "stripped_spruce_log", axis="y")
    s.fill(8, top, 2, 12, top, 6, "spruce_planks")
    s.fill(10, 1, 4, 10, top - 1, 4, "iron_block") if level == 3 else s.fill(10, 2, 4, 10, top - 1, 4, "iron_bars", north="false", south="false", east="false", west="false", **WET)
    s.fill(9, 0, 3, 11, 0, 5, "black_concrete")
    for x, block in ((9, "raw_iron_block"), (11, "coal_block"), (13, "raw_copper_block"))[:level]:
        s.set(x, 1, 11, block)
    return s


def granja(level):
    s = base(2 * M, ground="grass_block")
    for x in range(1, 29):
        for z in range(1, 22):
            if x % 5 == 0:
                s.set(x, 0, z, "water", level="0")
            else:
                s.set(x, 0, z, "farmland", moisture="7")
                crop = ("wheat", "carrots", "potatoes")[(x // 5) % level]
                s.set(x, 1, z, crop, age="7")
    hut(s, 2, 23, 10, 28, 3, "red_terracotta", "dark_oak_planks")
    for i in range(level):
        s.fill(15 + i * 4, 1, 25, 17 + i * 4, 2, 27, "hay_block", axis="y")
    return s


def cazador(level):
    s = base(M, ground="grass_block")
    hut(s, 3, 3, 8, 8, 2 + level, "spruce_planks", "dark_oak_planks", "spruce_log")
    for i in range(level):
        s.set(11, 1, 3 + i * 3, "hay_block", axis="y")
        s.set(11, 2, 3 + i * 3, "target")
    s.set(5, 1, 11, "campfire", lit="true", facing="south", signal_fire="false", **WET)
    return s


def pescador(level):
    s = base(M, ground="sand")
    hut(s, 1, 2, 7, 8, 2 + level, "birch_planks", "blue_terracotta")
    for i in range(level + 1):
        s.set(10, 1, 2 + i * 2, "barrel", facing="up", open="false")
    s.fill(9, 0, 10, 13, 0, 13, "oak_planks")
    return s


def taller(wall, roof, post, station):
    def make(level):
        s = base(M, ground="gravel")
        hut(s, 2, 2, 12, 9, 2 + level, wall, roof, post)
        for i in range(level + 1):
            s.set(3 + i * 3, 1, 11, station[i % len(station)])
        return s
    return make


def fundicion(level):
    s = taller("bricks", "deepslate_tiles", "polished_andesite", ("anvil", "cauldron"))(level)
    for x in (3, 11)[:1 + (level > 1)]:
        s.fill(x, 4, 3, x, 8 + level, 3, "bricks")
        s.set(x, 9 + level, 3, "campfire", lit="true", facing="south", signal_fire="true", **WET)
    return s


def banco(level):
    s = base(M, ground="smooth_stone")
    hut(s, 2, 2, 12, 9, 3 + level, "smooth_quartz", "quartz_bricks", "chiseled_quartz_block")
    for x in (3, 5, 9, 11):
        s.fill(x, 1, 11, x, 3 + level, 11, "quartz_pillar", axis="y")
    s.fill(3, 4 + level, 10, 11, 4 + level, 11, "quartz_bricks")
    s.set(7, 5 + level, 10, "gold_block")
    return s


def molino(level):
    s = base(M, ground="grass_block")
    top = 6 + level
    hut(s, 4, 3, 10, 8, top - 2, "cobblestone", "spruce_planks", "stripped_spruce_log")
    hub = top - 1
    s.set(7, hub, 9, "stripped_spruce_log", axis="z")
    for i in range(1, 4 + (level > 1)):
        for dx, dy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
            s.set(7 + dx * i, hub + dy * i, 9, "white_wool")
    return s


def carbonera(level):
    s = base(M, ground="gravel")
    hut(s, 1, 3, 8, 11, 3, "light_gray_concrete", "gray_concrete", "iron_block")
    for x, z in ((11, 3), (11, 8), (11, 12))[:level]:
        s.fill(x, 1, z, x + 1, 9, z + 1, "bricks")
        s.set(x, 10, z, "campfire", lit="true", facing="south", signal_fire="true", **WET)
    s.fill(2, 1, 13, 5, 1, 13, "coal_block")
    return s


def ballesta(level):
    s = base(M, ground="gravel")
    top = 4 + level * 2
    for x in (4, 10):
        for z in (4, 10):
            s.fill(x, 1, z, x, top, z, "stone_bricks")
    s.fill(3, top, 3, 11, top, 11, "spruce_planks")
    for i in range(3, 12):
        for x, z in ((i, 3), (i, 11), (3, i), (11, i)):
            if i % 2:
                s.set(x, top + 1, z, "stone_bricks")
    s.set(7, top + 1, 7, "dispenser", facing="up", triggered="false")
    s.fill(5, top + 2, 7, 9, top + 2, 7, "stripped_oak_log", axis="x")
    return s


BUILD = {
    "tienda": tienda, "lenador": lenador, "cantera": cantera, "mina": mina, "granja": granja,
    "cazador": cazador, "pescador": pescador,
    "carpinteria": taller("oak_planks", "spruce_planks", "oak_log", ("crafting_table", "smithing_table")),
    "canteria": taller("stone_bricks", "polished_andesite", "chiseled_stone_bricks", ("stonecutter", "chiseled_stone_bricks")),
    "fundicion": fundicion, "banco": banco, "molino": molino, "carbonera": carbonera, "ballesta": ballesta,
}

if __name__ == "__main__":
    out = sys.argv[1]
    for i, (name, make) in enumerate(BUILD.items()):
        for level in (1, 2, 3):
            s = make(level)
            s.connect_panes()
            key = "%s_%d" % (name, level)
            s.save(os.path.join(out, key + ".nbt"))
            infectar(s, 1000 + i * 3 + level).save(os.path.join(out, key + "_inf.nbt"))
    print(len(BUILD) * 6, "estructuras")
