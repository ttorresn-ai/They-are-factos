#!/usr/bin/env python3
"""Sala de mando. Uso: python3 mando.py DIR_NBT (no toca las demás; ejecútalo después de cuadricula.py)."""
import os
import sys

from estructuras import S, shell, entrance, stairwell, roof, cage_lamp, desk, planter
from cuadricula import infectar

LOT = 30


def mando(level):
    w, d = 21, 19
    b = S(w, level * 4 + 7, d)
    b.fill(0, 0, 0, w - 1, 0, d - 1, "smooth_stone")
    shell(b, 1, 1, w - 2, d - 4, level, wall="stone_bricks", trim="polished_deepslate", floor="spruce_planks")
    entrance(b, w // 2, d - 4, width=7, color="polished_deepslate")
    if level > 1:
        stairwell(b, 3, 2, level - 1)
    # Mesa de mapas al centro y escritorios al fondo.
    for x in (8, 9, 11, 12):
        for z in (6, 7):
            b.set(x, 1, z, "cartography_table")
    for x in (10,):
        for z in (6, 7):
            b.set(x, 1, z, "smooth_stone_slab", type="top", waterlogged="false")
    for x in (6, 14):
        desk(b, x, 3)
    b.set(10, 1, 3, "lectern", facing="south", has_book="false", powered="false")
    for x in (3, 17):
        b.set(x, 1, 12, "barrel", facing="up", open="false")
        planter(b, x, d - 2)
        cage_lamp(b, x, 1, d - 1)
    top = level * 4
    b.fill(w // 2, top + 1, 7, w // 2, top + 4, 7, "createdeco:andesite_support", facing="up", waterlogged="false")
    cage_lamp(b, w // 2, top + 5, 7)
    if level == 3:
        roof(b, 1, 1, w - 2, d - 4, top)
    # Centrado en su lote de 2x2 y arrimado a la acera sur.
    s = S(LOT, b.h, LOT)
    s.fill(0, 0, 0, LOT - 1, 0, LOT - 1, "smooth_stone")
    for (x, y, z), state in b.b.items():
        s.b[x + (LOT - w) // 2, y, z + LOT - d] = state
    return s


if __name__ == "__main__":
    out = sys.argv[1]
    for level in (1, 2, 3):
        s = mando(level)
        s.connect_panes()
        key = "planificacion_%d" % level
        s.save(os.path.join(out, key + ".nbt"))
        infectar(s, 3000 + level).save(os.path.join(out, key + "_inf.nbt"))
    print(6, "estructuras")
