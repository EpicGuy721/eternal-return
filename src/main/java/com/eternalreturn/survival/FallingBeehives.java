package com.eternalreturn.survival;

import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.mixin.survival.BeehiveBlockEntityInvoker;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BeehiveBlock;
import net.minecraft.block.entity.BeehiveBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.passive.BeeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldEvents;

/**
 * Beehives and bee nests hang on to whatever is next to them, on any side (survival.beehivesFall). With nothing left
 * beside, above or below (only air, water and plants and other blocks you could build into), one falls like sand and
 * breaks where it lands, as if mined without Silk Touch: a beehive drops itself, a bee nest nothing, the honey is lost,
 * and its bees come out angry at the nearest player (BeehiveFallMixin, and FallingBeehiveLandingMixin for the landing).
 * Generated nests never fall on their own: only a change next to one (a log cut, leaves decaying) checks it.
 */
public final class FallingBeehives {
	private static final int DELAY = 2;
	/** How far off the nearest player may be for the bees to go after them. */
	private static final double ANGER_RANGE = 16.0;

	private FallingBeehives() {
	}

	/** Schedules the fall if this is a hive with nothing next to it; returns whether it did. */
	public static boolean scheduleIfLoose(BlockState state, WorldAccess world, BlockPos pos) {
		if (!(state.getBlock() instanceof BeehiveBlock) || world.isClient() || !EternalReturnConfig.get().survival.beehivesFall || attached(world, pos)) {
			return false;
		}
		world.scheduleBlockTick(pos, state.getBlock(), DELAY);
		return true;
	}

	/** Whether any of the six neighbours is a block it can hang on to. */
	public static boolean attached(WorldAccess world, BlockPos pos) {
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (Direction direction : Direction.values()) {
			BlockState neighbour = world.getBlockState(at.set(pos, direction));
			if (!neighbour.isAir() && !neighbour.isReplaceable()) {
				return true;
			}
		}
		return false;
	}

	/** The scheduled tick: still loose, so it falls, carrying its bees. */
	public static void fall(BlockState state, ServerWorld world, BlockPos pos) {
		if (!(state.getBlock() instanceof BeehiveBlock) || !EternalReturnConfig.get().survival.beehivesFall || attached(world, pos)) {
			return;
		}
		BlockEntity hive = world.getBlockEntity(pos);
		NbtCompound data = hive == null ? null : hive.createNbtWithIdentifyingData(world.getRegistryManager());
		FallingBlockEntity falling = FallingBlockEntity.spawnFromBlock(world, pos, state);
		falling.blockEntityData = data;
		falling.setDestroyedOnLanding();
	}

	/** Landed: breaks as if mined without Silk Touch, and lets its bees out angry. */
	public static void land(FallingBlockEntity falling, BlockPos pos) {
		World world = falling.getWorld();
		BlockState state = falling.getBlockState();
		if (!(world instanceof ServerWorld server) || !(state.getBlock() instanceof BeehiveBlock)) {
			return;
		}
		BeehiveBlockEntity hive = new BeehiveBlockEntity(pos, state);
		if (falling.blockEntityData != null) {
			hive.read(falling.blockEntityData, world.getRegistryManager());
		}
		hive.setWorld(world);
		world.syncWorldEvent(WorldEvents.BLOCK_BROKEN, pos, Block.getRawIdFromState(state));
		Block.dropStacks(state, server, pos, hive, null, ItemStack.EMPTY);
		PlayerEntity nearest = world.getClosestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ANGER_RANGE, entity -> !entity.isSpectator()
				&& !(entity instanceof PlayerEntity player && player.isCreative()));
		for (Entity released : ((BeehiveBlockEntityInvoker) hive).eternalreturn$releaseBees(state, BeehiveBlockEntity.BeeState.EMERGENCY)) {
			if (nearest != null && released instanceof BeeEntity bee) {
				bee.setTarget(nearest);
			}
		}
	}
}
