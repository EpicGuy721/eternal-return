"""Paints the Valkyrie's 64x64 texture to the box-UV layout of tools/models/valkyrie.bbmodel (build_mob_models.py):
a pale face under blonde hair, a steel helm with small white wings, a white robe with a gold belt and hem, white
feathered wings. Old-Minecraft style (one hue per material, value shading, scattered shades). Writes
textures/entity/valkyrie/valkyrie.png.
"""
from oldpaint import Canvas, faces, ramp

c = Canvas(64, 64, 9133)
SKIN = ramp('#8a6a58', '#a8836e', '#c39d86', '#d6b29b', '#e6c7b1', '#f2dccb')
HAIR = ramp('#5e4a22', '#7d652d', '#9c7f39', '#b99946', '#d1b25a', '#e3c977')
ROBE = ramp('#73777d', '#8f949a', '#aaaeb4', '#c3c7cb', '#d9dcdf', '#ecedef')
GOLD = ramp('#54400f', '#745a15', '#967620', '#b8952b', '#d3b13e', '#e8cb5e')
STEEL = ramp('#2e3238', '#444a52', '#5d646d', '#78808a', '#959da6', '#b5bcc3')
EYE = ramp('#101418', '#f4f6f8')

# Head: skin, hair over the top, back and the upper sides, a fringe on the brow.
head = c.box((0, 0), (8, 8, 8), SKIN, 3.3, grad=0.4, noise=0.25)
c.paint(head['up'], 'up', HAIR, 3.4)
for side in ('south', 'east', 'west'):
    x0, y0, w, h = head[side]
    c.paint((x0, y0, w, h), side, HAIR, 3.6, grad=0.8)
face = head['north']
c.fill(face, 0, 0, 8, 2, HAIR, 3.9)
c.fill(face, 0, 2, 1, 5, HAIR, 3.4)
c.fill(face, 7, 2, 1, 5, HAIR, 3.4)
for x, col in ((1, EYE[1]), (2, EYE[0]), (5, EYE[0]), (6, EYE[1])):
    c.dot(face, x, 4, col)
c.dot(face, 3, 6, c.pick(SKIN, 1.6))
c.dot(face, 4, 6, c.pick(SKIN, 1.6))

# Helm (the head's outer cube): a steel cap over the top and the upper rows, a small white wing on each side.
helm = faces((32, 0), (8, 8, 8))
c.paint(helm['up'], 'up', STEEL, 3.4)
for side in ('north', 'south', 'east', 'west'):
    x0, y0, w, h = helm[side]
    c.paint((x0, y0, w, 3), side, STEEL, 3.2, grad=0.0)
    c.dot(helm[side], w // 2 - 1, 2, c.pick(GOLD, 4.0))   # a gold rivet on each side of the band
for side in ('east', 'west'):
    for y in range(0, 5):
        for x in range(2 + y // 2, 7):
            if (x + y) % 2 == 0 or y < 3:
                c.dot(helm[side], x if side == 'west' else 7 - x, y - 1 if y > 0 else 0, c.pick(ROBE, 4.4 - y * 0.35))

# Robe: white, a gold neckline and belt.
body = c.box((16, 16), (8, 10, 4), ROBE, 3.6, grad=0.6)
for side in ('north', 'south', 'east', 'west'):
    x0, y0, w, h = body[side]
    c.fill(body[side], 0, 7, w, 1, GOLD, 3.4)
c.fill(body['north'], 2, 0, 4, 1, GOLD, 3.6)
c.dot(body['north'], 3, 1, c.pick(SKIN, 3.4))
c.dot(body['north'], 4, 1, c.pick(SKIN, 3.4))


def pleats(fx, fy, fw, fh, face):
    return 0.45 if fx % 3 == 0 else 0.0


skirt = c.box((0, 32), (10, 8, 6), ROBE, 3.3, pleats, grad=0.7)
for side in ('north', 'south', 'east', 'west'):
    x0, y0, w, h = skirt[side]
    c.fill(skirt[side], 0, h - 1, w, 1, GOLD, 3.3)

# Arms: white sleeves, bare hands.
arm = c.box((40, 16), (3, 10, 3), ROBE, 3.5, grad=0.6)
for side in ('north', 'south', 'east', 'west'):
    c.fill(arm[side], 0, 7, 3, 3, SKIN, 3.0)
    c.fill(arm[side], 0, 6, 3, 1, GOLD, 3.4)
c.paint(arm['down'], 'down', SKIN, 3.6)


def feathers(fx, fy, fw, fh, face):
    """Rows of long feathers slanting back: a dark line between rows, each feather lighter at its root; the tips along
    the trailing edge greyer."""
    band = (fy + fx // 2) % 4
    t = {0: -1.3, 1: 0.6, 2: 0.3, 3: 0.0}[band]
    if fy >= fh - 3:
        t -= 0.5
    if face in ('north', 'south') and fx < 2:
        t += 0.5                                   # the stout leading edge by the shoulder
    return t


c.box((32, 32), (12, 14, 1), ROBE, 3.1, feathers, grad=0.5, noise=0.35)

print(c.save('valkyrie/valkyrie.png'))
