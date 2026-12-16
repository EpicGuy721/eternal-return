# Item textures

## What the data says

356 item textures from 1.13.2 compared with 1.21.5. Only 42 were never changed; 300 were
redrawn; 385 are new.

Items changed differently from mobs and blocks. Their palettes were already small (a median of
10 colors in both eras) and they did not become more clumped. Outline darkness and how often
items use near-black outlines (about 40% in both eras) did not change either.

What did change:

| Measure | 1.13.2 | 1.21.5 redraws |
|---|---|---|
| Hue shift between shadows and highlights (median) | 0.8 deg | 8.6 deg |
| Items with over 10 deg of hue shift | 24% | 47% |
| Items with high saturation (over 0.6) | 24% | 49% |

The side-by-side pairs show the same thing plus a change in form:
- **Hue-shifted, more saturated shading.** The gold ingot and golden horse armor shade into
  orange; wheat went from greenish yellow to golden; potions, lingering potions and other glass
  bottles became blue-tinted instead of neutral grey.
- **Chunkier, more 3D forms with brighter highlights.** The totem, quartz, beetroot, horse
  armor and filled map were redrawn to read as solid objects with strong highlight and shadow
  sides. Old versions are flatter: a soft ramp across the shape, in side profile where that
  was simpler (old horse armor is a flat silhouette).
- Some items lost hard black outlines (the spectral arrow, golden armor pieces, diamond), but
  just as many old items had soft or no outlines, so match the item's family rather than
  following a blanket rule.

## Rules

**Color**
- One hue per material, shaded by brightness. Gold is shaded with darker yellows and olive,
  not orange. Diamond is shaded with darker cyan, not teal-blue.
- Moderate saturation. Bright accents (redstone, apple red) are fine; don't push whole items
  to full saturation.
- Glass and bottles are neutral grey and white. Liquid contents carry the color.

**Form**
- Read the item as a simple shape with a gentle ramp across it, lighter toward the top left.
  No strong 3D sculpting, no glowing centers, no extra rim highlights.
- Side profile or flat views are fine when they're the simplest readable shape.
- Match the family. Tools share the stick and head layout of the vanilla tools; foods share the
  soft outlines of old bread and porkchop; ingots and gems match the old ingot and diamond.

**Outlines**
- Use what the family uses: near-black outlines where old siblings have them (tools, many
  minerals), a darker shade of the item's own hue where they have that. Don't tint outlines
  toward a different hue.

**Format**
- 16x16, fully opaque or fully transparent pixels. Items in Eternal Return that reuse an
  existing item should keep that item's texture (per the "apply it to an existing item first"
  principle), so only draw new sprites for genuinely new items.

## Workflow
1. Pick two or three 1.13.2 items from the same family and put them in the preview.
2. Draw the silhouette, then a 3 to 5 step ramp of one hue across it, then outlines in the
   family's style.
3. `python oldstyle_tex.py check out.png --kind item` and read the hue shift warning closely;
   it's the most useful signal for items.
4. `python oldstyle_tex.py preview <family items> out.png -o preview.png` and look. The checker
   misses form changes, so the visual comparison matters more for items than anything else.
5. Build and show Ryan the item in an inventory next to its siblings.
