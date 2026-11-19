package com.eternalreturn.mobs;

import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.worldgen.caves.CaveWorlds;
import com.eternalreturn.worldgen.terrain.FloatingIslands;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;

/**
 * Valkyries and Angels come with the floating islands of Eternal Return worlds: as the chunk holding an island's middle
 * is decorated (after its trees), a few of each are put down on the island's top in that chunk (more on a big
 * island) and stay (they don't despawn). Nowhere else do they appear on their own. Called after a chunk's features
 * (ChunkGeneratorExtraMixin); does nothing outside Eternal Return worlds' overworld.
 */
public final class IslandMobs {
	private IslandMobs() {
	}

	public static void chunk(ChunkGenerator generator, StructureWorldAccess world, Chunk chunk) {
		if (!(generator instanceof NoiseChunkGenerator noise) || !CaveWorlds.usesEternalReturnSettings(noise)
				|| world.toServerWorld().getRegistryKey() != World.OVERWORLD || !EternalReturnConfig.get().worldgen.floatingIslands) {
			return;
		}
		ChunkPos pos = chunk.getPos();
		var noiseConfig = world.toServerWorld().getChunkManager().getNoiseConfig();
		for (FloatingIslands.Island island : FloatingIslands.near(noiseConfig, pos)) {
			if (island.x() < pos.getStartX() || island.x() > pos.getEndX() || island.z() < pos.getStartZ() || island.z() > pos.getEndZ()) {
				continue;
			}
			ChunkRandom random = new ChunkRandom(new CheckedRandom(island.seed() ^ 0x5A17E5L));
			int valkyries = 1 + random.nextInt(2) + island.radius() / 50;
			int angels = 1 + (island.radius() >= 30 ? random.nextInt(2) : 0);
			for (int i = 0; i < valkyries; i++) {
				put(world, SevenMobs.VALKYRIE, pos, island, random, 2);
			}
			for (int i = 0; i < angels; i++) {
				put(world, SevenMobs.ANGEL, pos, island, random, 1);
			}
		}
	}

	/**
	 * On the island's top near its middle (within its half-width, in this chunk), on the ground or on a tree's crown,
	 * lift blocks up in the air. The highest ground in the column at least FloatingIslands.LOWEST_BOTTOM up is the island.
	 */
	private static void put(StructureWorldAccess world, EntityType<? extends MobEntity> type, ChunkPos chunk, FloatingIslands.Island island, ChunkRandom random,
			int lift) {
		int spread = Math.max(1, island.minor() / 2);
		for (int attempt = 0; attempt < 24; attempt++) {
			int x = Math.clamp(island.x() + random.nextInt(2 * spread + 1) - spread, chunk.getStartX(), chunk.getEndX());
			int z = Math.clamp(island.z() + random.nextInt(2 * spread + 1) - spread, chunk.getStartZ(), chunk.getEndZ());
			for (int y = FloatingIslands.MAX_TOP + 40; y >= FloatingIslands.LOWEST_BOTTOM; y--) {
				BlockPos ground = new BlockPos(x, y, z);
				BlockState state = world.getBlockState(ground);
				if (state.isAir() || state.isReplaceable() && state.getFluidState().isEmpty()) {
					continue;
				}
				boolean crown = state.isIn(BlockTags.LEAVES) || state.isIn(BlockTags.LOGS);
				if (!crown && !state.isSolidBlock(world, ground) || !world.isAir(ground.up(lift)) || !world.isAir(ground.up(lift + 1))) {
					break;
				}
				BlockPos at = ground.up(lift);
				MobEntity mob = type.create(world.toServerWorld());
				if (mob == null) {
					return;
				}
				mob.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
				mob.initialize(world, world.getLocalDifficulty(at), SpawnReason.STRUCTURE, null);
				mob.setPersistent();
				world.spawnEntityAndPassengers(mob);
				return;
			}
		}
	}
}
