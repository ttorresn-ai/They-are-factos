#!/usr/bin/env python3
"""Modelos y texturas de los civiles (requiere Pillow).

Genera las texturas, client/CivilParts.java (la geometría de los accesorios) y, con
`--vista archivo.png`, una vista previa. Cambia aquí y vuelve a ejecutar; no edites lo generado.
"""
import math, os, random, sys
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main')
TEXTURES = os.path.join(ROOT, 'resources', 'assets', 'rtscolony', 'textures', 'entity', 'civil')
JAVA = os.path.join(ROOT, 'java', 'com', 'ejemplo', 'rtscolony', 'client', 'CivilParts.java')
SIZE = 128
S = 4  # píxeles de textura por píxel del modelo (las UV no cambian)

# nombre: (parte del cuerpo, x, y, z, ancho, alto, fondo, holgura, color)
PARTS = {
    'casco':     ('head', -4, -9, -4, 8, 3, 8, .55, (196, 150, 52)),
    'lampara':   ('head', -1, -9, -6, 2, 2, 1, .1, (255, 232, 140)),
    'gafas':     ('head', -4, -7, -5, 8, 2, 1, .1, (150, 110, 60)),
    'gorra':     ('head', -4, -9, -4, 8, 2, 8, .35, (84, 92, 110)),
    'ala_paja':  ('head', -6, -8, -6, 12, 1, 12, 0, (214, 184, 100)),
    'copa_paja': ('head', -4, -11, -4, 8, 3, 8, .1, (222, 194, 112)),
    'capucha':   ('head', -4, -9, -4, 8, 3, 9, .6, (72, 92, 58)),
    'cofia':     ('head', -3, -10, -3, 6, 2, 5, .15, (236, 236, 228)),
    'ala_copa':  ('head', -5, -9, -5, 10, 1, 10, 0, (38, 34, 40)),
    'copa_alta': ('head', -3, -14, -3, 6, 5, 6, .2, (46, 40, 48)),
    'lentes':    ('head', -4, -5, -5, 8, 2, 1, .05, (190, 160, 80)),
    'melena':    ('head', -4, -7, 3, 8, 12, 2, .2, None),
    'mechon_i':  ('head', 3, -6, -4, 1, 10, 3, .2, None),
    'mechon_d':  ('head', -4, -6, -4, 1, 10, 3, .2, None),
    'cadera':    ('body', -5, 9, -2, 10, 4, 4, .3, None),
    'falda':     ('body', -5, 12, -2, 10, 5, 4, .5, None),
    'barba':     ('head', -3, -2, -5, 6, 2, 1, .05, None),
    'hombros':   ('body', -5, 0, -2, 10, 2, 4, .12, None),
    'mochila':   ('body', -3, 1, 2, 6, 8, 3, .1, (122, 90, 56)),
    'manta':     ('body', -4, -1, 2, 8, 3, 3, .2, (150, 62, 52)),
    'delantal':  ('body', -4, 5, -3, 8, 10, 1, .05, (120, 88, 62)),
    'aljaba':    ('body', -1, -2, 2, 3, 11, 2, .1, (96, 66, 40)),
    'bolso':     ('body', 3, 8, -3, 3, 4, 2, .2, (170, 52, 48)),
    'libro':     ('body', -6, 8, -2, 2, 5, 4, .1, (58, 72, 116)),
    'bufanda':   ('body', -4, 0, -2, 8, 3, 4, .6, (156, 58, 50)),
    'catalejo':  ('body', 4, 9, -2, 2, 6, 2, .1, (180, 140, 62)),
    'pecho':     ('body', -4, 0, 0, 8, 4, 3, .45, None),
    # Cargos
    'banda':     ('body', -4, 1, -3, 2, 10, 1, -.05, (196, 54, 48)),
    'medallon':  ('body', -1, 5, -4, 2, 2, 1, .1, (232, 190, 70)),
    'gorra_mando': ('head', -4, -11, -4, 8, 3, 8, .45, (44, 58, 88)),
    'visera':    ('head', -4, -8, -6, 8, 1, 2, .1, (22, 22, 26)),
    'insignia':  ('head', -1, -10, -6, 2, 2, 1, .05, (232, 190, 70)),
    'hombrera_i': ('left_arm', -1, -3, -2, 4, 2, 4, .35, (214, 170, 62)),
    'hombrera_d': ('right_arm', -3, -3, -2, 4, 2, 4, .35, (214, 170, 62)),
    'medallas':  ('body', 1, 2, -3, 3, 2, 1, -.1, (222, 186, 90)),
}

