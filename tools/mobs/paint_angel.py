"""Paints the Angel: its 64x64 skin in the player model's layout (the Angel is drawn with the player model) and the
64x32 texture of its wings and halo (tools/models/angel_wings.bbmodel, build_mob_models.py). A pale face, pale gold
hair, a long white robe with a gold sash, bare hands and feet; white feathered wings, a gold halo. Old-Minecraft
style. Writes textures/entity/angel/angel.png and angel_wings.png.
"""
from oldpaint import Canvas, faces, ramp

SKIN = ramp('#8a6a58', '#a8836e', '#c39d86', '#d6b29b', '#e6c7b1', '#f2dccb')
HAIR = ramp('#6d5f3c', '#8d7c4f', '#ab9862', '#c6b277', '#dccb93', '#ece0b4')
ROBE = ramp('#73777d', '#8f949a', '#aaaeb4', '#c3c7cb', '#d9dcdf', '#ecedef')
GOLD = ramp('#54400f', '#745a15', '#967620', '#b8952b', '#d3b13e', '#e8cb5e')
EYE = ramp('#101418', '#f4f6f8')

c = Canvas(64, 64, 5150)
SIDES = ('north', 'south', 'east', 'west')

# Head and hair (the hat layer is left empty).
head = c.box((0, 0), (8, 8, 8), SKIN, 3.3, grad=0.4, noise=0.25)
c.paint(head['up'], 'up', HAIR, 3.4)
for side in ('south', 'east', 'west'):
    c.paint(head[side], side, HAIR, 3.6, grad=0.8)
face = head['north']
c.fill(face, 0, 0, 8, 2, HAIR, 3.9)
c.fill(face, 0, 2, 1, 4, HAIR, 3.4)
c.fill(face, 7, 2, 1, 4, HAIR, 3.4)
for x, col in ((1, EYE[1]), (2, EYE[0]), (5, EYE[0]), (6, EYE[1])):
    c.dot(face, x, 4, col)
c.dot(face, 3, 6, c.pick(SKIN, 1.6))
c.dot(face, 4, 6, c.pick(SKIN, 1.6))

# Body: the robe, a gold collar and a gold sash across it.
body = c.box((16, 16), (8, 12, 4), ROBE, 3.6, grad=0.7)
c.fill(body['north'], 2, 0, 4, 1, GOLD, 3.6)
c.dot(body['north'], 3, 1, c.pick(SKIN, 3.4))
c.dot(body['north'], 4, 1, c.pick(SKIN, 3.4))
for side in SIDES:
    x0, y0, w, h = body[side]
    c.fill(body[side], 0, 8, w, 1, GOLD, 3.4)
for i in range(8):   # the sash, from the right shoulder down to the belt
    c.dot(body['north'], i, i + 1, c.pick(GOLD, 3.7))


# Arms: wide white sleeves to the wrist, bare hands.
def arm(off):
    f = c.box(off, (4, 12, 4), ROBE, 3.5, grad=0.6)
    for side in SIDES:
        c.fill(f[side], 0, 9, 4, 3, SKIN, 3.0)
        c.fill(f[side], 0, 8, 4, 1, GOLD, 3.4)
    c.paint(f['down'], 'down', SKIN, 3.7)


arm((40, 16))
arm((32, 48))


# Legs: the robe falls to the ankles, a gold hem, bare feet.
def pleats(fx, fy, fw, fh, face):
    return 0.45 if fx % 3 == 0 else 0.0


def leg(off):
    f = c.box(off, (4, 12, 4), ROBE, 3.3, pleats, grad=0.5)
    for side in SIDES:
        c.fill(f[side], 0, 9, 4, 1, GOLD, 3.3)
        c.fill(f[side], 0, 10, 4, 2, SKIN, 2.9)
    c.paint(f['down'], 'down', SKIN, 3.2)


leg((0, 16))
leg((16, 48))
print(c.save('angel/angel.png'))

# Wings and halo.
w = Canvas(64, 32, 5151)


def feathers(fx, fy, fw, fh, face):
    band = (fy + fx // 2) % 4
    t = {0: -1.3, 1: 0.6, 2: 0.3, 3: 0.0}[band]
    if fy >= fh - 3:
        t -= 0.5
    return t


w.box((0, 0), (1, 18, 14), ROBE, 3.1, feathers, grad=0.5, noise=0.35)
w.box((32, 0), (10, 1, 1), GOLD, 4.0, grad=0.0, noise=0.3)
w.box((32, 4), (1, 1, 8), GOLD, 4.0, grad=0.0, noise=0.3)
print(w.save('angel/angel_wings.png'))
