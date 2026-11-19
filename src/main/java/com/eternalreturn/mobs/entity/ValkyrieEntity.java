package com.eternalreturn.mobs.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.control.MoveControl;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldEvents;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * The Valkyrie: a small winged angel in a white robe and a winged helm, holding a mace, that flies as a vex does (but
 * not through walls). Hostile: it climbs to HOVER blocks over a player circling them (ORBIT blocks out, so it is
 * never a still mark for a shot), circles in over their head for HOLD ticks, then drops onto them
 * and swings its mace as it lands, the fall adding a mace's smash damage (counted for at most SMASH_FALL blocks); then
 * it climbs back and goes again. Out of a fight it drifts about the place it first appeared (its floating island).
 * Placed a few at a time on each floating island as it generates (IslandMobs). Drops feathers, a sapphire one time in 10 and its mace one
 * time in 100 (loot table eternalreturn:entities/valkyrie). No fall damage.
 */
public class ValkyrieEntity extends HostileEntity {
	private static final TrackedData<Boolean> DIVING = DataTracker.registerData(ValkyrieEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
	/** Blocks over the player it climbs to before it drops. */
	public static final double HOVER = 6.0;
	/** How far out it circles the player while it climbs and comes round again, in blocks. */
	public static final double ORBIT = 4.0;
	/** How fast it goes round, radians a tick (a lap in about 3 seconds). */
	public static final double ORBIT_SPEED = 0.1;
	/** Ticks it circles in over the player before it drops. */
	public static final int HOLD = 20;
	/** Ticks it climbs back after a drop. */
	public static final int RECOVER = 40;
	/** The fall counted for the mace's smash damage at most, in blocks (4 damage a block, as a mace's first 3). */
	public static final float SMASH_FALL = 3.0F;
	@Nullable
	private BlockPos home;
	private int smashes;

	public ValkyrieEntity(EntityType<? extends HostileEntity> type, World world) {
		super(type, world);
		this.moveControl = new FlyControl(this);
		this.experiencePoints = 10;
		this.setNoGravity(true);
		// Armed from the start (a /summon with data skips initialize); a saved one's hands replace this as it loads.
		this.initEquipment(world.getRandom(), null);
	}

	public static DefaultAttributeContainer.Builder createValkyrieAttributes() {
		return HostileEntity.createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 24.0).add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 1.0)
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0).add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(DIVING, false);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(1, new DiveGoal());
		this.goalSelector.add(8, new HoverHomeGoal());
		this.goalSelector.add(9, new LookAtEntityGoal(this, PlayerEntity.class, 16.0F));
		this.goalSelector.add(10, new LookAroundGoal(this));
		this.targetSelector.add(1, new RevengeGoal(this));
		this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
	}

	@Override
	public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, @Nullable EntityData data) {
		EntityData result = super.initialize(world, difficulty, reason, data);
		this.initEquipment(world.getRandom(), difficulty);
		this.home = this.getBlockPos();
		return result;
	}

	@Override
	protected void initEquipment(Random random, LocalDifficulty difficulty) {
		this.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));
		// Its loot table drops the mace (one time in 100), not its hand.
		this.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.0F);
	}

	public boolean isDiving() {
		return this.dataTracker.get(DIVING);
	}

	/** Drops that landed a blow. */
	public int getSmashes() {
		return this.smashes;
	}

	@Nullable
	public BlockPos getHome() {
		return this.home;
	}

	@Override
	public void tick() {
		super.tick();
		this.setNoGravity(true);
		if (!this.getWorld().isClient && this.home == null) {
			this.home = this.getBlockPos();
		}
	}

	/** Its mace hits harder for the drop it swung from, as a player's does, and throws up the same dust. */
	@Override
	public boolean tryAttack(Entity target) {
		float fall = Math.min(this.fallDistance, SMASH_FALL);
		boolean smash = this.fallDistance > 1.5F && this.getMainHandStack().isOf(Items.MACE);
		float damage = (float) this.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) + (smash ? 4.0F * fall : 0.0F);
		DamageSource source = this.getDamageSources().mobAttack(this);
		if (this.getWorld() instanceof ServerWorld world) {
			damage = net.minecraft.enchantment.EnchantmentHelper.getDamage(world, this.getWeaponStack(), target, source, damage);
		}
		boolean hit = target.damage(source, damage);
		if (hit) {
			if (this.getWorld() instanceof ServerWorld world) {
				net.minecraft.enchantment.EnchantmentHelper.onTargetDamaged(world, target, source);
				if (smash) {
					world.syncWorldEvent(WorldEvents.SMASH_ATTACK, target.getSteppingPos(), 750);
				}
			}
			this.onAttacking(target);
			if (smash) {
				this.smashes++;
			}
		}
		this.playSound(!smash ? SoundEvents.ITEM_MACE_SMASH_AIR : this.fallDistance > 5.0F ? SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY
				: SoundEvents.ITEM_MACE_SMASH_GROUND, 1.0F, 1.0F);
		this.fallDistance = 0.0F;
		return hit;
	}

	@Override
	public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
		return false;
	}

	@Override
	protected void fall(double heightDifference, boolean onGround, net.minecraft.block.BlockState state, BlockPos landedPosition) {
		// No fall to land from; the drop is counted by the dive alone (fallDistance, reset as each dive starts).
		if (heightDifference < 0.0 && !onGround) {
			this.fallDistance -= (float) heightDifference;
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_ALLAY_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_ALLAY_DEATH;
	}

	@Override
	public float getSoundPitch() {
		return super.getSoundPitch() * 0.8F;
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		if (this.home != null) {
			nbt.put("Home", NbtHelper.fromBlockPos(this.home));
		}
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.home = NbtHelper.toBlockPos(nbt, "Home").orElse(null);
	}

	/** Straight at the spot it is sent to, as a vex flies, but bumping into blocks. */
	static class FlyControl extends MoveControl {
		FlyControl(ValkyrieEntity owner) {
			super(owner);
		}

		@Override
		public void tick() {
			if (this.state != MoveControl.State.MOVE_TO) {
				return;
			}
			Vec3d to = new Vec3d(this.targetX - this.entity.getX(), this.targetY - this.entity.getY(), this.targetZ - this.entity.getZ());
			double distance = to.length();
			if (distance < this.entity.getBoundingBox().getAverageSideLength()) {
				this.state = MoveControl.State.WAIT;
				this.entity.setVelocity(this.entity.getVelocity().multiply(0.5));
				return;
			}
			this.entity.setVelocity(this.entity.getVelocity().add(to.multiply(this.speed * 0.05 / distance)));
			LivingEntity target = this.entity.getTarget();
			Vec3d face = target == null ? this.entity.getVelocity() : target.getPos().subtract(this.entity.getPos());
			this.entity.setYaw(-((float) MathHelper.atan2(face.x, face.z)) * MathHelper.DEGREES_PER_RADIAN);
			this.entity.bodyYaw = this.entity.getYaw();
		}
	}

	private enum Phase { RISE, HOLD, DIVE, RECOVER }

	/** Climb over the target, hold, drop onto it swinging, climb back; over again. */
	class DiveGoal extends Goal {
		private Phase phase = Phase.RISE;
		private int timer;
		private double angle;
		private int turn = 1;

		DiveGoal() {
			this.setControls(EnumSet.of(Goal.Control.MOVE, Goal.Control.LOOK));
		}

		@Override
		public boolean canStart() {
			LivingEntity target = ValkyrieEntity.this.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public boolean shouldRunEveryTick() {
			return true;
		}

		@Override
		public void start() {
			this.phase = Phase.RISE;
			this.timer = 0;
			LivingEntity target = ValkyrieEntity.this.getTarget();
			Vec3d from = target == null ? Vec3d.ZERO : ValkyrieEntity.this.getPos().subtract(target.getPos());
			this.angle = Math.atan2(from.z, from.x);
			this.turn = ValkyrieEntity.this.random.nextBoolean() ? 1 : -1;
		}

		@Override
		public void stop() {
			ValkyrieEntity.this.dataTracker.set(DIVING, false);
		}

		@Override
		public void tick() {
			ValkyrieEntity self = ValkyrieEntity.this;
			LivingEntity target = self.getTarget();
			if (target == null) {
				return;
			}
			self.getLookControl().lookAt(target, 30.0F, 30.0F);
			this.timer++;
			Vec3d above = target.getPos().add(0.0, HOVER, 0.0);
			switch (this.phase) {
				case RISE -> {
					// Up to its height circling the target, ORBIT blocks out, never a still mark for a shot.
					Vec3d spot = this.orbit(target, ORBIT, ORBIT_SPEED);
					self.getMoveControl().moveTo(spot.x, spot.y, spot.z, 1.6);
					if (this.timer >= 40 && Math.abs(spot.y - self.getY()) < 1.5 || this.timer > 160) {
						this.to(Phase.HOLD);
					}
				}
				case HOLD -> {
					// Still circling, closing in over the target's head.
					float closing = 1.0F - (float) this.timer / HOLD;
					Vec3d spot = this.orbit(target, 0.5 + (ORBIT - 0.5) * closing, ORBIT_SPEED * 1.5);
					self.getMoveControl().moveTo(spot.x, spot.y, spot.z, 1.4);
					if (this.timer >= HOLD) {
						self.fallDistance = 0.0F;
						self.dataTracker.set(DIVING, true);
						this.to(Phase.DIVE);
					}
				}
				case DIVE -> {
					self.getMoveControl().moveTo(self.getX(), self.getY(), self.getZ(), 0.0);
					Vec3d to = target.getPos().subtract(self.getPos());
					self.setVelocity(MathHelper.clamp(to.x * 0.2, -0.5, 0.5), -1.1, MathHelper.clamp(to.z * 0.2, -0.5, 0.5));
					if (self.getBoundingBox().expand(0.6).intersects(target.getBoundingBox())) {
						self.tryAttack(target);
						this.endDive();
					} else if (self.isOnGround() || self.verticalCollision || self.getY() < target.getY() - 1.5 || this.timer > 40) {
						// Missed: the mace hits the ground.
						if (self.getWorld() instanceof ServerWorld world && self.fallDistance > 1.5F) {
							world.syncWorldEvent(WorldEvents.SMASH_ATTACK, self.getSteppingPos(), 400);
						}
						self.playSound(SoundEvents.ITEM_MACE_SMASH_GROUND, 1.0F, 0.9F);
						this.endDive();
					}
				}
				case RECOVER -> {
					Vec3d spot = this.orbit(target, ORBIT, ORBIT_SPEED);
					self.getMoveControl().moveTo(spot.x, spot.y, spot.z, 1.4);
					if (this.timer >= RECOVER) {
						this.to(Phase.RISE);
					}
				}
			}
		}

		/** The next point on a circle of this radius round the target, HOVER blocks over it, going round by speed (radians a tick). */
		private Vec3d orbit(LivingEntity target, double radius, double speed) {
			this.angle += speed * this.turn;
			return target.getPos().add(Math.cos(this.angle) * radius, HOVER, Math.sin(this.angle) * radius);
		}

		private void endDive() {
			ValkyrieEntity.this.fallDistance = 0.0F;
			ValkyrieEntity.this.dataTracker.set(DIVING, false);
			ValkyrieEntity.this.setVelocity(ValkyrieEntity.this.getVelocity().multiply(0.2, 0.0, 0.2));
			this.to(Phase.RECOVER);
		}

		private void to(Phase next) {
			this.phase = next;
			this.timer = 0;
		}
	}

	/** Out of a fight: now and then drifts to somewhere over and around its home, 2 to 8 blocks up. */
	class HoverHomeGoal extends Goal {
		HoverHomeGoal() {
			this.setControls(EnumSet.of(Goal.Control.MOVE));
		}

		@Override
		public boolean canStart() {
			return ValkyrieEntity.this.getTarget() == null && !ValkyrieEntity.this.getMoveControl().isMoving() && ValkyrieEntity.this.random.nextInt(8) == 0;
		}

		@Override
		public boolean shouldContinue() {
			return false;
		}

		@Override
		public void start() {
			ValkyrieEntity self = ValkyrieEntity.this;
			BlockPos base = self.home != null ? self.home : self.getBlockPos();
			for (int i = 0; i < 3; i++) {
				BlockPos spot = base.add(self.random.nextInt(21) - 10, 2 + self.random.nextInt(7), self.random.nextInt(21) - 10);
				if (self.getWorld().isAir(spot)) {
					self.getMoveControl().moveTo(spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, 0.3);
					return;
				}
			}
		}
	}
}
