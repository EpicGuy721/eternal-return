# Block textures

## What the data says

532 block textures from 1.13.2 compared with 1.21.5. 204 were never changed; 322 were redrawn;
514 are new blocks.

| Measure (median) | 1.13.2 | 1.21.5 redraws | 1.21.5 new blocks |
|---|---|---|---|
| Distinct colors in a 16x16 tile | 24 | 7 | 8 |
| Colors covering 90% of the tile | 14 | 6 | 6 |
| Isolated pixels (no neighbour shares its color) | 0.48 | 0.29 | 0.29 |
| Shade changes that are subtle (under 6 luminance) | 0.16 | 0.01 | 0.00 |
| Hue shift between shadows and highlights | 1.3 deg | 3.4 deg | (18% of old tiles over 10 deg, 29% of redraws, 34% of new) |

In redrawn pairs, the color count dropped in 90% of cases. The pattern matches mobs: the
modern style posterizes, clumps, and drops fine shades.

What did **not** change: overall saturation, overall brightness, the direction light comes
from, and how much the outer ring of the tile is darkened or lightened. Old blocks are not
flatter or brighter than modern ones; they are finer-grained.

What the side-by-side pairs show:
- **Natural blocks** (netherrack, diorite, sand, mossy cobblestone, frosted ice) went from fine
  speckle to soft blobs. The old netherrack uses 137 colors; the new one uses 7.
- **Plants and crops** went from vivid, simple lime and leaf greens to olive greens with more
  leaf detail and yellow-shifted highlights. Across 64 redrawn plant textures, saturation fell
  from 0.66 to 0.59 (lower in 56% of pairs, so a tendency, not a law). Old wheat at full growth
  is greenish yellow with dark lines, not golden.
- **Crafted and storage blocks** gained designed motifs: concentric squares on the emerald
  block, a glowing carved face on the jack o'lantern, cleaned-up glass, sculpted gold block
  shading. Old versions are a simple frame or bevel with a plain or lightly marked center.
- Glass lost its diagonal streaks. Keep the streaks.

## Rules

**Surface**
- Natural blocks (stone and its variants, dirt, sand, gravel, netherrack, ores' host stone) are
  fine noise or scatter across the whole tile. Aim for 15+ colors and plenty of faint
  in-between shades. `noise` suits these better than `dither`.
- No soft blobs or rounded clumps of one shade. Stones in cobblestone are drawn with defined
  outlines and filled with noise.
- Shading stays in one hue. Gold is shaded with darker yellows, not oranges.

**Plants and crops**
- Simple shapes, readable at a glance. Fewer, bolder leaves rather than many small ones.
- Greens may be vivid. Don't mute them toward olive, and don't push highlights toward yellow.
- Biome-tinted textures (grass, leaves, vines, ferns) stay grayscale so the colormap tints them.

**Crafted and storage blocks**
- A frame or bevel and a simple center. No decorative patterns, glows or sculpted 3D shapes.
- Light falls the way it does in neighbouring vanilla blocks: lighter top and left edges,
  darker bottom and right, if the block has a bevel at all.

**Ores (Ryan's decision for this mod)**
- Every ore overlay uses the same shape and layout; only the mineral's colors change. Ore
  textures are the host stone variant with that overlay on top, so each stone variant gets
  each ore.
- Mineral blobs are a few shades of one hue with a lighter highlight pixel or two. No dark
  rim around the blobs (the 1.14 ores added darker rims) and no hue-shifted shading.

**Tiling**
- Natural blocks must tile seamlessly. Check with `preview --tiled`. The checker warns when the
  wrap-around edge contrast is much higher than the tile's own neighbour contrast.
- Avoid features that repeat visibly across a 3x3 grid (a single bright pixel in the same place
  every tile).

**Format**
- 16x16. Animated textures are vertical strips of 16x16 frames with a `.mcmeta` file.

## Workflow
1. Find the closest 1.13.2 neighbours (the stone it sits beside, the block it's crafted from)
   and put them in the preview.
2. Draw a flat base: shapes, bevels, markings, in a few shades of one hue per material.
3. Apply `noise` (natural blocks, `--amp 6` to `12`) or `dither` (crafted surfaces), masking
   frames and details that should stay crisp.
4. `python oldstyle_tex.py check out.png --kind block`
5. `python oldstyle_tex.py preview <neighbours> out.png -o preview.png --tiled` and look.
6. Build, place it in-world next to its neighbours, and show Ryan.
