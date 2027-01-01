"""Genera modelos, texturas y vista previa de las tropas (requiere Pillow).
Uso, desde la carpeta del proyecto:  python tools/modelos.py"""
import math, random, pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/rtscolony/textures/entity/tropas"
JAVA = ROOT / "src/main/java/com/ejemplo/rtscolony/army/SoldierModels.java"

SKIN = (198, 150, 116); DARK = (38, 40, 44); IRON = (170, 176, 182); STEEL = (96, 104, 114)
GOLD = (222, 180, 60); LEATHER = (122, 84, 52); CLOTH = (150, 140, 116); RED = (168, 48, 44)
GREEN = (78, 104, 62); OLIVE = (108, 112, 68); BLUE = (58, 86, 140); WHITE = (226, 228, 230)
CYAN = (90, 220, 235); ORANGE = (222, 112, 32); ACID = (140, 210, 50); BROWN = (90, 60, 40)
WOOD = (150, 112, 68); PURPLE = (110, 70, 140); SNOW = (190, 225, 240)

PARTS = ["head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"]

def B(part, x, y, z, w, h, d, color):
    return (part, x, y, z, w, h, d, color)

def human(shirt, pants, boots=DARK, skin=SKIN, sleeve=None):
    sleeve = sleeve or shirt
    c = [B("head", -4, -8, -4, 8, 8, 8, skin),          # la cara y el pelo se pintan en la textura
         B("head", -1, -4, -5, 2, 2, 1, skin),           # nariz
         B("body", -4, 0, -2, 8, 12, 4, shirt),
         B("body", -3, -1, -3, 6, 2, 6, sleeve),         # cuello
         B("body", -4, 9, -3, 8, 2, 6, LEATHER), B("body", -1, 9, -4, 2, 2, 1, GOLD),  # cinturón y hebilla
         B("body", -4, 11, -3, 3, 3, 1, LEATHER), B("body", 1, 11, -3, 3, 3, 1, LEATHER),  # bolsas
         B("body", -3, 0, -3, 1, 9, 1, LEATHER), B("body", 2, 0, -3, 1, 9, 1, LEATHER)]  # correas
    for part, x in (("right_arm", -3), ("left_arm", -1)):
        c += [B(part, x, -2, -2, 4, 8, 4, sleeve), B(part, x, 5, -3, 4, 2, 6, LEATHER),  # puño
              B(part, x, 7, -2, 4, 3, 4, skin), B(part, x, 9, -3, 4, 1, 1, skin)]    # mano
    for part in ("right_leg", "left_leg"):
        c += [B(part, -2, 0, -2, 4, 8, 4, pants), B(part, -2, 4, -3, 4, 2, 1, DARK),  # rodillera
              B(part, -2, 7, -3, 4, 1, 6, LEATHER), B(part, -2, 8, -3, 4, 3, 5, boots),
              B(part, -2, 11, -4, 4, 1, 6, DARK)]                                     # suela
    return c

# ---- armas (van en la mano; apuntan hacia delante) ----
def sword():
    return [B("right_arm", -2, 8, -1, 2, 2, 3, BROWN), B("right_arm", -4, 7, -2, 6, 4, 1, GOLD),
            B("right_arm", -2, 8, -14, 1, 2, 12, IRON), B("right_arm", -2, 9, -15, 1, 1, 1, IRON)]
def spear():
    return [B("right_arm", -2, 8, -18, 1, 1, 28, WOOD), B("right_arm", -3, 7, -20, 3, 3, 2, STEEL),
            B("right_arm", -2, 8, -25, 1, 1, 5, IRON), B("right_arm", -2, 7, -17, 1, 3, 2, RED)]
def axe(part, x, length=13):
    return [B(part, x, 8, 3 - length, 1, 1, length, WOOD), B(part, x, 3, 2 - length, 1, 6, 4, STEEL),
            B(part, x, 2, 3 - length, 1, 1, 2, IRON)]
def halberd():
    return axe("right_arm", -2, 24) + [B("right_arm", -2, 8, -27, 1, 1, 6, IRON),
                                      B("right_arm", -2, 9, -21, 1, 3, 1, STEEL)]
