package com.eternalreturn.gametest;

import com.eternalreturn.blocks.Foliage;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.Fertilizable;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkStatus;
import com.eternalreturn.worldgen.foliage.FoliagePatches;

/**
 * The foliage blocks (Foliage): the flowerbeds stack to four, take bone meal a quarter at a time and drop one per
 * quarter; the bush and red shrub stand on dirt, not sand, and bone meal spreads one beside them; dry grass stands on
 * sand, terracotta and dirt, is replaceable, keeps only to shears, and bone meal grows short into tall and tall
 * spreads short; the cactus flower goes on a cactus and sand, not stone, grows by itself on a full-grown cactus and
 * comes down with it; the tags; the foliage table names every block and only real ones. Flat runs (batch foliage).
 * In an Eternal Return world (batch foliage_worldgen), chunks round 25 spots grow most of the foliage, each where it
 * can stand.
 */
public class FoliageTests implements FabricGameTest {
	private static final String BATCH = "foliage";
	public static final String WORLDGEN_BATCH = "foliage_worldgen";
	private static final String ARENA = "eternalreturn_test:arena";

	/** A 7 x 7 floor of {@code floor} at test y 1, with air above it. */
	private static void floor(TestContext ctx, Block floor) {
		for (int x = 0; x < 7; x++) {
			for (int z = 0; z < 7; z++) {
				ctx.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
				ctx.setBlockState(new BlockPos(x, 1, z), floor);
				for (int y = 2; y < 7; y++) {
					ctx.setBlockState(new BlockPos(x, y, z), Blocks.AIR);
				}
			}
		}
	}

	private static int dropped(ServerWorld world, BlockPos near, Item item) {
		int count = 0;
		for (ItemEntity entity : world.getEntitiesByClass(ItemEntity.class, new Box(near).expand(4), entity -> entity.getStack().isOf(item))) {
			count += entity.getStack().getCount();
			entity.discard();
		}
		return count;
	}

	private static int count(ServerWorld world, BlockPos center, Block block) {
		int count = 0;
		for (BlockPos pos : BlockPos.iterate(center.add(-2, -1, -2), center.add(2, 1, 2))) {
			if (world.getBlockState(pos).isOf(block)) {
				count++;
			}
		}
		return count;
	}

	private static void boneMeal(ServerWorld world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		Fertilizable plant = (Fertilizable) state.getBlock();
		if (plant.isFertilizable(world, pos, state)) {
			plant.grow(world, world.random, pos, state);
		}
	}

	@GameTest(templateName = ARENA, batchId = BATCH, skyAccess = true, tickLimit = 40)
	public void flowerbedsStackAndDrop(TestContext ctx) {
		floor(ctx, Blocks.GRASS_BLOCK);
		ServerWorld world = ctx.getWorld();
		int x = 1;
		for (Block bed : new Block[] {Foliage.CHEERY_WILDFLOWERS, Foliage.HOPEFUL_WILDFLOWERS, Foliage.FAIRY_WILDFLOWERS, Foliage.CLOVERS}) {
			BlockPos pos = ctx.getAbsolutePos(new BlockPos(x, 2, 3));
			x += 1;
			ctx.assertTrue(bed.getDefaultState().canPlaceAt(world, pos), bed + " won't go on grass");
			world.setBlockState(pos, bed.getDefaultState(), Block.NOTIFY_ALL);
			boneMeal(world, pos);
			ctx.assertTrue(world.getBlockState(pos).get(FlowerbedBlock.FLOWER_AMOUNT) == 2, "bone meal didn't add a quarter to " + bed);
			world.setBlockState(pos, bed.getDefaultState().with(FlowerbedBlock.FLOWER_AMOUNT, 4), Block.NOTIFY_ALL);
			world.breakBlock(pos, true);
			int drops = dropped(world, pos, bed.asItem());
			ctx.assertTrue(drops == 4, bed + " dropped " + drops + ", not 4");
		}
		ctx.assertTrue(Foliage.CHEERY_WILDFLOWERS.getDefaultState().isIn(BlockTags.FLOWERS), "cheery wildflowers aren't flowers");
		ctx.assertTrue(Foliage.HOPEFUL_WILDFLOWERS.asItem().getDefaultStack().isIn(ItemTags.FLOWERS), "hopeful wildflowers aren't flower items");
		ctx.assertTrue(Foliage.FAIRY_WILDFLOWERS.getDefaultState().isIn(BlockTags.FLOWERS), "fairy wildflowers aren't flowers");
		ctx.assertTrue(Foliage.CLOVERS.getDefaultState().isIn(BlockTags.INSIDE_STEP_SOUND_BLOCKS), "clovers make no sound inside");
		ctx.assertTrue(Foliage.CACTUS_FLOWER.getDefaultState().isIn(BlockTags.FLOWERS), "the cactus flower isn't a flower");
		ctx.complete();
	}

