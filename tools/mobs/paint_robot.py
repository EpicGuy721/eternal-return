"""Paints the Robot's 64x64 texture to the box-UV layout of tools/models/robot.bbmodel (build_mob_models.py): worn
steel plate with rivets and seams, a dark visor with two amber lamp eyes, a red lamp on the antenna, a grille on the
chest, dark joints. Old-Minecraft style (one grey, value shading, scattered shades). Writes
textures/entity/robot/robot.png.
"""
from oldpaint import Canvas, ramp

c = Canvas(64, 64, 3141)
STEEL = ramp('#2c3034', '#3e4348', '#53595f', '#6a7177', '#848b91', '#a2a9ae')
DARK = ramp('#121416', '#1c1f22', '#272b2f')
AMBER = ramp('#c98a1c', '#f0b640')
RED = ramp('#9a2a20', '#d0453a')
SIDES = ('north', 'south', 'east', 'west')


def plate(fx, fy, fw, fh, face):
    """Panel seams every few pixels, a little darker; the rest flat steel."""
    if face in ('up', 'down'):
        return 0.0
    return -0.9 if (fy % 6 == 5) else 0.0


head = c.box((0, 0), (8, 8, 8), STEEL, 3.3, grad=0.6, noise=0.35)
face = head['north']
c.fill(face, 1, 2, 6, 3, DARK, 1.0, noise=0.2)            # the visor
c.dot(face, 2, 3, AMBER[1])
c.dot(face, 5, 3, AMBER[1])
c.dot(face, 3, 3, AMBER[0])
c.dot(face, 4, 3, DARK[0])
for x in range(2, 6):                                     # a speaker grille for a mouth
    c.dot(face, x, 6, DARK[1] if x % 2 == 0 else c.pick(STEEL, 2.0))
for side in SIDES:
    c.dot(head[side], 0, 0, STEEL[5])                      # rivets in the corners
    c.dot(head[side], 7, 0, STEEL[5])
c.box((32, 0), (1, 3, 1), DARK, 1.2, grad=0.0, noise=0.2)
c.dot((33, 0, 1, 1), 0, 0, RED[1])                         # the lamp on its tip

body = c.box((0, 16), (10, 12, 6), STEEL, 3.1, plate, grad=0.7, noise=0.35)
chest = body['north']
c.fill(chest, 2, 2, 6, 4, DARK, 1.2, noise=0.2)            # the grille
for y in (3, 5):
    for x in range(2, 8):
        c.dot(chest, x, y, c.pick(STEEL, 2.2))
c.dot(chest, 8, 8, RED[1])                                 # a status lamp
c.dot(chest, 7, 8, AMBER[1])
for side in SIDES:
    x0, y0, w, h = body[side]
    c.dot(body[side], 0, 0, STEEL[5])
    c.dot(body[side], w - 1, 0, STEEL[5])

arm = c.box((32, 16), (3, 12, 4), STEEL, 3.0, grad=0.6, noise=0.35)
for side in SIDES:
    x0, y0, w, h = arm[side]
    c.fill(arm[side], 0, 5, w, 1, DARK, 1.6, noise=0.2)    # the elbow joint
    c.fill(arm[side], 0, 10, w, 2, DARK, 2.0, noise=0.2)   # the grip
leg = c.box((0, 34), (4, 12, 4), STEEL, 2.8, grad=0.6, noise=0.35)
for side in SIDES:
    c.fill(leg[side], 0, 5, 4, 1, DARK, 1.6, noise=0.2)    # the knee
    c.fill(leg[side], 0, 11, 4, 1, DARK, 1.2, noise=0.2)   # the sole
print(c.save('robot/robot.png'))
