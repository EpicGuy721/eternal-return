# Old-style textures for Eternal Return

(Copied from the assistant skill in the untracked `.claude/skills/oldstyle-textures` on 2026-12-16 so every tool can read it. The commands below name the script by its file name; from the repo root it is `python docs/textures/oldstyle_tex.py ...`.)

Eternal Return targets the look of Minecraft before the 1.14 texture update. Every new texture
should look like it shipped somewhere between Beta 1.7.3 and 1.13.

Read the file for the kind of texture you're making. Each one explains what the data shows for
that category and gives its own rules:
- `mobs.md` for entity textures
- `blocks.md` for block textures, including ores and plants
- `items.md` for item sprites

## What's true across all three

These come from measuring every relevant vanilla texture: 143 mob textures from 1.12.2, 532
blocks and 356 items from 1.13.2, against their 1.21.5 counterparts.

1. **Keep shading in one hue.** Old textures vary brightness, not hue. Modern redraws rotate
   shadows and highlights toward other hues (gold shading toward orange, crop highlights toward
   yellow). This is the biggest item change and a real block change.
2. **Use a wide set of close shades, scattered.** For mobs and blocks, the redraws cut the
   palette to a handful of colors, merged scattered pixels into clumps, and dropped the faint
   in-between shades. Old surfaces either use many fine shades (Notch-style noise) or a small
   palette scattered pixel by pixel (Ryan's references). Never flat panels or mid-sized blobs.
3. **Simple, functional forms over designed motifs.** Modern redraws often add decorative
   patterns, glows and extra 3D detail. Old textures say what the thing is and stop.
4. **Several "obvious" differences are not real.** Overall saturation, light direction and
   beveled edges measured about the same in both eras for blocks and items, and saturation was
   flat for mobs too. Where saturation did change, the direction depends on the category (see
   each file).

Many vanilla textures in Ryan's 1.21.1 game are already modern. When a new texture will sit
next to vanilla content, compare it against the 1.13.2 (or 1.12.2 for mobs) version of its
neighbours, not the 1.21.1 one.

## Vanilla references

Mojang textures are for local comparison only. The repo is public, so keep them under
`references/vanilla/` and add that folder to `.gitignore`. Download:
- Blocks and items: `https://codeload.github.com/InventivetalentDev/minecraft-assets/tar.gz/refs/heads/1.13.2`
  (extract `*/textures/block/*` and `*/textures/item/*`)
- Mobs: same URL with `1.12.2` (extract `*/textures/entity/*`)

## The tool

`oldstyle_tex.py` (Pillow required):
- `check <files> [--kind mob|block|item]`: style metrics and verdicts. Kind is guessed from the
  path when omitted.
- `dither` and `noise`: surface passes that add scatter to a flat base. Use a mask PNG (white =
  apply) to protect eyes, outlines, accents.
- `preview <files> -o sheet.png [--tiled]`: upscaled contact sheet. `--tiled` repeats 16x16
  blocks 3x3 so seams and repetition show.

The checker is a guide, not a judge. How well it separates eras on vanilla textures:
- Mob animals: passes 85% of old, catches 63% of modern.
- Blocks: fails 34% of old blocks and 80% of modern ones.
- Items: never fails; warns on 27% of old and 48% of modern, because item changes are mostly
  color and form, which a script reads poorly.

Always look at the preview sheet next to the references before calling a texture done, and
have Ryan see it in game.

## Never, for any texture
- Semi-transparent edges or anti-aliasing (except textures that are meant to be translucent,
  like glass or ice, and then only in their interior)
- Starting from a 1.14+ vanilla texture and editing it
- Hue-shifted shadows or highlights
