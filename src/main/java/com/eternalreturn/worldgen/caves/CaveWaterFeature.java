package com.eternalreturn.worldgen.caves;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.config.EternalReturnConfig;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The water of the caves, laid once a chunk and all its neighbours are carved (last of the lakes step, in every overworld
 * biome; eternalreturn:cave_waters, Eternal Return worlds only): the subterranean seas (WaterTable) fill every cave below
 * their region's level, with rock walls where regions meet; the underground rivers (UndergroundRivers) get their streams
 * above that. Everything is decided from the world seed and this chunk's own carved blocks, and only this chunk's blocks are
 * written, so the chunk order never matters. Water that ends against open cave (where another cave crosses a river) is
 * given a tick, so it spills into that cave when the chunk loads; the shaft at a fed river's head is opened to the river
 * above, which then pours down it.
 */
public class CaveWaterFeature extends Feature<DefaultFeatureConfig> {
	public static final Feature<DefaultFeatureConfig> FEATURE = Registry.register(Registries.FEATURE, EternalReturn.id("cave_waters"), new CaveWaterFeature());
	private static final TagKey<net.minecraft.block.Block> HOST_STONES = TagKey.of(RegistryKeys.BLOCK, EternalReturn.id("biome_host_stones"));
	private static final Direction[] SPILL = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN};

	public CaveWaterFeature() {
		super(DefaultFeatureConfig.CODEC);
	}

	public static void register() {
		BiomeModifications.addFeature(com.eternalreturn.worldgen.WorldgenFeatures.overworld(), GenerationStep.Feature.LAKES,
				RegistryKey.of(RegistryKeys.PLACED_FEATURE, EternalReturn.id("cave_waters")));
	}

	private static boolean open(BlockState state) {
		return state.isAir();
	}

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		EternalReturnConfig.WorldgenTweaks settings = EternalReturnConfig.get().worldgen;
		if (!settings.caves.enabled || !settings.subterraneanSeas && !settings.undergroundRivers) {
			return false;
		}
		StructureWorldAccess world = context.getWorld();
		NoiseConfig noise = world.toServerWorld().getChunkManager().getNoiseConfig();
		int x0 = context.getOrigin().getX() & ~15;
		int z0 = context.getOrigin().getZ() & ~15;
		int bottom = world.getBottomY();
		BlockPos.Mutable pos = new BlockPos.Mutable();
		// Water levels of this chunk's columns and the ring round it (index (x - x0 + 1) * 18 + (z - z0 + 1)).
		int[] levels = new int[18 * 18];
		java.util.Arrays.fill(levels, WaterTable.DRY);
		boolean changed = false;
		if (settings.subterraneanSeas) {
			for (int x = x0 - 1; x <= x0 + 16; x++) {
				for (int z = z0 - 1; z <= z0 + 16; z++) {
					boolean inside = x >= x0 && x < x0 + 16 && z >= z0 && z < z0 + 16;
					WaterTable.Column column = WaterTable.column(noise, x, z);
					levels[(x - x0 + 1) * 18 + (z - z0 + 1)] = column.wall() == WaterTable.DRY ? column.level() : WaterTable.DRY;
					if (inside && column.level() != WaterTable.DRY) {
						changed |= this.fillColumn(world, pos, x, z, bottom, column);
					}
				}
			}
		}
		if (settings.undergroundRivers) {
			changed |= this.rivers(world, noise, context, pos, x0, z0, levels);
		}
		return changed;
	}

	/** One column of a sea: its open caves (and lava) up to the level turned to water, or, in a wall, to the column's stone. */
	private boolean fillColumn(StructureWorldAccess world, BlockPos.Mutable pos, int x, int z, int bottom, WaterTable.Column column) {
		boolean wall = column.wall() != WaterTable.DRY;
		BlockState stone = Blocks.STONE.getDefaultState();
		BlockState water = Blocks.WATER.getDefaultState();
		boolean changed = false;
		for (int y = bottom + 1; y <= column.level(); y++) {
			BlockState state = world.getBlockState(pos.set(x, y, z));
			if (state.isIn(BlockTags.BASE_STONE_OVERWORLD) || state.isIn(HOST_STONES)) {
				stone = state;
			} else if (open(state) || state.isOf(Blocks.LAVA)) {
				world.setBlockState(pos, wall ? stone : water, net.minecraft.block.Block.NOTIFY_LISTENERS);
				changed = true;
			}
		}
		return changed;
	}

	/**
	 * The rivers' streams in this chunk: each channel cell of a river's tunnel that is open (another cave may have taken the
	 * rock round it, never the channel itself) and above the sea gets its water, and the flowing water over each step.
	 */
	private boolean rivers(StructureWorldAccess world, NoiseConfig noise, FeatureContext<DefaultFeatureConfig> context, BlockPos.Mutable pos,
			int x0, int z0, int[] levels) {
		List<UndergroundRivers.River> rivers = UndergroundRivers.near(noise, context.getGenerator().getBiomeSource(), x0 - 1, z0 - 1, x0 + 16, z0 + 16);
		if (rivers.isEmpty()) {
			return false;
		}
		// The planned water of this chunk and the ring round it: cell -> level.
		Map<Long, Integer> planned = new HashMap<>();
		for (UndergroundRivers.River river : rivers) {
			int[] candidates = UndergroundRivers.candidates(river, x0 - 1, z0 - 1, x0 + 16, z0 + 16);
			if (candidates.length == 0) {
				continue;
			}
			for (int x = x0 - 1; x <= x0 + 16; x++) {
				for (int z = z0 - 1; z <= z0 + 16; z++) {
					UndergroundRivers.Spot spot = UndergroundRivers.spot(river, candidates, x, z);
					if (spot == null || !UndergroundRivers.inChannel(river, spot)) {
						continue;
					}
					int bed = river.bed()[spot.sample()];
					int sea = levels[(x - x0 + 1) * 18 + (z - z0 + 1)];
					if (bed + 1 > sea) {
						planned.put(BlockPos.asLong(x, bed + 1, z), river.water(spot.sample()));
					}
					int lip = river.lip(spot.sample());
					if (lip > 0 && bed + 2 > sea) {
						planned.put(BlockPos.asLong(x, bed + 2, z), lip);
					}
				}
			}
		}
		boolean changed = false;
		List<BlockPos> placed = new java.util.ArrayList<>();
		for (Map.Entry<Long, Integer> cell : planned.entrySet()) {
			pos.set(cell.getKey());
			if (pos.getX() < x0 || pos.getX() > x0 + 15 || pos.getZ() < z0 || pos.getZ() > z0 + 15 || !open(world.getBlockState(pos))) {
				continue;
			}
			world.setBlockState(pos, UndergroundRivers.fluid(cell.getValue()).getBlockState(), net.minecraft.block.Block.NOTIFY_LISTENERS);
			placed.add(pos.toImmutable());
			changed = true;
		}
		// Water beside open cave that gets none of its own spills into it when the chunk loads.
		for (BlockPos cell : placed) {
			for (Direction side : SPILL) {
				BlockPos next = cell.offset(side);
				int sea = Math.abs(next.getX() - x0 - 7.5) < 9 && Math.abs(next.getZ() - z0 - 7.5) < 9
						? levels[(next.getX() - x0 + 1) * 18 + (next.getZ() - z0 + 1)] : WaterTable.DRY;
				if (open(world.getBlockState(next)) && !planned.containsKey(next.asLong()) && next.getY() > sea) {
					FluidState fluid = world.getBlockState(cell).getFluidState();
					world.scheduleFluidTick(cell, fluid.getFluid(), 1);
					break;
				}
			}
		}
		// A fed river's shaft: open the bed of the river above and let it pour down.
		for (UndergroundRivers.River river : rivers) {
			for (int x = x0; x < x0 + 16; x++) {
				for (int z = z0; z < z0 + 16; z++) {
					if (!UndergroundRivers.inShaft(river, x, z)) {
						continue;
					}
					int y = river.bed()[0] + 1;
					while (y < world.getTopY() - 1 && (open(world.getBlockState(pos.set(x, y, z))) || world.getBlockState(pos).getFluidState().isIn(FluidTags.WATER))) {
						y++;
					}
					if (y >= world.getTopY() - 2 || y >= context.getGenerator().getSeaLevel()) {
						continue;
					}
					BlockPos above = new BlockPos(x, y + 1, z);
					if (world.getBlockState(above).getFluidState().isIn(FluidTags.WATER) && world.getBlockState(pos.set(x, y, z)).getFluidState().isEmpty()) {
						world.setBlockState(pos, Blocks.CAVE_AIR.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS);
						world.scheduleFluidTick(above, world.getBlockState(above).getFluidState().getFluid(), 1);
						changed = true;
					}
				}
			}
		}
		return changed;
	}
}
