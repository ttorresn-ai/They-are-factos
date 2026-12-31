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
    'melena':    ('head', -4, -7, 3, 8, 9, 2, .15, None),
    'mochila':   ('body', -3, 1, 2, 6, 8, 3, .1, (122, 90, 56)),
    'manta':     ('body', -4, -1, 2, 8, 3, 3, .2, (150, 62, 52)),
    'delantal':  ('body', -4, 5, -3, 8, 10, 1, .05, (120, 88, 62)),
    'aljaba':    ('body', -1, -2, 2, 3, 11, 2, .1, (96, 66, 40)),
    'bolso':     ('body', 3, 8, -3, 3, 4, 2, .2, (170, 52, 48)),
    'libro':     ('body', -6, 8, -2, 2, 5, 4, .1, (58, 72, 116)),
    'bufanda':   ('body', -4, 0, -2, 8, 3, 4, .6, (156, 58, 50)),
    'catalejo':  ('body', 4, 9, -2, 2, 6, 2, .1, (180, 140, 62)),
    'pecho':     ('body', -4, 0, 0, 8, 4, 2, -.02, None),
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
TILT = {'pecho': (1, -2, -.42)}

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
]
SKINS = [(232, 190, 154), (162, 112, 80)]
HAIRS = [(92, 60, 36), (36, 28, 26)]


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


def fill(img, rect, color, rng, grain=.07):
    x, y, w, h = rect
    for i in range(x, x + w):
        for j in range(y, y + h):
            img.putpixel((i, j), shade(color, 1 + rng.uniform(-grain, grain)))


