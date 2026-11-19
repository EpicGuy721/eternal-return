"""Shared painting helpers for the box-UV mob textures (old-Minecraft style: small ramps of one hue, value shading,
pixel-by-pixel scatter between close shades, no clumps, no semi-transparency). Used by the paint_*.py scripts here.
"""
import os
import random

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ENTITY = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'eternalreturn', 'textures', 'entity')

# Light by face: tops lit, undersides dark, sides a little darker than the front.
LIGHT = {'up': 0.8, 'north': 0.0, 'south': -0.2, 'east': -0.4, 'west': -0.4, 'down': -1.5}
STEPS = 3
SCATTER = 2.5


def ramp(*cs):
    return [tuple(int(c.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in cs]


def faces(off, size):
    """The six face rectangles (x, y, w, h) of a box-UV cube at texture offset off with size (w, h, d)."""
    u, v = off
    w, h, d = size
    return {
        'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d),
        'east': (u, v + d, d, h), 'north': (u + d, v + d, w, h),
        'west': (u + d + w, v + d, d, h), 'south': (u + 2 * d + w, v + d, w, h),
    }


class Canvas:
    def __init__(self, w, h, seed):
        self.img = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        self.px = self.img.load()
        self.rng = random.Random(seed)

    def pick(self, colours, t):
        """Scatters pixel by pixel between close shades: each ramp step is split into STEPS in-between shades."""
        f = max(0, min((len(colours) - 1) * STEPS, int(t * STEPS + self.rng.random())))
        a, b = colours[f // STEPS], colours[min(len(colours) - 1, f // STEPS + 1)]
        k = (f % STEPS) / STEPS
        return tuple(round(a[i] + (b[i] - a[i]) * k) for i in range(3)) + (255,)

    def paint(self, rect, face, colours, base, pattern=None, grad=0.9, noise=0.4):
        """Fills a face from a ramp: base value, lit by the face's direction, lighter at the top, noise, scattered."""
        x0, y0, fw, fh = rect
        for fy in range(fh):
            for fx in range(fw):
                t = base + LIGHT[face]
                if face not in ('up', 'down') and fh > 1:
                    t += grad * (0.5 - (fy + 0.5) / fh)
                if pattern:
                    t += pattern(fx, fy, fw, fh, face)
                t += (self.rng.random() - 0.5) * noise * SCATTER
                self.px[x0 + fx, y0 + fy] = self.pick(colours, t)

    def box(self, off, size, colours, base, pattern=None, **kw):
        f = faces(off, size)
        for face, rect in f.items():
            self.paint(rect, face, colours, base, pattern, **kw)
        return f

    def dot(self, rect, fx, fy, colour):
        x0, y0, fw, fh = rect
        if 0 <= fx < fw and 0 <= fy < fh:
            self.px[x0 + fx, y0 + fy] = colour

    def fill(self, rect, fx, fy, w, h, colours, t, noise=0.3):
        """A small scattered patch inside a face (markings, plates)."""
        for y in range(fy, fy + h):
            for x in range(fx, fx + w):
                self.dot(rect, x, y, self.pick(colours, t + (self.rng.random() - 0.5) * noise * SCATTER))

    def clear(self, rect, fx, fy, w, h):
        for y in range(fy, fy + h):
            for x in range(fx, fx + w):
                self.dot(rect, x, y, (0, 0, 0, 0))

    def save(self, rel):
        path = os.path.join(ENTITY, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        self.img.save(path)
        return path
