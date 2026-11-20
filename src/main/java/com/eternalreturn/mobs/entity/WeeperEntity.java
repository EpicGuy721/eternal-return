package com.eternalreturn.mobs.entity;

import com.eternalreturn.mixin.mobs.CreeperEntityAccessor;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * The weeper: a grey creeper with one great eye. It walks, hisses and blows up as a creeper does (same fuse, same
 * blast, charged by lightning, gunpowder when killed), but while any player is looking at it it can't move at all and
 * its fuse goes back to the start: it has to begin hissing over once nobody is watching.
 *
 * "Looking at it": the weeper's eyes or the middle of its body lie within {@link #VIEW_HALF_ANGLE} degrees of where the
 * player is facing, no further than {@link #VIEW_RANGE} blocks, with nothing solid in between (an enderman's stare check
 * turned round, with a wider cone: being anywhere near the middle of the player's view is enough, not only being stared
 * in the face). Spectators don't count.
 */
public class WeeperEntity extends CreeperEntity {
	/** Half the width of the cone a player watches, in degrees: most of the screen at the default field of view. */
	public static final double VIEW_HALF_ANGLE = 45.0;
	public static final double VIEW_RANGE = 64.0;
	private static final double VIEW_COS = Math.cos(Math.toRadians(VIEW_HALF_ANGLE));
	/** Sent to clients so their swelling animation stops and resets with the server's fuse. */
	private static final TrackedData<Boolean> WATCHED = DataTracker.registerData(WeeperEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

	public WeeperEntity(EntityType<? extends CreeperEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(WATCHED, false);
	}

	public boolean isWatched() {
		return this.dataTracker.get(WATCHED);
	}

	@Override
	public void tick() {
		if (!this.getWorld().isClient) {
			this.dataTracker.set(WATCHED, this.isAlive() && isWatchedByAnyone(this));
		}
		boolean watched = this.isWatched();
		if (watched) {
			resetFuse();
		}
		super.tick();
		if (watched) {
			resetFuse();
		}
	}

	private void resetFuse() {
		CreeperEntityAccessor fuse = (CreeperEntityAccessor) this;
		fuse.eternalreturn$setCurrentFuseTime(0);
		fuse.eternalreturn$setLastFuseTime(0);
	}

	/** Watched, the fuse doesn't count up (and the hiss isn't started), even if it was lit with flint and steel. */
	@Override
	public int getFuseSpeed() {
		return this.isWatched() ? -1 : super.getFuseSpeed();
	}

	/** Watched, it thinks and moves not at all: no walking, no turning, no lighting its fuse. */
	@Override
	protected boolean isImmobile() {
		return super.isImmobile() || this.isWatched();
	}

	/** Whether any player (not a spectator) in the weeper's world is looking at it. */
	public static boolean isWatchedByAnyone(LivingEntity mob) {
		for (PlayerEntity player : mob.getWorld().getPlayers()) {
			if (isWatchedBy(mob, player)) {
				return true;
			}
		}
		return false;
	}

	public static boolean isWatchedBy(LivingEntity mob, PlayerEntity player) {
		if (player.isSpectator() || !player.isAlive() || player.squaredDistanceTo(mob) > VIEW_RANGE * VIEW_RANGE) {
			return false;
		}
		Vec3d eye = player.getEyePos();
		Vec3d facing = player.getRotationVec(1.0F);
		return sees(mob, eye, facing, mob.getEyePos()) || sees(mob, eye, facing, mob.getBoundingBox().getCenter());
	}

	private static boolean sees(LivingEntity mob, Vec3d eye, Vec3d facing, Vec3d point) {
		Vec3d to = point.subtract(eye);
		double distance = to.length();
		if (distance < 1.0E-4) {
			return true;
		}
		if (facing.dotProduct(to) / distance < VIEW_COS) {
			return false;
		}
		return mob.getWorld().raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mob))
				.getType() == HitResult.Type.MISS;
	}

}
