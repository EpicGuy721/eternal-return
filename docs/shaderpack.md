# Eternal Return Beta shader pack

**2026-11-12: the owner switched to Complementary Reimagined r5.9.3 with Euphoria Patches 1.10.5** (with their own
settings file from their Modrinth profile), giving up on beta lighting under shaders. This pack stays in the repo but
isn't what they play. Findings with Complementary in the compat client (Iris 1.8.14-beta.1, Sodium 0.8.13):

- It loads and runs with the whole pack; no shader errors. Coloured light under it is Complementary's own
  (`COLORED_LIGHTING=128` in the owner's settings copy in the run folder; the owner chose it): ColorLight leaves
  blocks untinted while a shader pack is on (ColorLightShaderPackTintMixin) and is unchanged with shaders off.
- Its glowing ores pick an ore's pixels out by colour (tuned for stone and deepslate) and give glowing ores coloured
  light, both by block id; it reaches our ore variants through the vanilla ore tags. Our variants draw two layers,
  host stone and ore spots, and a pack gives a block one id, so the stone layer went through the ore's colour test
  too: speckled and pale stones (andesite, diorite, packed ice, the sandstones) lit up outside the spots. Now:
  - IrisOreHostMixin gives each of our ores the id the pack gives the matching vanilla ore (rubies unlit redstone
    ore's, sapphires lapis ore's), so they get its glow and its coloured light; under Complementary rubies and
    sapphires take its red and blue emissive blocks' ids (21030, 21044) instead, since its colour tests for redstone
    and lapis ore miss most of their pixels;
  - SodiumOreFacesMixin (through Iris's own per-face override, ShaderOreFaces) gives the host stone faces id 0, an
    ordinary block that Complementary also leaves out of its light, so only the spot faces glow and give light. The
    Nether ruby ore is drawn in two layers too (tools/gems/build_gems.py), so its red netherrack isn't taken for rubies.
  Checked by measurement (2026-11-12): each ore alone, straight on, glow on and off, texel by texel against the plain
  host stone (16x16 grid, spots from our overlay textures); stone texels that came out brighter all touch an ore spot
  (the bloom halo); the floor around each ore lights up as around vanilla ores (red for rubies, blue for sapphires).
  Before the fix up to 124 of 159 stone texels glowed (diorite diamond ore) and rubies and sapphires gave no light.
- Its coloured lighting colours light by block id from a fixed table; light blocks it doesn't know (all of ours)
  got its near-white default. ShaderLightColors (from IrisOreHostMixin, Complementary only) gives such blocks, and the
  vanilla lights the owner recoloured in ColorLight, the id of the pack's light block whose light comes closest to
  the block's ColorLight colour (ColorLight's own table, the owner's colours and colorlight_follow.json included). The
  candidates' light colours were measured in game; the pack's coloured candles and glow lichen all cast the same warm
  light with the owner's settings, so they aren't used. Checked 2026-11-15 with the whole pack (Vanilla Backport, batch 13): the
  pack has its own ids for the backported copper torches and lanterns (10984, 10988), so they keep its own light, and
  no light block was left with neither a pack id nor a ColorLight colour. The log line "light blocks with no shader
  pack light colour" lists any that are, for when a new light block comes in. Measured difference from the ColorLight colour (degrees of
  colour direction, light on a white floor): green mushroom 7 -> 3, its cap block 18 -> 3, ice crystal 29 -> 13, sea
  lantern 31 -> 12, glow lichen 51 -> 39; torch, soul torch, shroomlight and the dyed lamp were already within 10,
  glowstone stays 19 (the pack has no pure yellow light). Borrowing an id also borrows how the pack draws the block
  (green mushrooms glow like froglights). Dyed redstone lamps keep their colour per placed block, which a pack can't
  see, so they share ColorLight's lamp colour.
- The glowing block edges in dark caves are Complementary's World Outline (on in the owner's settings), which adds a
  light line along edges that stand out; it isn't this mod.
- Its block list matches by name and by some vanilla tags (leaves, saplings, crops, small flowers, the ore tags,
  sand, ice, ...), so our leaves and plants in those tags are handled like vanilla's; blocks only listed by name
  (our light-giving blocks, for example) get no special treatment. Its license (Complementary License 1.7) forbids
  changing the pack, "including simple variable changes or block property additions", and allows it in a modpack only
  through Modrinth's or CurseForge's own systems, credited; support for our blocks would have to go into Euphoria
  Patches upstream (euphoriapatches.com/properties).
- Frame rate at 1920x1080 with the owner's settings: about 60 fps outdoors and 90 in a torch-lit room (about 400
  without shaders).

An Iris shader pack in `shaderpack/EternalReturnBeta` that keeps beta's lighting and adds outlines, wavy foliage, water reflections, soft sun shadows and its own clouds. Every effect has a switch on Iris's shader pack settings screen.

## Installing

- `./gradlew runClientCompat` loads Iris 1.8.14-beta.1 (the build made for the Sodium in the pack).
- `python tools/shaderpack/build_pack.py --install run` copies the pack into `run/shaderpacks`; `--zip` writes `build/shaderpack/EternalReturnBeta.zip` for another game folder. Then pick it under Video Settings, Shader Packs.
- `block.properties` (which blocks sway, which block is water) is written by that script: vanilla's leaves, plants, double plants and vines from its lists, Eternal Return's leaves and plants from their block models. Rerun it when the mod gets new leaves or plants; don't edit the file by hand.

## What it does

