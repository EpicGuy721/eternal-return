package com.eternalreturn.mobs.entity;

import com.eternalreturn.items.LaserBlaster;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SkinOverlayOwner;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.ProjectileDeflection;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * The Robot: a steel walker of the End with a laser blaster (LaserBlaster: it shoots the blaster's bolts). Neutral: it
 * shoots only at whoever hurt it, keeping RANGE blocks off. When a player comes within FIELD_REACH blocks it puts up a
 * force field for FIELD_TICKS (5 seconds): while it is up the robot takes no damage, shots glance off it and players
 * inside FIELD_RADIUS are shoved out; it keeps shooting through it. Then the field needs FIELD_COOLDOWN ticks (15
 * seconds) before it can go up again. Drops iron, redstone, gold and copper (loot table eternalreturn:entities/robot);
 * never its blaster. Uncommon in the End.
 */
public class RobotEntity extends PathAwareEntity implements SkinOverlayOwner {
	private static final TrackedData<Integer> FIELD = DataTracker.registerData(RobotEntity.class, TrackedDataHandlerRegistry.INTEGER);
	public static final int FIELD_TICKS = 100;
	public static final int FIELD_COOLDOWN = 300;
	public static final double FIELD_REACH = 4.0;
	public static final double FIELD_RADIUS = 2.5;
	public static final double RANGE = 10.0;
	public static final int SHOT_COOLDOWN = 25;
	private int fieldCooldown;

	public RobotEntity(EntityType<? extends PathAwareEntity> type, World world) {
		super(type, world);
		this.experiencePoints = 10;
		// Armed from the start (a /summon with data skips initialize); a saved one's hands replace this as it loads.
		this.initEquipment(world.getRandom(), null);
	}

	public static DefaultAttributeContainer.Builder createRobotAttributes() {
		return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 40.0).add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0).add(EntityAttributes.GENERIC_ARMOR, 6.0).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.5);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(FIELD, 0);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(1, new BlasterGoal());
		this.goalSelector.add(6, new WanderAroundFarGoal(this, 0.7));
		this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 10.0F));
		this.goalSelector.add(8, new LookAroundGoal(this));
		this.targetSelector.add(1, new RevengeGoal(this));
	}

	@Override
	public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, @Nullable EntityData data) {
		EntityData result = super.initialize(world, difficulty, reason, data);
		this.initEquipment(world.getRandom(), difficulty);
		return result;
	}

	@Override
	protected void initEquipment(Random random, LocalDifficulty difficulty) {
		this.equipStack(EquipmentSlot.MAINHAND, new ItemStack(LaserBlaster.BLASTER));
		this.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.0F);
	}

	/** Ticks the force field has left (0: down). */
	public int getField() {
		return this.dataTracker.get(FIELD);
	}

	public boolean isShielded() {
		return this.getField() > 0;
	}

	public int getFieldCooldown() {
		return this.fieldCooldown;
	}

	@Override
	public boolean shouldRenderOverlay() {
		return this.isShielded();
	}

	@Override
	protected void mobTick() {
		super.mobTick();
		int field = this.getField();
		if (field > 0) {
			this.dataTracker.set(FIELD, field - 1);
			for (PlayerEntity player : this.getWorld().getEntitiesByClass(PlayerEntity.class, this.getBoundingBox().expand(FIELD_RADIUS),
					p -> !p.isSpectator() && !p.isCreative() && p.squaredDistanceTo(this) < FIELD_RADIUS * FIELD_RADIUS)) {
				Vec3d away = player.getPos().subtract(this.getPos()).multiply(1.0, 0.0, 1.0);
				away = away.lengthSquared() < 1.0E-4 ? new Vec3d(1.0, 0.0, 0.0) : away.normalize();
				player.addVelocity(away.x * 0.6, 0.25, away.z * 0.6);
				player.velocityModified = true;
			}
			if (field == 1) {
				this.fieldCooldown = FIELD_COOLDOWN;
				this.playSound(SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.0F, 1.4F);
			}
		} else if (this.fieldCooldown > 0) {
			this.fieldCooldown--;
		} else if (this.getWorld().getClosestPlayer(this.getX(), this.getY(), this.getZ(), FIELD_REACH,
				p -> p instanceof PlayerEntity player && !player.isSpectator() && !player.isCreative()) != null) {
			this.raiseField();
		}
	}

	/** Puts the field up (whatever its cooldown). */
	public void raiseField() {
		this.dataTracker.set(FIELD, FIELD_TICKS);
		this.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, 1.0F, 1.4F);
	}

	@Override
	public boolean damage(DamageSource source, float amount) {
		if (this.isShielded() && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (!this.getWorld().isClient) {
				this.playSound(SoundEvents.ITEM_SHIELD_BLOCK, 1.0F, 1.6F);
				// Still notes who went for it, as a hit would.
				if (source.getAttacker() instanceof LivingEntity attacker && attacker != this) {
					this.setAttacker(attacker);
				}
			}
			return false;
		}
		return super.damage(source, amount);
	}

	@Override
	public ProjectileDeflection getProjectileDeflection(ProjectileEntity projectile) {
		return this.isShielded() && projectile.getOwner() != this ? ProjectileDeflection.SIMPLE : super.getProjectileDeflection(projectile);
	}

	@Override
	public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BLOCK_NOTE_BLOCK_BIT.value();
	}

	@Override
	public float getSoundPitch() {
		return 0.6F + this.random.nextFloat() * 1.2F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_IRON_GOLEM_DEATH;
	}

	@Override
	protected void playStepSound(net.minecraft.util.math.BlockPos pos, net.minecraft.block.BlockState state) {
		this.playSound(SoundEvents.ENTITY_IRON_GOLEM_STEP, 0.4F, 1.6F);
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putInt("FieldCooldown", this.fieldCooldown);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.fieldCooldown = nbt.getInt("FieldCooldown");
	}

	/** Keeps RANGE blocks off its target and shoots a bolt every SHOT_COOLDOWN ticks while it can see it. */
	class BlasterGoal extends Goal {
		private int cooldown;

		BlasterGoal() {
			this.setControls(EnumSet.of(Goal.Control.MOVE, Goal.Control.LOOK));
		}

		@Override
		public boolean canStart() {
			LivingEntity target = RobotEntity.this.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public void start() {
			RobotEntity.this.setAttacking(true);
			this.cooldown = 10;
		}

		@Override
		public void stop() {
			RobotEntity.this.setAttacking(false);
			RobotEntity.this.getNavigation().stop();
		}

		@Override
		public boolean shouldRunEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			RobotEntity self = RobotEntity.this;
			LivingEntity target = self.getTarget();
			if (target == null) {
				return;
			}
			self.getLookControl().lookAt(target, 30.0F, 30.0F);
			double distance = self.squaredDistanceTo(target);
			boolean sees = self.getVisibilityCache().canSee(target);
			if (distance > RANGE * RANGE || !sees) {
				self.getNavigation().startMovingTo(target, 1.0);
			} else if (distance < (RANGE - 4) * (RANGE - 4)) {
				Vec3d away = self.getPos().subtract(target.getPos()).normalize().multiply(4.0);
				self.getNavigation().startMovingTo(self.getX() + away.x, self.getY(), self.getZ() + away.z, 1.0);
			} else {
				self.getNavigation().stop();
			}
			if (--this.cooldown <= 0 && sees && self.getMainHandStack().isOf(LaserBlaster.BLASTER)) {
				Vec3d muzzle = new Vec3d(self.getX(), self.getEyeY() - 0.4, self.getZ());
				Vec3d direction = target.getEyePos().subtract(0.0, 0.3, 0.0).subtract(muzzle);
				LaserBlaster.fire(self, muzzle.add(direction.normalize().multiply(0.8)), direction, 3 - self.getWorld().getDifficulty().getId());
				self.swingHand(net.minecraft.util.Hand.MAIN_HAND);
				this.cooldown = SHOT_COOLDOWN;
			}
		}
	}
}
