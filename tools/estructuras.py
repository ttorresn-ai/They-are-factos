"""Modelos de bloques, NBT y vista isométrica. Lo usa cuadricula.py."""
import gzip
import struct

from PIL import Image, ImageDraw, ImageFont

# Paleta de la Frontera: ventanas y luces ámbar; el verde enfermo se reserva a la infección.
AMBER_PANE = "orange_stained_glass_pane"
AMBER_GLASS = "orange_stained_glass"
AMBER_LIGHT = "shroomlight"


# ---------- NBT ----------
def name_(s):
    b = s.encode()
    return struct.pack(">H", len(b)) + b


def tag(v):
    if isinstance(v, int):
        return 3, struct.pack(">i", v)
    if isinstance(v, str):
        return 8, name_(v)
    if isinstance(v, list):
        items = [tag(x) for x in v]
        kind = items[0][0] if items else 0
        return 9, bytes([kind]) + struct.pack(">i", len(items)) + b"".join(p for _, p in items)
    out = b""
    for k, x in v.items():
        t, p = tag(x)
        out += bytes([t]) + name_(k) + p
    return 10, out + b"\0"


# ---------- Modelo de bloques ----------
class S:
    def __init__(self, w, h, d):
        self.w, self.h, self.d = w, h, d
        self.b = {(x, y, z): ("air", ()) for x in range(w) for y in range(h) for z in range(d)}

    def set(self, x, y, z, name, **props):
        if (x, y, z) in self.b:
            self.b[x, y, z] = (name, tuple(sorted(props.items())))

    def fill(self, x1, y1, z1, x2, y2, z2, name, **props):
        for x in range(x1, x2 + 1):
            for y in range(y1, y2 + 1):
                for z in range(z1, z2 + 1):
                    self.set(x, y, z, name, **props)

    def get(self, x, y, z):
        return self.b.get((x, y, z), ("air", ()))[0]

    def connect_panes(self):
        sides = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}
        for (x, y, z), (n, _) in list(self.b.items()):
            if n.endswith(("_pane", "_fence", "_hedge")) or n == "iron_bars":
                props = {}
                for side, (dx, dz) in sides.items():
                    o = self.get(x + dx, y, z + dz)
                    solid = o.endswith(("_pane", "concrete", "quartz", "_block", "stone")) or o == "iron_bars" or o.endswith(("_fence", "_hedge"))
                    props[side] = "true" if solid else "false"
                self.set(x, y, z, n, **dict(dict(self.b[x, y, z][1]), **props))

    def save(self, path):
        palette, blocks = [], []
        for pos, state in sorted(self.b.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
            if state not in palette:
                palette.append(state)
            blocks.append({"pos": list(pos), "state": palette.index(state)})
        pal = []
        for n, props in palette:
            entry = {"Name": n if ":" in n else "minecraft:" + n}
            if props:
                entry["Properties"] = dict(props)
            pal.append(entry)
        root = {"DataVersion": 3955, "size": [self.w, self.h, self.d],
                "palette": pal, "blocks": blocks, "entities": []}
        with gzip.open(path, "wb") as f:
            f.write(b"\x0a" + name_("") + tag(root)[1])


# ---------- Piezas comunes ----------
def door(s, x, z, facing="north", hinge="left", kind="iron_door"):
    for y, half in ((1, "lower"), (2, "upper")):
        s.set(x, y, z, kind, facing=facing, half=half, hinge=hinge, open="false", powered="false")


def bed(s, x, z, color="white", y=1):
    """Cabecera al norte."""
    s.set(x, y, z, color + "_bed", facing="north", part="head", occupied="false")
    s.set(x, y, z + 1, color + "_bed", facing="north", part="foot", occupied="false")


def desk(s, x, z):
    s.set(x, 1, z, "smooth_quartz_slab", type="top", waterlogged="false")
    s.set(x, 1, z + 1, "birch_stairs", facing="south", half="bottom", shape="straight", waterlogged="false")


def shell(s, x1, z1, x2, z2, floors, wall="white_concrete", trim="gray_concrete", floor="smooth_stone"):
    """Volumen moderno: losa, pilares, ventanales corridos, techo plano con antepecho."""
    for f in range(floors):
        base = f * 4
        s.fill(x1, base, z1, x2, base, z2, floor)
        for y in range(base + 1, base + 4):
            for x in range(x1, x2 + 1):
                for z in range(z1, z2 + 1):
                    ex, ez = x in (x1, x2), z in (z1, z2)
                    if not (ex or ez):
                        continue
                    pillar = (ex and ez) or (ez and (x - x1) % 4 == 0) or (ex and (z - z1) % 4 == 0)
                    if y == base + 3 or pillar:
                        s.set(x, y, z, wall)
                    else:
                        s.set(x, y, z, AMBER_PANE)
    # Las lámparas van al final: si no, el suelo del piso siguiente las tapa.
    for f in range(floors):
        for x in range(x1 + 2, x2, 4):
            for z in range(z1 + 2, z2, 4):
                s.set(x, f * 4 + 4, z, AMBER_LIGHT)
    s.shells = getattr(s, "shells", []) + [(x1, z1, x2, z2, floors)]
    top = floors * 4
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if s.get(x, top, z) != AMBER_LIGHT:
                s.set(x, top, z, "light_gray_concrete")
            if x in (x1, x2) or z in (z1, z2):
                s.set(x, top, z, trim)
                s.set(x, top + 1, z, trim)


def entrance(s, cx, z, width=5, color="gray_concrete"):
    """Puerta doble con marquesina hacia el sur."""
    s.fill(cx - 2, 1, z, cx + 1, 3, z, color)
    door(s, cx - 1, z, hinge="right")
    door(s, cx, z, hinge="left")
    # Botones a ambos lados del muro, junto a cada hoja: fuera (sur) y dentro (norte).
    for x in (cx - 2, cx + 1):
        for dz, side in ((1, "south"), (-1, "north")):
            s.set(x, 2, z + dz, "stone_button", face="wall", facing=side, powered="false")
    half = width // 2
    s.fill(cx - half - 1, 3, z + 1, cx + half, 3, z + 2, "smooth_stone_slab", type="bottom", waterlogged="false")


def stairwell(s, x, z, floors):
    for y in range(1, floors * 4 + 1):
        s.set(x, y, z, "ladder", facing="east", waterlogged="false")
        s.set(x - 1, y, z, "white_concrete")


# ---------- Create Deco ----------
def cage_lamp(s, x, y, z, facing="up", metal="andesite"):
    # inverted=true + lit=true: encendida sin redstone.
    s.set(x, y, z, "createdeco:yellow_%s_lamp" % metal, facing=facing, inverted="true", lit="true", waterlogged="false")


def fence(s, cells):
    """Reja de malla; las conexiones se calculan al guardar."""
    for x, z in cells:
        s.set(x, 1, z, "createdeco:andesite_mesh_fence", up="false", north="false", south="false",
              east="false", west="false", waterlogged="false")


def planter(s, x, z):
    s.set(x, 1, z, "azalea_leaves", persistent="true", distance="1", waterlogged="false")


def roof(s, x1, z1, x2, z2, top):
    """Equipos de azotea (solo nivel 3)."""
    for x in (x1 + 2, x1 + 3):
        s.set(x, top + 1, z1 + 2, "createdeco:industrial_iron_hull", facing="up")
    s.fill(x2 - 2, top + 1, z1 + 2, x2 - 2, top + 2, z1 + 2, "createdeco:andesite_support",
           facing="up", waterlogged="false")
    cage_lamp(s, x2 - 2, top + 3, z1 + 2)


# ---------- Refurbished Furniture ----------
def furn(s, x, y, z, name, facing=None, **props):
    """facing = lado del respaldo o fondo (north: pegado al muro norte, se usa mirando al norte).
    En sillas y sofás, quien se sienta mira hacia el lado contrario."""
    if facing:
        props["facing"] = facing
    s.set(x, y, z, "refurbished_furniture:" + name, **props)


def office(s, x, y, z):
    furn(s, x, y, z, "oak_desk", "north")
    furn(s, x, y + 1, z, "computer", "north")
    furn(s, x, y, z + 1, "oak_chair", "south", tucked="false")


def hedge(s, x, z):
    s.set(x, 1, z, "refurbished_furniture:oak_hedge", north="false", south="false",
          east="false", west="false", waterlogged="false")


# ---------- Edificios (frente al sur). level = pisos ----------
STYLES = (("white_concrete", "gray_concrete", "birch_planks"),
          ("bricks", "white_concrete", "spruce_planks"),
          ("light_gray_concrete", "cyan_terracotta", "oak_planks"),
          ("smooth_sandstone", "brown_concrete", "dark_oak_planks"))


def casa(level=2, variant=0):
    wall, trim, floor = STYLES[variant]
    s = S(13, level * 4 + 4, 13)
    s.fill(0, 0, 0, 12, 0, 12, "grass_block", snowy="false")
    door_x = (6, 4, 8, 6)[variant]
    s.fill(door_x - 1, 0, 10, door_x, 0, 12, "smooth_stone")
    x2 = 9 if variant == 3 else 11  # la variante 3 deja un jardín lateral
    shell(s, 1, 1, x2, 9, level, wall=wall, trim=trim, floor=floor)
    entrance(s, door_x, 9, width=(3, 3, 3, 5)[variant], color=trim)
    cage_lamp(s, door_x + 2, 2, 10, "south")
    if level > 1:
        stairwell(s, 3, 2, level - 1)
    for f in range(level):
        for x in (5, 7):
            bed(s, x, 2, y=f * 4 + 1, color=("white", "red", "blue", "green")[variant])
    sofa = ("gray", "white", "blue", "light_gray")[variant]
    for i, item in enumerate(("light_fridge", "light_stove", "white_kitchen_sink", "white_kitchen_drawer")):
        furn(s, x2 - 1, 1, 5 + i, item, "east")
    # En la variante 1 la puerta está en x=3: un solo asiento para no taparla.
    for x in ((2,) if variant == 1 else (2, 3)):
        furn(s, x, 1, 8, sofa + "_sofa", "south", shape="default")
    furn(s, 2, 1, 6, "television", "north")
    table = 6 if variant == 3 else 7  # la casa estrecha tiene la cocina en x=8
    furn(s, table, 1, 6, "oak_table")
    furn(s, table - 1, 1, 6, "oak_chair", "west", tucked="false")
    furn(s, table + 1, 1, 6, "oak_chair", "east", tucked="false")
    for f in range(level):
        furn(s, min(9, x2 - 1), f * 4 + 1, 2, "oak_drawer", "north")
    if variant == 1:  # chimenea
        s.fill(x2 - 1, level * 4, 2, x2 - 1, level * 4 + 2, 2, "bricks")
    if variant == 2:  # balcón corrido
        for f in range(1, level):
            s.fill(1, f * 4, 10, 11, f * 4, 10, "smooth_stone")
            for x in range(1, 12):
                s.set(x, f * 4 + 1, 10, "createdeco:andesite_mesh_fence", up="false", north="false",
                      south="false", east="false", west="false", waterlogged="false")
    if variant == 3:
        fence(s, [(12, z) for z in range(0, 13)])
        for z in (2, 4, 6, 8):
            planter(s, 11, z)
    for x in (1, 11):
        planter(s, x, 11)
    if level == 3:
        roof(s, 1, 1, x2, 9, level * 4)
    return s


def ayuntamiento(level=3):
    s = S(17, level * 4 + 7, 17)
    s.fill(0, 0, 0, 16, 0, 16, "smooth_stone")
    shell(s, 1, 1, 15, 13, level, trim="blue_concrete", floor="polished_andesite")
    entrance(s, 8, 13, width=7, color="blue_concrete")
    if level > 1:
        stairwell(s, 3, 3, level - 1)
    s.fill(5, 1, 5, 11, 1, 5, "smooth_quartz_slab", type="top", waterlogged="false")
    s.set(8, 1, 3, "lectern", facing="north", has_book="false", powered="false")
    for f in range(level):
        for x in (5, 8, 11):
            office(s, x, f * 4 + 1, 8)
    for x in (12, 13):
        furn(s, x, 1, 11, "blue_sofa", "south", shape="default")
    for x in (2, 14):
        planter(s, x, 15)
        cage_lamp(s, x, 1, 16)
    top = level * 4
    s.fill(8, top + 1, 7, 8, top + 4, 7, "createdeco:andesite_support", facing="up", waterlogged="false")
    cage_lamp(s, 8, top + 5, 7)
    if level == 3:
        roof(s, 1, 1, 15, 13, top)
    return s


def escuela(level=2):
    s = S(23, level * 4 + 4, 19)
    s.fill(0, 0, 0, 22, 0, 18, "smooth_stone")
    shell(s, 1, 1, 21, 11, level, trim="yellow_concrete", floor="birch_planks")
    entrance(s, 11, 11, color="yellow_concrete")
    if level > 1:
        stairwell(s, 3, 2, level - 1)
    for f in range(level):
        y = f * 4 + 1
        s.fill(7, y, 1, 15, y + 1, 1, "black_concrete")
        for x in (5, 8, 11, 14, 17):
            for z in (4, 7):
                furn(s, x, y, z, "oak_desk", "north")
                furn(s, x, y, z + 1, "oak_chair", "south", tucked="false")
    s.fill(2, 0, 13, 20, 0, 17, "orange_concrete")
    s.fill(11, 0, 13, 11, 0, 17, "white_concrete")
    s.fill(10, 0, 12, 11, 0, 13, "smooth_stone")
    fence(s, [(x, z) for x in (0, 22) for z in range(12, 19)])
    top = level * 4
    # Campanario: una torre esbelta distingue la escuela desde lejos.
    s.fill(18, top + 1, 3, 18, top + 3, 3, "yellow_concrete")
    s.fill(17, top + 4, 2, 19, top + 4, 4, "gray_concrete")
    cage_lamp(s, 18, top + 5, 3)
    if level == 3:
        roof(s, 1, 1, 21, 11, top)
    return s


def hospital(level=3):
    s = S(23, level * 4 + 4, 19)
    s.fill(0, 0, 0, 22, 0, 18, "smooth_stone")
    shell(s, 1, 1, 21, 13, level, trim="red_concrete", floor="smooth_quartz")
    entrance(s, 11, 13, width=9, color="red_concrete")
    if level > 1:
        stairwell(s, 3, 2, level - 1)
    for f in range(level):
        for x in (5, 8, 14, 17, 19):
            bed(s, x, 2, y=f * 4 + 1)
    s.set(11, 1, 6, "brewing_stand", has_bottle_0="false", has_bottle_1="false", has_bottle_2="false")
    s.set(12, 1, 6, "cauldron")
    for f in range(level):
        for x in (6, 9, 15):
            furn(s, x, f * 4 + 1, 2, "white_kitchen_drawer", "north")
    for x in (5, 6, 16, 17):
        furn(s, x, 1, 11, "white_sofa", "south", shape="default")
    for z in (6, 7):
        furn(s, 20, 1, z, "white_basin", "east")
    for x in (3, 19):
        cage_lamp(s, x, 1, 16)
        planter(s, x, 17)
    top = level * 4
    if level > 1:  # cruz en la fachada
        s.fill(10, top - 3, 13, 12, top - 1, 13, "white_concrete")
        s.fill(11, top - 3, 13, 11, top - 1, 13, "red_concrete")
        s.fill(10, top - 2, 13, 12, top - 2, 13, "red_concrete")
    if level < 3:  # cruz roja en la azotea: se lee hospital desde la vista RTS
        s.fill(8, top, 4, 14, top, 4, "white_concrete")
        s.fill(10, top, 2, 12, top, 6, "white_concrete")
        s.fill(11, top, 2, 11, top, 6, "red_concrete")
        s.fill(10, top, 4, 12, top, 4, "red_concrete")
    if level == 3:  # helipuerto
        s.fill(7, top, 3, 15, top, 11, "gray_concrete")
        s.fill(9, top, 5, 9, top, 9, "white_concrete")
        s.fill(13, top, 5, 13, top, 9, "white_concrete")
        s.fill(10, top, 7, 12, top, 7, "white_concrete")
        for x, z in ((7, 3), (15, 3), (7, 11), (15, 11)):
            cage_lamp(s, x, top + 1, z)
    return s


def deposito(level=2):
    h = 3 + level * 2
    s = S(19, h + 4, 17)
    s.fill(0, 0, 0, 18, 0, 16, "gray_concrete")
    s.fill(1, 1, 1, 17, h, 11, "light_gray_concrete")
    s.fill(2, 1, 2, 16, h - 1, 10, "air")
    for x in range(1, 18, 4):
        s.fill(x, 1, 11, x, h, 11, "createdeco:industrial_iron_hull", facing="south")
        s.fill(x, 1, 1, x, h, 1, "gray_concrete")
    for x1 in (2, 10):
        s.fill(x1, 1, 11, x1 + 2, 3, 11, "air")
        s.fill(x1, 4, 11, x1 + 2, 4, 11, "yellow_concrete")
        s.fill(x1, 0, 12, x1 + 2, 0, 16, "black_concrete")
        cage_lamp(s, x1 + 1, 4, 12, "south", "industrial_iron")
    s.fill(1, h + 1, 1, 17, h + 1, 11, "cyan_terracotta")
    for x in (4, 9, 14):
        s.fill(x, h, 3, x, h, 9, AMBER_LIGHT)
    if level >= 2:  # respiraderos de cubierta
        for x in (4, 9, 14):
            s.fill(x, h + 2, 5, x, h + 3, 5, "createdeco:industrial_iron_hull", facing="up")
    for x in range(3, 16, 2):
        for y in range(1, level + 1):
            s.set(x, y, 3, "barrel", facing="up", open="false")
    if level == 3:
        roof(s, 1, 1, 17, 11, h + 1)
    fence(s, [(x, z) for x in (0, 18) for z in range(0, 17)])
    return s


def refugio():
    """Edificio abandonado con barricada: aquí aparecen civiles por rescatar."""
    s = S(11, 8, 11)
    s.fill(0, 0, 0, 10, 0, 10, "gravel")
    shell(s, 1, 1, 9, 8, 1, wall="light_gray_concrete", floor="stone_bricks")
    door(s, 5, 8, kind="spruce_door")
    for x, y, z in ((2, 1, 8), (2, 2, 8), (3, 2, 8), (7, 2, 8), (9, 1, 4), (9, 2, 4), (1, 2, 3)):
        s.set(x, y, z, "spruce_planks")
    for x, y, z in ((8, 4, 2), (7, 4, 2), (8, 4, 3), (8, 5, 1), (9, 5, 1), (9, 3, 1), (3, 4, 6)):
        s.set(x, y, z, "air")
    for x, z in ((3, 9), (4, 10), (7, 9), (0, 6)):
        s.set(x, 1, z, "cobblestone_wall", up="true", north="none", south="none",
              east="none", west="none", waterlogged="false")
    for x, y, z in ((2, 1, 2), (3, 1, 2), (8, 1, 7)):
        s.set(x, y, z, "cobweb")
    bed(s, 6, 2, "brown")
    s.set(5, 1, 2, "barrel", facing="up", open="false")
    return s


# ---------- Calles 15x15: acera 3 | carril 4 | línea 1 | carril 4 | acera 3 ----------
ASPHALT, WALK = "gray_concrete", "smooth_stone"


def post(s, x, z):
    s.fill(x, 1, z, x, 4, z, "createdeco:andesite_support", facing="up", waterlogged="false")


def lamp(s, x, z, dx, dz):
    post(s, x, z)
    s.set(x, 5, z, "polished_andesite")
    cage_lamp(s, x + dx, 5, z + dz, {(0, 1): "south", (0, -1): "north", (1, 0): "east", (-1, 0): "west"}[dx, dz])


def road(arms):
    """arms: subconjunto de 'nsew' hacia donde sale la calle."""
    s = S(15, 7, 15)
    s.fill(0, 0, 0, 14, 0, 14, WALK)
    s.fill(3, 0, 3, 11, 0, 11, ASPHALT)

    def put(arm, along, across, name):
        x, z = {"n": (across, along), "s": (across, 14 - along),
                "w": (along, across), "e": (14 - along, across)}[arm]
        s.set(x, 0, z, name)

    for arm in arms:
        for along in range(0, 3):
            for across in range(3, 12):
                put(arm, along, across, ASPHALT)
    return s, put


def recta(crosswalk=False):
    s, put = road("ew")
    for x in range(15):
        if x % 5 < 3:
            s.set(x, 0, 7, "yellow_concrete")
    if crosswalk:
        s.fill(4, 0, 3, 10, 0, 11, ASPHALT)
        for z in range(3, 12, 2):
            s.fill(5, 0, z, 9, 0, z, "white_concrete")
        s.fill(3, 0, 8, 3, 0, 11, "white_concrete")
        s.fill(11, 0, 3, 11, 0, 6, "white_concrete")
    else:
        lamp(s, 7, 1, 0, 1)
        lamp(s, 7, 13, 0, -1)
    return s


BUILDINGS = {"ayuntamiento": ayuntamiento, "casa": casa, "escuela": escuela,
             "hospital": hospital, "deposito": deposito, "refugio": refugio}

# ---------- Más edificios ----------
def pad(w, level, d, ground="smooth_stone", extra=6):
    s = S(w, level * 4 + extra, d)
    s.fill(0, 0, 0, w - 1, 0, d - 1, ground, **({"snowy": "false"} if ground == "grass_block" else {}))
    return s


def block_building(w, d, level, wall, trim, floor="smooth_stone", extra=6, ground="smooth_stone"):
    s = pad(w, level, d, ground, extra)
    x2, z2 = w - 2, d - 4
    shell(s, 1, 1, x2, z2, level, wall=wall, trim=trim, floor=floor)
    entrance(s, w // 2, z2, color=trim)
    if level > 1:
        stairwell(s, 3, 2, level - 1)
    if level == 3:
        roof(s, 1, 1, x2, z2, level * 4)
    return s


def comisaria(level=2):
    s = block_building(19, 17, level, "white_concrete", "blue_concrete")
    for x in (5, 8, 11):
        office(s, x, 1, 5)
    fence(s, [(x, 3) for x in range(13, 17)])
    cage_lamp(s, 5, 2, 14, "south")
    cage_lamp(s, 13, 2, 14, "south")
    top = level * 4
    # Baliza azul sobre mástil: comisaría reconocible en la silueta.
    s.fill(9, top + 1, 3, 9, top + 3, 3, "blue_concrete")
    cage_lamp(s, 9, top + 4, 3, "up", "industrial_iron")
    return s


def cuartel(level=2):
    s = block_building(21, 19, level, "green_terracotta", "gray_concrete", "polished_andesite")
    for f in range(level):
        for x in (6, 9, 12, 15, 17):
            bed(s, x, 3, y=f * 4 + 1, color="green")
    fence(s, [(x, 18) for x in range(21) if not 8 <= x <= 12])
    fence(s, [(x, z) for x in (0, 20) for z in range(14, 19)])
    top = level * 4
    # Mástil con bandera verde oliva en la azotea.
    s.fill(10, top + 1, 3, 10, top + 6, 3, "gray_concrete")
    s.fill(11, top + 5, 3, 13, top + 6, 3, "green_wool")
    return s


def bomberos(level=2):
    s = block_building(19, 17, level, "red_concrete", "white_concrete")
    for x1 in (2, 13):
        s.fill(x1, 1, 13, x1 + 3, 3, 13, "createdeco:industrial_iron_hull", facing="south")
        s.fill(x1, 0, 14, x1 + 3, 0, 16, "black_concrete")
    top = level * 4
    # Torre de secado de mangueras: silueta alta y a rayas rojo/blanco.
    for y in range(top + 1, top + 6 + level):
        s.set(16, y, 3, "white_concrete" if (y - top) % 2 == 0 else "red_concrete")
    s.fill(15, top + 6 + level, 2, 17, top + 6 + level, 4, "gray_concrete")
    cage_lamp(s, 16, top + 7 + level, 3, "up", "industrial_iron")
    return s


def mercado(level=2):
    s = block_building(13, 13, level, "white_concrete", "orange_concrete", "polished_andesite")
    for x in (3, 9):
        for z in (3, 5):
            s.set(x, 1, z, "barrel", facing="up", open="false")
            furn(s, x + 1, 1, z, "white_kitchen_drawer", "north")
    for i, x in enumerate(range(3, 10)):
        s.set(x, 4, 10, ("white_wool", "orange_wool")[i % 2])
    return s


def apartamentos(level=2):
    floors = level * 2
    s = pad(13, floors, 13, "smooth_stone", extra=8)
    shell(s, 1, 1, 11, 9, floors, wall="smooth_sandstone", trim="cyan_terracotta", floor="birch_planks")
    entrance(s, 6, 9, width=3, color="cyan_terracotta")
    stairwell(s, 3, 2, floors - 1)
    for f in range(floors):
        for x in (5, 7, 9):
            bed(s, x, 2, y=f * 4 + 1, color="light_blue")
        if f:
            s.fill(1, f * 4, 10, 11, f * 4, 10, "smooth_stone")
            for x in range(1, 12):
                s.set(x, f * 4 + 1, 10, "createdeco:andesite_mesh_fence", up="false", north="false",
                      south="false", east="false", west="false", waterlogged="false")
    roof(s, 1, 1, 11, 9, floors * 4)
    top = floors * 4
    # Tanque de agua en la azotea: los bloques de vivienda se reconocen por su remate.
    for dx, dz in ((0, 0), (2, 0), (0, 2), (2, 2)):
        s.fill(8 + dx, top + 1, 6 + dz, 8 + dx, top + 2, 6 + dz, "createdeco:industrial_iron_hull", facing="up")
    s.fill(7, top + 3, 5, 10, top + 5, 8, "light_gray_concrete")
    s.set(8, top + 6, 6, "createdeco:industrial_iron_hull", facing="up")
    return s


def torre(level=2):
    h = 6 + level * 3
    s = S(13, h + 6, 13)
    s.fill(0, 0, 0, 12, 0, 12, "gravel")
    for x in (4, 8):
        for z in (4, 8):
            s.fill(x, 1, z, x, h, z, "createdeco:industrial_iron_hull", facing="south")
    for y in range(4, h, 4):
        s.fill(4, y, 4, 8, y, 4, "createdeco:andesite_support", facing="east", waterlogged="false")
        s.fill(4, y, 8, 8, y, 8, "createdeco:andesite_support", facing="east", waterlogged="false")
    s.fill(3, h, 3, 9, h, 9, "polished_andesite")
    for i in range(3, 10):
        for x, z in ((i, 3), (i, 9), (3, i), (9, i)):
            s.set(x, h + 1, z, "createdeco:andesite_mesh_fence", up="false", north="false",
                  south="false", east="false", west="false", waterlogged="false")
    s.fill(3, h + 4, 3, 9, h + 4, 9, "gray_concrete")
    for x in (3, 9):
        for z in (3, 9):
            s.fill(x, h + 1, z, x, h + 3, z, "createdeco:andesite_support", facing="up", waterlogged="false")
    cage_lamp(s, 6, h + 5, 6)
    s.fill(6, 1, 6, 6, h, 6, "ladder", facing="south", waterlogged="false")
    s.fill(6, 1, 5, 6, h, 5, "gray_concrete")
    fence(s, [(x, z) for x in range(1, 12) for z in (1, 11) if not (z == 11 and 5 <= x <= 7)])
    fence(s, [(x, z) for x in (1, 11) for z in range(2, 11)])
    return s


def invernadero(level=2):
    s = pad(13, 1, 13, "coarse_dirt", 5 + level)
    for x in range(1, 12):
        for z in range(1, 10):
            if x in (1, 11) or z in (1, 9):
                for y in range(1, 2 + level):
                    s.set(x, y, z, "white_concrete" if x in (1, 6, 11) else "glass")
            s.set(x, 2 + level, z, "glass")
    s.fill(6, 1, 9, 6, 2, 9, "air")
    for x in (2, 4, 6, 8, 10):  # luces de cultivo ámbar en los pasillos
        for z in (3, 7):
            s.set(x, 0, z, AMBER_LIGHT)
    for x in (3, 5, 7, 9):
        s.fill(x, 0, 2, x, 0, 8, "moss_block")
        s.fill(x, 1, 2, x, 1, 8, "flowering_azalea_leaves" if x % 4 == 1 else "azalea_leaves",
               persistent="true", distance="1", waterlogged="false")
    return s


def agua(level=2):
    h = 7 + level * 2
    s = S(13, h + 8, 13)
    s.fill(0, 0, 0, 12, 0, 12, "gravel")
    for x in (3, 9):
        for z in (3, 9):
            s.fill(x, 1, z, x, h, z, "createdeco:andesite_support", facing="up", waterlogged="false")
    for y in range(h, h + 3 + level):
        for x in range(2, 11):
            for z in range(2, 11):
                if abs(x - 6) + abs(z - 6) <= 6:
                    s.set(x, y, z, "light_blue_terracotta" if y == h + 1 else "white_concrete")
    s.fill(6, 1, 6, 6, h - 1, 6, "createdeco:industrial_iron_hull", facing="south")
    cage_lamp(s, 6, h + 3 + level, 6)
    return s


def gasolinera(level=2):
    s = pad(13, 1, 13, "gray_concrete", 4)
    shell(s, 1, 1, 11, 5, 1, wall="white_concrete", trim="red_concrete")
    entrance(s, 6, 5, width=3, color="red_concrete")
    for x in range(3, 10):  # estantería y mostrador de la tienda
        furn(s, x, 1, 2, "white_kitchen_drawer", "north")
    furn(s, 9, 1, 4, "oak_desk", "west")
    furn(s, 9, 2, 4, "computer", "west")
    for x in (2, 10):
        s.fill(x, 1, 10, x, 4, 10, "createdeco:andesite_support", facing="up", waterlogged="false")
    s.fill(1, 5, 7, 11, 5, 12, "white_concrete")
    s.fill(1, 5, 12, 11, 5, 12, "red_concrete")
    for x in range(4, 4 + level * 2, 2):
        # Surtidor: estación de carga de Superb Warfare sobre un pedestal (sin el mod queda el pedestal).
        s.set(x, 1, 9, "createdeco:industrial_iron_hull", facing="south")
        s.set(x, 2, 9, "superbwarfare:charging_station", facing="south", show_range="false")
    for x in (3, 9):
        cage_lamp(s, x, 4, 11, "down")
    return s


def radar(level=2):
    """Caseta de operadores con un mástil y una antena parabólica en la azotea."""
    s = block_building(13, 13, level, "light_gray_concrete", "cyan_concrete", "polished_andesite", extra=12)
    top = level * 4
    for x in (4, 8):  # consolas de vigilancia
        office(s, x, 1, 3)
    s.fill(6, top + 1, 5, 6, top + 5, 5, "createdeco:industrial_iron_hull", facing="south")
    # plato: un disco que se curva hacia el sur
    for dx in range(-3, 4):
        for dy in range(-3, 4):
            d = dx * dx + dy * dy
            if d <= 10:
                s.set(6 + dx, top + 8 + dy, 6 if d <= 4 else 7, "smooth_quartz")
    s.set(6, top + 8, 7, "iron_bars")  # alimentador
    s.set(6, top + 8, 8, "cyan_concrete")  # acento tecnológico propio, no rojo de amenaza
    for x, z in ((2, 2), (10, 2)):
        s.fill(x, top + 1, z, x, top + 2, z, "iron_bars")
        cage_lamp(s, x, top + 3, z)
    cage_lamp(s, 3, 2, 10, "south")
    cage_lamp(s, 9, 2, 10, "south")
    return s


EXTRA = {"radar": radar, "comisaria": comisaria, "cuartel": cuartel, "bomberos": bomberos, "mercado": mercado,
         "apartamentos": apartamentos, "torre": torre, "invernadero": invernadero, "agua": agua,
         "gasolinera": gasolinera}


def planta(level=2):
    """Subestación: sala de control, transformadores y patio cercado."""
    s = pad(21, level, 19, "gravel")
    shell(s, 1, 1, 9, 11, level, wall="light_gray_concrete", trim="yellow_concrete")
    entrance(s, 5, 11, width=3, color="yellow_concrete")
    if level > 1:
        stairwell(s, 3, 2, level - 1)
    for i in range(level):
        x = 11 + i * 3
        s.fill(x, 1, 3, x + 1, 3, 5, "createdeco:industrial_iron_hull", facing="south")
        for z in (3, 5):
            s.set(x, 4, z, "lightning_rod", facing="up", powered="false", waterlogged="false")
        s.fill(x, 0, 2, x + 1, 0, 8, "yellow_concrete")
    fence(s, [(x, z) for x in (10, 20) for z in range(1, 13)])
    fence(s, [(x, 1) for x in range(11, 20)])
    return s


EXTRA["planta"] = planta
BUILDINGS["planta"] = planta


# ---------- Investigación y edificios de las armas de fuego ----------
def laboratorio(level=2):
    s = block_building(21, 19, level, "white_concrete", "cyan_concrete", "smooth_quartz", extra=9)
    for f in range(level):
        y = f * 4 + 1
        for x in (6, 9, 12, 15):  # mesas de ensayo
            s.set(x, y, 5, "smooth_quartz_slab", type="top", waterlogged="false")
            if x % 2:
                s.set(x, y + 1, 5, "brewing_stand", has_bottle_0="true", has_bottle_1="false",
                      has_bottle_2="true")
            else:
                s.set(x, y + 1, 5, "end_rod", facing="up")
        for x in range(6, 17):
            s.set(x, y, 2, "bookshelf")
        for x in (8, 12):
            office(s, x, y, 9)
        s.set(17, y, 9, "cauldron")
    top = level * 4
    for r, dy in ((3, 1), (3, 2), (2, 3), (1, 4)):  # cúpula del observatorio
        for x in range(13 - r, 14 + r):
            for z in range(8 - r, 9 + r):
                if max(abs(x - 13), abs(z - 8)) == r or dy == 4:
                    s.set(x, top + dy, z, "light_blue_stained_glass")
    cage_lamp(s, 13, top + 1, 8)
    s.fill(13, top + 5, 8, 13, top + 6, 8, "end_rod", facing="up")
    for x in (3, 17):
        cage_lamp(s, x, 1, 17)
        planter(s, x, 16)
    return s


def fusileria(level=2):
    """Cuartel de fusileros al fondo y campo de tiro delante."""
    s = pad(23, level, 25, "coarse_dirt")
    shell(s, 1, 1, 21, 10, level, wall="smooth_sandstone", trim="brown_concrete", floor="spruce_planks")
    entrance(s, 11, 10, color="brown_concrete")
    if level > 1:
        stairwell(s, 3, 2, level - 1)
    for f in range(level):
        y = f * 4 + 1
        for x in (6, 9, 12, 15, 18):
            bed(s, x, 2, y=y, color="brown")
        for x in range(14, 20):
            s.set(x, y, 8, "barrel", facing="up", open="false")
    s.fill(9, 0, 11, 13, 0, 24, "smooth_stone")
    for x0 in (2, 15):  # dos carriles de tiro a cada lado del camino
        for x in (x0 + 1, x0 + 4):
            s.fill(x, 1, 13, x, 1, 13, "hay_block", axis="y")
            s.set(x, 2, 13, "target", power="0")
            s.fill(x - 1, 1, 21, x + 1, 1, 21, "cut_sandstone_slab", type="bottom", waterlogged="false")
        s.fill(x0, 1, 12, x0 + 5, 2, 12, "spruce_planks")
    fence(s, [(x, z) for x in (0, 22) for z in range(11, 25)])
    if level >= 2:
        for x in (1, 21):
            post(s, x, 17)
            cage_lamp(s, x, 5, 17)
    if level == 3:
        roof(s, 1, 1, 21, 10, level * 4)
    return s


def armeria(level=2):
    """Búnker compacto con taller de armas."""
    s = pad(13, level, 13, "gray_concrete")
    shell(s, 1, 1, 11, 9, level, wall="light_gray_concrete", trim="black_concrete", floor="polished_andesite")
    for f in range(level):  # aspilleras en lugar de ventanales
        for y in range(f * 4 + 1, f * 4 + 4):
            for x in range(1, 12):
                for z in range(1, 10):
                    if s.get(x, y, z) == AMBER_PANE:
                        s.set(x, y, z, *(("iron_bars",) if y == f * 4 + 2 else ("gray_concrete",)))
    entrance(s, 6, 9, width=3, color="black_concrete")
    if level > 1:
        stairwell(s, 3, 2, level - 1)
    for f in range(level):
        y = f * 4 + 1
        for x in range(5, 11):
            s.set(x, y, 2, "barrel", facing="south", open="false")
        s.set(9, y, 5, "smithing_table")
        s.set(9, y, 6, "anvil", facing="north")
        s.set(2, y, 6, "grindstone", face="floor", facing="east")
    for x in (1, 2, 3, 9, 10, 11):  # sacos terreros
        s.set(x, 1, 11, "cut_sandstone")
        if x % 2:
            s.set(x, 2, 11, "cut_sandstone_slab", type="bottom", waterlogged="false")
    for x in (3, 9):
        cage_lamp(s, x, 2, 10, "south", "industrial_iron")
    if level == 3:
        roof(s, 1, 1, 11, 9, level * 4)
    return s


def francotiradores(level=2):
    """Refugio camuflado con un puesto de tiro elevado."""
    top = 7 + level * 3
    s = S(13, top + 6, 13)
    s.fill(0, 0, 0, 12, 0, 12, "coarse_dirt")
    shell(s, 1, 1, 11, 8, 1, wall="green_terracotta", trim="brown_concrete", floor="spruce_planks")
    entrance(s, 6, 8, width=3, color="brown_concrete")
    for x in (7, 9):
        bed(s, x, 2, color="green")
    s.set(2, 1, 6, "barrel", facing="up", open="false")
    for x in (2, 6):  # pilares de la plataforma
        for z in (2, 6):
            s.fill(x, 5, z, x, top - 1, z, "stripped_spruce_log", axis="y")
    s.fill(1, top, 1, 7, top, 7, "spruce_planks")
    for i in range(1, 8):
        for x, z in ((i, 1), (i, 7), (1, i), (7, i)):
            s.set(x, top + 1, z, "green_terracotta")
    for x in (1, 7):
        for z in (1, 7):
            s.fill(x, top + 2, z, x, top + 3, z, "stripped_spruce_log", axis="y")
    s.fill(1, top + 4, 1, 7, top + 4, 7, "green_terracotta")
    s.fill(3, 1, 3, 3, top + 1, 3, "ladder", facing="east", waterlogged="false")
    s.fill(2, 1, 3, 2, top - 1, 3, "stripped_spruce_log", axis="y")
    s.set(3, top + 1, 3, "air")
    cage_lamp(s, 4, top + 5, 4)
    for x in (2, 10):  # dianas y matorrales en el patio
        s.set(x, 1, 11, "hay_block", axis="y")
        s.set(x, 2, 11, "target", power="0")
    for x in (1, 3, 9, 11):
        planter(s, x, 10)
    if level >= 2:
        fence(s, [(x, z) for x in (0, 12) for z in range(0, 13)])
    if level == 3:
        for x in (9, 10):
            s.set(x, 5, 3, "createdeco:industrial_iron_hull", facing="up")
    return s


# ---------- Mobiliario de las paredes laterales, según el uso del edificio ----------
F = "refurbished_furniture:"
MUEBLES = {
    "ayuntamiento": (F + "oak_drawer", "bookshelf", F + "oak_desk"),
    "escuela": ("bookshelf", F + "oak_drawer", "bookshelf"),
    "hospital": (F + "white_kitchen_drawer", F + "white_basin", "cauldron"),
    "comisaria": (F + "oak_desk", F + "oak_drawer", "iron_bars"),
    "cuartel": (F + "oak_drawer", "barrel", F + "oak_table"),
    "bomberos": ("barrel", "cauldron", F + "oak_table", F + "blue_stool"),
    "planta": (F + "oak_desk", "barrel", F + "oak_drawer"),
    "mercado": ("barrel", F + "white_kitchen_drawer", F + "oak_table"),
    "apartamentos": (F + "light_fridge", F + "light_stove", F + "white_kitchen_sink", F + "oak_table"),
    "gasolinera": (F + "white_kitchen_drawer", "barrel", F + "light_fridge"),
    "laboratorio": ("bookshelf", F + "white_kitchen_drawer", "cauldron"),
    "fusileria": ("barrel", F + "oak_drawer", F + "oak_table"),
    "armeria": ("barrel", "smithing_table"),
    "francotiradores": (F + "oak_drawer", F + "oak_table"),
}


def amueblar(name, s):
    items = MUEBLES.get(name)
    if not items:
        return s
    for x1, z1, x2, z2, floors in getattr(s, "shells", []):
        for f in range(floors):
            y, i = f * 4 + 1, 0
            for x, side in ((x1 + 1, "west"), (x2 - 1, "east")):
                for z in range(z1 + 2, z2 - 1, 2):
                    if s.get(x, y, z) != "air" or s.get(x, y - 1, z) == "air" or s.get(x, y + 1, z) == "ladder":
                        continue
                    n = items[i % len(items)]
                    i += 1
                    if n.startswith(F):
                        furn(s, x, y, z, n[len(F):], side)
                        if n.endswith("oak_desk"):
                            furn(s, x, y + 1, z, "computer", side)
                    elif n == "barrel":
                        s.set(x, y, z, n, facing="up", open="false")
                    elif n == "iron_bars":
                        s.fill(x, y, z, x, y + 1, z, n, north="true", south="true", east="false",
                               west="false", waterlogged="false")
                    else:
                        s.set(x, y, z, n)
    return s


NUEVOS = {"laboratorio": laboratorio, "fusileria": fusileria, "armeria": armeria,
          "francotiradores": francotiradores}
BUILDINGS.update(NUEVOS)


# ---------- Postes eléctricos ----------
def poste_madera():
    s = S(3, 10, 1)
    s.fill(0, 1, 0, 0, 7, 0, "stripped_spruce_log", axis="y")
    for x in (1, 2):
        s.set(x, 7, 0, "spruce_fence", north="false", south="false", east=str(x == 1).lower(),
              west="true", waterlogged="false")
    for x in (0, 2):
        s.set(x, 8, 0, "lightning_rod", facing="up", powered="false", waterlogged="false")
    return s


def poste_concreto():
    s = S(3, 12, 1)
    s.fill(0, 1, 0, 0, 9, 0, "light_gray_concrete")
    s.fill(1, 9, 0, 2, 9, 0, "iron_bars", waterlogged="false")
    s.set(1, 7, 0, "createdeco:industrial_iron_hull", facing="east")  # transformador
    for x in (0, 2):
        s.set(x, 10, 0, "end_rod", facing="up")
    return s


def torre_alta():
    s = S(5, 22, 5)
    for y in range(1, 19):
        o = 0 if y < 7 else (1 if y < 14 else 2)
        for x in {o, 4 - o}:
            for z in {o, 4 - o}:
                s.set(x, y, z, "createdeco:industrial_iron_hull", facing="south")
        if y in (6, 13):
            for i in range(o, 5 - o):
                for x, z in ((i, o), (i, 4 - o), (o, i), (4 - o, i)):
                    s.set(x, y, z, "createdeco:andesite_mesh_fence", up="false", north="false",
                          south="false", east="false", west="false", waterlogged="false")
    for y in (15, 18):
        s.fill(0, y, 2, 4, y, 2, "iron_bars", waterlogged="false")
    s.set(2, 19, 2, "lightning_rod", facing="up", powered="false", waterlogged="false")
    return s
BUILDINGS.update(EXTRA)

# ---------- Vista isométrica ----------
COLORS = {"stripped_spruce_log": (115, 85, 50), "spruce_fence": (115, 85, 50), "lightning_rod": (200, 120, 80),
          "end_rod": (240, 240, 230), "rtscolony:acometida": (80, 220, 255),
          "green_terracotta": (76, 83, 42), "glass": (190, 225, 235), "moss_block": (89, 109, 45),
          "flowering_azalea_leaves": (150, 110, 140), "coarse_dirt": (119, 85, 59), "white_wool": (233, 236, 236),
          "orange_wool": (240, 118, 20), "light_blue_terracotta": (113, 108, 137), "green_bed": (80, 110, 30),
          "sculk": (12, 45, 55), "mycelium": (111, 98, 101), "mossy_cobblestone": (100, 120, 90),
          "warped_wart_block": (22, 120, 122), "verdant_froglight": (180, 240, 170),
          "oak_log": (105, 82, 50), "refurbished_furniture:gray_sofa": (90, 95, 100), "refurbished_furniture:oak_hedge": (55, 110, 40), "refurbished_furniture:post_box": (200, 40, 40), "refurbished_furniture:recycle_bin": (50, 140, 80), "refurbished_furniture:oak_table": (162, 130, 78), "refurbished_furniture:blue_stool": (50, 70, 170), "refurbished_furniture:blue_trampoline": (40, 90, 210), "refurbished_furniture:oak_chair": (150, 115, 70), 
          "bricks": (150, 82, 65), "cyan_terracotta": (87, 92, 92), "smooth_sandstone": (222, 210, 160),
          "brown_concrete": (96, 60, 32), "spruce_planks": (115, 85, 50), "oak_planks": (162, 130, 78),
          "dark_oak_planks": (66, 43, 20), "azalea_leaves": (90, 130, 45), "blue_bed": (50, 60, 160),
          "green_bed": (80, 110, 30), "createdeco:andesite_support": (125, 135, 125),
          "createdeco:andesite_mesh_fence": (150, 160, 150), "createdeco:industrial_iron_hull": (80, 84, 92),
          "createdeco:yellow_andesite_lamp": (255, 225, 110), "createdeco:yellow_industrial_iron_lamp": (255, 225, 110),
          "white_concrete": (222, 226, 227), "gray_concrete": (62, 66, 70), "light_gray_concrete": (142, 142, 134),
          "smooth_stone": (165, 165, 165), "smooth_stone_slab": (165, 165, 165), "black_concrete": (20, 21, 25),
          "yellow_concrete": (240, 175, 22), "red_concrete": (150, 35, 35), "blue_concrete": (45, 47, 143),
          "orange_concrete": (220, 98, 10), "light_blue_stained_glass_pane": (125, 185, 220),
          "orange_stained_glass_pane": (255, 176, 84), "orange_stained_glass": (255, 176, 84),
          "shroomlight": (255, 180, 88), "redstone_block": (170, 28, 28), "redstone_lamp": (255, 196, 116),
          "cracked_stone_bricks": (105, 105, 105), "mossy_stone_bricks": (102, 122, 92),
          "exposed_copper": (162, 112, 78), "weathered_copper": (108, 153, 110),
          "waxed_exposed_copper": (162, 112, 78), "waxed_weathered_copper": (108, 153, 110),
          "green_wool": (84, 122, 54), "yellow_wool": (248, 198, 40), "blue_concrete": (45, 47, 143),
          "cyan_concrete": (21, 138, 145), "light_blue_stained_glass": (125, 185, 220),
          "birch_planks": (195, 178, 123), "birch_stairs": (195, 178, 123), "polished_andesite": (130, 134, 134),
          "smooth_quartz": (236, 232, 225), "smooth_quartz_slab": (236, 232, 225), "sea_lantern": (195, 235, 225),
          "iron_bars": (105, 108, 110), "iron_door": (195, 195, 195), "spruce_door": (105, 80, 48),
          "spruce_planks": (115, 85, 50), "grass_block": (100, 155, 60), "gravel": (128, 124, 122),
          "cyan_terracotta": (87, 92, 92), "barrel": (135, 100, 55), "oak_leaves": (60, 120, 40),
          "stone_bricks": (120, 120, 120), "cobblestone_wall": (105, 105, 105), "cobweb": (225, 225, 225),
          "white_bed": (235, 235, 235), "red_bed": (160, 40, 40), "brown_bed": (110, 75, 45),
          "daylight_detector": (60, 70, 110), "ladder": (150, 120, 70), "purple_concrete": (100, 32, 156), "purple_stained_glass": (150, 90, 190),
          "bookshelf": (150, 115, 70), "brewing_stand": (180, 160, 90), "cauldron": (70, 70, 75), "target": (225, 90, 90),
          "hay_block": (190, 160, 40), "cut_sandstone": (215, 200, 150), "cut_sandstone_slab": (215, 200, 150),
          "smithing_table": (55, 50, 65), "stone_button": (120, 120, 120), "anvil": (65, 65, 70), "grindstone": (140, 140, 140),
          "stripped_spruce_log": (115, 85, 50)}
LOW = ("_slab", "_bed", "daylight_detector", "_lamp", "_sofa", "_stool", "_table", "_trampoline")


def render(blocks, path, title, a=8):
    """blocks: {(x,y,z): nombre}. Cámara desde el sureste."""
    def iso(x, y, z):
        return ((x - z) * a, (x + z) * a / 2 - y * a)

    pts = [iso(x + i, y + j, z + k) for (x, y, z) in blocks for i in (0, 1) for j in (0, 1) for k in (0, 1)]
    mx, my = min(p[0] for p in pts), min(p[1] for p in pts)
    w = int(max(p[0] for p in pts) - mx) + 40
    h = int(max(p[1] for p in pts) - my) + 80
    img = Image.new("RGB", (w, h), (32, 36, 44))
    d = ImageDraw.Draw(img)
    for (x, y, z), n in sorted(blocks.items(), key=lambda i: (i[0][0] + i[0][2] + i[0][1], i[0][1])):
        c = COLORS.get(n, (200, 0, 200))
        t = 0.5 if n.endswith(LOW) else 1.0

        def p(i, j, k):
            u, v = iso(x + i, y + j * t, z + k)
            return (u - mx + 20, v - my + 60)

        for face, shade in ((((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)), 1.0),
                            (((0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)), 0.8),
                            (((1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)), 0.62)):
            d.polygon([p(*f) for f in face], fill=tuple(int(v * shade) for v in c))
    d.text((16, 14), title, fill=(255, 255, 255), font=ImageFont.load_default(size=28))
    img.save(path)
    return img


def solid(s, off=(0, 0, 0)):
    return {(x + off[0], y + off[1], z + off[2]): n for (x, y, z), (n, _) in s.b.items() if n != "air"}