- **Beta lighting**: the brightness of each light level is Nostalgic Tweaks 2.0's old-lighting table (its `LightTextureHelper`, with round-robin relight on, which darkens sky light in the world itself at night). Nostalgic Tweaks' own table doesn't reach a shader pack, so the pack repeats it. Faces keep vanilla's flat per-face shading (`oldLighting`); mobs and chests get vanilla's two fixed lights. Nether and End floors follow Nostalgic Tweaks too. Measured against the same scenes without shaders, torch-lit rooms, night and the Nether match closely.
- **Outlines**: dark lines only where a shape ends: silhouettes against what's behind, corners and steps (from depth and facing). Blocks joined into a flat wall or floor get no lines between them. Mobs, items, chests and water edges are outlined. Lines are one pixel wide. Leaves and plants are left out by default (busy with fancy leaves); a setting turns them on. Lines fade out where a block is under 12 pixels tall on screen (Outline Fade setting) and into the fog: further off, a one-block step would be nearly all line, and lines merged and blinked as the camera moved.
- **Wavy foliage**: leaves, grass, flowers, saplings, crops, double plants and hanging vines sway, more in rain, only under open sky. Their shadows sway with them.
- **Water reflections**: screen-space reflections of what's on screen, falling back to the sky colour (and to the water's own colour where no sky reaches it), stronger at low angles. The reflected picture is slightly blurred, so cutout leaves don't flicker between leaf and hole as the camera moves, and a reflection only counts where the ray lands on a surface, not where it passes behind one (that smeared leaves and trunks down the water). Where a ray ends up behind something and finds nothing, what it would reflect isn't on screen: the water shows plainly there (a patch of sky there cut the shape of the leaves out of the reflected hill). A ray that passes behind leaves and comes out into open sky (through the gaps) still reflects that sky, or canopies became solid blue boxes.
- **Sun shadows**: soft (12-sample) shadows that only dim daylight, never torchlight, about a third darker by default; faint by moonlight, none in rain. Faces edge-on to the sun (every side at noon) fade between lit and shadowed instead of reading the shadow map, which made them flicker. The player casts a sun shadow in first person too (`shadowPlayer`). Sun shadows fall only on ground in full sky light: wherever leaves or an overhang already shade it in beta's way (lower sky light), a sun shadow beside that shade looked doubled (a tree's branch logs did that under its canopy). Leaves cast none by default either (Leaf Shadows setting): they already shade the ground below in beta's way, by blocking sky light, and a sun shadow beside that shade looked doubled. The sun keeps beta's path straight overhead (Sun Tilt setting for longer shadows).
- **No round shadows**: Iris hides the round shadows under mobs and the player while a pack draws sun shadows, and the owner wants only the shaped sun shadows (2026-11-12), so there are none underground, where no sunlight reaches.
- **Held items** are marked apart in the pack's buffers (with blending off for that buffer: the mark sits in its alpha channel, and blended it kept the world behind the item): no outlines, clouds or reflections are drawn over them (the depth there can be the world's behind the hand, which showed through the item), and they're lit from fixed directions on screen, so they don't darken when the player looks down.
- **Clouds**: with this Iris and Sodium, the game's own clouds don't show under any shader pack (not even Iris's fallback), so the pack draws beta's flat clouds itself from the game's cloud texture (resource packs apply), at height 128 to match Nostalgic Tweaks.

## Compatibility (checked 2026-11-11/12)

- **ColorLight** knows about Iris: while a pack is on it drops its GPU lighting and bakes the colour into the blocks; turning the pack off brings the GPU lighting back. Coloured light shows under the pack. Our ColorLight changes that rewrite its GPU shader (yellow torches by day, the lava sliver fix) don't apply while a pack is on. Two mod changes cover its baked colours instead: ColorLightBakedDaylightMixin fades a light's colour by how much of the brightness at a face comes from the sky rather than the torch, on beta's light table (ColorLight faded it by daylight alone, so every torch was white in the open by day), and ColorLightBakeWaitMixin makes each block wait while ColorLight is refilling its light after a block change (blocks built in that moment came out white, so placing or breaking a block flashed the lights around it white). It waits at most 3 ms: a refill can take over a second, and waiting it out on every block held a placed block back from showing for that long (2026-11-13, found by profiling the owner's pack: the chunk builders spent 15% of their time waiting there). Past that the block is built anyway, the builder stops waiting for 50 ms, and the chunk sections built meanwhile are built again once ColorLight is done (ColorLightRebuilds), so any white lasts a frame or two.
- **LambDynamicLights**: moving light works under the pack (coloured by ColorLight).
- **Nostalgic Tweaks**: light levels, round-robin relight, fog distances and flat lighting reach the pack; its brightness table and the Nether's thick fog don't, so the pack applies both itself.

## Frame rate

A debug view (`DEBUG_VIEW=1` in `shaderpacks/EternalReturnBeta.txt`) colours each pixel by what the pack thinks it is.

Measured at 1920x1080 on the owner's PC (uncapped, same scenes with shaders off and on):

| Scene | Off | On | On, shadows off |
|---|---|---|---|
| Forest / desert, day | 311-338 fps | 156-182 fps | 252 fps |
| Torch room with mobs | 204-245 fps | 166-188 fps | 222 fps |
| Lake | 336 fps | 174 fps | |

About 3 ms a frame outdoors, most of it shadows (about 2.4 ms); about 1 ms indoors. The low-sun morning view cost most (110 fps): long shadows cover more of the map.
