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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * The weeper: a grey creeper with one great eye. It walks, hisses and blows up as a creeper does (same fuse, same
 * blast, charged by lightning, gunpowder when killed), but while any player is looking at it it can't move at all and
 * its fuse goes back to the start: it has to begin hissing over once nobody is watching.
 *
 * "Looking at it" means looking right at its eye ({@link #eyePoint}, the middle of the great eye on the front of its
 * head): the player's line of sight passes within {@link #EYE_RADIUS} blocks of it (a little more far off, an aiming
 * allowance of {@link #AIM_SLACK} blocks a block of distance), and at most as far off as an enderman's stare check allows;
 * the eye faces the player (not the back of its head), no further than {@link #VIEW_RANGE} blocks, with nothing solid in
 * between. Looking at its body, or a little to one side of the eye, doesn't count. Spectators don't count.
 */
public class WeeperEntity extends CreeperEntity {
	public static final double VIEW_RANGE = 64.0;
	/** About the great eye's own half-width (6 pixels across on an 8-pixel head) for a creeper-sized weeper, in blocks. */
	public static final double EYE_RADIUS = 0.25;
	/** How much further off the eye a look may pass per block of distance (keeps a far weeper possible to hold). */
	public static final double AIM_SLACK = 0.01;
	/** A creeper's height: the model's sizes below are for it, scaled for large or small weepers. */
	private static final double BASE_HEIGHT = 1.7;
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

	/**
	 * The middle of the great eye, in the world: on the front of the head (the creeper model's head turns on a pivot
	 * 18 pixels up; the eye's middle is 4 pixels above that and the face 4 pixels in front), turned with the head.
	 */
	public static Vec3d eyePoint(LivingEntity mob) {
		double scale = mob.getHeight() / BASE_HEIGHT;
		Vec3d offset = new Vec3d(0.0, 4.0 / 16.0, 4.0 / 16.0).rotateX(-mob.getPitch() * MathHelper.RADIANS_PER_DEGREE)
				.rotateY(-mob.getHeadYaw() * MathHelper.RADIANS_PER_DEGREE);
		return mob.getPos().add(0.0, 18.0 / 16.0 * scale, 0.0).add(offset.multiply(scale));
	}

	public static boolean isWatchedBy(LivingEntity mob, PlayerEntity player) {
		if (player.isSpectator() || !player.isAlive() || player.squaredDistanceTo(mob) > VIEW_RANGE * VIEW_RANGE) {
			return false;
		}
		Vec3d eye = player.getEyePos();
		Vec3d facing = player.getRotationVec(1.0F);
		Vec3d point = eyePoint(mob);
		Vec3d to = point.subtract(eye);
		double distance = to.length();
		if (distance < 1.0E-4) {
			return true;
		}
		// The eye faces the player: its face turned towards them, not the back of its head.
		Vec3d face = Vec3d.fromPolar(mob.getPitch(), mob.getHeadYaw());
		if (face.dotProduct(to) >= 0.0) {
			return false;
		}
		double along = facing.dotProduct(to);
		if (along <= 0.0) {
			return false;
		}
		// How far the player's line of sight passes from the eye, and the enderman's limit on the angle.
		double miss = facing.crossProduct(to).length();
		double scale = mob.getHeight() / BASE_HEIGHT;
		if (miss > EYE_RADIUS * scale + AIM_SLACK * distance || along / distance < 1.0 - 0.025 / distance) {
			return false;
		}
		return mob.getWorld().raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mob))
				.getType() == HitResult.Type.MISS;
	}
}
