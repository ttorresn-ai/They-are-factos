"""Módulos de 15x15: calles que se conectan y lotes de 1x1 o 2x2. Uso: cuadricula.py SALIDA_NBT SALIDA_PNG"""
import itertools
import os
import random
import sys

from estructuras import (amueblar, ASPHALT, BUILDINGS, S, cage_lamp, casa, lamp, furn, hedge, planter, post, refugio,
                         poste_concreto, poste_madera, render, road, solid, torre_alta)

M = 15
SMALL = ("casa", "refugio", "parque", "mercado", "apartamentos", "torre", "invernadero", "agua", "gasolinera", "armeria",
         "francotiradores", "radar")
BIG = ("planta", "ayuntamiento", "escuela", "hospital", "deposito", "comisaria", "cuartel", "bomberos",
       "laboratorio", "fusileria")
NUEVOS = ("laboratorio", "fusileria", "armeria", "francotiradores", "radar")


def calle(arms, paso=False):
    s, put = road(arms)
    straight = set(arms) in ({"n", "s"}, {"e", "w"})
    if len(arms) <= 2:
        for arm in arms:
            for a in range(7):
                if a % 4 < 2:
                    put(arm, a, 7, "yellow_concrete")
    else:
        for arm in arms:
            for across in range(3, 12, 2):
                for along in range(3):
                    put(arm, along, across, "white_concrete")
        for x, z in ((1, 1), (13, 1), (1, 13), (13, 13)):
            post(s, x, z)
            cage_lamp(s, x, 5, z)
    if paso:
        assert straight
        arm = arms[0]
        for a in range(4, 11):
            for across in range(3, 12):
                put(arm, a, across, "white_concrete" if across % 2 and 5 <= a <= 9 else ASPHALT)
    elif straight and "w" in arms:
        lamp(s, 7, 1, 0, 1)
        lamp(s, 7, 13, 0, -1)
    elif straight:
        lamp(s, 1, 7, 1, 0)
        lamp(s, 13, 7, -1, 0)
    return s


def parque(level):
    s = S(M, 7, M)
    s.fill(0, 0, 0, 14, 0, 14, "grass_block", snowy="false")
    s.fill(6, 0, 0, 8, 0, 14, "smooth_stone")
    s.fill(0, 0, 6, 14, 0, 8, "smooth_stone")
    for i in range(1, 14):
        if not 5 <= i <= 9:
            for x, z in ((i, 0), (0, i), (14, i)):
                hedge(s, x, z)
    for x, z in ((5, 2), (5, 3), (9, 2), (9, 3)):
        furn(s, x, 1, z, "gray_sofa", "west" if x == 5 else "east", shape="default")
    post(s, 5, 9)
    cage_lamp(s, 5, 5, 9)
    for x, z in ((3, 3), (11, 3))[:level - 1]:
        s.fill(x, 1, z, x, 3, z, "oak_log", axis="y")
        s.fill(x - 1, 3, z - 1, x + 1, 4, z + 1, "oak_leaves", persistent="true", distance="1", waterlogged="false")
    if level >= 2:
        furn(s, 3, 1, 11, "oak_table")
        furn(s, 2, 1, 11, "blue_stool")
        furn(s, 4, 1, 11, "blue_stool")
    if level == 3:
        for x in (10, 12):
            furn(s, x, 1, 11, "blue_trampoline")
    return s