	@GameTest(templateName = ARENA, batchId = BATCH, skyAccess = true, tickLimit = 40)
	public void shrubsSpread(TestContext ctx) {
		floor(ctx, Blocks.DIRT);
		ServerWorld world = ctx.getWorld();
		for (Block shrub : new Block[] {Foliage.BUSH, Foliage.RED_SHRUB}) {
			BlockPos pos = ctx.getAbsolutePos(new BlockPos(shrub == Foliage.BUSH ? 1 : 5, 2, 3));
			ctx.assertTrue(shrub.getDefaultState().canPlaceAt(world, pos), shrub + " won't go on dirt");
			world.setBlockState(pos, shrub.getDefaultState(), Block.NOTIFY_ALL);
			boneMeal(world, pos);
			ctx.assertTrue(count(world, pos, shrub) == 2, "bone meal didn't spread " + shrub);
			ctx.assertTrue(!world.getBlockState(pos).isReplaceable(), shrub + " is replaceable");
			world.breakBlock(pos, true);
			ctx.assertTrue(dropped(world, pos, shrub.asItem()) == 1, shrub + " didn't drop itself");
		}
		ctx.setBlockState(new BlockPos(3, 1, 6), Blocks.SAND);
		ctx.assertTrue(!Foliage.BUSH.getDefaultState().canPlaceAt(world, ctx.getAbsolutePos(new BlockPos(3, 2, 6))), "a bush went on sand");
		ctx.complete();
	}

	@GameTest(templateName = ARENA, batchId = BATCH, skyAccess = true, tickLimit = 40)
	public void dryGrassGrows(TestContext ctx) {
		floor(ctx, Blocks.SAND);
		ServerWorld world = ctx.getWorld();
		BlockState shortGrass = Foliage.SHORT_DRY_GRASS.getDefaultState();
		BlockPos pos = ctx.getAbsolutePos(new BlockPos(3, 2, 3));
		ctx.assertTrue(shortGrass.canPlaceAt(world, pos), "short dry grass won't go on sand");
		ctx.setBlockState(new BlockPos(0, 1, 0), Blocks.TERRACOTTA);
		ctx.assertTrue(shortGrass.canPlaceAt(world, ctx.getAbsolutePos(new BlockPos(0, 2, 0))), "short dry grass won't go on terracotta");
		ctx.setBlockState(new BlockPos(6, 1, 6), Blocks.STONE);
		ctx.assertTrue(!shortGrass.canPlaceAt(world, ctx.getAbsolutePos(new BlockPos(6, 2, 6))), "short dry grass went on stone");
		world.setBlockState(pos, shortGrass, Block.NOTIFY_ALL);
		ctx.assertTrue(world.getBlockState(pos).isReplaceable(), "short dry grass isn't replaceable");
		boneMeal(world, pos);
		ctx.assertTrue(world.getBlockState(pos).isOf(Foliage.TALL_DRY_GRASS), "bone meal didn't grow short dry grass tall");
		boneMeal(world, pos);
		ctx.assertTrue(count(world, pos, Foliage.SHORT_DRY_GRASS) == 1, "bone meal on tall dry grass didn't spread short dry grass");
		world.breakBlock(pos, true);
		ctx.assertTrue(dropped(world, pos, Foliage.TALL_DRY_GRASS.asItem()) == 0, "tall dry grass dropped without shears");
		ctx.complete();
	}