# Partes inclinadas: (pivote y, pivote z, giro en X). Sus coordenadas son relativas al pivote.
# El pecho sale del torso en pendiente: a ras arriba y con más volumen abajo.
TILT = {'pecho': (1, -3, -.5)}

# Mismo orden que CivilProfile.Trade. accesorios, camisa, chaleco, pantalón
TRADES = [
    ('MINER', ['casco', 'lampara', 'mochila'], (112, 104, 96), (84, 62, 44), (66, 60, 56)),
    ('ENGINEER', ['gafas', 'gorra', 'delantal'], (170, 156, 130), (92, 66, 46), (60, 58, 66)),
    ('FARMER', ['ala_paja', 'copa_paja', 'delantal'], (168, 82, 66), (112, 130, 84), (104, 84, 58)),
    ('HUNTER', ['capucha', 'aljaba', 'manta'], (86, 104, 68), (100, 72, 46), (78, 66, 48)),
    ('NURSE', ['cofia', 'bolso'], (214, 214, 206), (112, 140, 150), (86, 92, 104)),
    ('MERCHANT', ['ala_copa', 'copa_alta', 'bolso'], (228, 220, 200), (110, 46, 60), (52, 46, 52)),
    ('SCHOLAR', ['lentes', 'libro'], (220, 214, 198), (66, 72, 108), (70, 64, 60)),
    ('LOOKOUT', ['gorra', 'bufanda', 'catalejo', 'mochila'], (90, 98, 112), (58, 62, 74), (58, 54, 50)),
    ('MAYOR', ['ala_copa', 'copa_alta', 'banda', 'medallon'], (232, 228, 216), (40, 44, 60), (38, 36, 42)),
    ('COMMANDER', ['gorra_mando', 'visera', 'insignia', 'hombrera_i', 'hombrera_d', 'medallas'],
     (44, 58, 88), (36, 46, 72), (30, 36, 52)),
    # Oficios nuevos al final: mismo orden que CivilProfile.Trade.
    ('CARPINTERO', ['gorra', 'delantal', 'manta'], (176, 128, 84), (104, 74, 50), (82, 66, 52)),
    ('PANADERO', ['cofia', 'delantal', 'bolso'], (238, 224, 196), (148, 110, 74), (100, 84, 68)),
    ('HERRERO', ['capucha', 'delantal', 'mochila'], (94, 82, 74), (58, 52, 50), (50, 46, 44)),
    ('TELEGRAFISTA', ['gorra', 'gafas', 'catalejo'], (86, 112, 126), (52, 72, 88), (48, 56, 66)),
    ('MAESTRO', ['lentes', 'libro', 'bufanda'], (196, 182, 154), (88, 100, 76), (74, 68, 58)),
    ('SASTRE', ['copa_paja', 'bufanda', 'bolso'], (172, 146, 168), (92, 60, 88), (62, 54, 66)),
]
SKINS = [(232, 190, 154), (162, 112, 80)]
HAIRS = [(92, 60, 36), (36, 28, 26)]
HAIRS_F = [(128, 70, 38), (40, 28, 30), (196, 146, 82)]
# accesorios según el sexo y escala (ancho, fondo) de torso y brazos
EXTRA = {1: ['melena', 'mechon_i', 'mechon_d', 'pecho', 'cadera', 'falda'], 0: ['barba', 'hombros']}
BUILD = {1: {'body': (.86, .94), 'arm': (.72, .78)}, 0: {'body': (1.14, 1.1), 'arm': (1.24, 1.18)}}


