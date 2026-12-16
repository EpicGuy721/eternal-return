# Mob textures

Eternal Return targets the look of Minecraft before the 1.14 texture update. Mob textures should
look like they shipped somewhere between Beta 1.7.3 and 1.13.

Reference files live in `references/mobs/`:
- `oatmealsheep.png`: Ryan's primary style example. Treat it as the target.
- `dirty_pig.png`: Ryan's second example. Good markings and palette, but its large flat areas
  drift toward the modern look, so copy its colors and mud details, not its flat panels.
- Pre-1.14 vanilla textures for comparison. These are Mojang assets and the repo is public, so
  keep them in `references/vanilla/` and add that folder to `.gitignore`. Fetch them from
  `https://codeload.github.com/InventivetalentDev/minecraft-assets/tar.gz/refs/heads/1.12.2`
  (extract `*/textures/entity/*`).

## What the data says

These rules come from comparing every mob-related entity texture in 1.12.2 (143 files) with
1.21.5 (254 redrawn or new files), plus side-by-side viewing of redrawn pairs.

| Measure (median) | Golden (to 1.6) | Late silver (1.7 to 1.12) | Modern redraws | Modern new mobs |
|---|---|---|---|---|
| Identical neighbouring pixels | 0.32 | 0.29 | 0.49 | 0.46 |
| Isolated pixels (no neighbour shares its color) | about 0.40 overall | | about 0.17 overall | |
| Colors covering 90% of the texture | 27 | 22 | 8 | 9 |
| Shade changes that are subtle (under 6 luminance) | 0.26 | 0.34 | 0.05 | 0.02 |

What changed in the redraws: the palette collapsed to a handful of shades, scattered pixels
merged into clumps, and the fine in-between shades disappeared. In 69 redrawn pairs, the color
count dropped or held steady in 91% of cases and the identical-neighbour share rose in 69%.

What did **not** reliably change, despite looking like it in a few examples:
- Saturation. Redrawn textures were on average slightly *less* saturated. The bright orange of
  the 1.21.5 warm pig and warm chicken is specific to those variants.
- Hue-shifted shadows. Hue variation inside a material is 2 to 4 degrees in every era. The
  purple-grey cold chicken is an exception, not the rule.
- Baked lighting. Top-to-bottom gradients and edge darkening measured about the same in old and
  modern textures.

Two more caveats:
- The difference shows up on organic surfaces: fur, hide, wool, feathers, skin. Clothing, robes,
  slimes, ghasts and many illager-era textures were already flat before 1.14 (the evoker,
  vindicator, witch and villager all score 0.53 to 0.76 identical neighbours in 1.12.2). Flat is
  acceptable for cloth and goo.
- There are two old sub-styles. Golden-era (Notch) textures use continuous procedural noise,
  often hundreds of colors (the 1.12.2 pig has 1,056). Late-silver textures (1.8 to 1.12) and
  Ryan's references use a small palette scattered pixel by pixel. Both are old. What makes a
  texture modern is clumping, not palette size alone.

## Style rules

**Surface (most important)**
- Organic surfaces are scattered, never clumped. Neighbouring pixels should usually differ.
  No large single-color panels, no mid-sized blobs of one shade.
- Default to the hand-dithered look of the references: 4 to 7 shades of one base color,
  scattered pixel by pixel (`dither`). Use continuous noise (`noise`) when a softer,
  golden-era feel is wanted, or when a dithered texture still reads too blocky.
- Noise and dithering change brightness only, so the hue stays put.
- Wool, feathers and shaggy fur get a stronger spread (wider steps) than skin or short hide.

**Gradients and fur**
- Old fur and hide (wolf, rabbit, horse) is shaded with soft, many-shade gradients that drift
  across a face, sitting under the scatter. The modern redraws replaced these with directional
  streaks and strand strokes. Use gentle gradients, never streaks or painted strands.

**Markings**
- Old markings are either crisp-edged shapes (the 1.12.2 spider's angular dark blotches,
  cow patches) or soft gradients, always with scatter inside them. The modern redraws turned
  crisp markings into mottled, low-definition clumps. Keep markings defined, and build them in
  2 to 4 shades of the base hue or a related darker color.
