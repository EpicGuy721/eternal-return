"""Paints the Psyker's 64x64 texture to the box-UV layout of vanilla's illager model (which draws it, with the
evoker's poses): an illager's grey face with a heavy brow, pale violet eyes and a violet mark on the brow, a deep
violet hood (the model's hat layer) and robe with lilac trim. Old-Minecraft style; cloth stays fairly flat, as the
old illagers' robes were. Writes textures/entity/psyker/psyker.png.
"""
from oldpaint import Canvas, faces, ramp

c = Canvas(64, 64, 7781)
SKIN = ramp('#4f5759', '#5f686a', '#707a7c', '#838d8f', '#97a0a2', '#a9b1b2')
ROBE = ramp('#1a1029', '#26183b', '#33214f', '#422b66', '#53377e', '#674694')
TRIM = ramp('#6e5d8c', '#8a78a8', '#a593c2')
EYE = ramp('#cdb6f2', '#f1e8ff')
SIDES = ('north', 'south', 'east', 'west')

head = c.box((0, 0), (8, 10, 8), SKIN, 2.8, grad=0.5, noise=0.3)
face = head['north']
c.fill(face, 0, 3, 8, 1, SKIN, 0.8, noise=0.2)        # the brow
for x, col in ((1, EYE[0]), (2, EYE[1]), (5, EYE[1]), (6, EYE[0])):
    c.dot(face, x, 4, col)
c.dot(face, 3, 1, TRIM[2])                             # the mark on the brow
c.dot(face, 4, 1, TRIM[2])
c.dot(face, 3, 8, c.pick(SKIN, 1.0))
c.dot(face, 4, 8, c.pick(SKIN, 1.0))
c.box((24, 0), (2, 4, 2), SKIN, 2.6, grad=0.3, noise=0.3)

# The hood (hat layer): over the top, the back and the sides, open in front below its brim.
hood = faces((32, 0), (8, 12, 8))
c.paint(hood['up'], 'up', ROBE, 3.2, noise=0.25)
for side in ('south', 'east', 'west'):
    c.paint(hood[side], side, ROBE, 3.0, grad=0.6, noise=0.25)
x0, y0, w, h = hood['north']
c.paint((x0, y0, w, 2), 'north', ROBE, 3.2, grad=0.0, noise=0.25)
c.fill(hood['north'], 0, 2, 1, 9, ROBE, 2.9, noise=0.25)
c.fill(hood['north'], 7, 2, 1, 9, ROBE, 2.9, noise=0.25)
c.fill(hood['north'], 0, 1, 8, 1, TRIM, 1.2, noise=0.2)

body = c.box((16, 20), (8, 12, 6), ROBE, 2.9, grad=0.5, noise=0.25)
c.fill(body['north'], 3, 0, 2, 12, TRIM, 1.0, noise=0.2)
robe = c.box((0, 38), (8, 20, 6), ROBE, 2.8, grad=0.6, noise=0.25)
for side in SIDES:
    x0, y0, w, h = robe[side]
    c.fill(robe[side], 0, h - 2, w, 1, TRIM, 1.0, noise=0.2)
c.fill(robe['north'], 3, 0, 2, 18, TRIM, 0.9, noise=0.2)

# Crossed arms: sleeves, the hands at the ends of the bar.
c.box((44, 22), (4, 8, 4), ROBE, 3.0, grad=0.5, noise=0.25)
bar = c.box((40, 38), (8, 4, 4), ROBE, 3.0, grad=0.3, noise=0.25)
for side in ('north', 'south'):
    c.fill(bar[side], 0, 0, 2, 4, SKIN, 2.8)
    c.fill(bar[side], 6, 0, 2, 4, SKIN, 2.8)
c.box((0, 22), (4, 12, 4), ROBE, 2.4, grad=0.5, noise=0.25)
arm = c.box((40, 46), (4, 12, 4), ROBE, 3.0, grad=0.5, noise=0.25)
for side in SIDES:
    c.fill(arm[side], 0, 9, 4, 3, SKIN, 2.8)
    c.fill(arm[side], 0, 8, 4, 1, TRIM, 1.0, noise=0.2)
c.paint(arm['down'], 'down', SKIN, 3.0)
print(c.save('psyker/psyker.png'))
