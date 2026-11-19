"""Paints the weeper's 64x32 skin (old-Minecraft style): a grey creeper, mottled as the old creeper is, with one great
eye filling the middle of its face where a creeper's eyes and mouth would be.

The weeper is drawn with vanilla's creeper model, so the faces follow its box-UV offsets (CreeperEntityModel: head 8x8x8
at 0,0; body 8x12x4 at 16,16; the four legs share 4x6x4 at 0,16). Writes
src/main/resources/assets/eternalreturn/textures/entity/weeper.png (or the path given).
"""
import math
import os
import random
import sys

from PIL import Image

W, H = 64, 32
STEPS = 3


def ramp(*cs):
    """The skin's shades: the given stops with STEPS - 1 close in-between shades after each."""
    stops = [tuple(int(c.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4)) for c in cs]
    out = []
    for a, b in zip(stops, stops[1:]):
        out += [tuple(round(a[k] + (b[k] - a[k]) * j / STEPS) for k in range(3)) + (255,) for j in range(STEPS)]
    return out + [stops[-1] + (255,)]


# One cold grey, varied by value only.
SKIN = ramp('#2e3132', '#55595a', '#7f8384', '#a9adad', '#d2d5d4')
BASE = 2.5

# Light by the direction a face points: tops lit, undersides dark.
LIGHT = {'up': 0.6, 'north': 0.0, 'south': -0.2, 'east': -0.35, 'west': -0.35, 'down': -1.2}


def faces(off, size):
    u, v = off
    w, h, d = size
    return {
        'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d),
        'east': (u, v + d, d, h), 'north': (u + d, v + d, w, h),
        'west': (u + d + w, v + d, d, h), 'south': (u + 2 * d + w, v + d, w, h),
    }


HEAD = faces((0, 0), (8, 8, 8))
BODY = faces((16, 16), (8, 12, 4))
LEG = faces((0, 16), (4, 6, 4))

# The eye on the head's front (8x8): w white, s white in shadow, i iris, p pupil; its corners left as skin, so it's round.
EYE = [
    '........',
    '..wwww..',
    '.wwiiww.',
    '.wippiw.',
    '.wippiw.',
    '.swiiws.',
    '..ssss..',
    '........',
]
EYE_COLOURS = {
    'w': (232, 232, 224, 255),
    's': (196, 197, 190, 255),
    'i': (122, 30, 30, 255),
    'p': (12, 12, 12, 255),
}


class Painter:
    def __init__(self, seed):
        self.img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        self.px = self.img.load()
        self.rng = random.Random(seed)
        self.waves = [(self.rng.uniform(0.2, 0.4), self.rng.uniform(0.2, 0.4), self.rng.uniform(0, 6.3))
                      for _ in range(3)]
        # The creeper's mottling: crisp-edged blotches a couple of pixels across, darker and lighter, on a coarse grid.
        self.blotch = {}

    def drift(self, x, y):
        return sum(math.sin(x * a + y * b + p) for a, b, p in self.waves) / 3 * 0.4

    def mottle(self, x, y):
        cell = (x // 2, y // 2)
        if cell not in self.blotch:
            r = self.rng.random()
            self.blotch[cell] = -1.0 if r < 0.22 else 0.8 if r > 0.84 else 0.0
        return self.blotch[cell]

    def pick(self, t):
        i = int(math.floor(t * STEPS + self.rng.random()))
        return SKIN[max(0, min(len(SKIN) - 1, i))]

    def paint(self, rect, light, grad):
        x0, y0, fw, fh = rect
        for fy in range(fh):
            for fx in range(fw):
                x, y = x0 + fx, y0 + fy
                t = BASE + light + self.drift(x, y) + self.mottle(x, y) + (self.rng.random() - 0.5) * 1.1
                if grad and fh > 1:
                    t += grad * (0.5 - (fy + 0.5) / fh)
                self.px[x, y] = self.pick(t)

    def box(self, f, grad=0.6, shade=0.0):
        for face, rect in f.items():
            self.paint(rect, LIGHT[face] + shade, grad if face not in ('up', 'down') else 0)


def paint(seed=7121):
    p = Painter(seed)
    p.box(HEAD)
    p.box(BODY, shade=-0.1)
    p.box(LEG, grad=1.0, shade=-0.2)
    x0, y0 = HEAD['north'][:2]
    for fy, row in enumerate(EYE):
        for fx, c in enumerate(row):
            if c in EYE_COLOURS:
                p.px[x0 + fx, y0 + fy] = EYE_COLOURS[c]
    return p.img


def main():
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
        root, 'src/main/resources/assets/eternalreturn/textures/entity/weeper.png')
    paint().save(out)
    print('wrote', out)


if __name__ == '__main__':
    main()