def infectar(s, seed):
    """Copia deteriorada coherente: ventanas rotas, humedad en zócalos, óxido, escombros y luces enfermas."""
    rnd = random.Random(seed)
    out = S(s.w, s.h, s.d)
    out.b = dict(s.b)
    for (x, y, z), (n, props) in sorted(s.b.items()):
        r = rnd.random()
        if n == "superbwarfare:charging_station":
            out.set(x, y, z, "cobweb")  # un edificio infectado pierde sus surtidores
        elif y == 0:
            if r < 0.24:
                out.set(x, y, z, rnd.choice(("sculk", "mycelium", "coarse_dirt", "moss_block")))
        elif n.endswith("_pane") or n == "glass" or n.endswith("stained_glass"):
            if r < 0.72:
                out.set(x, y, z, "cobweb" if r < 0.18 else "air")
        elif n in ("sea_lantern", "shroomlight") or n.endswith("froglight"):
            out.set(x, y, z, "verdant_froglight", axis="y")
        elif n.endswith("_lamp"):
            if r < 0.45:
                out.set(x, y, z, "cobweb")
        elif n in ("createdeco:industrial_iron_hull", "iron_block") or n == "iron_bars":
            if r < 0.3:
                out.set(x, y, z, rnd.choice(("exposed_copper", "weathered_copper", "waxed_exposed_copper")))
        elif n.endswith(("_concrete", "_terracotta", "bricks", "sandstone")) or n in (
                "smooth_stone", "polished_andesite", "smooth_quartz"):
            if y <= 2 and r < 0.34:
                out.set(x, y, z, rnd.choice(("mossy_cobblestone", "mossy_stone_bricks", "moss_block")))
            elif r < 0.12:
                out.set(x, y, z, rnd.choice(("mossy_stone_bricks", "cracked_stone_bricks", "sculk")))
        elif n.startswith("refurbished_furniture:"):
            if r < 0.5:
                out.set(x, y, z, "cobweb")
        elif n == "air" and r < 0.04 and s.get(x, y - 1, z) != "air":
            out.set(x, y, z, "cobweb")
    # Cubiertas vencidas: algunas losas altas faltan o están agrietadas (silueta de ruina, sin abrir boquetes en muros).
    tops = {}
    for (x, y, z), (n, _) in out.b.items():
        if n != "air" and ((x, z) not in tops or y > tops[x, z]):
            tops[x, z] = y
    for (x, z), y in sorted(tops.items()):
        if y >= 6 and rnd.random() < 0.1:
            n = out.get(x, y, z)
            if n.endswith(("_concrete", "planks", "bricks", "terracotta", "tiles", "slab", "sandstone")):
                out.set(x, y, z, "air" if rnd.random() < 0.6 else "cracked_stone_bricks")
    out.connect_panes()
    return out


# ---------- Murallas: 5 de grosor, centradas en el módulo ----------
def reja(s, x, y, z):
    s.set(x, y, z, "createdeco:andesite_mesh_fence", up="false", north="false", south="false",
          east="false", west="false", waterlogged="false")


