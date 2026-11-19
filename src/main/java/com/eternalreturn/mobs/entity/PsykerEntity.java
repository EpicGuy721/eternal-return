package com.eternalreturn.mobs.entity;

import com.eternalreturn.mobs.Psyking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SpellcastingIllagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.List;

/**
 * The Psyker: an illager in a violet robe whose spell turns the passive and neutral mobs round it (within RANGE
 * blocks, up to MAX_PSYKED at a time) against the player it is after, for Psyking.DURATION ticks (Psyking). It keeps
 * its distance as an evoker does and casts again every CAST_COOLDOWN ticks. No mob can be set on it: any mob near it that
 * takes it for a target drops it at once (tamed wolves, iron golems, the mobs it turned and whatever it hit). Rare, in
 * the dark, as a monster spawns.
 */
public class PsykerEntity extends SpellcastingIllagerEntity {
	public static final double RANGE = 12.0;
	public static final int MAX_PSYKED = 6;
	public static final int CAST_COOLDOWN = 100;

	public PsykerEntity(EntityType<? extends SpellcastingIllagerEntity> type, World world) {
		super(type, world);
		this.experiencePoints = 10;
	}

	public static DefaultAttributeContainer.Builder createPsykerAttributes() {
		return HostileEntity.createHostileAttributes().add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.5).add(EntityAttributes.GENERIC_FOLLOW_RANGE, 16.0)
				.add(EntityAttributes.GENERIC_MAX_HEALTH, 24.0);
	}

	@Override
	protected void initGoals() {
		super.initGoals();
		this.goalSelector.add(0, new SwimGoal(this));
		this.goalSelector.add(1, new LookAtTargetGoal());
		this.goalSelector.add(2, new FleeEntityGoal<>(this, PlayerEntity.class, 8.0F, 0.6, 1.0));
		this.goalSelector.add(4, new PsykGoal());
		this.goalSelector.add(8, new WanderAroundGoal(this, 0.6));
		this.goalSelector.add(9, new LookAtEntityGoal(this, PlayerEntity.class, 3.0F, 1.0F));
		this.goalSelector.add(10, new LookAtEntityGoal(this, MobEntity.class, 8.0F));
		this.targetSelector.add(1, new RevengeGoal(this, RaiderEntity.class).setGroupRevenge());
		this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true).setMaxTimeWithoutVisibility(300));
	}

	/**
	 * Mobs pick and keep targets only among those that "can take damage" (as an axolotl playing dead can't): it says it
	 * can't, so none goes for it. Players' blows and shots aren't asked and hurt it as usual.
	 */
	@Override
	public boolean canTakeDamage() {
		return false;
	}

	@Override
	protected void mobTick() {
		super.mobTick();
		// No mob may be set on it (one set on it by other means than its own goals: a command, a plugin).
		if (this.getWorld() instanceof ServerWorld world) {
			for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, this.getBoundingBox().expand(32.0), mob -> mob.getTarget() == this)) {
				mob.setTarget(null);
			}
		}
	}

	/** The mobs round it it could turn. */
	public List<MobEntity> psykable() {
		Box box = this.getBoundingBox().expand(RANGE);
		return this.getWorld().getEntitiesByClass(MobEntity.class, box, mob -> Psyking.canPsyk(mob) && !Psyking.isPsyked(mob) && mob.squaredDistanceTo(this) <= RANGE * RANGE);
	}

	/** Turns up to MAX_PSYKED of the mobs round it on the player. How many it turned. */
	public int psyk(PlayerEntity player) {
		List<MobEntity> mobs = this.psykable();
		mobs.sort(java.util.Comparator.comparingDouble(mob -> mob.squaredDistanceTo(this)));
		int turned = 0;
		for (MobEntity mob : mobs) {
			if (turned >= MAX_PSYKED) {
				break;
			}
			Psyking.psyk(mob, player);
			turned++;
		}
		return turned;
	}

	@Override
	public void addBonusForWave(ServerWorld world, int wave, boolean unused) {
	}

	@Override
	public SoundEvent getCelebratingSound() {
		return SoundEvents.ENTITY_EVOKER_CELEBRATE;
	}

	@Override
	protected SoundEvent getCastSpellSound() {
		return SoundEvents.ENTITY_EVOKER_CAST_SPELL;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_EVOKER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_EVOKER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_EVOKER_DEATH;
	}

	@Override
	public float getSoundPitch() {
		return super.getSoundPitch() * 1.15F;
	}

	/** Casts on the passive and neutral mobs about when there are some and it has a player to set them on. */
	class PsykGoal extends CastSpellGoal {
		@Override
		public boolean canStart() {
			return super.canStart() && PsykerEntity.this.getTarget() instanceof PlayerEntity && !PsykerEntity.this.psykable().isEmpty();
		}

		@Override
		protected void castSpell() {
			if (PsykerEntity.this.getTarget() instanceof PlayerEntity player) {
				PsykerEntity.this.psyk(player);
			}
		}

		@Override
		protected int getSpellTicks() {
			return 40;
		}

		@Override
		protected int startTimeDelay() {
			return CAST_COOLDOWN;
		}

		@Override
		protected SoundEvent getSoundPrepare() {
			return SoundEvents.ENTITY_EVOKER_PREPARE_WOLOLO;
		}

		@Override
		protected Spell getSpell() {
			return Spell.DISAPPEAR;
		}
	}
}
