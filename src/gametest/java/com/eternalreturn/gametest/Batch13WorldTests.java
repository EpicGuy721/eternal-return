package com.eternalreturn.gametest;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.villager.BiomeMaps;
import com.eternalreturn.worldgen.caves.CavePotFeature;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.VillagerProfession;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Feature batch 13 in an Eternal Return world: decorated pots on cave floors (some holding loot), and cartographers' maps
 * to biomes. (The prismarine round the subterranean seas: UndergroundWaterTests.)
 */
public class Batch13WorldTests implements FabricGameTest {
	public static final String BATCH = "batch13_world";

	/** Pots stand on cave floors out of the sky's sight, in ones and twos; about half hold loot. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 4_000_000)
	public void cavePotsOnCaveFloors(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		ChunkPos centre = new ChunkPos(new BlockPos(1200, 0, -800));
		int pots = 0;
		int withLoot = 0;
		int chunks = 0;
		BlockPos example = null;
		for (int cx = centre.x - 5; cx <= centre.x + 5; cx++) {
			for (int cz = centre.z - 5; cz <= centre.z + 5; cz++) {
				world.getChunk(cx, cz, ChunkStatus.FULL, true);
			}
		}
		for (int cx = centre.x - 4; cx <= centre.x + 4; cx++) {
			for (int cz = centre.z - 4; cz <= centre.z + 4; cz++) {
				WorldChunk chunk = world.getChunk(cx, cz);
				chunks++;
				for (var entity : chunk.getBlockEntities().values()) {
					if (!(entity instanceof DecoratedPotBlockEntity pot)) {
						continue;
					}
					BlockPos at = pot.getPos();
					pots++;
					withLoot += pot.getLootTable() != null ? 1 : 0;
					ctx.assertTrue(world.getBlockState(at.down()).isSideSolidFullSquare(world, at.down(), Direction.UP), "a pot on solid ground at " + at.toShortString());
					ctx.assertTrue(!world.isSkyVisible(at) && at.getY() <= 57, "underground at " + at.toShortString());
					if (example == null) {
						example = at;
					}
				}
			}
		}
		EternalReturn.LOGGER.info("[cave pots] {} pots in {} chunks, {} with loot; /tp @s {}", pots, chunks, withLoot,
				example == null ? "-" : example.getX() + " " + (example.getY() + 1) + " " + example.getZ());
		ctx.assertTrue(pots >= 4 && pots <= chunks, pots + " pots in " + chunks + " chunks (expected a few, far fewer than one a chunk)");
		ctx.assertTrue(withLoot > 0 && withLoot < pots, withLoot + " of " + pots + " hold loot (about half)");
		ctx.complete();
	}

	/** A cartographer's two biome maps: each to a biome other than its own, marked with an X, the two different. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 2000)
	public void cartographersSellBiomeMaps(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		VillagerEntity villager = ctx.spawnEntity(EntityType.VILLAGER, new BlockPos(3, 1, 3));
		villager.setVillagerData(villager.getVillagerData().withProfession(VillagerProfession.CARTOGRAPHER));
		var home = world.getChunkManager().getChunkGenerator().getBiomeSource().getBiome(villager.getBlockX() >> 2, world.getSeaLevel() >> 2,
				villager.getBlockZ() >> 2, world.getChunkManager().getNoiseConfig().getMultiNoiseSampler());
		long start = System.nanoTime();
		TradeOffer first = new BiomeMaps.Factory(12).create(villager, Random.create(3));
		long millis = (System.nanoTime() - start) / 1_000_000;
		ctx.assertTrue(first != null, "a biome map to sell");
		villager.getOffers().add(first);
		TradeOffer second = new BiomeMaps.Factory(14).create(villager, Random.create(3));
		ctx.assertTrue(second != null, "a second biome map");
		Identifier a = first.getSellItem().get(BiomeMaps.MAP_BIOME);
		Identifier b = second.getSellItem().get(BiomeMaps.MAP_BIOME);
		EternalReturn.LOGGER.info("[biome maps] {} and {} (home {}), the first found in {} ms", a, b, home.getIdAsString(), millis);
		ctx.assertTrue(first.getSellItem().isOf(Items.FILLED_MAP) && a != null && !home.matchesId(a), "a filled map to another biome: " + a);
		ctx.assertTrue(!a.equals(b), "the two maps go to different biomes: " + a + ", " + b);
		var decorations = first.getSellItem().get(DataComponentTypes.MAP_DECORATIONS);
		ctx.assertTrue(decorations != null && !decorations.decorations().isEmpty(), "with an X on it");
		ctx.assertTrue(first.getOriginalFirstBuyItem().isOf(Items.EMERALD) && first.getOriginalFirstBuyItem().getCount() == 12
				&& first.getSecondBuyItem().map(item -> item.itemStack().isOf(Items.COMPASS)).orElse(false), "12 emeralds and a compass");
		villager.discard();
		ctx.complete();
	}

	/** A novice cartographer already sells a biome map, and each level up to expert adds another, each to a different biome. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 2000)
	public void biomeMapsAtEveryLevel(TestContext ctx) {
		VillagerEntity villager = ctx.spawnEntity(EntityType.VILLAGER, new BlockPos(3, 1, 3));
		villager.setVillagerData(villager.getVillagerData().withProfession(VillagerProfession.CARTOGRAPHER).withLevel(1));
		java.util.Set<Identifier> biomes = new java.util.HashSet<>();
		java.util.function.IntSupplier count = () -> (int) villager.getOffers().stream().filter(o -> o.getSellItem().contains(BiomeMaps.MAP_BIOME))
				.peek(o -> biomes.add(o.getSellItem().get(BiomeMaps.MAP_BIOME))).count();
		ctx.assertTrue(count.getAsInt() == 1, "a novice sells one biome map: " + villager.getOffers().size() + " offers");
		ctx.assertTrue(villager.getOffers().stream().filter(o -> o.getSellItem().contains(BiomeMaps.MAP_BIOME)).findFirst()
				.map(o -> o.getOriginalFirstBuyItem().getCount() == 8).orElse(false), "for 8 emeralds");
		for (int level = 2; level <= 4; level++) {
			villager.setVillagerData(villager.getVillagerData().withLevel(level));
			BiomeMaps.levelUp(villager);
			ctx.assertTrue(count.getAsInt() == level, "level " + level + ": " + level + " biome maps");
		}
		ctx.assertTrue(biomes.size() == 4, "four different biomes: " + biomes);
		villager.discard();
		ctx.complete();
	}
}
