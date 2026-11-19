"""Paints the Psyker's overlay (textures/entity/psyker/psyker_overlay.png, 64x64, the illager model's layout). The
Psyker is drawn in game on the resource pack's own evoker texture (client CompositeMobTextures), so its face, shirt and
legs are every other illager's; this overlay, transparent elsewhere, gives it its own clothes: a deep violet robe,
sleeves and hood (the model's hat layer, which the Psyker shows as the illusioner does) with lilac trim down the front
and round the hem, and a few pale flecks scattered over the cloth. Flat cloth, as the old illagers' robes are drawn.
"""
from oldpaint import Canvas, faces, ramp

c = Canvas(64, 64, 7781)
ROBE = ramp('#1f1433', '#281a42', '#30204f', '#38265b')
TRIM = ramp('#7d68a3', '#9a86bd')
FLECK = ramp('#a593c8')
SIDES = ('north', 'south', 'east', 'west')


def cloth(rect, fleck_chance=0.025, darker=0):
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            r = c.rng.random()
            if r < fleck_chance:
                col = FLECK[0]
            else:
                col = ROBE[max(0, min(3, 1 + (1 if r > 0.8 else 0) - (1 if r < 0.2 else 0) - darker))]
            c.px[x0 + x, y0 + y] = col


def box(off, size, **kw):
    f = faces(off, size)
    for name, rect in f.items():
        cloth(rect, darker=1 if name in ('down',) else 0, **kw)
    return f


# The robe (the body's outer layer), trim down the front and round the hem.
robe = box((0, 38), (8, 20, 6))
for y in range(20):
    c.dot(robe['north'], 3, y, TRIM[1])
    c.dot(robe['north'], 4, y, TRIM[0])
for side in SIDES:
    x0, y0, w, h = robe[side]
    for x in range(w):
        c.dot(robe[side], x, h - 2, TRIM[(x % 2)])

# The hood (hat layer): over the top, back and sides; open in front below a trimmed brim.
hood = faces((32, 0), (8, 12, 8))
cloth(hood['up'])
for side in ('south', 'east', 'west'):
    cloth(hood[side])
x0, y0, w, h = hood['north']
cloth((x0, y0, w, 2), fleck_chance=0.0)
cloth((x0, y0 + 2, 1, h - 2), fleck_chance=0.0)
cloth((x0 + w - 1, y0 + 2, 1, h - 2), fleck_chance=0.0)
for x in range(w):
    c.dot(hood['north'], x, 1, TRIM[x % 2])

# Sleeves of the folded arms and of the casting arms; the hands (the bar's ends and the arms' tips) are left to the base.
box((44, 22), (4, 8, 4))
bar = faces((40, 38), (8, 4, 4))
for name, rect in bar.items():
    x0, y0, w, h = rect
    if name in ('north', 'south', 'up', 'down'):
        cloth((x0 + 2, y0, w - 4, h))
arm = faces((40, 46), (4, 12, 4))
for name, rect in arm.items():
    x0, y0, w, h = rect
    if name == 'down':
        continue
    if name == 'up':
        cloth(rect)
        continue
    cloth((x0, y0, w, 10))
    for x in range(w):
        c.dot(arm[name], x, 9, TRIM[x % 2])
print(c.save('psyker/psyker_overlay.png'))