- Avoid big bold graphic shapes that ignore the body (the warm pig's dark back stripe, the warm
  cow's pale belly oval).
- A few tiny storytelling pixels are welcome when they fit the animal, like the grass sprig and
  grey pebbles on the dirty pig. Keep them to a handful.

**Color**
- One hue per material, varied by brightness. Prefer earthy, slightly muted colors.
- Keep shadows the same hue as the base. Don't rotate them toward purple or blue.
- Accent colors (eyes, nostrils, pink inner ears, a red wattle, a beak) are small and flat, and
  should be masked out of the scatter pass.

**Faces**
- Eyes: per eye, one black pupil pixel and one white pixel, the classic layout. No eyelids,
  eyebrows, highlights, or larger "expressive" eyes. The redraws mostly kept faces intact, so
  matching old faces is easy: copy the old proportions.
- Snouts, beaks and muzzles: a simple rectangle in a lighter or darker shade, with plain 1 pixel
  nostrils.

**Canvas and geometry**
- Canvas changes in modern versions followed model changes: horses went from 128x128 to 64x64,
  the bat and vex from 64x64 to 32x32, the pig and cow from 64x32 to 64x64 when extra parts were
  added. Old mobs use the base model cubes only. Do not add extra cubes for fur layers, horns,
  tufts or fluff unless Ryan asks. Show thickness and warmth through color and scatter.
- Canvas size must match the texture size declared in the model's `TexturedModelData.of(...)`.
  New mobs for this mod should default to 64x32 with old-style proportions. For a vanilla 1.21.1
  mob, read its model layer first and match whatever UV layout it actually uses.
- Fully opaque or fully transparent pixels only. No semi-transparency, no anti-aliasing.

## Variants (biome variants, bird species, etc.)

Variants change colors and markings, never the method: same scatter, same gradients, same
eyes, same geometry.
- Cold variant: darker or greyer coat, wider shade spread, maybe a lighter speckled ruff.
  Not a fur overlay layer.
- Warm variant: dusty tans, ochres or muted rust. Not bright orange.
- Bird species: identify the real bird by its main colors and a few defined marking areas (cap,
  wing bar, breast patch), each scattered inside.

## Workflow

1. Read the model class to get the UV layout and canvas size. Generate a UV guide image if
   helpful (each cube face filled with a distinct flat color) so faces line up.
2. Build a **flat base**: fill each face with its base color, add any soft gradients, and paint
   markings. Make a mask PNG (white = apply scatter) that leaves out eyes, nostrils, beak,
   wattle and other flat accents.
3. Apply the surface pass. Default:
   `python oldstyle_tex.py dither base.png out.png --shades 5 --step 10 --mask mask.png`
   Golden-era alternative:
   `python oldstyle_tex.py noise base.png out.png --amp 8 --mask mask.png`
   Use a larger `--step` or `--amp` for wool, feathers and shaggy coats.
4. Check:
   `python oldstyle_tex.py check out.png`
   FAIL means both scatter tests failed (too many identical neighbours and too few isolated
   pixels). Fix it. WARN means one failed; look again. The "small palette" note is
   informational only.
5. Make a preview sheet with the references, and look at it before calling the texture done:
   `python oldstyle_tex.py preview references/mobs/*.png out.png -o preview.png`
6. Build and launch the game so Ryan can view the mob in-world. Report what you made and the
   checker numbers.

The checker is a guide, not a judge. On vanilla animal textures it passes 85% of the old ones
and catches 63% of the modern ones; on all mob textures together the separation is weaker
because flat cloth and goo textures exist in both eras. Your eyes on the preview sheet, and
Ryan's in game, have the final word.

## Things to never do
- Large flat single-color areas or mid-sized clumps on fur, hide, wool, feathers or skin
- Directional streaks or painted fur strands
- Mottling crisp markings into vague blobs
- Bold graphic shapes that ignore the body
- Hue-shifted shadows or neon-bright colors
- Extra model cubes for fur, horns or fluff (unless asked)
- Semi-transparent or anti-aliased pixels
- Starting from a 1.14+ vanilla texture and editing it
