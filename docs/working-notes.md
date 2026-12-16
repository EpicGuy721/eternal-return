# Working notes

How the owner wants work on this repo done, and pitfalls that each cost a failed run. Read this before starting a session (it used to live only in one machine's assistant memory).

## Working rules

- Reports in plain language: the owner doesn't read Java, so say what changed in the game, not in the code. Use they/them for the owner.
- Commit when the tests pass, with the owner's git identity (as on earlier commits); push only when asked.
- Never accept the Minecraft EULA for the owner; never run `gradle --stop`.
- Feature batches: ask the few design questions up front (with a recommended option), then implement everything, write gametests and run the two flat runs (`./gradlew runGametest`, `./gradlew runGametestNoModernerBeta`).
- `-PperfMods` adds the pack's logic and memory mods (Lithium, FerriteCore, ModernFix, Debugify) to the dev runs and game tests; run the flat runs with it after changing game logic that those mods also touch (mob AI, ticking, redstone, collisions).
- Never run the full suite (`runAllGametests`, 25 to 50 minutes) or a whole multi-batch run such as `runGametestEternalReturn` without `-PgametestBatches` (about an hour) unless the owner says so. Pick the few batches a change can affect: `./gradlew runGametestEternalReturn -PgametestBatches=a,b`. The two flat runs are the only whole runs allowed unasked. Give new tests their own batchId; read failures from `build/gametest/<run>/report.xml`.
- New gametest batches that need a generated (Eternal Return) world must be added to `GameTestWorld.GENERATED_WORLD_BATCHES`, or they run (and fail) in the flat runs; add them to the Eternal Return run's batch list in build.gradle.
- Check visual changes in game before calling them done. On the owner's PC this is a temporary client class `DebugShots` (registered in EternalReturnClient, gated on `run/eternalreturn_shots.flag`) that makes or loads a world, teleports in spectator and saves screenshots, run with `-PhiddenWindow` so it never disturbs the owner (the window opens off screen; set `pauseOnLostFocus = false` and close any open screen every tick). Scripted and test clients must never be heard: `-PhiddenWindow` (or `-Pmuted` for a scripted run with the window shown) plays at master volume 0 (MutedTestRunMixin) without changing the volume saved in `run/options.txt`; never set the volume in `options.txt` itself, which the owner's own runs share. The game test runs are servers and play no sound. Wait for the chunks before each shot (client `isChunkLoaded` over the view plus `worldRenderer.isTerrainRenderComplete()`): a fixed wait gives sky-only pictures while the server lags generating them. Delete the class, its register line, the flag, the save and the screenshots afterwards. A machine without a display (cloud) can't do this: give the owner `/tp` coordinates and ask them to look.
- `./gradlew runClientCompat` runs the released jar with the owner's pack: Sodium, Nostalgic Tweaks, ColorLight, LambDynamicLights, C2ME, Moderner Beta, Particle Rain, Olaf's Relatively Placed Blocks, Mod Menu, Reese's Sodium Options, Basic Storage, Inmis, Vehicle Upgrade, Easy Shulker Boxes and others (full list in the README; from the local `run` folder; compat notes in the README). Sodium can't run in the Yarn dev client (`runClient`). Modrinth Maven picks a version by its number, and some mods use one number for every Minecraft version (Olaf's 2.0.2 resolved to its 1.20.1 build): pin those by version id.
- Changing vanilla gameplay is fine for this modpack; prefer the owner's designs over keeping vanilla mechanics, but mention real costs (compat, saved worlds, performance). Non-Eternal Return worldgen must still not change (CLAUDE.md).
- Textures: old-Minecraft style (small ramps of 4 to 6 values, value shading with dithering, high contrast, colder colours); [docs/textures/](textures/README.md) has the details and a checker script.
- The PC's system Python may lack Pillow or pypdf; `C:/Users/ryanh/AppData/Local/Programs/Python/Python313/python` has them.

## Gametest pitfalls

- The scripted test player (FishingTests.survivalPlayer) isn't ticked and loads no chunks where it is teleported: `ctx.runAtEveryTick(player::playerTick)` when ticking matters, `world.setChunkForced` before checking entities far away.
- Test areas are 8x8 with a barrier ceiling unless `@GameTest(skyAccess = true)`; barriers pass light. Barrier walls block mobs' sight and pathing.
- Rain fades in: `isRaining()` stays false until `world.setRainGradient(1.0F)`.
- mobGriefing: tests that need it on set it on and leave it. Tests that change config, time or weather go in their own batch (tests in a batch run side by side). Noise-making tests too (game events reach mobs in neighbouring tests).
- Client mixins can't be checked in the cloud: a machine without a display never loads them (Phase 5's fog-tint mixin crashed the owner's game at launch: a MixinExtras `@Local(argsOnly = true) float` where the method has two float arguments). Check every client mixin's target and each `@Local` capture against the method's bytecode with `javap -c -p` on the named Minecraft jar in `.gradle/loom-cache`, and always give `@Local` an explicit `ordinal` when the method has more than one argument or local of that type.
- A fresh cloud container: Loom 1.18-SNAPSHOT needs Java 25 (put a JDK 25 on `JAVA_HOME` for Gradle), `gradlew` isn't executable in git (`sh gradlew ...`), and Maven Central may answer 429 on the first download burst (retry after a minute; each try caches more).
- Client mixins never load in gametests. Mixin `@At(args = "classValue=...")` strings are not remapped (use class literals); never match Minecraft classes by name at runtime, never branch on `CallbackInfo.getId()`: production uses intermediary names. Only `runClientCompat` (the released jar) catches these.
- `ctx.addInstantFinalTask` is not a cleanup hook (it completes the test at once).
- In `eternalreturn_test:arena` the stone floor is at test y 1 (stand on y 2).
- `setAiDisabled(true)` freezes a mob entirely; clear its goals instead. Idle monsters may sit down (Lounging): keep them up with `Lounging.stand(mob)`. Wait for targeting rather than asserting at a fixed tick.
- Test runs save their config to `build/gametest/<run>/config/eternalreturn.json` and later runs read it.
- Only the test areas' own chunks tick entities; mobs don't despawn on the test server; a passing test removes its entities, a failing one leaves them ticking.
- Every test of a run sits in one grid, 5 blocks apart, and keeps its blocks (and biome fills) after it ends: a mob that searches widely (a bear looking for river water) finds the leftovers next door, behind the barrier walls.
- A mob or boat wider than a block put down at the edge of the 8x8 area overlaps the barrier wall and can rest on it and stick: spawn wide things a block in.
- `ctx.getRelativePos` returns x and z negated for unrotated tests: use `pos - ctx.getAbsolutePos(BlockPos.ORIGIN)`.
- Placed light takes a while to spread: wait for it rather than a fixed tick. So does a placed roof's shade (sky light stays 15 under it at first), and barriers pass light: a roofed arena with only the barrier walls round it lets daylight in at the sides. An entity's first `baseTick()` sees no fluids: tick twice.
- Don't call `ctx.runAtEveryTick`/`runAtTick` from inside a running task (or a helper that does, such as one that spawns and keeps a mob standing): the test keeps tasks in a hash map it is iterating. Poll from one every-tick task instead.
- A run stuck at "Saving worlds": the report is already written; stop only the gametest java process (its command line has `-Deternalreturn.gametest.batches`), never the Gradle daemon. A thread dump (jstack) shows deadlocks.
- Flaky tests: `-PgametestRepeat=50 -PgametestBatches=a,b` runs the batches 50 times in one server.
- The Eternal Return test world (seed 173164) has structures off (vanilla's test level): tests of structures start and place them by hand (LandmarkTests). Block ticks don't run high in its sky. `generator.getHeight` near coasts costs about 0.36 s (Moderner Beta's ocean distance), so check biomes before heights in anything that runs often.
- StructureTemplate mirroring flips across the template's corner: compute positions with `StructureTemplate.transform`.

## Block and render pitfalls

- Adding a property to vanilla blocks: WallBlock's shape maps are keyed by its original states (look up the bare state); a BooleanProperty's first value (true) becomes the default; code in Blocks' class init must not reach back into maps being filled; override getCullingShape and isTransparent when the outline grows; each added state costs about 2 KB of heap.
- Shape methods that read the world deadlock at shutdown (the lighting thread); overlay quads z-fight unless they have the face's exact corners; pull UVs in from sprite edges; CUTOUT, not CUTOUT_MIPPED, for overlays.
- Fabric attachment sync gives the client no redraw signal: send your own payload and call `worldRenderer.scheduleBlockRenders`.
- Nostalgic Tweaks' old lighting caches light blocking per block, not per state, on the render thread (the first state met wins): an extended piston went black under its arm. OldLightingOpacityMixin puts each state's own value back for blocks whose states differ. A client light bug in the owner's pack: compare client and server light at the spot (`world.getLightLevel(LightType.SKY, pos)` on both) before suspecting this mod.
- The owner plays with Nostalgic Tweaks' old lighting (no smooth light, round-robin relight) and "Full Block Outlines" on some blocks; ColorLight colours light per block id from its own thread.

## Notes from feature batch 11 (cloud session)

- Loom 1.18-SNAPSHOT now resolves to a build that needs Gradle to run on Java 25 ("Dependency requires at least JVM runtime version 25"). A cloud container with only Java 21 can download Temurin 25 (api.adoptium.net) and run `JAVA_HOME=<jdk25> bash ./gradlew ...`; the mod itself still compiles for Java 21.
- A test player just joined (FishingTests.survivalPlayer) can't be hurt for 60 ticks (ServerPlayerEntity.joinInvulnerabilityTicks), except by damage that bypasses invulnerability: use `getDamageSources().outOfWorld()` to measure damage at once.
- Items dropped beside a working piston get flung and pushed along by the moving blocks: look for them over the whole test area, not next to where they dropped.
- Game test runs set `-Dfabric-api.gametest`; RandomSpawns is off there unless a test turns it on (every test player would otherwise be sent thousands of blocks off on joining).
- Nostalgic Tweaks is reached by reflection (SwordBlocking): its SwordBlockingHelper.isBlocking and GameplayTweak.SWORD_BLOCK_DAMAGE_REDUCTION (2.0.0-beta.922). If a newer version renames them, Defense quietly does nothing; the log says so once.

- The vanilla world's decorated fingerprint ignores leaves' distance (since leaves count to 10 in every world, LeafDistance, the generator marks some leaves near vanilla's limit a step differently); the baseline was re-recorded at the commit before that change with the same rule, so it still proves the leaves themselves unchanged.

## Worldgen speed (2026-11-07)

- Measure with `./gradlew runGametestBenchmark` (docs/performance.md), profile with `-PbenchProfile` and `tools/bench/jfr_steps.py`. Minecraft 1.21.1 runs structure starts, surface, carving and decoration one chunk at a time on one queue: anything slow there (per-block work in surface rules above all) holds up every core.
- Moderner Beta's per-block biome lookup is expensive; Eternal Return's biome stone surface rules call it for every block down to bedrock. `ModernerBetaBiomeCacheMixin` remembers each 4x4x4 cell's answer. A Mixin field initializer in that class didn't run for every instance (NullPointerException from structure placement): create such fields on first use.
- Moderner Beta lists biomes in a different order each start, which reordered decoration features (and their random numbers): decoration never repeated. `FeatureOrder` fixes the order in Eternal Return worlds, so the `er_fingerprint` decorated check repeats exactly. Plain Moderner Beta worlds still don't repeat.

## More notes (moved from one machine's assistant memory, 2026-12-16)

The owner
- Running the game for the owner means `./gradlew runClientCompat` (their whole pack, Sodium included), never plain `runClient`, which can't load Sodium. When they launch `runClient` themselves, run it in the background and report any crash, exception or ERROR lines when it exits.
- The owner starts a new conversation (or tool session) for each feature batch: keep lasting knowledge in this file and CLAUDE.md, not in the chat.
- Their play settings, kept in the `run` folder for in-game checks: smooth lighting off in Minecraft (`run/options.txt` `ao:false`) and in ColorLight (`run/config/colorlight.json` `SMOOTH_LIGHTING: false`), Nostalgic Tweaks' round-robin relight and old light colours on, the Golden Days resource pack. Judge lighting changes under those settings, not with smooth lighting turned on for nicer pictures.
- Only the owner's recorded answers (docs/worldgen-brief*.md and their own messages) are their design. Limits an earlier session chose and wrote into docs or comments ("as designed") are assumptions: when reporting one, say where it came from and offer to change it.
- Shaders: the owner plays Complementary Reimagined r5.9.3 with Euphoria Patches 1.10.5 and their own settings (coloured lighting from the pack). The custom Eternal Return Beta pack (branch `iris-shaderpack`) was abandoned on 2026-11-12: don't propose more work on it unless asked. Complementary's licence forbids editing it (block.properties included), so shader fixes go through Iris and ColorLight on this mod's side (IrisOreHostMixin, SodiumOreFacesMixin, ShaderLightColors, the ColorLight mixins). Verify shader fixes by measuring (one block alone, straight on, texel by texel against the plain block), not by eyeballing small screenshots.

Textures
- The old-style texture rules and checker are in [docs/textures/](textures/README.md).
- New textures must match the rest of the pack: a variant of an existing family is built on that family's base texture, not painted from scratch (every illager on the evoker, a golem of a block on that block). Prefer building it in game from the player's resource pack (client `CompositeMobTextures`: pack texture plus this mod's overlay) so it follows whatever pack is in use; never copy Golden Days pixels into the repo. The owner called the from-scratch Psyker and obsidian golem "very ugly" (2026-11-19).

ColorLight and LambDynamicLights (both in the dev runs and runClientCompat)
- ColorLight's GPU lighting exists only with Sodium (so only in runClientCompat); toggle `GPU_PIPELINE` and `ENABLE` in `run/config/colorlight.json`. Test light changes with GPU on and off, and against a run without ColorLight (comment out its compatMods line), before calling something this mod's bug.
- With GPU on, only glowing block items and minecart blocks give moving light; burning mobs, falling blocks and the like are dark (ColorLight's, left to them by the owner's choice). Our ColorLight mixins: moving light at full strength (ColorLightMovingLightMixin), torches yellow by day and no black slivers at lava (ColorLightShaderMixin, rewriting ColorLight's shader as Sodium loads it, since resource packs can't), held light equal to placed (ColorLightHeldLevelMixin), brighter weak lights (ColorLightBrighter), shared colours (colorlight_follow.json), dyed lamps (ColorLightLamps). CompatTests pin the lines they rely on.
- ColorLight takes up to about 5 seconds after a world loads to light anything; read light colours later than that in checks. Its engine can be read by reflection: `ColorLightEngineHolder.get().getColor(x, y, z)`.

Profiling the owner's pack
- `./gradlew runClientCompat -PhiddenWindow -Pprofile=<file.jfr>` records a flight recording; read it with the Java 25 `jfr` (`C:/Program Files/Java/jdk-25/bin/jfr.exe`, not the JDK 8 one on PATH), with `--stack-depth 20` (it cuts stacks to 5 frames otherwise). Look at jdk.ThreadPark per thread for waits and jdk.ExecutionSample for hot code. ModernFix's watchdog dumps every thread into the log when a server tick takes over 40 s (grep "single server tick"). Keep caches that worldgen threads share free of locks (CellCache).

Scripted checks
- A brand-new world from a temporary DebugShots: `client.createIntegratedServerLoader().createAndStart(name, LevelInfo, new GeneratorOptions(seed, true, false), registries -> worldPreset.createDimensionsRegistryHolder(), new TitleScreen())` from the title screen. Use a copy of the owner's save for anything else (`-PquickPlay=<copy>`), and delete the copy after.
- Stop only the java process you started (its command line has `-Deternalreturn.hiddenWindow=true`), never the owner's game or the Gradle daemon.
- The End's noise router fields are wrapped in `DensityFunctionTypes.RegistryEntryHolder` even when written inline: unwrap before `instanceof`.
- A failed Fabric launch leaves an error window process running that holds `run/logs`: close it. If LambDynamicLights breaks `runClient` at launch again, look at `lambDynLightsNested()` in build.gradle first.
