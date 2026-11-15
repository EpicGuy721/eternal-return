"""Paints the empty cave map's item sprite (textures/item/cave_map.png) in the old style: a sheet of parchment shaded
in one hue, a winding dark tunnel across it and a torch's yellow spot. Run: python tools/powertools/paint_cave_map.py"""
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'eternalreturn', 'textures', 'item', 'cave_map.png')
# Parchment ramp (one hue, light to dark) and its outline; the tunnel's slate ramp; the torch.
PAPER = [(236, 226, 196), (222, 210, 176), (206, 192, 156), (188, 172, 136)]
EDGE = (110, 92, 62)
SLATE = [(84, 88, 98), (64, 67, 76), (46, 48, 56)]
TORCH = [(255, 232, 96), (222, 178, 52)]
# The sheet: rows 2-13, columns 1-14, two corners clipped as the old map's are.
img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
px = img.load()
for y in range(2, 14):
    for x in range(1, 15):
        if (x, y) in [(1, 2), (14, 13)]:
            continue
        edge = y in (2, 13) or x in (1, 14) or (x, y) in [(2, 2), (13, 13)]
        if edge:
            px[x, y] = EDGE + (255,)
            continue
        # Lighter toward the top left, scattered by a fixed dither.
        shade = (x + y - 4) // 6 + ((x * 7 + y * 13) % 5 == 0)
        px[x, y] = PAPER[min(shade, 3)] + (255,)
# A winding tunnel from the left edge to the lower right.
tunnel = [(2, 6), (3, 6), (4, 6), (4, 7), (5, 7), (6, 7), (6, 8), (7, 8), (8, 8), (8, 9), (9, 9), (10, 9), (10, 10), (11, 10), (12, 10),
          (12, 11), (6, 6), (7, 5), (7, 4), (8, 4), (9, 4)]
for i, (x, y) in enumerate(tunnel):
    px[x, y] = SLATE[(x + y) % 3] + (255,)
# Torches lit along it.
px[5, 6] = TORCH[0] + (255,)
px[11, 9] = TORCH[1] + (255,)
px[10, 4] = TORCH[0] + (255,)
img.save(OUT)
print('wrote', OUT)
