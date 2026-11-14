package com.eternalreturn.blocks;

import com.eternalreturn.weather.Wind;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * A wind vane or windmill (WindBlocks). On the server it updates the block's redstone signal each second; in a player's
 * game it turns the vane's arrow into the wind (swinging a little, more in a strong wind) and spins the windmill's sails
 * as fast as the wind there blows, for WindBlockRenderer to draw. Nothing is saved: both settle to the wind on loading.
 */
public class WindBlockEntity extends BlockEntity {
	/** The way the vane's arrow points (radians, as the wind's angle), now and last tick. */
	public float yaw;
	public float prevYaw;
	private float yawSpeed;
	/** How far round the sails have turned (radians), now and last tick, and how fast they turn. */
	public float spin;
	public float prevSpin;
	private float spinSpeed;
	/** The wind here (strength as a share of full, times the shelter), looked at every ten ticks. */
	private float wind;
	private boolean settled;

	public WindBlockEntity(BlockPos pos, BlockState state) {
		super(WindBlocks.WIND_BLOCK_ENTITY, pos, state);
	}

	public static void serverTick(World world, BlockPos pos, BlockState state, WindBlockEntity entity) {
		if ((world.getTime() + pos.asLong()) % 20L != 0L || !(state.getBlock() instanceof WindBlocks.WindBlock block)) {
			return;
		}
		int power = block.power(world, pos, state);
		if (power != state.get(WindBlocks.POWER)) {
			world.setBlockState(pos, state.with(WindBlocks.POWER, power), Block.NOTIFY_ALL);
		}
	}

	public static void clientTick(World world, BlockPos pos, BlockState state, WindBlockEntity entity) {
		if (!entity.settled || (world.getTime() + pos.asLong()) % 10L == 0L) {
			entity.wind = Wind.level(world, pos) * Wind.exposure(world, pos);
		}
		entity.prevYaw = entity.yaw;
		entity.prevSpin = entity.spin;
		// The arrow points the way the wind comes from.
		float target = Wind.angle(world) + MathHelper.PI;
		if (!entity.settled) {
			entity.yaw = target;
			entity.prevYaw = target;
			entity.settled = true;
		}
		if (Wind.baseSpeed(world) > 0.001F) {
			float off = MathHelper.wrapDegrees((target - entity.yaw) * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE;
			entity.yawSpeed += off * (0.01F + 0.04F * entity.wind) + (world.random.nextFloat() - 0.5F) * 0.03F * entity.wind;
		}
		entity.yawSpeed *= 0.85F;
		entity.yaw += entity.yawSpeed;
		entity.spinSpeed += (entity.wind * 0.35F - entity.spinSpeed) * 0.03F;
		entity.spin += entity.spinSpeed;
		if (entity.spin > MathHelper.TAU * 64.0F) {
			entity.spin -= MathHelper.TAU * 64.0F;
			entity.prevSpin -= MathHelper.TAU * 64.0F;
		}
	}
}
