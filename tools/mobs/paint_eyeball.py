"""Paints the eyeball's 64x32 box-UV texture and its glow layer (old-Minecraft style: small ramps, value shading, dithering).

The face layout follows the cubes' box-UV offsets in tools/models/eyeball.bbmodel (EyeballModel draws the same boxes):
a white cube of an eyeball 10 pixels across with an 8x8 iris on its front, and five thin vein tendrils of three segments
trailing behind. Red veins spread from the back over the white and fade out toward the iris.

Writes src/main/resources/assets/eternalreturn/textures/entity/eyeball/eyeball.png, eyeball_glow.png (the iris alone,
burning red as the laser charges) and eyeball_glow_rest.png (the iris in its own colours, its faint glow in the dark), or
into the folder given.
"""
import os
import random
import sys

from PIL import Image

W, H = 64, 32
img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
glow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
px = img.load()
gpx = glow.load()
rng = random.Random(4417)


def ramp(*cs):
    return [tuple(int(c.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in cs]


# Cold off-whites, a little grey, as old textures keep their whites.
WHITE = ramp('#77767c', '#98979c', '#b5b4b8', '#cfcdcf', '#e3e1e1', '#f3f1ee')
# Blood red, one hue, darker toward the roots.
VEIN = ramp('#3d0b0d', '#5c1214', '#7d1a1a', '#9e2522', '#bb3a32', '#cf5a4f')
# Thin vein ends: pale pinks fading into the white.
PINK = ramp('#b98a8a', '#cfa2a0', '#ddb7b4')
PURPLE = ramp('#2a1645', '#3c2163', '#52307f', '#6a449a')
BLUE = ramp('#1a2c66', '#253f8c', '#3457b0', '#4b74cc', '#6f95dc')
PUPIL = ramp('#08070c', '#141219')[0]

# Light by face: tops lit, undersides dark, sides a little darker than the front.
LIGHT = {'up': 0.6, 'north': 0.0, 'south': -0.3, 'east': -0.35, 'west': -0.35, 'down': -1.2}
STEPS = 3
SCATTER = 2.5


def faces(off, size):
    """Box-UV rects (x, y, w, h) of a cube of size (w, h, d) at uv offset off. 'east' is the strip left of the front."""
    u, v = off
    w, h, d = size
    return {
        'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d),
        'east': (u, v + d, d, h), 'north': (u + d, v + d, w, h),
        'west': (u + d + w, v + d, d, h), 'south': (u + 2 * d + w, v + d, w, h),
    }


def pick(colours, t):
    """Scatters pixel by pixel between close shades: each ramp step is split into STEPS in-between shades."""
    f = max(0, min((len(colours) - 1) * STEPS, int(t * STEPS + rng.random())))
    a, b = colours[f // STEPS], colours[min(len(colours) - 1, f // STEPS + 1)]
    k = (f % STEPS) / STEPS
    return tuple(round(a[i] + (b[i] - a[i]) * k) for i in range(3)) + (255,)


def paint(rect, face, colours, base, grad=0.6, noise=0.35):
    x0, y0, fw, fh = rect
    for fy in range(fh):
        for fx in range(fw):
            t = base + LIGHT[face]
            if face not in ('up', 'down') and fh > 1:
                t += grad * (0.5 - (fy + 0.5) / fh)
            t += (rng.random() - 0.5) * noise * SCATTER
            px[x0 + fx, y0 + fy] = pick(colours, t)


def backness(face, fx, fy, fw, fh):
    """How near the back (the tail end) a pixel of a face is: 1 at the back edge, 0 at the front edge."""
    if face == 'east':
        return 1.0 - fx / max(1, fw - 1)
    if face == 'west':
        return fx / max(1, fw - 1)
    if face in ('up', 'down'):
        return 1.0 - fy / max(1, fh - 1)
    return 1.0 if face == 'south' else 0.0


def vein_colour(life):
    """life 1 at a vein's root, 0 at its tip: dark red, then lighter red, then a pale pink end."""
    if life > 0.35:
        return pick(VEIN, 1.0 + life * 3.0)
    return pick(PINK, life * 4.0)


def walk(rect, start, step, length, depth=0):
    """A vein: a crooked line from start, mostly along step, branching now and then."""
    x0, y0, fw, fh = rect
    x, y = start
    for i in range(length):
        if 0 <= x < fw and 0 <= y < fh:
            px[x0 + x, y0 + y] = vein_colour(1.0 - i / length)
        # Mostly straight on, sometimes a pixel aside (a diagonal step keeps the line joined at the corners).
        if rng.random() < 0.35:
            if step[0] == 0:
                x += rng.choice((-1, 1))
            else:
                y += rng.choice((-1, 1))
        else:
            x += step[0]
            y += step[1]
        if depth < 2 and i > 1 and rng.random() < 0.12:
            side = (step[1], step[0]) if rng.random() < 0.5 else (-step[1], -step[0])
            branch = ((step[0] + side[0]), (step[1] + side[1]))
            branch = (max(-1, min(1, branch[0])), max(-1, min(1, branch[1])))
            walk(rect, (x, y), branch if rng.random() < 0.5 else step, max(2, (length - i) // 2), depth + 1)


def veins(rect, face):
    """Veins over one face, running from its back edge toward the front (from the middle outward on the back face)."""
    x0, y0, fw, fh = rect
    if face == 'south':
        cx, cy = fw // 2, fh // 2
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (1, -1), (-1, -1)):
            walk(rect, (cx + (dx > 0) - 1 + rng.randint(0, 1), cy + (dy > 0) - 1 + rng.randint(0, 1)),
                 (dx, dy) if dx == 0 or dy == 0 else ((dx, 0) if rng.random() < 0.5 else (0, dy)), max(fw, fh) // 2 + 1)
        return
    if face == 'north':
        return
    count = max(2, (fh if face in ('east', 'west') else fw) // 3)
    across = fh if face in ('east', 'west') else fw
    starts = rng.sample(range(across), min(count, across))
    for a in starts:
        reach = rng.randint(int(0.45 * (fw if face in ('east', 'west') else fh)), int(0.85 * (fw if face in ('east', 'west') else fh)))
        if face == 'east':
            walk(rect, (0, a), (1, 0), reach)
        elif face == 'west':
            walk(rect, (fw - 1, a), (-1, 0), reach)
        else:
            walk(rect, (a, 0), (0, 1), reach)


def eyeball_box(off, size):
    for face, rect in faces(off, size).items():
        paint(rect, face, WHITE, 3.6)
        # A faint pink flush toward the back, under the veins.
        x0, y0, fw, fh = rect
        for fy in range(fh):
            for fx in range(fw):
                if backness(face, fx, fy, fw, fh) > 0.75 and rng.random() < 0.35:
                    px[x0 + fx, y0 + fy] = pick(PINK, 1.0 + rng.random())
        veins(rect, face)


# The eyeball: one 10-pixel cube, slightly bigger than a player's head.
eyeball_box((0, 0), (10, 10, 10))

# The iris, painted on the front: purple rim, blue ring, a square black pupil, one glint.
IRIS = ['..PPPP..',
        '.PpBBpP.',
        'PpBBBBpP',
        'PBBKKBbP',
        'PBBKKBBP',
        'PpBBBBpP',
        '.PpBBpP.',
        '..PPPP..']
x0, y0, fw, fh = faces((0, 0), (10, 10, 10))['north']
x0 += 1
y0 += 1
for fy, row in enumerate(IRIS):
    for fx, c in enumerate(row):
        if c == '.':
            continue
        if c == 'P':
            colour = pick(PURPLE, 1.0 + rng.random())
        elif c == 'p':
            colour = pick(PURPLE, 2.4 + rng.random() * 0.6)
        elif c == 'B':
            colour = pick(BLUE, 1.6 + rng.random() * 1.2)
        elif c == 'b':
            colour = pick(BLUE, 3.6)
        else:
            colour = PUPIL
        px[x0 + fx, y0 + fy] = colour
px[x0 + 3, y0 + 3] = WHITE[5][:3] + (255,)  # the glint

# The glow layer: the iris alone, the ring burning bright, the pupil a white-hot point (drawn additively, so black is unlit).
for fy, row in enumerate(IRIS):
    for fx, c in enumerate(row):
        if c in 'Bb':
            gpx[x0 + fx, y0 + fy] = (255, 70 + rng.randint(0, 40), 60, 255)
        elif c in 'Pp':
            gpx[x0 + fx, y0 + fy] = (190, 25, 40, 255)
        elif c == 'K':
            gpx[x0 + fx, y0 + fy] = (255, 230, 210, 255)

# The resting glow: the iris in its own colours, a faint light in the dark.
rest = Image.new('RGBA', (W, H), (0, 0, 0, 0))
for fy, row in enumerate(IRIS):
    for fx, c in enumerate(row):
        if c != '.':
            rest.putpixel((x0 + fx, y0 + fy), px[x0 + fx, y0 + fy])

# Tendrils: two sets of three thin segments (1x1x3), darker at the root.
for u in (40, 48):
    for v, base in ((0, 1.2), (4, 2.2), (8, 3.2)):
        for face, rect in faces((u, v), (1, 1, 3)).items():
            paint(rect, face, VEIN, base + (0.3 if u == 48 else 0.0), grad=0.0, noise=0.45)

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'eternalreturn', 'textures', 'entity', 'eyeball')
os.makedirs(out, exist_ok=True)
img.save(os.path.join(out, 'eyeball.png'))
glow.save(os.path.join(out, 'eyeball_glow.png'))
rest.save(os.path.join(out, 'eyeball_glow_rest.png'))