def muralla(arms, level):
    h = 3 + level * 2  # nivel 1: 5, nivel 2: 7, nivel 3: 9
    s = S(M, 15, M)
    s.fill(0, 0, 0, 14, 0, 14, "coarse_dirt")
    boxes = [(5, 5, 9, 9)]
    boxes += [{"n": (5, 0, 9, 4), "s": (5, 10, 9, 14), "e": (10, 5, 14, 9), "w": (0, 5, 4, 9)}[a] for a in arms]
    cells = {(x, z) for x1, z1, x2, z2 in boxes for x in range(x1, x2 + 1) for z in range(z1, z2 + 1)}
    for x, z in cells:
        for y in range(1, h + 1):
            band = "gray_concrete" if y in (1, h) else "light_gray_concrete"
            s.set(x, y, z, band)
        # borde: vecino fuera del muro pero dentro del módulo (los extremos conectados quedan abiertos)
        edge = any((x + dx, z + dz) not in cells and 0 <= x + dx < M and 0 <= z + dz < M
                   for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            s.set(x, h + 1, z, "gray_concrete")
            if (x + z) % 3 == 0:
                s.set(x, h + 2, z, "gray_concrete")
            elif level >= 2:
                reja(s, x, h + 2, z)
    if level >= 2:  # contrafuertes
        for x, z in cells:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if (x + dx, z + dz) not in cells and 0 <= x + dx < M and 0 <= z + dz < M and (x + z) % 5 == 2:
                    s.fill(x + dx, 1, z + dz, x + dx, h // 2, z + dz, "gray_concrete")
    straight = arms in ("ns", "ew")
    if level == 3 or not straight:  # torreta en esquinas, cruces y extremos
        for x in (5, 9):
            for z in (5, 9):
                s.fill(x, h + 1, z, x, h + 4, z, "createdeco:industrial_iron_hull", facing="south")
        s.fill(5, h + 4, 5, 9, h + 4, 9, "gray_concrete")
        cage_lamp(s, 7, h + 5, 7)
    for x, z in ((7, 7),):
        if straight and level < 3:
            cage_lamp(s, x, h + 1, z)
    return s


def puerta(axis, level):
    """axis = dirección de la muralla; el paso es perpendicular (9 bloques, como el asfalto)."""
    h = 5 + level * 2
    s = S(M, 15, M)

    def fill(u1, y1, v1, u2, y2, v2, name, **props):  # u a lo largo del muro, v a lo ancho
        for u in range(u1, u2 + 1):
            for v in range(v1, v2 + 1):
                for y in range(y1, y2 + 1):
                    s.set(*((u, y, v) if axis == "ew" else (v, y, u)), name, **props)

    fill(0, 0, 0, 14, 0, 14, "smooth_stone")
    fill(3, 0, 0, 11, 0, 14, "gray_concrete")
    for v in range(0, 15, 4):
        fill(7, 0, v, 7, 0, min(v + 1, 14), "yellow_concrete")
    for u1 in (0, 12):
        fill(u1, 1, 4, u1 + 2, h, 10, "light_gray_concrete")
        fill(u1, 1, 4, u1 + 2, 1, 10, "gray_concrete")
        fill(u1, h, 4, u1 + 2, h, 10, "gray_concrete")
        for u in (u1, u1 + 2):
            for v in (4, 10):
                fill(u, h + 1, v, u, h + 2, v, "gray_concrete")
                cage_lamp(s, *((u, h + 3, v) if axis == "ew" else (v, h + 3, u)))
    fill(3, 5, 5, 11, h - 2, 9, "light_gray_concrete")  # dintel
    for u in range(3, 12):
        fill(u, 5, 9, u, 5, 9, ("yellow_concrete", "black_concrete")[u % 2])
        fill(u, 5, 5, u, 5, 5, ("yellow_concrete", "black_concrete")[u % 2])
    if level >= 2:
        fill(3, h - 1, 5, 11, h - 1, 5, "gray_concrete")
        fill(3, h - 1, 9, 11, h - 1, 9, "gray_concrete")
    return s


def lote(name, level, variant=0):
    """Centra el edificio en su lote y lo arrima a la acera sur."""
    if name == "parque":
        return parque(level)
    b = casa(level, variant) if name == "casa" else (refugio() if name == "refugio" else amueblar(name, BUILDINGS[name](level)))
    size = M if name in SMALL else 2 * M
    s = S(size, b.h, size)
    ground = "grass_block" if name in SMALL else "smooth_stone"
    s.fill(0, 0, 0, size - 1, 0, size - 1, ground, **({"snowy": "false"} if name in SMALL else {}))
    ox, oz = (size - b.w) // 2, size - b.d
    for (x, y, z), state in b.b.items():
        s.b[x + ox, y, z + oz] = state
    if name not in SMALL:  # jardineras y luces en el borde del lote
        for x in range(2, size - 2, 5):
            planter(s, x, 1)
            cage_lamp(s, x + 2, 1, 1)
        furn(s, 1, 1, size - 2, "post_box", "north")
        furn(s, size - 2, 1, size - 2, "recycle_bin", "north", open="false")
    if name == "deposito":
        s.set(3, 1, 27, "rtscolony:muelle")  # embudos de Create para cargar o descargar trenes
    if name == "planta":
        s.set(3, 1, 27, "rtscolony:acometida")  # aquí se enchufan los cables de FE
    return s


def main(nbt_dir, png_dir):
    os.makedirs(nbt_dir, exist_ok=True)
    os.makedirs(png_dir, exist_ok=True)
    for f in os.listdir(nbt_dir):
        if f.endswith(".nbt"):
            os.remove(os.path.join(nbt_dir, f))
    mods = {}
    for n in range(1, 5):
        for arms in itertools.combinations("nsew", n):
            mods["calle_" + "".join(arms)] = calle(arms)
    mods["calle_ns_paso"] = calle(("n", "s"), True)
    mods["calle_ew_paso"] = calle(("e", "w"), True)
    for level in (1, 2, 3):
        for name in BIG + tuple(n for n in SMALL if n not in ("casa", "refugio")):
            mods["%s_%d" % (name, level)] = lote(name, level)
        for v in range(4):
            mods["casa_%d_%d" % (v, level)] = lote("casa", level, v)
    mods["refugio"] = lote("refugio", 1)
    for level in (1, 2, 3):
        for n in range(1, 5):
            for arms in itertools.combinations("nsew", n):
                a = "".join(arms)
                mods["muralla_%s_%d" % (a, level)] = muralla(a, level)
        for axis in ("ns", "ew"):
            mods["puerta_%s_%d" % (axis, level)] = puerta(axis, level)

    for i, name in enumerate(sorted(mods, key=lambda n: (n.split("_")[0] in NUEVOS, n))):
        if not name.startswith(("calle_", "refugio")):
            mods[name].connect_panes()
            mods[name + "_inf"] = infectar(mods[name], i)
            if name.startswith("muralla_"):  # brecha
                broken = mods[name + "_inf"]
                for x in range(5, 10):
                    for y in range(2, 15):
                        for z in range(5, 10):
                            if abs(x - 7) + abs(z - 7) + max(0, 5 - y) < 4:
                                broken.set(x, y, z, "air")
    for fn in (poste_madera, poste_concreto, torre_alta):
        mods[fn.__name__] = fn()
    scene = {}
    for i, name in enumerate(("poste_madera", "poste_concreto", "torre_alta", "planta_3")):
        scene.update(solid(mods[name], ((0, 12, 24, 36)[i], 0, (36, 24, 12, 0)[i])))
    render(scene, os.path.join(png_dir, "energia.png"), "Postes y planta electrica", a=9)
    for name, s in mods.items():
        if not name.endswith("_inf"):
            s.connect_panes()
        s.save(os.path.join(nbt_dir, name + ".nbt"))

    def show(items, file, title, cols, a):
        scene = {}
        for i, key in enumerate(items):
            scene.update(solid(mods[key], ((i % cols) * 34, 0, (i // cols) * 34)))
        render(scene, os.path.join(png_dir, file), title, a=a)

    show(["casa_%d_%d" % (v, l) for l in (1, 2, 3) for v in range(4)], "casas.png",
         "4 casas (columnas) x 3 niveles (filas)", 4, 6)
    show(["%s_%d" % (n, l) for n in ("ayuntamiento", "escuela", "hospital", "deposito") for l in (1, 2, 3)],
         "niveles.png", "Niveles 1, 2 y 3", 3, 5)

    show(["parque_1", "parque_2", "parque_3"], "parques.png", "Parque, niveles 1 a 3", 3, 9)

    nuevos = ("comisaria", "cuartel", "bomberos", "mercado", "apartamentos", "torre", "invernadero", "agua",
              "gasolinera")
    show([n + "_2" for n in nuevos], "nuevos.png", "Nuevos edificios (nivel 2)", 3, 7)
    show(["casa_0_2", "casa_0_2_inf", "hospital_2", "hospital_2_inf"], "infectados.png",
         "Sano (izquierda) e infectado (derecha)", 2, 8)

    show(["%s_%d" % (n, l) for n in NUEVOS for l in (1, 2, 3)], "militares.png",
         "Laboratorio, Fusileria, Armeria y Tiradores: niveles 1 a 3", 3, 7)

    base = {}
    ring = {(i, j) for i in range(6) for j in range(5) if i in (0, 5) or j in (0, 4)}
    for i, j in ring:
        arms = "".join(k for k, (di, dj) in (("n", (0, -1)), ("s", (0, 1)), ("e", (1, 0)), ("w", (-1, 0)))
                       if (i + di, j + dj) in ring)
        key = "puerta_ew_2" if (i, j) == (2, 4) else "muralla_%s_2" % arms
        base.update(solid(mods[key], (i * M, 0, j * M)))
    render(base, os.path.join(png_dir, "muralla.png"), "Perimetro (nivel 2) con puerta", a=6)
    show(["muralla_ew_1", "muralla_ew_2", "muralla_ew_3", "puerta_ew_1", "puerta_ew_2", "puerta_ew_3"],
         "muralla_niveles.png", "Muralla y puerta, niveles 1 a 3", 3, 9)

    n = 7
    roads = {(i, j) for i in range(n) for j in range(n) if i % 3 == 0 or j % 3 == 0}
    city = {}
    for i, j in roads:
        arms = "".join(k for k, (di, dj) in (("n", (0, -1)), ("s", (0, 1)), ("e", (1, 0)), ("w", (-1, 0)))
                       if (i + di, j + dj) in roads)
        key = "calle_" + arms + ("_paso" if arms == "ew" and i % 3 == 1 else "")
        city.update(solid(mods[key], (i * M, 0, j * M)))
    for key, i, j in (("hospital_3", 1, 1), ("ayuntamiento_3", 4, 1), ("escuela_2", 1, 4),
                      ("casa_0_2", 4, 4), ("casa_1_3", 5, 4), ("casa_2_3", 4, 5), ("parque_3", 5, 5)):
        city.update(solid(mods[key], (i * M, 0, j * M)))
    render(city, os.path.join(png_dir, "ciudad.png"), "Ciudad modular", a=6)
    print(len(mods), "estructuras")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
