"""Paints the obsidian golem's 128x128 texture to the box-UV layout of vanilla's iron golem model (which draws it):
obsidian's near-black purple with paler purple glints scattered through it, a heavier brow, glowing violet eyes.
Old-Minecraft style. Writes textures/entity/obsidian_golem/obsidian_golem.png.
"""
from oldpaint import Canvas, ramp

c = Canvas(128, 128, 6610)
OBS = ramp('#09070d', '#120d19', '#1b1425', '#251b33', '#302343', '#3f2e58')
GLINT = ramp('#5b4384', '#7a5aa6', '#9b7cc4')
EYE = ramp('#c9a8f0', '#efe2ff')


def flecks(face_rect, chance, rng=c.rng):
    """Obsidian's paler purple glints, one pixel each."""
    x0, y0, w, h = face_rect
    for y in range(h):
        for x in range(w):
            if rng.random() < chance:
                c.px[x0 + x, y0 + y] = GLINT[rng.randrange(3) if rng.random() < 0.3 else 0]


def part(off, size, base=2.6, chance=0.05):
    f = c.box(off, size, OBS, base, grad=0.6, noise=0.5)
    for name, rect in f.items():
        flecks(rect, chance * (0.4 if name == 'down' else 1.0))
    return f


head = part((0, 0), (8, 10, 8), 2.8)
part((24, 0), (2, 4, 2), 2.9)
part((0, 40), (18, 12, 11), 2.5)
part((0, 70), (9, 5, 6), 2.2)
part((60, 21), (4, 30, 6), 2.6)
part((60, 58), (4, 30, 6), 2.6)
part((37, 0), (6, 16, 5), 2.3)
part((60, 0), (6, 16, 5), 2.3)

face = head['north']
c.fill(face, 0, 2, 8, 1, OBS, 0.6, noise=0.2)   # the brow
for x, y in ((1, 3), (2, 3), (5, 3), (6, 3)):
    c.dot(face, x, y, EYE[0] if x in (1, 6) else EYE[1])
print(c.save('obsidian_golem/obsidian_golem.png'))