def texture(trade, female, tone):
    name, parts, shirt, vest, legs = TRADES[trade]
    rng = random.Random(trade * 10 + female * 2 + tone)
    img = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    skin, hair, boots = SKINS[tone], HAIRS[(tone + trade + female) % 2], (58, 42, 32)

    head = faces(0, 0, 8, 8, 8)
    for key, rect in head.items():
        fill(img, rect, hair if key in ('up', 'back') else skin, rng, .04)
    for key in ('right', 'left', 'back'):
        x, y, w, h = head[key]
        fill(img, (x, y, w, 3 if key != 'back' else 7), hair, rng)
    fx, fy = head['front'][:2]
    fill(img, (fx, fy, 8, 2), hair, rng)
    for ex in (1, 5):
        img.putpixel((fx + ex, fy + 4), (240, 240, 236, 255))
        img.putpixel((fx + ex + 1, fy + 4), (52, 70, 84, 255) if ex == 1 else (240, 240, 236, 255))
        if ex == 5:
            img.putpixel((fx + 5, fy + 4), (52, 70, 84, 255))
        fill(img, (fx + ex, fy + 3, 2, 1), hair, rng)
    img.putpixel((fx + 3, fy + 5), shade(skin, .86))
    img.putpixel((fx + 4, fy + 5), shade(skin, .86))
    fill(img, (fx + 3, fy + 6, 2, 1), (172, 90, 84) if female else shade(skin, .7)[:3], rng, 0)
    if not female and trade in (0, 3, 5):  # barba corta
        fill(img, (fx + 1, fy + 7, 6, 1), hair, rng)

    for key, (x, y, w, h) in faces(16, 16, 8, 12, 4).items():  # torso
        fill(img, (x, y, w, h), shirt, rng)
        if key in ('front', 'back', 'left', 'right'):
            if key == 'front':
                fill(img, (x, y, 3, 10), vest, rng)
                fill(img, (x + 5, y, 3, 10), vest, rng)
                for j in (2, 5, 8):
                    img.putpixel((x + 3, y + j), (206, 170, 80, 255))
            else:
                fill(img, (x, y, w, 10), vest, rng)
            fill(img, (x, y + 10, w, 1), (60, 44, 32), rng)
            fill(img, (x, y + 11, w, 1), legs, rng)
    for key, (x, y, w, h) in faces(40, 16, 4, 12, 4).items():  # brazo
        fill(img, (x, y, w, h), skin if key == 'down' else shirt, rng)
        if key in ('front', 'back', 'left', 'right'):
            fill(img, (x, y + 8, w, 4), skin, rng, .04)
    for key, (x, y, w, h) in faces(0, 16, 4, 12, 4).items():  # pierna
        fill(img, (x, y, w, h), boots if key == 'down' else legs, rng)
        if key in ('front', 'back', 'left', 'right'):
            fill(img, (x, y + 8, w, 4), boots, rng)

    if female:  # misma ropa que el torso, fila a fila, para que la prenda siga sin cortes
        u, v = UV['pecho']
        chest = faces(u, v, 8, 4, 2)
        tx, ty = faces(16, 16, 8, 12, 4)['front'][:2]
        for key, (x, y, w, h) in chest.items():
            for i in range(w):
                for j in range(h):
                    col = i if w == 8 else (0 if key == 'right' else 7)
                    row = 1 + j if h == 4 else (1 if key == 'up' else 4)
                    img.putpixel((x + i, y + j), img.getpixel((tx + col, ty + row)))

    for part in parts + (['melena'] if female else []):
        p = PARTS[part]
        color = p[8] or hair
        for key, (x, y, w, h) in faces(*UV[part], *p[4:7]).items():
            fill(img, (x, y, w, h), color, rng)
            if part in ('mochila', 'bolso', 'libro') and key in ('front', 'back', 'left', 'right'):
                fill(img, (x, y + 1, w, 1), shade(color, .65)[:3], rng)
            if part in ('copa_alta', 'copa_paja') and key in ('front', 'back', 'left', 'right'):
                fill(img, (x, y + h - 1, w, 1), (150, 52, 46), rng)
            if part in ('gafas', 'lentes') and key == 'front':
                for i in (1, 2, 5, 6):
                    for j in range(h):
                        img.putpixel((x + i, y + j), (150, 210, 220, 255) if part == 'gafas' else (214, 232, 238, 255))
            if part == 'bolso' and key == 'front' and trade == 4:  # cruz de enfermería
                for i, j in ((1, 0), (0, 1), (1, 1), (2, 1), (1, 2)):
                    img.putpixel((x + i, y + j), (244, 244, 240, 255))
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
    return f'''package com.ejemplo.rtscolony.client;

/** Generado por tools/civiles.py. No editar a mano. */
final class CivilParts {{
    record Part(String name, String bone, int u, int v, int x, int y, int z, int w, int h, int d, float grow,
                int pivotY, int pivotZ, float tilt) {{}}

    static final int TEXTURE_SIZE = {SIZE};

    static final Part[] ALL = {{
{(","+chr(10)).join(lines)}
    }};

    /** Accesorios de cada oficio, en el orden de CivilProfile.Trade. "melena" y "pecho" van aparte. */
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


def quads(img, bone, x, y, z, w, h, d, grow, uv, tilt=None):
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
    for part in TRADES[trade][1] + (['melena', 'pecho'] if female else []):
        p = PARTS[part]
        boxes.append((*p[:8], UV[part], TILT.get(part)))
    ca, sa, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(.22), math.sin(.22)
    for box in boxes:
        for pts, color in quads(img, *box):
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
    names = ['Minero', 'Mecánica', 'Granjero', 'Cazadora', 'Enfermera', 'Comerciante', 'Erudito', 'Vigía']
    women = [0, 1, 0, 1, 1, 0, 0, 1]
    canvas = Image.new('RGB', (1000, 820), (44, 46, 52))
    pen = ImageDraw.Draw(canvas)
    try:
        font = ImageFont.truetype('DejaVuSans.ttf', 18)
    except OSError:
        font = ImageFont.load_default()
    for i in range(8):
        ox, oy = 125 + 250 * (i % 4), 150 + 400 * (i // 4)
        draw(canvas, i, women[i], (i // 3) % 2, ox, oy, .5)
        pen.text((ox, oy + 240), names[i], fill=(232, 232, 232), font=font, anchor="mm")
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
