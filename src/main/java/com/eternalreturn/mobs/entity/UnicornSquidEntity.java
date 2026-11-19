package com.eternalreturn.mobs.entity;

import com.eternalreturn.mobs.UnicornSquids;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.passive.SquidEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * The unicorn squid: a squid with a horn that swims through the air as squids swim through water (the same pulsing
 * thrusts, drift, tilt and roll), keeping well clear of the ground and of anything solid ahead. Passive: hurt, it
 * squirts a cloud of rainbow ink and darts away from its attacker. It never sinks or falls, needs no water to
 * breathe and takes no fall damage. It despawns as a squid does (at once beyond 128 blocks of every player, now and
 * then beyond 32), but by horizontal distance, since it lives far above the players who see it. Drops one random dye
 * (loot table entities/unicorn_squid). Spawned high in the overworld's sky by UnicornSquids.
 */
public class UnicornSquidEntity extends SquidEntity {
	/** Blocks of air kept between it and the ground (or the sea) below. */
	public static final int GROUND_CLEARANCE = 12;
	private static final int IMMEDIATE_DESPAWN = 128;
	private static final int DESPAWN_START = 32;

	public UnicornSquidEntity(EntityType<? extends SquidEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(0, new SkySwimGoal(this));
	}

	/** Air counts as water: SquidEntity swims in it (and WaterCreatureEntity never runs out of breath). */
	@Override
	public boolean isInsideWaterOrBubbleColumn() {
		return true;
	}

	@Override
	public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
		return false;
	}

	@Override
	public ParticleEffect getInkParticle() {
		return UnicornSquids.RAINBOW_INK;
	}

	@Override
	public void checkDespawn() {
		if (this.getWorld().getDifficulty() == Difficulty.PEACEFUL && this.isDisallowedInPeaceful()) {
			this.discard();
			return;
		}
		if (this.isPersistent() || this.cannotDespawn()) {
			this.despawnCounter = 0;
			return;
		}
		double nearest = Double.MAX_VALUE;
		for (PlayerEntity player : this.getWorld().getPlayers()) {
			if (!player.isSpectator()) {
				double dx = player.getX() - this.getX();
				double dz = player.getZ() - this.getZ();
				nearest = Math.min(nearest, dx * dx + dz * dz);
			}
		}
		if (nearest == Double.MAX_VALUE) {
			return;
		}
		if (nearest > IMMEDIATE_DESPAWN * IMMEDIATE_DESPAWN) {
			this.discard();
		} else if (this.despawnCounter > 600 && this.random.nextInt(800) == 0 && nearest > DESPAWN_START * DESPAWN_START) {
			this.discard();
		} else if (nearest < DESPAWN_START * DESPAWN_START) {
			this.despawnCounter = 0;
		}
	}

	/** Air (or water) ahead for the next second or so of swimming along this vector. */
	boolean clearAhead(double vx, double vy, double vz) {
		Box box = this.getBoundingBox().expand(0.5);
		for (int step = 4; step <= 20; step += 4) {
			if (!this.getWorld().isSpaceEmpty(this, box.offset(vx * step, vy * step, vz * step))) {
				return false;
			}
		}
		return true;
	}

	/** Height above the ground (or water) under it. */
	int heightAboveGround() {
		return MathHelper.floor(this.getY()) - this.getWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ());
	}

	/**
	 * Picks a new swimming direction now and then (as SquidEntity's own goal does in water), rising when near the ground
	 * and sinking when near the top of the world, and turns before swimming into anything; hurt, it swims straight away
	 * from its attacker instead.
	 */
	static class SkySwimGoal extends Goal {
		private final UnicornSquidEntity squid;
		private float x;
		private float y;
		private float z;

		SkySwimGoal(UnicornSquidEntity squid) {
			this.squid = squid;
		}

		@Override
		public boolean canStart() {
			return true;
		}

		@Override
		public boolean shouldRunEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity attacker = this.squid.getAttacker();
			if (attacker != null && this.squid.squaredDistanceTo(attacker) < 100.0 && this.flee(attacker)) {
				return;
			}
			boolean none = this.x == 0.0F && this.y == 0.0F && this.z == 0.0F;
			if (none || this.squid.getRandom().nextInt(50) == 0 || !this.squid.clearAhead(this.x, this.y, this.z)) {
				this.pick();
			}
			this.squid.setSwimmingVector(this.x, this.y, this.z);
		}

		private void pick() {
			var random = this.squid.getRandom();
			int above = this.squid.heightAboveGround();
			int belowTop = this.squid.getWorld().getTopY() - MathHelper.floor(this.squid.getY());
			for (int attempt = 0; attempt < 8; attempt++) {
				float angle = random.nextFloat() * MathHelper.TAU;
				float vy = -0.1F + random.nextFloat() * 0.2F;
				if (above < GROUND_CLEARANCE) {
					vy = 0.05F + random.nextFloat() * 0.05F;
				} else if (belowTop < 10) {
					vy = -0.1F + random.nextFloat() * 0.05F;
				}
				float vx = MathHelper.cos(angle) * 0.2F;
				float vz = MathHelper.sin(angle) * 0.2F;
				this.x = vx;
				this.y = vy;
				this.z = vz;
				if (this.squid.clearAhead(vx, vy, vz)) {
					return;
				}
			}
			// Hemmed in: straight up if it can, else hang still.
			if (this.squid.clearAhead(0.0, 0.1, 0.0)) {
				this.x = 0.0F;
				this.y = 0.1F;
				this.z = 0.0F;
			} else {
				this.x = 0.0F;
				this.y = 0.0F;
				this.z = 0.0F;
			}
		}

		/** A dart away from the attacker (level, or upward when near the ground), as fast as a fleeing squid. */
		private boolean flee(LivingEntity attacker) {
			Vec3d away = this.squid.getPos().subtract(attacker.getPos());
			if (this.squid.heightAboveGround() < GROUND_CLEARANCE) {
				away = new Vec3d(away.x, Math.abs(away.y) + 1.0, away.z);
			}
			if (away.lengthSquared() < 1.0E-4) {
				return false;
			}
			Vec3d v = away.normalize().multiply(0.45);
			if (!this.squid.clearAhead(v.x, v.y, v.z)) {
				return false;
			}
			this.x = (float) v.x;
			this.y = (float) v.y;
			this.z = (float) v.z;
			this.squid.setSwimmingVector(this.x, this.y, this.z);
			return true;
		}
	}
}
