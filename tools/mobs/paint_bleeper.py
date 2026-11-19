"""Paints the Bleeper's 64x64 texture (a tall blue creeper) to the box-UV layout of tools/models/bleeper.bbmodel
(written by build_mob_models.py). Old-Minecraft style: one cold blue, mottled as the old creeper is, the classic
black face. Writes textures/entity/bleeper/bleeper.png.
"""
import random

from oldpaint import Canvas, ramp

c = Canvas(64, 64, 4021)
BLUE = ramp('#16233a', '#203352', '#2b456c', '#385a88', '#4a72a3', '#6690bd', '#8aaed2')
BLACK = ramp('#05070b', '#0c1119')

blotch_rng = random.Random(77)
BLOTCHES = {}


def mottle(fx, fy, fw, fh, face):
    """Crisp little patches a step lighter or darker, as the old creeper's hide has (fixed per face pixel)."""
    key = (face, fw, fh, fx // 2, fy // 2)
    if key not in BLOTCHES:
        r = blotch_rng.random()
        BLOTCHES[key] = 0.9 if r < 0.22 else -0.9 if r < 0.44 else 0.0
    return BLOTCHES[key]


head = c.box((0, 0), (8, 8, 8), BLUE, 3.4, mottle, grad=0.6)
body = c.box((16, 16), (8, 18, 4), BLUE, 3.2, mottle, grad=1.2)
leg = c.box((0, 16), (4, 9, 4), BLUE, 2.9, mottle, grad=0.9)

face = head['north']
for x, y in [(1, 2), (2, 2), (1, 3), (2, 3), (5, 2), (6, 2), (5, 3), (6, 3),
             (3, 4), (4, 4), (2, 5), (3, 5), (4, 5), (5, 5), (2, 6), (3, 6), (4, 6), (5, 6), (2, 7), (5, 7)]:
    c.dot(face, x, y, BLACK[0] if (x + y) % 3 else BLACK[1])

# The soles a shade darker.
for name in ('north', 'south', 'east', 'west'):
    for fx in range(4):
        c.dot(leg[name], fx, 8, c.pick(BLUE, 1.2))

print(c.save('bleeper/bleeper.png'))
