package com.eternalreturn.mobs.entity;

import com.eternalreturn.mobs.Eyeballs;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Flutterer;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.control.FlightMoveControl;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.pathing.BirdNavigation;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.EnumSet;

/**
 * The eyeball: a floating eye trailing a tail of veins, a hostile of the dark (night on the surface and caves, alone).
 * It drifts about a few blocks above the ground, bobbing, and never walks. A player it can see within LASER_RANGE
 * blocks gets a beam from its iris: it locks on, the iris glows as it charges for CHARGE ticks, then the beam hits
 * (its attack damage, 4, scaled by difficulty: 3 on Easy, 6 on Hard; armour and shields help). Hiding behind a block
 * breaks the beam. It keeps 4 to 10 blocks off, holding still while it charges. It burns in sunlight like a zombie.
 * 12 health; drops nothing but experience. On death it drops, spins, squashes and pops in a burst of red.
 */
public class EyeballEntity extends HostileEntity implements Flutterer {
	/** Blocks within which it lasers a target it can see. */
	public static final double LASER_RANGE = 16.0;
	/** Ticks from the beam locking on to it hitting. */
	public static final int CHARGE = 40;
	/** Ticks of rest after a hit before the next lock-on. */
	public static final int COOLDOWN = 40;
	/** How long the death animation runs before it pops (LivingEntity removes a dead mob at 20). */
	public static final int DEATH_TICKS = 20;
	private static final TrackedData<Integer> BEAM_TARGET = DataTracker.registerData(EyeballEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private LivingEntity cachedBeamTarget;
	/** Client side: how long the beam has been charging, for its colour and the iris's glow. */
	private int beamTicks;

	public EyeballEntity(EntityType<? extends EyeballEntity> type, World world) {
		super(type, world);
		this.experiencePoints = 5;
		this.moveControl = new FlightMoveControl(this, 20, true);
		this.setNoGravity(true);
		this.setPathfindingPenalty(PathNodeType.DANGER_FIRE, -1.0F);
		this.setPathfindingPenalty(PathNodeType.DAMAGE_FIRE, -1.0F);
		this.setPathfindingPenalty(PathNodeType.WATER, -1.0F);
		this.setPathfindingPenalty(PathNodeType.LAVA, -1.0F);
	}

	public static DefaultAttributeContainer.Builder createEyeballAttributes() {
		return HostileEntity.createHostileAttributes()
				.add(EntityAttributes.GENERIC_MAX_HEALTH, 12.0)
				.add(EntityAttributes.GENERIC_FLYING_SPEED, 0.5)
				.add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0)
				.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.0);
	}

	@Override
	protected EntityNavigation createNavigation(World world) {
		BirdNavigation navigation = new BirdNavigation(this, world);
		navigation.setCanPathThroughDoors(false);
		navigation.setCanSwim(true);
		navigation.setCanEnterOpenDoors(true);
		return navigation;
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(2, new LaserGoal(this));
		this.goalSelector.add(6, new FloatAroundGoal(this));
		this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
		this.goalSelector.add(8, new LookAroundGoal(this));
		this.targetSelector.add(1, new RevengeGoal(this));
		this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(BEAM_TARGET, 0);
	}

	/** Whether it can laser this target now: in sight and in range. */
	public boolean lasers(LivingEntity target) {
		return this.squaredDistanceTo(target) <= LASER_RANGE * LASER_RANGE && this.canSee(target);
	}

	public boolean hasBeamTarget() {
		return this.dataTracker.get(BEAM_TARGET) != 0;
	}

	void setBeamTarget(int entityId) {
		this.dataTracker.set(BEAM_TARGET, entityId);
	}

	public LivingEntity getBeamTarget() {
		if (!this.hasBeamTarget()) {
			return null;
		}
		if (!this.getWorld().isClient) {
			return this.getTarget();
		}
		if (this.cachedBeamTarget == null && this.getWorld().getEntityById(this.dataTracker.get(BEAM_TARGET)) instanceof LivingEntity living) {
			this.cachedBeamTarget = living;
		}
		return this.cachedBeamTarget;
	}

	/** 0 when the beam locks on, 1 when it hits. */
	public float getBeamProgress(float tickDelta) {
		return Math.min(1.0F, (this.beamTicks + tickDelta) / CHARGE);
	}

	public int getBeamTicks() {
		return this.beamTicks;
	}

	@Override
	public void onTrackedDataSet(TrackedData<?> data) {
		super.onTrackedDataSet(data);
		if (BEAM_TARGET.equals(data)) {
			this.beamTicks = 0;
			this.cachedBeamTarget = null;
		}
	}

	/** The beam's hit: armour and shields count, the death message names the eyeball. */
	public DamageSource laserSource() {
		return new DamageSource(this.getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(Eyeballs.LASER), this);
	}

	@Override
	public void tickMovement() {
		if (this.getWorld().isClient && this.hasBeamTarget() && this.beamTicks < CHARGE) {
			this.beamTicks++;
		}
		// It floats while it lives, whatever a summon command's data says.
		if (this.isAlive() && !this.hasNoGravity()) {
			this.setNoGravity(true);
		}
		if (this.isAlive() && this.isAffectedByDaylight()) {
			this.setOnFireFor(8.0F);
		}
		// A gentle bob while it hangs in the air with nowhere to go.
		if (!this.getWorld().isClient && this.isAlive() && !this.isOnGround() && this.getNavigation().isIdle()) {
			this.addVelocity(0.0, MathHelper.sin(this.age * 0.08F) * 0.0015, 0.0);
		}
		super.tickMovement();
	}

	@Override
	public boolean isInAir() {
		return !this.isOnGround();
	}

	@Override
	public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
		return false;
	}

	@Override
	protected void fall(double heightDifference, boolean onGround, BlockState state, BlockPos landedPosition) {
	}

	/** Its float gives out: it drops as it dies. */
	@Override
	public void onDeath(DamageSource damageSource) {
		super.onDeath(damageSource);
		this.setNoGravity(false);
		this.setBeamTarget(0);
	}

	/** At the end of the death animation it pops: a burst of red and white, and a wet squish. */
	@Override
	protected void updatePostDeath() {
		super.updatePostDeath();
		if (this.deathTime == DEATH_TICKS && this.getWorld() instanceof ServerWorld world) {
			Vec3d at = this.getBoundingBox().getCenter();
			world.spawnParticles(new DustParticleEffect(new Vector3f(0.62F, 0.08F, 0.08F), 1.2F), at.x, at.y, at.z, 24, 0.25, 0.25, 0.25, 0.0);
			world.spawnParticles(new DustParticleEffect(new Vector3f(0.92F, 0.9F, 0.88F), 1.0F), at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.0);
			world.playSound(null, at.x, at.y, at.z, Eyeballs.POP, this.getSoundCategory(), 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Eyeballs.AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Eyeballs.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Eyeballs.DEATH;
	}

	/** Lasers what it can see in range and keeps its distance: 4 to 10 blocks off, a little above, still while it charges. */
	static class LaserGoal extends Goal {
		private final EyeballEntity eyeball;
		private int beamTicks;
		private int repath;

		LaserGoal(EyeballEntity eyeball) {
			this.eyeball = eyeball;
			this.setControls(EnumSet.of(Goal.Control.MOVE, Goal.Control.LOOK));
		}

		@Override
		public boolean canStart() {
			LivingEntity target = this.eyeball.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public void start() {
			this.beamTicks = -20;
			this.repath = 0;
		}

		@Override
		public void stop() {
			this.eyeball.setBeamTarget(0);
			this.eyeball.getNavigation().stop();
		}

		@Override
		public boolean shouldRunEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity target = this.eyeball.getTarget();
			if (target == null) {
				return;
			}
			this.eyeball.getLookControl().lookAt(target, 30.0F, 30.0F);
			boolean inSight = this.eyeball.lasers(target);
			this.move(target, inSight);
			if (inSight) {
				this.beamTicks++;
				if (this.beamTicks == 0) {
					this.eyeball.setBeamTarget(target.getId());
					this.eyeball.playSound(Eyeballs.CHARGE, 1.0F, 1.0F);
				} else if (this.beamTicks >= CHARGE) {
					target.damage(this.eyeball.laserSource(), (float) this.eyeball.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE));
					this.eyeball.playSound(Eyeballs.LASER_SOUND, 1.0F, 1.0F);
					this.eyeball.setBeamTarget(0);
					this.beamTicks = -COOLDOWN;
				}
			} else {
				// Out of range, or hidden: a charging beam breaks; a rest carries on.
				if (this.beamTicks >= 0) {
					this.eyeball.setBeamTarget(0);
					this.beamTicks = -10;
				} else if (this.beamTicks < -1) {
					this.beamTicks++;
				}
			}
		}

		private void move(LivingEntity target, boolean inSight) {
			EntityNavigation navigation = this.eyeball.getNavigation();
			if (this.beamTicks >= 0 && inSight) {
				// Charging: hold still, the beam steady.
				navigation.stop();
				return;
			}
			if (--this.repath > 0) {
				return;
			}
			Random random = this.eyeball.getRandom();
			this.repath = 10 + random.nextInt(10);
			double distance = this.eyeball.squaredDistanceTo(target);
			double above = target.getEyeY() + 1.0 + random.nextDouble() * 2.0;
			if (!inSight || distance > 10.0 * 10.0) {
				navigation.startMovingTo(target.getX(), above, target.getZ(), 1.0);
			} else if (distance < 4.0 * 4.0) {
				Vec3d away = this.eyeball.getPos().subtract(target.getPos()).multiply(1.0, 0.0, 1.0).normalize().multiply(5.0);
				navigation.startMovingTo(this.eyeball.getX() + away.x, above, this.eyeball.getZ() + away.z, 1.2);
			} else if (random.nextInt(3) == 0) {
				// Drift sideways a little between shots.
				double angle = random.nextDouble() * Math.PI * 2.0;
				navigation.startMovingTo(this.eyeball.getX() + Math.cos(angle) * 3.0, above, this.eyeball.getZ() + Math.sin(angle) * 3.0, 0.8);
			}
		}
	}

	/** With nothing to hunt it drifts to a spot of open air within 6 blocks, 1 to 4 blocks above the ground. */
	static class FloatAroundGoal extends Goal {
		private final EyeballEntity eyeball;

		FloatAroundGoal(EyeballEntity eyeball) {
			this.eyeball = eyeball;
			this.setControls(EnumSet.of(Goal.Control.MOVE));
		}

		@Override
		public boolean canStart() {
			// Soon off the ground (on it or within half a block), now and then once it hangs in the air.
			boolean low = !this.eyeball.getWorld().isSpaceEmpty(this.eyeball, this.eyeball.getBoundingBox().offset(0.0, -0.5, 0.0));
			return this.eyeball.getNavigation().isIdle() && this.eyeball.getRandom().nextInt(low ? 2 : 30) == 0;
		}

		@Override
		public boolean shouldContinue() {
			return !this.eyeball.getNavigation().isIdle();
		}

		@Override
		public void start() {
			World world = this.eyeball.getWorld();
			Random random = this.eyeball.getRandom();
			BlockPos from = this.eyeball.getBlockPos();
			for (int i = 0; i < 10; i++) {
				BlockPos spot = from.add(random.nextInt(13) - 6, random.nextInt(6) - 2, random.nextInt(13) - 6);
				if (!world.isAir(spot) || !world.isAir(spot.up())) {
					continue;
				}
				int height = 1;
				while (height <= 5 && world.isAir(spot.down(height))) {
					height++;
				}
				if (height < 2 || height > 4) {
					continue;
				}
				if (this.eyeball.getNavigation().startMovingTo(spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, 1.0)) {
					return;
				}
			}
		}
	}
}
