package com.eternalreturn.gametest;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.worldgen.caves.UndergroundRivers;
import com.eternalreturn.worldgen.caves.WaterTable;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Underground rivers and subterranean seas (the owner's designs of 2026-11-14; batch underground_waters, Eternal Return
 * run). Rivers: how many there are and how many are fed from a river above; the nearest one and the nearest fed one are
 * generated and checked block by block (water along the channel, a current, a dry tunnel over it, the shaft opened under
 * the river above). Seas: the share of flooded regions, and a flooded spot generated and checked (its caves full of water up
 * to the level, no open cave or lava under it). Logs a /tp for each.
 */
public class UndergroundWaterTests implements FabricGameTest {
	public static final String BATCH = "underground_waters";

	private static void generate(ServerWorld world, Set<ChunkPos> chunks) {
		for (ChunkPos chunk : chunks) {
			world.getChunk(chunk.x, chunk.z, ChunkStatus.FULL, true);
		}
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 4_000_000)
	public void undergroundRiversFlow(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		NoiseConfig noise = world.getChunkManager().getNoiseConfig();
		BiomeSource biomes = world.getChunkManager().getChunkGenerator().getBiomeSource();
		int rivers = 0;
		int fed = 0;
		UndergroundRivers.River nearest = null;
		UndergroundRivers.River nearestFed = null;
		double best = Double.MAX_VALUE;
		double bestFed = Double.MAX_VALUE;
		for (int cx = -160; cx <= 160; cx++) {
			for (int cz = -160; cz <= 160; cz++) {
				UndergroundRivers.River river = UndergroundRivers.plan(noise, biomes, cx, cz);
				if (river == null) {
					continue;
				}
				rivers++;
				double d = (double) cx * cx + (double) cz * cz;
				if (river.shaft()) {
					fed++;
					if (d < bestFed) {
						bestFed = d;
						nearestFed = river;
					}
				}
				if (!river.shaft() && d < best) {
					best = d;
					nearest = river;
				}
			}
		}
		List<String> problems = new ArrayList<>();
		EternalReturn.LOGGER.info("[rivers] {} rivers within 2,560 blocks of spawn, {} fed by a river above", rivers, fed);
		if (rivers < 300 || rivers > 3000) {
			problems.add(rivers + " rivers in 321 x 321 chunks");
		}
		if (fed * 10 < rivers || fed * 10 > rivers * 6) {
			problems.add(fed + " of " + rivers + " rivers fed from above, expected about a third");
		}
		Set<ChunkPos> riverChunks = new LinkedHashSet<>();
		List<BlockPos> wetCells = new ArrayList<>();
		for (UndergroundRivers.River river : new UndergroundRivers.River[]{nearest, nearestFed}) {
			if (river == null) {
				problems.add("no river found");
				continue;
			}
			Set<ChunkPos> chunks = new LinkedHashSet<>();
			for (int x = river.minX() - 16; x <= river.maxX() + 16; x += 16) {
				for (int z = river.minZ() - 16; z <= river.maxZ() + 16; z += 16) {
					chunks.add(new ChunkPos(x >> 4, z >> 4));
				}
			}
			generate(world, chunks);
			riverChunks.addAll(chunks);
			int channel = 0;
			int wet = 0;
			int flowing = 0;
			int sources = 0;
			int tunnel = 0;
			int open = 0;
			for (int i = 0; i < river.length(); i += 1) {
				int x = (int) Math.floor(river.xs()[i]);
				int z = (int) Math.floor(river.zs()[i]);
				int bed = river.bed()[i];
				channel++;
				FluidState fluid = world.getFluidState(new BlockPos(x, bed + 1, z));
				if (fluid.isIn(FluidTags.WATER)) {
					wet++;
					wetCells.add(new BlockPos(x, bed + 1, z));
					if (fluid.isStill()) {
						sources++;
					} else {
						flowing++;
					}
				}
				for (int y = bed + 3; y <= bed + 5; y++) {
					tunnel++;
					BlockState above = world.getBlockState(new BlockPos(x, y, z));
					if (above.isAir() || above.isOf(Blocks.VINE) || above.isOf(Blocks.GLOW_LICHEN)) {
						open++;
					}
				}
			}
			String where = String.format("/tp @s %.0f %d %.0f", river.xs()[river.length() / 2], river.bed()[river.length() / 2] + 3, river.zs()[river.length() / 2]);
			EternalReturn.LOGGER.info("[rivers] {} river, {} samples, beds y {} to {}: channel {} of {} wet ({} springs, {} flowing), tunnel {} of {} open; {}",
					river.shaft() ? "fed" : "plain", river.length(), river.bed()[0], river.bed()[river.length() - 1], wet, channel, sources, flowing, open, tunnel, where);
			if (wet * 10 < channel * 6 || flowing * 2 < wet || open * 10 < tunnel * 6) {
				problems.add(String.format("river at %.0f %.0f: channel %d of %d wet (%d flowing), tunnel %d of %d open", river.xs()[0], river.zs()[0], wet, channel, flowing, open, tunnel));
			}
			if (river.shaft()) {
				// The shaft at the head: open from the water up, under the bed of the river above (which pours in once the
				// chunk ticks).
				int x = (int) Math.floor(river.xs()[0]);
				int z = (int) Math.floor(river.zs()[0]);
				int y = river.bed()[0] + 2;
				while (y < 62 && (world.getBlockState(new BlockPos(x, y, z)).isAir() || world.getFluidState(new BlockPos(x, y, z)).isIn(FluidTags.WATER))) {
					y++;
				}
				BlockPos top = new BlockPos(x, y, z);
				EternalReturn.LOGGER.info("[rivers] fed river's shaft reaches y {} ({} there): /tp @s {} {} {}", y, world.getBlockState(top), x, river.bed()[0] + 3, z);
				if (y - river.bed()[0] < 15) {
					problems.add("the fed river's shaft at " + x + " " + z + " stops at y " + y + ", bed " + river.bed()[0]);
				}
			}
		}
		ctx.assertTrue(problems.isEmpty(), String.join("; ", problems));
		// The water must hold once it is updated: tick every wet channel cell of both rivers with their chunks ticking, as a
		// player's block updates would (the first build drained: its flowing water only reached the spring at the head).
		for (ChunkPos chunk : riverChunks) {
			world.setChunkForced(chunk.x, chunk.z, true);
		}
		for (BlockPos cell : wetCells) {
			world.scheduleFluidTick(cell, world.getFluidState(cell).getFluid(), 1);
			world.updateNeighbors(cell, world.getBlockState(cell).getBlock());
		}
		ctx.waitAndRun(300, () -> {
			int still = 0;
			for (BlockPos cell : wetCells) {
				if (world.getFluidState(cell).isIn(FluidTags.WATER)) {
					still++;
				}
			}
			for (ChunkPos chunk : riverChunks) {
				world.setChunkForced(chunk.x, chunk.z, false);
			}
			EternalReturn.LOGGER.info("[rivers] after 300 ticks of updates, {} of {} wet channel cells still hold water", still, wetCells.size());
			ctx.assertTrue(still * 10 >= wetCells.size() * 9, "rivers drained once updated: " + still + " of " + wetCells.size() + " channel cells still wet");
			ctx.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 4_000_000)
	public void subterraneanSeasFillTheDeepCaves(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		NoiseConfig noise = world.getChunkManager().getNoiseConfig();
		int samples = 0;
		int flooded = 0;
		BlockPos spot = null;
		for (int x = -4096; x <= 4096; x += 64) {
			for (int z = -4096; z <= 4096; z += 64) {
				WaterTable.Column column = WaterTable.column(noise, x, z);
				samples++;
				if (column.level() == WaterTable.DRY) {
					continue;
				}
				flooded++;
				if (spot == null && Math.abs(x) <= 2048 && Math.abs(z) <= 2048) {
					boolean inside = true;
					for (int[] o : new int[][]{{40, 0}, {-40, 0}, {0, 40}, {0, -40}}) {
						WaterTable.Column near = WaterTable.column(noise, x + o[0], z + o[1]);
						inside &= near.level() == column.level() && near.wall() == WaterTable.DRY;
					}
					if (inside) {
						spot = new BlockPos(x, column.level(), z);
					}
				}
			}
		}
		List<String> problems = new ArrayList<>();
		double share = flooded / (double) samples;
		EternalReturn.LOGGER.info("[seas] {}% of the world has a water table", String.format("%.1f", share * 100));
		if (share < 0.2 || share > 0.5) {
			problems.add(String.format("%.1f%% of the world has a water table, expected about a third", share * 100));
		}
		ctx.assertTrue(spot != null, "no flooded region near spawn");
		ChunkPos centre = new ChunkPos(spot);
		Set<ChunkPos> chunks = new LinkedHashSet<>();
		for (int cx = centre.x - 3; cx <= centre.x + 3; cx++) {
			for (int cz = centre.z - 3; cz <= centre.z + 3; cz++) {
				chunks.add(new ChunkPos(cx, cz));
			}
		}
		generate(world, chunks);
		int water = 0;
		int openBelow = 0;
		int lavaBelow = 0;
		int openAbove = 0;
		int prismarine = 0;
		int prismarineByWater = 0;
		BlockPos example = null;
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int x = (centre.x - 2) * 16; x < (centre.x + 3) * 16; x++) {
			for (int z = (centre.z - 2) * 16; z < (centre.z + 3) * 16; z++) {
				for (int y = world.getBottomY() + 1; y <= spot.getY() + 12; y++) {
					BlockState state = world.getBlockState(pos.set(x, y, z));
					if (state.isOf(Blocks.PRISMARINE) || state.isOf(Blocks.DARK_PRISMARINE)) {
						prismarine++;
						for (net.minecraft.util.math.Direction side : net.minecraft.util.math.Direction.values()) {
							if (world.getBlockState(pos.offset(side)).getFluidState().isIn(FluidTags.WATER)) {
								prismarineByWater++;
								break;
							}
						}
					}
					if (y <= spot.getY()) {
						if (state.getFluidState().isIn(FluidTags.WATER)) {
							water++;
							if (example == null && y == spot.getY() && world.getBlockState(pos.up()).isAir()) {
								example = pos.toImmutable();
							}
						} else if (state.isAir()) {
							openBelow++;
						} else if (state.isOf(Blocks.LAVA)) {
							lavaBelow++;
						}
					} else if (state.isAir()) {
						openAbove++;
					}
				}
			}
		}
		EternalReturn.LOGGER.info("[seas] flooded spot {} (level y {}): {} water, {} open and {} lava below the level, {} open in the 12 above; /tp @s {}",
				spot.toShortString(), spot.getY(), water, openBelow, lavaBelow, openAbove, example == null ? "-" : example.getX() + " " + (example.getY() + 1) + " " + example.getZ());
		if (water < 500 || openBelow * 50 > water || lavaBelow * 100 > water) {
			problems.add("flooded spot " + spot.toShortString() + ": " + water + " water, " + openBelow + " open, " + lavaBelow + " lava below the level");
		}
		// The rock round the sea: some of it prismarine, all of that touching the water (worldgen.seaPrismarine).
		EternalReturn.LOGGER.info("[seas] {} prismarine round the sea, {} of it touching water", prismarine, prismarineByWater);
		if (prismarine < 100 || prismarineByWater < prismarine * 0.9) {
			problems.add(prismarine + " prismarine round the sea, " + prismarineByWater + " of it touching water");
		}
		ctx.assertTrue(problems.isEmpty(), String.join("; ", problems));
		ctx.complete();
	}
}
