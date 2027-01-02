"""Genera las plantillas del Portal al Nether (portal_N y portal_N_inf). Requiere nbtlib y Pillow."""
import random
from nbtlib import File, Compound, List, Int, String

OUT = 'src/main/resources/data/rtscolony/structure/'
SIZE, HEIGHT = 15, 14
SALIDA = (7, 1, 14)  # borde del módulo: el embudo se pone por fuera


def build(level, infected):
    rnd = random.Random(level * 10 + infected)
    blocks = {}
    def put(x, y, z, name, props=None):
        blocks[(x, y, z)] = (name, tuple(sorted((props or {}).items())))
    for x in range(SIZE):
        for y in range(HEIGHT):
            for z in range(SIZE):
                put(x, y, z, 'minecraft:air')
    for x in range(SIZE):
        for z in range(SIZE):
            near = abs(x - 7) <= 4 and abs(z - 6) <= 3
            put(x, 0, z, 'minecraft:netherrack' if near and rnd.random() < 0.55
                else 'minecraft:polished_blackstone_bricks')
    # Marco: más alto en cada nivel. El velo es vidrio, no portal de verdad (no teletransporta).
    top = 6 + level * 2
    for x in range(4, 11):
        for y in range(1, top + 1):
            edge = x in (4, 10) or y in (1, top)
            if edge:
                put(x, y, 6, 'minecraft:crying_obsidian' if rnd.random() < 0.12 * level else 'minecraft:obsidian')
            else:
                put(x, y, 6, 'minecraft:purple_stained_glass')
    corners = [(1, 1), (13, 1), (1, 13), (13, 13)]
    for x, z in corners:
        for y in range(1, 2 + level):
            put(x, y, z, 'minecraft:polished_blackstone_bricks')
        put(x, 2 + level, z, 'minecraft:soul_lantern')
    for z in range(8, 14):
        put(7, 0, z, 'minecraft:gilded_blackstone' if level == 3 else 'minecraft:chiseled_polished_blackstone')
    if level >= 2:
        for x, z in ((2, 6), (12, 6)):
            put(x, 1, z, 'minecraft:magma_block')
            put(x, 2, z, 'minecraft:magma_block')
    sx, sy, sz = SALIDA
    put(sx, sy, sz, 'rtscolony:salida_nether')
    if infected:
        for (x, y, z), (name, _) in list(blocks.items()):
            if (x, y, z) == SALIDA:
                continue
            if name == 'minecraft:air' and y == 1 and rnd.random() < 0.08:
                put(x, y, z, 'minecraft:cobweb')
            elif name != 'minecraft:air' and rnd.random() < 0.15:
                put(x, y, z, 'minecraft:mossy_cobblestone')
    return blocks


def save(name, blocks):
    palette, index, out = [], {}, []
    for pos, state in blocks.items():
        if state not in index:
            index[state] = len(palette)
            entry = Compound({'Name': String(state[0])})
            if state[1]:
                entry['Properties'] = Compound({k: String(v) for k, v in state[1]})
            palette.append(entry)
        out.append(Compound({'pos': List[Int]([Int(v) for v in pos]), 'state': Int(index[state])}))
    File({'DataVersion': Int(3955), 'size': List[Int]([Int(SIZE), Int(HEIGHT), Int(SIZE)]),
          'palette': List[Compound](palette), 'blocks': List[Compound](out),
          'entities': List[Compound]([])}, gzipped=True).save(OUT + name + '.nbt')


for level in (1, 2, 3):
    save(f'portal_{level}', build(level, 0))
    save(f'portal_{level}_inf', build(level, 1))

# Textura de la boca de salida.
from PIL import Image, ImageDraw
im = Image.new('RGBA', (16, 16), (45, 38, 48, 255))
d = ImageDraw.Draw(im)
d.rectangle([1, 1, 14, 14], outline=(110, 90, 120, 255))
d.rectangle([4, 4, 11, 11], fill=(12, 6, 16, 255), outline=(190, 90, 230, 255))
im.save('src/main/resources/assets/rtscolony/textures/block/salida_nether.png')
