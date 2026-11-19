package com.eternalreturn.mobs;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.mobs.entity.UnicornSquidEntity;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * Unicorn squids' rainbow ink and their spawning. Ordinary mob spawning never picks a spot high in open air, so
 * they have a spawner of their own, as phantoms do: every 10 seconds, for each player in the overworld, a chance
 * (mobs.unicornSquidChance, 1 in 60, about once every 10 minutes; times mobs.unicornSquidRainMultiplier, 1.5, while
 * it rains) that 2 to 4 of them turn up 24 to 64 blocks away across, between y 200 and 260 (and at least 16 blocks
 * above the ground or any floating island there), in open air, unless 8 or more are already about. Every world's
 * overworld, day or night; no biome's spawn list changes, so world generation doesn't either.
 */
public final class UnicornSquids {
	public static final SimpleParticleType RAINBOW_INK = Registry.register(Registries.PARTICLE_TYPE, EternalReturn.id("rainbow_ink"),
			FabricParticleTypes.simple());
	public static final int CHECK_TICKS = 200;
	public static final int MIN_Y = 200;
	public static final int MAX_Y = 260;
	public static final int MAX_NEARBY = 8;

	private UnicornSquids() {
	}

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(world -> {
			if (world.getTime() % CHECK_TICKS != 0 || world.getRegistryKey() != World.OVERWORLD
					|| !world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) {
				return;
			}
			EternalReturnConfig.MobTweaks config = EternalReturnConfig.get().mobs;
			double chance = config.unicornSquidChance * (world.isRaining() ? config.unicornSquidRainMultiplier : 1.0);
			for (ServerPlayerEntity player : world.getPlayers()) {
				if (!player.isSpectator() && world.random.nextDouble() < chance) {
					trySpawn(world, player, world.random);
				}
			}
		});
	}

	/** A group of 2 to 4 high in the sky near the player, if there's room and not too many are about already. */
	public static List<UnicornSquidEntity> trySpawn(ServerWorld world, PlayerEntity player, Random random) {
		List<UnicornSquidEntity> spawned = new ArrayList<>();
		Box around = new Box(player.getX() - 128, world.getBottomY(), player.getZ() - 128, player.getX() + 128, world.getTopY(), player.getZ() + 128);
		if (world.getEntitiesByClass(UnicornSquidEntity.class, around, squid -> true).size() >= MAX_NEARBY) {
			return spawned;
		}
		for (int attempt = 0; attempt < 10 && spawned.isEmpty(); attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = 24.0 + random.nextDouble() * 40.0;
			BlockPos centre = skySpot(world, MathHelper.floor(player.getX() + Math.cos(angle) * distance),
					MathHelper.floor(player.getZ() + Math.sin(angle) * distance), random);
			if (centre == null) {
				continue;
			}
			int count = 2 + random.nextInt(3);
			for (int i = 0; i < count; i++) {
				BlockPos at = i == 0 ? centre : centre.add(random.nextInt(7) - 3, random.nextInt(5) - 2, random.nextInt(7) - 3);
				UnicornSquidEntity squid = spawnAt(world, at, SpawnReason.NATURAL);
				if (squid != null) {
					spawned.add(squid);
				}
			}
		}
		return spawned;
	}

	/** A spot in open air at this column, MIN_Y to MAX_Y and 16 or more above whatever is below, in a ticking chunk. */
	static BlockPos skySpot(ServerWorld world, int x, int z, Random random) {
		BlockPos probe = new BlockPos(x, MIN_Y, z);
		if (!world.shouldTickEntity(probe)) {
			return null;
		}
		int low = Math.max(MIN_Y, world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) + 16);
		int high = Math.min(MAX_Y, world.getTopY() - 12);
		if (low > high) {
			return null;
		}
		BlockPos pos = new BlockPos(x, low + random.nextInt(high - low + 1), z);
		return world.isSpaceEmpty(new Box(pos).expand(2.0)) ? pos : null;
	}

	/** One unicorn squid at this spot (its centre), if it fits there. */
	public static UnicornSquidEntity spawnAt(ServerWorld world, BlockPos at, SpawnReason reason) {
		UnicornSquidEntity squid = NewMobs.UNICORN_SQUID.create(world);
		if (squid == null) {
			return null;
		}
		squid.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, world.random.nextFloat() * 360.0F, 0.0F);
		if (!world.isSpaceEmpty(squid, squid.getBoundingBox())) {
			return null;
		}
		squid.initialize(world, world.getLocalDifficulty(at), reason, null);
		world.spawnEntity(squid);
		return squid;
	}
}
