package com.eternalreturn.mobs.entity;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.items.Gems;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.UnbreakableComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.control.FlightMoveControl;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.pathing.BirdNavigation;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/**
 * The Angel: shaped as a player, robed, with white wings and a gold halo; it flies (as a bee does). Neutral: it fights
 * only whoever hits it (the angel hit, not the ones round it), with its golden sword (Sharpness 10, Fire Aspect 10,
 * unbreakable; never dropped, whatever kills it). It always has Regeneration I, without particles. Right-click it with a
 * sapphire: it takes one, looks at it a moment (ADMIRE ticks, the sapphire in its other hand) and tosses you a random
 * enchanted book (loot table eternalreturn:gameplay/angel_bartering). It picks nothing up from the ground. Out of a
 * fight it drifts about the place it first appeared (its floating island). Placed with the floating islands as they
 * generate (IslandMobs), never otherwise.
 */
public class AngelEntity extends PathAwareEntity {
	public static final int ADMIRE = 60;
	public static final RegistryKey<LootTable> BARTERING = RegistryKey.of(RegistryKeys.LOOT_TABLE, EternalReturn.id("gameplay/angel_bartering"));
	@Nullable
	private BlockPos home;
	private int admiring;
	@Nullable
	private UUID admirer;

	public AngelEntity(EntityType<? extends PathAwareEntity> type, World world) {
		super(type, world);
		this.moveControl = new FlightMoveControl(this, 20, true);
		this.setPathfindingPenalty(PathNodeType.DANGER_FIRE, -1.0F);
		this.setPathfindingPenalty(PathNodeType.WATER, -1.0F);
		this.setPathfindingPenalty(PathNodeType.FENCE, -1.0F);
		this.experiencePoints = 20;
		this.setCanPickUpLoot(false);
	}