def bow(part="left_arm", x=0):
    return [B(part, x, 9, -3, 1, 2, 6, LEATHER), B(part, x, 8, -8, 1, 1, 5, WOOD),
            B(part, x, 8, 3, 1, 1, 5, WOOD), B(part, x, 7, -9, 1, 1, 1, WOOD),
            B(part, x, 7, 8, 1, 1, 1, WOOD), B(part, x, 6, -8, 1, 1, 16, WHITE)]
def crossbow():
    return [B("right_arm", -2, 6, -3, 2, 11, 2, WOOD), B("right_arm", -7, 14, -3, 12, 2, 1, STEEL),
            B("right_arm", -7, 12, -3, 12, 1, 1, WHITE), B("right_arm", -1, 12, -4, 1, 8, 1, IRON)]

# ---- accesorios ----
def helmet(col, crest=None):
    c = [B("head", -4, -10, -4, 8, 1, 8, col), B("head", -5, -6, -5, 10, 1, 1, DARK),
         B("head", -5, -9, -5, 10, 3, 10, col), B("head", -5, -6, 3, 10, 4, 2, col),
         B("head", -5, -6, -5, 2, 4, 8, col), B("head", 3, -6, -5, 2, 4, 8, col)]
    if crest: c.append(B("head", -1, -12, -4, 2, 3, 8, crest))
    return c
def hood(col):
    return [B("head", -5, -9, -4, 10, 2, 9, col), B("head", -5, -7, 2, 10, 8, 3, col),
            B("head", -5, -7, -4, 1, 7, 6, col), B("head", 4, -7, -4, 1, 7, 6, col)]
def cap(col):
    return [B("head", -5, -9, -5, 10, 2, 10, col), B("head", -4, -8, -8, 8, 1, 3, col)]
def brim(col, band):
    return [B("head", -7, -8, -7, 14, 1, 14, col), B("head", -4, -12, -4, 8, 4, 8, col),
            B("head", -5, -9, -5, 10, 1, 10, band)]
def goggles(col): return [B("head", -4, -6, -6, 8, 2, 1, col)]
def mask(col): return [B("head", -3, -3, -6, 6, 3, 2, col), B("head", -1, -2, -8, 2, 2, 2, DARK)]
def plate(col, trim):
    return [B("body", -5, 0, -3.5, 10, 8, 7, col), B("body", -1, 1, -4, 2, 5, 1, trim),
            B("body", -4, 8, -3, 8, 1, 6, DARK), B("body", -5, 0, -4, 10, 1, 1, trim)]
def pads(col):
    return [B("right_arm", -4, -3, -3, 6, 3, 6, col), B("left_arm", -2, -3, -3, 6, 3, 6, col),
            B("right_arm", -5, -1, -3, 2, 3, 6, col), B("left_arm", 3, -1, -3, 2, 3, 6, col)]