	@GameTest(templateName = ARENA, batchId = BATCH, skyAccess = true, tickLimit = 40)
	public void cactusFlowers(TestContext ctx) {
		floor(ctx, Blocks.SAND);
		ServerWorld world = ctx.getWorld();
		BlockPos base = ctx.getAbsolutePos(new BlockPos(3, 2, 3));
		for (int y = 0; y < 3; y++) {
			world.setBlockState(base.up(y), Blocks.CACTUS.getDefaultState(), Block.NOTIFY_ALL);
		}
		BlockState flower = Foliage.CACTUS_FLOWER.getDefaultState();
		ctx.assertTrue(flower.canPlaceAt(world, base.up(3)), "a cactus flower won't go on a cactus");
		ctx.assertTrue(flower.canPlaceAt(world, ctx.getAbsolutePos(new BlockPos(0, 2, 0))), "a cactus flower won't go on sand");
		ctx.setBlockState(new BlockPos(6, 1, 6), Blocks.STONE);
		ctx.assertTrue(!flower.canPlaceAt(world, ctx.getAbsolutePos(new BlockPos(6, 2, 6))), "a cactus flower went on stone");
		// A full-grown cactus flowers by itself, given time (about one random tick in 40).
		BlockPos top = base.up(2);
		for (int tick = 0; tick < 2000 && world.isAir(top.up()); tick++) {
			world.getBlockState(top).randomTick(world, top, world.random);
		}
		ctx.assertTrue(world.getBlockState(top.up()).isOf(Foliage.CACTUS_FLOWER), "a full-grown cactus never flowered");
		// It comes down with the cactus.
		world.setBlockState(top, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
		ctx.assertTrue(!world.getBlockState(top.up()).isOf(Foliage.CACTUS_FLOWER), "the cactus flower stayed up with no cactus under it");
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void foliageTableNamesEveryBlock(TestContext ctx) {
		java.util.Map<String, java.util.List<FoliagePatches.Entry>> table = FoliagePatches.table();
		java.util.Set<Block> named = new java.util.HashSet<>();
		table.values().forEach(entries -> entries.forEach(entry -> named.add(entry.block())));
		for (Block block : Foliage.all()) {
			ctx.assertTrue(named.contains(block), Registries.BLOCK.getId(block) + " grows nowhere in foliage.json");
		}
		ctx.assertTrue(FoliagePatches.entriesOf(Identifier.of("minecraft:desert")).stream().anyMatch(entry -> entry.block() == Foliage.SHORT_DRY_GRASS),
				"no dry grass in the desert");
		// Every biome it names exists (with Moderner Beta: without it some of Eternal Return's biomes are missing).
		for (String biome : GameTestWorld.isModernerBetaLoaded() ? table.keySet() : java.util.Set.<String>of()) {
			ctx.assertTrue(ctx.getWorld().getRegistryManager().get(RegistryKeys.BIOME).containsId(Identifier.of(biome)),
					"foliage.json names a biome that doesn't exist: " + biome);
		}
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = WORLDGEN_BATCH, tickLimit = 2_000_000)
	public void foliageGrowsInEternalReturnWorlds(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		FoliagePatches.PLACED.clear();
		java.util.List<String> misplaced = new java.util.ArrayList<>();
		java.util.Map<String, Integer> found = new java.util.TreeMap<>();
		for (int gx = -2; gx <= 2; gx++) {
			for (int gz = -2; gz <= 2; gz++) {
				ChunkPos centre = new ChunkPos(gx * 40 + 60, gz * 40 - 30);
				for (int cx = centre.x - 1; cx <= centre.x + 1; cx++) {
					for (int cz = centre.z - 1; cz <= centre.z + 1; cz++) {
						world.getChunk(cx, cz, ChunkStatus.FULL, true);
					}
				}
				// The middle chunk's foliage, each where it can stand.
				for (int x = centre.getStartX(); x <= centre.getEndX(); x++) {
					for (int z = centre.getStartZ(); z <= centre.getEndZ(); z++) {
						int top = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);
						for (int y = top - 6; y <= top; y++) {
							BlockPos pos = new BlockPos(x, y, z);
							BlockState state = world.getBlockState(pos);
							if (Foliage.all().contains(state.getBlock())) {
								found.merge(Registries.BLOCK.getId(state.getBlock()).getPath(), 1, Integer::sum);
								if (!state.canPlaceAt(world, pos)) {
									misplaced.add(state + " at " + pos.toShortString());
								}
							}
						}
					}
				}
			}
		}
		java.util.Map<String, Integer> placed = new java.util.TreeMap<>();
		FoliagePatches.PLACED.forEach((block, count) -> placed.put(Registries.BLOCK.getId(block).getPath(), count.get()));
		com.eternalreturn.EternalReturn.LOGGER.info("Foliage placed round 25 spots: {}; in their middle chunks: {}", placed, found);
		ctx.assertTrue(placed.size() >= 3, "only " + placed.size() + " kinds of foliage grew: " + placed);
		ctx.assertTrue(misplaced.isEmpty(), misplaced.size() + " foliage blocks where they can't stand: " + misplaced.subList(0, Math.min(5, misplaced.size())));
		ctx.complete();
	}
}
