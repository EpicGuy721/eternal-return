"""Paints the obsidian golem's overlays. The golem itself is drawn in game from the resource pack's own obsidian block
(client CompositeMobTextures tiles it over every face of vanilla's iron golem model); these go on top:
- textures/entity/obsidian_golem/obsidian_golem_overlay.png (128x128, transparent but for its face): a deep brow over
  the eyes, the eyes, and crying obsidian's violet tears running from them;
- textures/entity/obsidian_golem/obsidian_golem_eyes.png: the eyes alone, drawn glowing (as a spider's are).
Old-Minecraft style: small flat accents, no semi-transparency.
"""
from oldpaint import Canvas, faces, ramp

EYE = ramp('#b98be8', '#f0e2ff')
TEAR = ramp('#4b1f8c', '#6a2fb8', '#8c4fe0')
BROW = ramp('#06040a', '#0d0914')

face = faces((0, 0), (8, 10, 8))['north']   # the head's front (8 wide, 10 high)
EYES = [(1, 3, EYE[0]), (2, 3, EYE[1]), (5, 3, EYE[1]), (6, 3, EYE[0])]

over = Canvas(128, 128, 6611)
for x in range(8):
    over.dot(face, x, 2, BROW[x % 2])
for x, y, col in EYES:
    over.dot(face, x, y, col)
# Tears: a drip under each eye, longer on one side.
for x, length in ((2, 3), (5, 2)):
    for i in range(length):
        over.dot(face, x, 4 + i, TEAR[min(2, i)] if i < length - 1 else TEAR[0])
print(over.save('obsidian_golem/obsidian_golem_overlay.png'))

eyes = Canvas(128, 128, 6612)
for x, y, col in EYES:
    eyes.dot(face, x, y, col)
print(eyes.save('obsidian_golem/obsidian_golem_eyes.png'))
