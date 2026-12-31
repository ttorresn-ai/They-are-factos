#!/usr/bin/env python3
"""Vista previa animada de los gestos (requiere Pillow y un JDK): python3 tools/gestos.py salida.gif

Las poses salen de Gesture.java, así que se ve lo mismo que calcula el juego.
"""
import os, subprocess, sys, tempfile
sys.dont_write_bytecode = True
from PIL import Image, ImageDraw, ImageFont
import civiles

NAMES = ['Explicar', 'Saludar', 'Asentir', 'Negar', 'Señalar', 'Encogerse', 'Pensar', 'Celebrar', 'Alarma', 'Lamentar']
DUMP = '''import com.ejemplo.rtscolony.Gesture;
public class Dump {
    public static void main(String[] a) {
        for (int t = 0; t < 60; t += 2) for (Gesture g : Gesture.values()) {
            var p = g.pose(t, 60);
            System.out.println(p.weight() + " " + p.headX() + " " + p.headY() + " " + p.headZ() + " " + p.rightX()
                    + " " + p.rightY() + " " + p.rightZ() + " " + p.leftX() + " " + p.leftY() + " " + p.leftZ());
        }
    }
}
'''


def poses():
    source = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'java', 'com', 'ejemplo', 'rtscolony', 'Gesture.java')
    with tempfile.TemporaryDirectory() as tmp:
        dump = os.path.join(tmp, 'Dump.java')
        with open(dump, 'w') as f:
            f.write(DUMP)
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, source, dump], check=True, capture_output=True)
        out = subprocess.run(['java', '-cp', tmp, 'Dump'], check=True, capture_output=True, text=True).stdout
    return [[float(v) for v in line.split()] for line in out.splitlines()]


def main(path):
    values = poses()
    try:
        font = ImageFont.truetype('DejaVuSans.ttf', 17)
    except OSError:
        font = ImageFont.load_default()
    frames = []
    for n in range(30):
        canvas = Image.new('RGB', (1000, 660), (44, 46, 52))
        pen = ImageDraw.Draw(canvas)
        for g, name in enumerate(NAMES):
            w, hx, hy, hz, *arms = values[n * len(NAMES) + g]
            pose = {'head': (w * hx, w * hy, w * hz), 'right_arm': tuple(w * v for v in arms[:3]),
                    'left_arm': tuple(w * v for v in arms[3:])}
            x, y = 100 + 200 * (g % 5), 115 + 330 * (g // 5)
            civiles.draw(canvas, g % 8, g % 2, (g // 2) % 2, x, y, .5, 7, pose)
            pen.text((x, y + 190), name, fill=(232, 232, 232), font=font, anchor='mm')
        frames.append(canvas)
    frames[0].save(path, save_all=True, append_images=frames[1:], duration=100, loop=0)
    frames[9].save(os.path.splitext(path)[0] + '.png')


if __name__ == '__main__':
    main(sys.argv[1])
