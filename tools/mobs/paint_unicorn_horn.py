"""Paints the unicorn squid's horn texture, 32x16 (old-Minecraft style: one hue, value shading, dithering).

The horn is three boxes drawn by UnicornSquidRenderer.getHornModelData: 3x3x3 at uv (0, 0), 2x3x2 at (12, 0) and
1x2x1 at (20, 0), bottom to top. Box UV lays each box's four sides out in one strip that runs round it, so a
spiral groove is drawn as a diagonal across that strip, continuous round every box (each box's perimeter is a
multiple of the groove's period). Writes
src/main/resources/assets/eternalreturn/textures/entity/squid/unicorn_horn.png (or the path given).
"""
import os
import random
import sys

from PIL import Image

W, H = 32, 16
img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
px = img.load()
rng = random.Random(1117)


def ramp(*cs):
    return [tuple(int(c.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in cs]


# Pearl: a cold off-white, value steps only.
PEARL = ramp('#4f5254', '#74787a', '#9a9e9f', '#bcbfbe', '#d8dad6', '#eeefea')
LIGHT = {'up': 1.0, 'north': 0.0, 'south': -0.3, 'east': -0.6, 'west': -0.6, 'down': -1.6}
PERIOD = 4


def shade(t):
    """A ramp shade for value t (0 darkest), scattered by a little noise so neighbours usually differ."""
    t += rng.uniform(-0.55, 0.55)
    return PEARL[max(0, min(len(PEARL) - 1, int(round(t))))]


def box(off, size, height_below):
    """One box: its sides run round it (east, north, west, south), the top and bottom above them."""
    u, v = off
    w, h, d = size
    sides = [('east', d), ('north', w), ('west', d), ('south', w)]
    col = 0
    for face, fw in sides:
        for fx in range(fw):
            for fy in range(h):
                around = col + fx
                up = height_below + (h - 1 - fy)  # height above the horn's foot
                groove = (around + up) % PERIOD == 0
                t = 3.6 + LIGHT[face] + up * 0.12 - (1.6 if groove else 0.0)
                px[u + col + fx, v + d + fy] = shade(t)
        col += fw
    for face, x0 in (('up', u + d), ('down', u + d + w)):
        for fx in range(w):
            for fy in range(d):
                px[x0 + fx, v + fy] = shade(3.6 + LIGHT[face] + height_below * 0.12)


box((0, 0), (3, 3, 3), 0)
box((12, 0), (2, 3, 2), 3)
box((20, 0), (1, 2, 1), 6)

out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets',
                                                         'eternalreturn', 'textures', 'entity', 'squid', 'unicorn_horn.png')
os.makedirs(os.path.dirname(out), exist_ok=True)
img.save(out)
print('wrote', os.path.normpath(out))