	public static DefaultAttributeContainer.Builder createAngelAttributes() {
		return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 40.0).add(EntityAttributes.GENERIC_FLYING_SPEED, 0.6)
				.add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3).add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 2.0).add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0);
	}

	@Override
	protected EntityNavigation createNavigation(World world) {
		BirdNavigation navigation = new BirdNavigation(this, world);
		navigation.setCanPathThroughDoors(false);
		navigation.setCanSwim(false);
		navigation.setCanEnterOpenDoors(true);
		return navigation;
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(1, new MeleeAttackGoal(this, 1.4, true));
		this.goalSelector.add(2, new AdmireGoal());
		this.goalSelector.add(6, new DriftHomeGoal());
		this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 12.0F));
		this.goalSelector.add(9, new LookAroundGoal(this));
		// Only the angel that was hit (RevengeGoal without group revenge).
		this.targetSelector.add(1, new RevengeGoal(this));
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
		this.equipStack(EquipmentSlot.MAINHAND, sword(this.getWorld()));
	}

	/** Its golden sword: Sharpness 10, Fire Aspect 10, unbreakable. */
	public static ItemStack sword(World world) {
		ItemStack sword = new ItemStack(Items.GOLDEN_SWORD);
		var enchantments = world.getRegistryManager().get(RegistryKeys.ENCHANTMENT);
		RegistryEntry<Enchantment> sharpness = enchantments.entryOf(Enchantments.SHARPNESS);
		RegistryEntry<Enchantment> fire = enchantments.entryOf(Enchantments.FIRE_ASPECT);
		sword.addEnchantment(sharpness, 10);
		sword.addEnchantment(fire, 10);
		sword.set(DataComponentTypes.UNBREAKABLE, new UnbreakableComponent(true));
		return sword;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.getWorld() instanceof ServerWorld world && this.isAlive()) {
			if (this.home == null) {
				this.home = this.getBlockPos();
			}
			if (this.age % 20 == 0) {
				StatusEffectInstance regen = this.getStatusEffect(StatusEffects.REGENERATION);
				if (regen == null || !regen.isInfinite()) {
					this.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, StatusEffectInstance.INFINITE, 0, false, false, false));
				}
			}
			if (this.getMainHandStack().isEmpty()) {
				this.equipStack(EquipmentSlot.MAINHAND, sword(world));
			}
			if (this.admiring > 0 && --this.admiring == 0) {
				this.barter(world);
			}
		}
	}

	@Override
	protected void dropEquipment(ServerWorld world, DamageSource source, boolean causedByPlayer) {
		// Its sword is never dropped.
	}

	/** Right-clicked with a sapphire (by a player it isn't fighting, while not already looking at one): it takes one. */
	@Override
	protected ActionResult interactMob(PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		if (!stack.isOf(Gems.SAPPHIRE) || this.getTarget() == player || this.admiring > 0) {
			return super.interactMob(player, hand);
		}
		if (!this.getWorld().isClient) {
			stack.decrementUnlessCreative(1, player);
			this.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Gems.SAPPHIRE));
			this.setEquipmentDropChance(EquipmentSlot.OFFHAND, 0.0F);
			this.admiring = ADMIRE;
			this.admirer = player.getUuid();
			this.getNavigation().stop();
			this.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.0F, 1.2F);
		}
		return ActionResult.success(this.getWorld().isClient);
	}

	/** Done looking: the sapphire gone, a book thrown to whoever gave it (or dropped here if they're gone). */
	private void barter(ServerWorld world) {
		this.equipStack(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		PlayerEntity player = this.admirer == null ? null : world.getPlayerByUuid(this.admirer);
		this.admirer = null;
		LootTable table = world.getServer().getReloadableRegistries().getLootTable(BARTERING);
		LootContextParameterSet params = new LootContextParameterSet.Builder(world).add(LootContextParameters.THIS_ENTITY, this).build(LootContextTypes.BARTER);
		for (ItemStack stack : table.generateLoot(params)) {
			net.minecraft.entity.ai.brain.task.LookTargetUtil.give(this, stack, player != null ? player.getPos() : this.getPos());
		}
		this.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.0F, 1.0F);
	}

	public boolean isAdmiring() {
		return this.admiring > 0;
	}

	@Override
	public boolean damage(DamageSource source, float amount) {
		boolean hurt = super.damage(source, amount);
		if (hurt && this.admiring > 0 && source.getAttacker() != null) {
			// Hit while looking: no book.
			this.admiring = 0;
			this.admirer = null;
			this.equipStack(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		}
		return hurt;
	}

	@Override
	public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
		return false;
	}

	@Override
	protected void fall(double heightDifference, boolean onGround, net.minecraft.block.BlockState state, BlockPos landedPosition) {
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_PLAYER_DEATH;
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

	/** Holding still and looking at the player who gave it the sapphire. */
	class AdmireGoal extends Goal {
		AdmireGoal() {
			this.setControls(EnumSet.of(Goal.Control.MOVE, Goal.Control.LOOK));
		}

		@Override
		public boolean canStart() {
			return AngelEntity.this.admiring > 0;
		}

		@Override
		public void tick() {
			AngelEntity self = AngelEntity.this;
			self.getNavigation().stop();
			PlayerEntity player = self.admirer == null ? null : self.getWorld().getPlayerByUuid(self.admirer);
			if (player != null) {
				self.getLookControl().lookAt(player, 30.0F, 30.0F);
			}
		}
	}

	/** Out of a fight: now and then flies to somewhere over and around its home, 1 to 6 blocks up. */
	class DriftHomeGoal extends Goal {
		DriftHomeGoal() {
			this.setControls(EnumSet.of(Goal.Control.MOVE));
		}

		@Override
		public boolean canStart() {
			return AngelEntity.this.getTarget() == null && AngelEntity.this.getNavigation().isIdle() && AngelEntity.this.random.nextInt(10) == 0;
		}

		@Override
		public boolean shouldContinue() {
			return AngelEntity.this.getNavigation().isFollowingPath() && AngelEntity.this.getTarget() == null;
		}

		@Override
		public void start() {
			AngelEntity self = AngelEntity.this;
			BlockPos base = self.home != null ? self.home : self.getBlockPos();
			for (int i = 0; i < 4; i++) {
				BlockPos spot = base.add(self.random.nextInt(17) - 8, 1 + self.random.nextInt(6), self.random.nextInt(17) - 8);
				if (self.getWorld().isAir(spot) && self.getNavigation().startMovingTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0)) {
					return;
				}
			}
		}
	}
}