def footprint(w, h, d):
    return 2 * (w + d), d + h


def pack():
    """Reparte los accesorios por el atlas, fuera de la zona de la piel (arriba a la izquierda 64x32)."""
    used = [(0, 0, 64, 32)]
    out = {}
    for name, p in sorted(PARTS.items(), key=lambda i: -footprint(*i[1][4:7])[1]):
        fw, fh = footprint(*p[4:7])
        spot = next((x, y) for y in range(SIZE - fh + 1) for x in range(SIZE - fw + 1)
                    if all(x + fw <= a or a + aw <= x or y + fh <= b or b + ah <= y for a, b, aw, ah in used))
        used.append((*spot, fw, fh))
        out[name] = spot
    return out


UV = pack()


def faces(u, v, w, h, d):
    return {'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c) + (255,)


def fill(img, rect, color, rng, grain=.05):
    x, y, w, h = rect
    for i in range(x, x + w):
        for j in range(y, y + h):
            img.putpixel((i, j), shade(color, 1 + rng.uniform(-grain, grain)))


def hd(rect):
    return tuple(v * S for v in rect)


def face(img, rect, skin, hair, female, scar, rng):
    """Cara de 32x32. Mujer: ojos grandes con pestañas y labios; hombre: ceño, mandíbula y barba de días."""
    ox, oy = rect[:2]

    def box(x, y, w, h, c):
        fill(img, (ox + x, oy + y, w, h), c[:3], rng, .02)

    white, iris = (244, 242, 238), (58, 112, 128) if female else (74, 66, 52)
    box(0, 0, 32, 6, hair)
    if female:
        for x, w, h in ((0, 3, 26), (29, 3, 26), (3, 5, 4), (8, 8, 2)):  # flequillo de lado y mechones
            box(x, 6, w, h - 6 if h > 6 else h, hair)
        for x in (6, 19):
            box(x, 12, 7, 1, shade(hair, .85))        # ceja fina y arqueada
            box(x + (0 if x == 6 else 5), 13, 2, 1, shade(hair, .85))
            box(x, 15, 7, 1, (42, 26, 28))            # pestañas
            box(x - 1 if x == 6 else x + 7, 14, 1, 1, (42, 26, 28))
            box(x + 1, 16, 5, 3, white)
            box(x + 2, 16, 3, 3, iris)
            box(x + 3, 17, 1, 2, (20, 22, 30))
            box(x + 2, 16, 1, 1, white)
        for x in (4, 24):
            box(x, 21, 4, 2, (min(255, skin[0] + 6), int(skin[1] * .85), int(skin[2] * .86)))
        box(15, 19, 2, 3, shade(skin, .9))
        lips = (184, 66, 82)
        box(13, 25, 2, 1, shade(lips, .85))
        box(17, 25, 2, 1, shade(lips, .85))
        box(12, 26, 8, 1, shade(lips, .85))
        box(13, 27, 6, 1, shade(lips, 1.12))
    else:
        box(0, 6, 2, 12, hair)
        box(30, 6, 2, 12, hair)
        box(2, 6, 28, 2, shade(skin, .92))
        for x, step in ((5, 1), (19, -1)):
            for i in range(8):  # cejas gruesas en ceño
                drop = i // 3 if step == 1 else (7 - i) // 3
                box(x + i, 11 + drop, 1, 3, shade(hair, .8))
            box(x + 1, 15, 6, 1, shade(skin, .6))
            box(x + 1, 16, 6, 2, (214, 208, 200))
            box(x + 3, 16, 2, 2, iris)
        box(14, 17, 4, 7, shade(skin, .88))
        box(13, 23, 6, 1, shade(skin, .7))
        stubble = tuple((a + b) // 2 for a, b in zip(skin, hair))
        box(2, 23, 5, 9, stubble)
        box(25, 23, 5, 9, stubble)
        box(7, 25, 18, 7, stubble)
        box(11, 27, 10, 1, shade(skin, .55))
        if scar:
            for i in range(9):
                box(22 + i // 3, 10 + i + (3 if i > 4 else 0), 1, 1, (178, 98, 92))


def texture(trade, female, tone):
    name, parts, shirt, vest, legs = TRADES[trade]
    rng = random.Random(trade * 10 + female * 2 + tone)
    img = Image.new('RGBA', (SIZE * S, SIZE * S), (0, 0, 0, 0))
    skin = SKINS[tone]
    hair = HAIRS_F[(tone + trade) % 3] if female else HAIRS[(tone + trade) % 2]
    boots, belt = (58, 42, 32), (60, 44, 32)

    head = faces(0, 0, 8, 8, 8)
    for key, rect in head.items():
        fill(img, hd(rect), hair if key in ('up', 'back') else skin, rng, .03)
    for key in ('right', 'left', 'back'):
        x, y, w, h = hd(head[key])
        fill(img, (x, y, w, (30 if female else 24) if key == 'back' else 12), hair, rng, .09)
        if female and key != 'back':
            fill(img, (x, y, w, 26), hair, rng, .09)
    face(img, hd(head['front']), skin, hair, female, (trade + tone) % 2 == 0, rng)

    for key, rect in faces(16, 16, 8, 12, 4).items():  # torso
        x, y, w, h = hd(rect)
        fill(img, (x, y, w, h), shirt, rng)
        if key not in ('front', 'back', 'left', 'right'):
            continue
        if key == 'front':
            for j in range(40):  # chaleco abierto en V
                gap = max(3, 7 - j // 5) if female else max(4, 9 - j // 4)
                fill(img, (x, y + j, 16 - gap, 1), vest, rng)
                fill(img, (x + 16 + gap, y + j, 16 - gap, 1), vest, rng)
            for j in (18, 26, 34):
                fill(img, (x + 15, y + j, 2, 2), (214, 180, 90), rng, 0)
            if not female:  # correa cruzada y pectorales marcados
                for j in range(40):
                    fill(img, (x + 3 + j * 22 // 40, y + j, 4, 1), belt, rng)
                fill(img, (x + 3, y + 15, 26, 1), shade(vest, .6)[:3], rng)
        else:
            fill(img, (x, y, w, 40), vest, rng)
        if female and key in ('front', 'back'):  # cintura entallada
            for j in range(16, 38):
                k = max(1, 5 - abs(j - 30) // 2)
                for edge in (x, x + w - k):
                    fill(img, (edge, y + j, k, 1), shade(vest, .62)[:3], rng)
        if female:  # corsé de cuero
            fill(img, (x + (3 if key in ('front', 'back') else 0), y + 22, w - (6 if key in ('front', 'back') else 0), 17),
                 (78, 34, 40), rng)
            if key == 'front':
                for j in range(24, 38, 4):
                    fill(img, (x + 13, y + j, 6, 1), (214, 180, 90), rng, 0)
        fill(img, (x, y + 39, w, 5), belt, rng)
        fill(img, (x, y + 44, w, 4), legs, rng)
        if key == 'front':
            fill(img, (x + 13, y + 39, 6, 5), (206, 170, 80), rng)

    for key, rect in faces(40, 16, 4, 12, 4).items():  # brazo
        x, y, w, h = hd(rect)
        fill(img, (x, y, w, h), skin if key == 'down' else shirt, rng)
        if key not in ('front', 'back', 'left', 'right'):
            continue
        start = 32 if female else 20  # los hombres van remangados
        fill(img, (x, y + start, w, 48 - start), skin, rng, .03)
        fill(img, (x, y + start - 3, w, 3), shade(shirt, .75)[:3], rng)
        if not female:
            fill(img, (x, y + start, 3, 36 - start), shade(skin, .82)[:3], rng)
            fill(img, (x + w - 4, y + start + 3, 2, 10), shade(skin, .85)[:3], rng)
            fill(img, (x, y + 37, w, 11), (74, 52, 36), rng)  # guantes de cuero
        else:
            fill(img, (x, y + 36, w, 2), (206, 170, 80), rng)

    for key, rect in faces(0, 16, 4, 12, 4).items():  # pierna
        x, y, w, h = hd(rect)
        fill(img, (x, y, w, h), boots if key == 'down' else legs, rng)
        if key in ('front', 'back', 'left', 'right'):
            top = 26 if female else 30
            fill(img, (x, y + top, w, 48 - top), boots, rng)
            fill(img, (x, y + top, w, 2), shade(boots, 1.5)[:3], rng)
            fill(img, (x, y + 45, w, 3), (30, 24, 22), rng)
            fill(img, (x, y, 2, top), shade(legs, .8)[:3], rng)
            if not female:
                fill(img, (x, y + 20, w, 3), shade(legs, .7)[:3], rng)

    extra = EXTRA[female]
    if female:  # misma ropa que el torso, fila a fila, para que la prenda siga sin cortes
        u, v = UV['pecho']
        tx, ty = faces(16, 16, 8, 12, 4)['front'][:2]
        for key, rect in faces(u, v, 8, 4, 3).items():
            x, y, w, h = hd(rect)
            for i in range(w):
                for j in range(h):
                    col = i if w == 8 * S else (0 if key == 'right' else 8 * S - 1)
                    row = S + j if h == 4 * S else (S if key == 'up' else 4 * S)
                    img.putpixel((x + i, y + j), img.getpixel((tx * S + col, ty * S + row)))

    skirt = tuple(min(255, int(c * 1.15)) for c in vest)
    colors = {'cadera': skirt, 'falda': skirt, 'hombros': vest}
    for part in parts + [p for p in extra if p != 'pecho']:
        p = PARTS[part]
        color = p[8] or colors.get(part, hair)
        for key, rect in faces(*UV[part], *p[4:7]).items():
            x, y, w, h = hd(rect)
            fill(img, (x, y, w, h), color, rng, .09 if color == hair else .05)
            side = key in ('front', 'back', 'left', 'right')
            if part in ('mochila', 'bolso', 'libro') and side:
                fill(img, (x, y + S, w, S), shade(color, .65)[:3], rng)
            if part in ('copa_alta', 'copa_paja') and side:
                fill(img, (x, y + h - S, w, S), (150, 52, 46), rng)
            if part == 'falda' and side:  # pliegues y ribete
                for i in range(S, w, 2 * S):
                    fill(img, (x + i, y, S // 2, h), shade(color, .75)[:3], rng)
                fill(img, (x, y + h - S, w, S // 2), (206, 170, 80), rng)
            if part in ('cadera', 'hombros') and side:
                fill(img, (x, y + h - S // 2, w, S // 2), belt, rng)
            if part in ('gafas', 'lentes') and key == 'front':
                for i in (1, 2, 5, 6):
                    fill(img, (x + i * S, y, S, h), (150, 210, 220) if part == 'gafas' else (214, 232, 238), rng)
            if part == 'bolso' and key == 'front' and trade == 4:  # cruz de enfermería
                for i, j in ((1, 0), (0, 1), (1, 1), (2, 1), (1, 2)):
                    fill(img, (x + i * S, y + j * S, S, S), (244, 244, 240), rng, 0)
    return img


def java():
    lines = []
    for name, (bone, x, y, z, w, h, d, grow, _) in PARTS.items():
        u, v = UV[name]
        py, pz, rx = TILT.get(name, (0, 0, 0))
        lines.append(f'            new Part("{name}", "{bone}", {u}, {v}, {x}, {y}, {z}, {w}, {h}, {d}, '
                     f'{grow}F, {py}, {pz}, {rx}F)')
    wears = []
    for name, parts, *_ in TRADES:
        wears.append('            {' + ', '.join(f'"{p}"' for p in parts) + '}')
    extras = []
    for sex in (1, 0):
        extras.append('{' + ', '.join(f'"{p}"' for p in EXTRA[sex]) + '}')
    build = {sex: ', '.join(f'{v}F' for k in ('body', 'arm') for v in BUILD[sex][k]) for sex in (1, 0)}
    return f'''package com.ejemplo.rtscolony.client;

/** Generado por tools/civiles.py. No editar a mano. */
final class CivilParts {{
    record Part(String name, String bone, int u, int v, int x, int y, int z, int w, int h, int d, float grow,
                int pivotY, int pivotZ, float tilt) {{}}

    static final int TEXTURE_SIZE = {SIZE};

    static final Part[] ALL = {{
{(","+chr(10)).join(lines)}
    }};

    static final String[] FEMALE = {extras[0]};
    static final String[] MALE = {extras[1]};
    /** Escalas: torso x, torso z, brazo x, brazo z. */
    static final float[] FEMALE_BUILD = {{{build[1]}}};
    static final float[] MALE_BUILD = {{{build[0]}}};

    /** Accesorios de cada oficio, en el orden de CivilProfile.Trade. Los de cada sexo van aparte. */
    static final String[][] WORN = {{
{(","+chr(10)).join(wears)}
    }};

    private CivilParts() {{}}
}}
'''


# ---------- Vista previa ----------

PIVOTS = {'head': (0, 0, 0), 'body': (0, 0, 0), 'right_arm': (-5, 2, 0), 'left_arm': (5, 2, 0),
          'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0)}
BODY = [('head', -4, -8, -4, 8, 8, 8, 0, (0, 0)), ('body', -4, 0, -2, 8, 12, 4, 0, (16, 16)),
        ('right_arm', -3, -2, -2, 4, 12, 4, 0, (40, 16)), ('left_arm', -1, -2, -2, 4, 12, 4, 0, (40, 16)),
        ('right_leg', -2, 0, -2, 4, 12, 4, 0, (0, 16)), ('left_leg', -2, 0, -2, 4, 12, 4, 0, (0, 16))]


def quads(img, bone, x, y, z, w, h, d, grow, uv, tilt=None, scale=(1, 1)):
    px, py, pz = PIVOTS[bone]
    x0, y0, z0 = px + x - grow, py + y - grow, pz + z - grow
    x1, y1, z1 = px + x + w + grow, py + y + h + grow, pz + z + d + grow
    # origen, eje u, eje v de cada cara visible (el frente es -z; y crece hacia abajo)
    planes = {'front': ((x0, y0, z0), (x1 - x0, 0, 0), (0, y1 - y0, 0), 1.0),
              'back': ((x1, y0, z1), (x0 - x1, 0, 0), (0, y1 - y0, 0), .8),
              'right': ((x0, y0, z1), (0, 0, z0 - z1), (0, y1 - y0, 0), .72),
              'left': ((x1, y0, z0), (0, 0, z1 - z0), (0, y1 - y0, 0), .72),
              'up': ((x0, y0, z1), (x1 - x0, 0, 0), (0, 0, z0 - z1), 1.12)}
    rects = faces(*uv, w, h, d)
    for key, (o, a, b, light) in planes.items():
        tx, ty, tw, th = rects[key]
        tx, ty, tw, th = tx * S, ty * S, tw * S, th * S
        for i in range(tw):
            for j in range(th):
                c = img.getpixel((tx + i, ty + j))
                if c[3] == 0:
                    continue
                pts = [tuple(o[k] + a[k] * s / tw + b[k] * t / th for k in range(3))
                       for s, t in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1))]
                if tilt:  # mismo giro y pivote que PartPose en el juego
                    ty_, tz_, rx = tilt
                    pts = [(a_, ty_ + b_ * math.cos(rx) - c_ * math.sin(rx), tz_ + b_ * math.sin(rx) + c_ * math.cos(rx))
                           for a_, b_, c_ in pts]
                pts = [(px + (a_ - px) * scale[0], b_, pz + (c_ - pz) * scale[1]) for a_, b_, c_ in pts]
                yield pts, shade(c[:3], light)


def turn(point, pivot, rot):
    """Gira como ModelPart: alrededor del pivote, primero X, luego Y, luego Z."""
    x, y, z = (point[i] - pivot[i] for i in range(3))
    rx, ry, rz = rot
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    x, z = x * math.cos(ry) + z * math.sin(ry), z * math.cos(ry) - x * math.sin(ry)
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    return (x + pivot[0], y + pivot[1], z + pivot[2])


def draw(canvas, trade, female, tone, ox, oy, yaw, scale=9, pose=None):
    img = texture(trade, female, tone)
    polys = []
    boxes = [(b, *rest) for b, *rest in BODY]
    for part in [p for p in TRADES[trade][1] if not (female and p == 'delantal')] + EXTRA[female]:
        p = PARTS[part]
        boxes.append((*p[:8], UV[part], TILT.get(part)))
    ca, sa, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(.22), math.sin(.22)
    for box in boxes:
        bone = box[0]
        kind = 'body' if bone == 'body' else 'arm' if bone.endswith('arm') else None
        args = box if len(box) == 10 else (*box, None)
        for pts, color in quads(img, *args, BUILD[female][kind] if kind else (1, 1)):
            if pose and box[0] in pose:
                pts = [turn(q, PIVOTS[box[0]], pose[box[0]]) for q in pts]
            out, depth = [], 0
            for x, y, z in pts:
                rx, rz = x * ca - z * sa, x * sa + z * ca
                ry, rz = y * cp + rz * sp, rz * cp - y * sp
                out.append((ox + rx * scale, oy + ry * scale))
                depth += rz
            polys.append((depth, out, color))
    pen = ImageDraw.Draw(canvas)
    for _, pts, color in sorted(polys, key=lambda p: -p[0]):
        pen.polygon(pts, fill=color)


def preview(path):
    names = ['Minero', 'Mecánica', 'Granjera', 'Cazadora', 'Enfermera', 'Comerciante']
    trades, women = [0, 1, 2, 3, 4, 5], [0, 1, 1, 1, 1, 0]
    canvas = Image.new('RGB', (1500, 840), (44, 46, 52))
    pen = ImageDraw.Draw(canvas)
    try:
        font = ImageFont.truetype('DejaVuSans.ttf', 18)
    except OSError:
        font = ImageFont.load_default()
    for i in range(6):
        for row, yaw in enumerate((.35, 1.25)):
            draw(canvas, trades[i], women[i], (i // 3) % 2, 125 + 250 * i, 160 + 420 * row, yaw)
        pen.text((125 + 250 * i, 400), names[i], fill=(232, 232, 232), font=font, anchor="mm")
    canvas.save(path)


if __name__ == '__main__':
    os.makedirs(TEXTURES, exist_ok=True)
    for t, (name, *_) in enumerate(TRADES):
        for female in (0, 1):
            for tone in (0, 1):
                texture(t, female, tone).save(os.path.join(TEXTURES, f'{name.lower()}_{"f" if female else "m"}{tone}.png'))
    with open(JAVA, 'w', encoding='utf-8') as f:
        f.write(java())
    if '--vista' in sys.argv:
        preview(sys.argv[sys.argv.index('--vista') + 1])