def pack(col, w=8, h=9, d=4):
    return [B("body", -w // 2, 1, 2, w, h, d, col), B("body", -w // 2 + 1, 4, 2 + d, w - 2, h - 4, 1, col),
            B("body", -w // 2, 0, 2, w, 1, d, LEATHER)]
def tanks(col, cap_col):
    return [B("body", -5, 0, 3, 4, 10, 4, col), B("body", 1, 0, 3, 4, 10, 4, col),
            B("body", -4, -2, 4, 2, 2, 2, cap_col), B("body", 2, -2, 4, 2, 2, 2, cap_col)]
def quiver(): return [B("body", 0, -3, 2, 4, 11, 3, LEATHER), B("body", 1, -6, 3, 2, 3, 1, WHITE)]
def cape(col): return [B("body", -5, 0, 3, 10, 17, 1, col)]
def nozzle(col, glow):
    return [B("right_arm", -2, 7, -2, 3, 9, 3, col), B("right_arm", -2, 16, -2, 3, 2, 3, glow)]

def dog(fur, belly, extra):
    c = [B("body", -4, 9, -7, 8, 7, 14, fur), B("body", -3, 16, -6, 6, 1, 11, belly),
         B("body", -1, 8, 7, 2, 2, 8, fur),
         B("head", -3, -3, -5, 6, 6, 6, fur), B("head", -2, 0, -9, 4, 3, 4, belly),
         B("head", -1, 0, -10, 2, 2, 1, DARK),
         B("head", -3, -6, -2, 2, 3, 2, fur), B("head", 1, -6, -2, 2, 3, 2, fur),
         B("head", -2, -2, -6, 1, 1, 1, GOLD), B("head", 1, -2, -6, 1, 1, 1, GOLD),
         B("head", -2, 3, -8, 4, 1, 4, DARK), B("head", -2, 2, -8, 1, 1, 1, WHITE), B("head", 1, 2, -8, 1, 1, 1, WHITE),
         B("body", -5, 9, -6, 10, 6, 5, fur), B("body", -4, 8, -7, 8, 2, 3, LEATHER), B("body", -1, 7, 14, 2, 2, 2, belly)]
    for part in ("right_arm", "left_arm", "right_leg", "left_leg"):
        c += [B(part, -1, 0, -1, 3, 7, 3, fur), B(part, -1, 7, -2, 3, 1, 4, belly)]
    return c + extra
DOG_PIVOTS = {"head": (0, 11, -8), "right_arm": (-3, 16, -5), "left_arm": (2, 16, -5),
              "right_leg": (-3, 16, 5), "left_leg": (2, 16, 5)}

def drone():
    c = [B("body", -5, 2, -5, 10, 4, 10, STEEL), B("body", -3, 6, -3, 6, 2, 6, DARK),
         B("body", -13, 3, -1, 26, 1, 2, IRON), B("body", -1, 3, -13, 2, 1, 26, IRON),
         B("head", -2, 6, -6, 4, 4, 4, DARK), B("head", -1, 7, -7, 2, 2, 1, RED),
         B("body", -4, 0, -4, 8, 2, 8, IRON), B("body", -1, -4, 2, 1, 4, 1, DARK), B("body", -1, -5, 2, 1, 1, 1, RED)]
    for part in ("right_arm", "left_arm", "right_leg", "left_leg"):
        c += [B(part, -6, 0, -1, 12, 1, 2, CYAN), B(part, -1, 0, -1, 2, 3, 2, DARK)]
    return c
DRONE_PIVOTS = {"head": (0, 0, 0), "body": (0, 0, 0), "right_arm": (-12, 1, 0), "left_arm": (12, 1, 0),
                "right_leg": (0, 1, 12), "left_leg": (0, 1, -12)}

def sentry():
    return [B("body", -2, 14, -2, 4, 8, 4, DARK), B("body", -8, 22, -1, 16, 2, 2, STEEL),
            B("body", -1, 22, -8, 2, 2, 16, STEEL),
            B("head", -5, -4, -5, 10, 8, 10, OLIVE), B("head", -3, -2, -14, 2, 2, 9, DARK),
            B("head", 1, -2, -14, 2, 2, 9, DARK), B("head", -2, -6, -1, 4, 2, 4, STEEL),
            B("head", -1, -3, -6, 2, 2, 1, RED),
            B("head", -7, -3, -3, 2, 6, 7, STEEL), B("head", 5, -3, -3, 2, 6, 7, GOLD),
            B("head", -3, -2, -16, 2, 2, 2, STEEL), B("head", 1, -2, -16, 2, 2, 2, STEEL),
            B("body", -9, 21, -2, 3, 3, 4, DARK), B("body", 6, 21, -2, 3, 3, 4, DARK)]
SENTRY_PIVOTS = {"head": (0, 10, 0)}

def walker():
    c = [B("body", -8, -2, -6, 16, 12, 12, OLIVE), B("body", -6, 10, -4, 12, 3, 8, DARK),
         B("body", -10, 0, -3, 2, 7, 6, STEEL), B("body", 8, 0, -3, 2, 7, 6, STEEL),
         B("body", 9, 1, -16, 4, 4, 14, DARK),
         B("head", -4, -6, -4, 8, 5, 8, STEEL), B("head", -3, -5, -5, 6, 2, 1, ORANGE),
         B("head", 3, -11, 2, 1, 5, 1, DARK), B("head", 3, -12, 2, 1, 1, 1, RED),
         B("body", -6, 1, -7, 12, 6, 1, STEEL), B("body", -4, 2, -8, 8, 1, 1, GOLD),
         B("body", -5, -5, 2, 3, 3, 3, DARK), B("body", 2, -5, 2, 3, 3, 3, DARK),
         B("body", 8, 0, -18, 6, 6, 2, STEEL), B("body", -11, -2, -4, 3, 3, 8, OLIVE)]
    for part, x in (("right_leg", -3), ("left_leg", -1)):
        c += [B(part, x, 0, -2, 4, 6, 4, STEEL), B(part, x, 5, 0, 4, 5, 4, DARK),
              B(part, x - 1, 10, -4, 6, 2, 9, STEEL)]
    return c
WALKER_PIVOTS = {"right_leg": (-5, 12, 0), "left_leg": (5, 12, 0)}

HUMAN_PIVOTS = {"head": (0, 0, 0), "hat": (0, 0, 0), "body": (0, 0, 0), "right_arm": (-5, 2, 0),
                "left_arm": (5, 2, 0), "right_leg": (-2, 12, 0), "left_leg": (2, 12, 0)}

# ---- equipo militar moderno ----
TAN = (166, 146, 108); NAVY = (40, 52, 84); VISOR = (110, 170, 200); NVG = (90, 255, 140)
def combat_helmet(col, nvg=False):
    c = helmet(col) + [B("head", -6, -6, -2, 1, 3, 3, DARK), B("head", 5, -6, -2, 1, 3, 3, DARK),  # auriculares
                       B("head", 4, -4, -6, 1, 1, 4, DARK)]                                         # micrófono
    if nvg:
        c += [B("head", -1, -10, -6, 2, 2, 1, DARK), B("head", -3, -11, -7, 2, 2, 3, DARK),
              B("head", 1, -11, -7, 2, 2, 3, DARK), B("head", -3, -11, -8, 2, 2, 1, NVG), B("head", 1, -11, -8, 2, 2, 1, NVG)]
    return c
def vest(col, pouch):
    return ([B("body", -5, 0, -3.5, 10, 9, 7, col)]
            + [B("body", x, 4, -4.5, 2, 4, 1, pouch) for x in (-4, -1, 2)]                  # cargadores
            + [B("body", -4, 1, -4.5, 3, 2, 1, pouch), B("right_leg", -3, 1, -1, 1, 5, 3, DARK)])  # parche y pistolera
def radio(col):
    return pack(col) + [B("body", 3, -9, 4, 1, 10, 1, DARK), B("body", 3, -10, 4, 1, 1, 1, RED)]
def ghillie():
    c = []
    for i, x in enumerate(range(-5, 5, 2)):
        col = (GREEN, OLIVE, BROWN)[i % 3]
        c += [B("body", x, -1, 3, 2, 12 + i % 3 * 2, 2, col), B("head", x, -10, -4 + i % 2 * 3, 2, 2, 4, col)]
    for part, x in (("right_arm", -4), ("left_arm", -1)):
        c += [B(part, x, -3, -3, 5, 2, 6, OLIVE)]
    return c
def baton(): return [B("right_arm", -2, 8, -10, 1, 2, 12, DARK), B("right_arm", -3, 8, -2, 3, 2, 1, STEEL)]
def ammo_belt():
    return [B("body", x, x // 2 + 3, -4.5, 1, 3, 1, GOLD) for x in range(-5, 5)]

def U(label, cubes, body="HUMAN", pivots=HUMAN_PIVOTS):
    return (label, cubes, body, {**HUMAN_PIVOTS, **pivots})

UNITS = {
 "militia": U("Milicia", human(CLOTH, BROWN) + cap(LEATHER) + sword()),
 "spearman": U("Lancero", human(BLUE, DARK) + helmet(IRON) + plate(IRON, BLUE) + spear()),
 "archer": U("Arquero", human(GREEN, BROWN) + hood(GREEN) + quiver() + bow()),
 "crossbow": U("Ballestero", human(BROWN, DARK) + cap(STEEL) + quiver() + plate(LEATHER, IRON) + crossbow()),
 "shield": U("Antidisturbios", human(NAVY, DARK) + combat_helmet(NAVY) + [B("head", -4, -7, -6.5, 8, 6, 1, VISOR)] + vest(DARK, NAVY) + pads(DARK) + baton()),
 "rifle": U("Fusilero", human(OLIVE, OLIVE) + combat_helmet(GREEN) + vest(OLIVE, TAN) + radio(GREEN)),
 "shotgun": U("Escopetero", human(DARK, DARK) + combat_helmet(DARK) + goggles(ORANGE) + mask(STEEL) + vest(DARK, RED) + pads(DARK)),
 "sniper": U("Francotirador", human(GREEN, OLIVE) + hood(OLIVE) + goggles(DARK) + ghillie()),
 "grenadier": U("Granadero", human(TAN, BROWN) + combat_helmet(TAN) + vest(TAN, OLIVE) + pack(BROWN, 10, 7)
                + [B("body", x, 0, -5, 2, 3, 2, DARK) for x in (-4, -1, 2)]),
 "flamer": U("Lanzallamas", human(DARK, DARK) + helmet(STEEL) + mask(STEEL) + tanks(ORANGE, DARK)
             + nozzle(STEEL, ORANGE)),
 "medic": U("Médico", human(WHITE, STEEL) + cap(WHITE) + pack(WHITE)
            + [B("body", -1, 2, -3.5, 2, 6, 1, RED), B("body", -3, 4, -3.6, 6, 2, 1, RED),
               B("head", -1, -11, -1, 2, 2, 2, RED)]),
 "tesla": U("Electro", human(BLUE, DARK) + helmet(STEEL) + goggles(CYAN) + tanks(STEEL, CYAN)
            + nozzle(GOLD, CYAN) + [B("body", -1, -6, 4, 2, 6, 2, CYAN)]),
 "colossus": U("Coloso", human(STEEL, DARK, STEEL, sleeve=STEEL) + helmet(DARK, ORANGE) + plate(IRON, ORANGE)
               + pads(DARK) + pack(DARK, 12, 12, 6)
               + [B("right_arm", -4, 5, -3, 6, 7, 6, IRON), B("left_arm", -2, 5, -3, 6, 7, 6, IRON)]),
 "scout": U("Explorador", human(CLOTH, GREEN) + hood(BROWN) + pack(GREEN, 6, 6, 3) + bow()),
 "ranger": U("Cazadora", human(LEATHER, GREEN) + brim(BROWN, RED) + quiver() + cape(BROWN) + bow()),
 "berserker": U("Berserker", human(SKIN, BROWN) + [B("head", -5, -10, -3, 10, 3, 8, RED),
                B("head", -4, -2, -6, 8, 6, 2, RED)] + pads(LEATHER) + axe("right_arm", -2) + axe("left_arm", 0)),
 "halberdier": U("Alabardero", human(RED, DARK) + helmet(IRON, RED) + plate(STEEL, GOLD) + pads(IRON) + halberd()),
 "drummer": U("Tambor", human(RED, WHITE) + brim(DARK, GOLD)
              + [B("body", -5, 6, -8, 10, 6, 5, WOOD), B("body", -5, 5, -8, 10, 1, 5, WHITE)]),
 "rocket": U("Cohetero", human(OLIVE, DARK) + helmet(DARK) + goggles(GREEN) + pack(BROWN)
             + [B("body", -10, -5, -10, 5, 5, 20, GREEN), B("body", -10, -5, -13, 5, 5, 3, RED)]),
 "mortar": U("Mortero", human(OLIVE, OLIVE) + helmet(OLIVE) + [B("body", -3, -8, 2, 6, 18, 6, DARK),
             B("body", -4, -10, 1, 8, 2, 8, STEEL), B("body", -6, 10, 3, 12, 2, 6, STEEL)]),
 "cryo": U("Criogénico", human(SNOW, BLUE) + helmet(WHITE) + mask(SNOW) + tanks(CYAN, WHITE)
           + nozzle(WHITE, CYAN)),
 "acid": U("Químico", human(GOLD, GOLD, sleeve=GOLD) + hood(GOLD) + mask(DARK) + goggles(ACID)
           + tanks(ACID, DARK) + nozzle(DARK, ACID)),
 "gauss": U("Cañón Gauss", human(DARK, STEEL) + helmet(STEEL) + goggles(PURPLE) + pack(PURPLE)
            + [B("right_arm", -2, 5, -2, 4, 15, 4, STEEL), B("right_arm", -3, 20, -3, 6, 2, 6, PURPLE)]
            + [B("right_arm", -3, y, -3, 6, 1, 6, CYAN) for y in (9, 13, 17)]),
 "marshal": U("Alguacil", human(NAVY, DARK) + cap(NAVY) + vest(DARK, NAVY) + [B("body", -3, 1, -5, 2, 2, 1, GOLD)]),
 "assault": U("Asalto", human(DARK, STEEL) + combat_helmet(DARK, nvg=True) + mask(DARK) + vest(STEEL, DARK) + pads(DARK) + pack(DARK)),
 "gunner": U("Ametrallador", human(OLIVE, BROWN) + combat_helmet(OLIVE) + vest(OLIVE, TAN) + ammo_belt() + pack(OLIVE, 10, 11, 5) + pads(OLIVE)),
 "carabinero": U("Carabinero", human(TAN, OLIVE) + combat_helmet(BROWN) + vest(OLIVE, TAN) + pads(TAN)
                 + pack(BROWN, 7, 8, 4) + [B("body", -3, 1, -5, 2, 2, 1, GOLD), B("head", -1, -11, -5, 2, 1, 1, GOLD)]),
 "cazador": U("Cazador", human(GREEN, BROWN) + brim(BROWN, OLIVE) + goggles(DARK) + vest(OLIVE, TAN)
              + pack(GREEN, 7, 9, 4) + [B("body", 2, 1, -5, 2, 3, 1, GOLD)]),
 "driver": U("Conductor", human(LEATHER, DARK) + cap(BROWN) + goggles(STEEL) + vest(BROWN, TAN)),
 "engineer": U("Ingeniero", human(ORANGE, BLUE) + helmet(GOLD) + goggles(CYAN) + pack(STEEL, 10, 10, 5)
               + [B("body", 3, -6, 4, 1, 7, 1, IRON), B("right_arm", -2, 9, -4, 3, 2, 8, IRON),
                  B("right_arm", -3, 8, -7, 5, 4, 3, STEEL)]),
 "dog": U("Sabueso", dog(BROWN, CLOTH, [B("head", -4, 2, -3, 8, 2, 5, RED)]), "DOG", DOG_PIVOTS),
 "bomb_dog": U("Perro bomba", dog(DARK, STEEL, [B("body", -5, 5, -4, 10, 5, 8, RED),
               B("body", -1, 2, -1, 2, 3, 2, GOLD)]), "DOG", DOG_PIVOTS),
 "drone": U("Dron", drone(), "DRONE", DRONE_PIVOTS),
 "sentry": U("Torreta", sentry(), "SENTRY", SENTRY_PIVOTS),
 "walker": U("Caminante", walker(), "WALKER", WALKER_PIVOTS),
}

def pack_uv(cubes, width=128):
    """Reparte el desplegado de cada caja por filas."""
    order = sorted(range(len(cubes)), key=lambda i: -(cubes[i][5] + cubes[i][6]))
    uv, x, y, row = {}, 0, 0, 0
    for i in order:
        _, _, _, _, w, h, d, _ = cubes[i]
        bw, bh = 2 * (w + d), d + h
        if x + bw > width: x, y, row = 0, y + row, 0
        uv[i] = (x, y); x += bw; row = max(row, bh)
    size = 64
    while size < y + row: size *= 2
    return uv, size

def faces(u, v, w, h, d):
    """Rectángulos del desplegado de una caja de Minecraft."""
    return {"down": (u + d, v, w, d), "up": (u + d + w, v, w, d), "west": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "east": (u + d + w, v + d, d, h),
            "south": (u + 2 * d + w, v + d, w, h)}

CAMO = {OLIVE, GREEN, TAN}
METAL = {IRON, STEEL, GOLD}
HAIR = [(52, 34, 22), (96, 62, 30), (28, 26, 26), (170, 128, 62), (120, 52, 30)]

def texture(name, cubes, uv, size):
    rnd = random.Random(name)
    img = Image.new("RGBA", (128, size), (0, 0, 0, 0))
    def put(x, y, col, k=1.0):
        img.putpixel((x, y), tuple(max(0, min(255, int(c * k))) for c in col) + (255,))
    for i, (part, _, _, _, w, h, d, col) in enumerate(cubes):
        for face, (x, y, fw, fh) in faces(*uv[i], w, h, d).items():
            # manchas de camuflaje: bloques de 2x2
            patch = {(a, b): rnd.choice((0.72, 1.0, 1.0, 1.18)) for a in range(fw // 2 + 1) for b in range(fh // 2 + 1)}
            for px in range(fw):
                for py in range(fh):
                    k = 1 + rnd.uniform(-0.05, 0.05)
                    k *= {"up": 1.12, "down": 0.72}.get(face, 1.08 - 0.2 * py / max(1, fh - 1))  # luz desde arriba
                    if col in CAMO: k *= patch[px // 2, py // 2]
                    elif col in METAL:
                        if (px + py) % 7 == 0: k *= 1.22                     # reflejo
                        if fw > 3 and fh > 3 and px in (1, fw - 2) and py in (1, fh - 2): k *= 0.6  # remaches
                    elif col != SKIN and (px + py) % 2: k *= 0.95            # tejido
                    if fw > 2 and fh > 2:
                        if px == 0 or py == fh - 1: k *= 0.8
                        elif py == 0 and col in METAL: k *= 1.18
                    put(x + px, y + py, col, k)
        if part == "head" and (w, h, d) == (8, 8, 8) and col == SKIN:
            face_paint(put, faces(*uv[i], w, h, d), HAIR[sum(map(ord, name)) % len(HAIR)])
    img.save(TEX / f"{name}.png")
    return img

def face_paint(put, f, hair):
    x, y, _, _ = f["north"]
    for px in range(8):                      # flequillo
        put(x + px, y, hair)
        if px in (0, 1, 7): put(x + px, y + 1, hair)
    for ex in (1, 5):
        put(x + ex, y + 3, hair, 0.8); put(x + ex + 1, y + 3, hair, 0.8)   # cejas
        put(x + ex, y + 4, (235, 235, 235)); put(x + ex + 1, y + 4, (45, 60, 90))
    for px in range(2, 6): put(x + px, y + 6, (140, 86, 72))               # boca
    for px in range(1, 7): put(x + px, y + 7, SKIN, 0.86)                  # mentón
    for name, rows in (("west", 4), ("east", 4), ("south", 7), ("up", 8)):
        fx, fy, fw, fh = f[name]
        for px in range(fw):
            for py in range(min(rows, fh)): put(fx + px, fy + py, hair, 1 - 0.12 * ((px + py) % 3 == 0))

def preview(cubes, pivots, img, cell=260):
    """Vista 3/4 en proyección ortográfica, con la textura real."""
    a, b = math.radians(32), math.radians(18)
    def proj(p):
        x, y, z = p
        x, z = x * math.cos(a) - z * math.sin(a), x * math.sin(a) + z * math.cos(a)
        return x, y * math.cos(b) - z * math.sin(b), z * math.cos(b) + y * math.sin(b)
    uv, _ = pack_uv(cubes)
    quads = []
    for i, (part, x, y, z, w, h, d, _) in enumerate(cubes):
        ox, oy, oz = pivots[part]
        x, y, z = x + ox, y + oy, z + oz
        f = faces(*uv[i], w, h, d)
        # cara: origen, eje u, eje v, tamaño, desplegado, sombra
        for o, du, dv, key, shade in (((x, y, z), (1, 0, 0), (0, 1, 0), "north", 0.92),
                                      ((x, y, z + d), (0, 0, -1), (0, 1, 0), "west", 0.7),
                                      ((x, y, z + d), (1, 0, 0), (0, 0, -1), "down", 1.1)):
            tx, ty, tw, th = f[key]
            for s in range(tw):
                for t in range(th):
                    pts = [proj(tuple(o[k] + du[k] * (s + m) + dv[k] * (t + n) for k in range(3)))
                           for m, n in ((0, 0), (1, 0), (1, 1), (0, 1))]
                    c = img.getpixel((tx + s, ty + t))
                    quads.append((sum(p[2] for p in pts) / 4, [p[:2] for p in pts],
                                  tuple(min(255, int(v * shade)) for v in c[:3])))
    xs = [p[0] for q in quads for p in q[1]]; ys = [p[1] for q in quads for p in q[1]]
    scale = min((cell - 40) / (max(xs) - min(xs)), (cell - 50) / (max(ys) - min(ys)), 6.5)
    cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    out = Image.new("RGB", (cell, cell), (52, 58, 66))
    draw = ImageDraw.Draw(out)
    for _, pts, col in sorted(quads, key=lambda q: -q[0]):
        draw.polygon([((px - cx) * scale + cell / 2, (py - cy) * scale + cell / 2 - 10) for px, py in pts], fill=col)
    return out

def java(entries):
    out = ["package com.ejemplo.rtscolony.army;", "",
           "// Generado por tools/modelos.py: no editar a mano.",
           "import com.ejemplo.rtscolony.RtsColony;", "import com.ejemplo.rtscolony.UnitKind;",
           "import java.util.Locale;", "import net.minecraft.client.model.geom.ModelLayerLocation;",
           "import net.minecraft.client.model.geom.PartPose;",
           "import net.minecraft.client.model.geom.builders.CubeListBuilder;",
           "import net.minecraft.client.model.geom.builders.LayerDefinition;",
           "import net.minecraft.client.model.geom.builders.MeshDefinition;",
           "import net.minecraft.resources.ResourceLocation;",
           "import net.neoforged.neoforge.client.event.EntityRenderersEvent;", "",
           "public final class SoldierModels {",
           "    public static ModelLayerLocation layer(UnitKind kind) {",
           "        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RtsColony.MODID,",
           "                \"tropa_\" + kind.name().toLowerCase(Locale.ROOT)), \"main\");", "    }", "",
           "    static SoldierModel.Body body(UnitKind kind) {", "        return switch (kind) {"]
    for name, (_, _, body, _) in UNITS.items():
        if body != "HUMAN": out.append(f"            case {name.upper()} -> SoldierModel.Body.{body};")
    out += ["            default -> SoldierModel.Body.HUMAN;", "        };", "    }", "",
            "    public static void register(EntityRenderersEvent.RegisterLayerDefinitions event) {"]
    for name in UNITS:
        out.append(f"        event.registerLayerDefinition(layer(UnitKind.{name.upper()}), SoldierModels::{name});")
    out.append("    }")
    for name, cubes, pivots, uv, size in entries:
        out += ["", f"    private static LayerDefinition {name}() {{", "        var mesh = new MeshDefinition();",
                "        var root = mesh.getRoot();"]
        for part in PARTS:
            out.append(f'        root.addOrReplaceChild("{part}", CubeListBuilder.create()')
            for i, (p, x, y, z, w, h, d, _) in enumerate(cubes):
                if p == part:
                    out.append(f"                .texOffs({uv[i][0]}, {uv[i][1]}).addBox({x}F, {y}F, {z}F, {w}, {h}, {d})")
            px, py, pz = pivots[part]
            out[-1] += f", PartPose.offset({px}, {py}, {pz}));"
        out += [f"        return LayerDefinition.create(mesh, 128, {size});", "    }"]
    out.append("}")
    JAVA.write_text("\n".join(out) + "\n", encoding="utf-8")

TEX.mkdir(parents=True, exist_ok=True)
entries, shots = [], []
for name, (label, cubes, body, pivots) in UNITS.items():
    uv, size = pack_uv(cubes)
    img = texture(name, cubes, uv, size)
    entries.append((name, cubes, pivots, uv, size))
    shots.append((label, preview(cubes, pivots, img)))
java(entries)
cols, cell = 4, 260
sheet = Image.new("RGB", (cols * cell, math.ceil(len(shots) / cols) * cell), (30, 32, 36))
try:
    font = ImageFont.truetype("DejaVuSans.ttf", 18)
except OSError:
    font = ImageFont.load_default(size=18)
for i, (label, shot) in enumerate(shots):
    ImageDraw.Draw(shot).text((cell / 2, cell - 18), label, fill=(240, 240, 240), anchor="mm", font=font)
    sheet.paste(shot, (i % cols * cell, i // cols * cell))
sheet.save(ROOT / "tools/vista_tropas.png")
print(len(UNITS), "tropas")
