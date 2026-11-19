package com.eternalreturn.mobs.entity;

import com.eternalreturn.mobs.SevenMobs;
import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.block.Blocks;
import net.minecraft.block.CarvedPumpkinBlock;
import net.minecraft.block.pattern.BlockPattern;
import net.minecraft.block.pattern.BlockPatternBuilder;
import net.minecraft.block.pattern.CachedBlockPosition;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.loot.LootTable;
import net.minecraft.predicate.block.BlockStatePredicate;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * The obsidian golem: an iron golem's shape, made of obsidian. Built as an iron golem is, from four obsidian blocks in
 * a T with a carved pumpkin (or jack o'lantern) on top (CarvedPumpkinObsidianGolemMixin). Hostile to everything that
 * lives: players (its builder too), every mob, other obsidian golems. Five times an iron golem's health
 * (HEALTH_TIMES), four times its blows (DAMAGE_TIMES, an iron golem's swing with four times the attack). Takes no
 * knockback. Rare in the End. Drops obsidian (loot table eternalreturn:entities/obsidian_golem).
 */
public class ObsidianGolemEntity extends IronGolemEntity {
	public static final double HEALTH_TIMES = 5.0;
	public static final double DAMAGE_TIMES = 4.0;
	@Nullable
	private static BlockPattern pattern;

	public ObsidianGolemEntity(EntityType<? extends IronGolemEntity> type, World world) {
		super(type, world);
		this.experiencePoints = 50;
	}

	public static DefaultAttributeContainer.Builder createObsidianGolemAttributes() {
		DefaultAttributeContainer iron = IronGolemEntity.createIronGolemAttributes().build();
		return IronGolemEntity.createIronGolemAttributes()
				.add(EntityAttributes.GENERIC_MAX_HEALTH, iron.getBaseValue(EntityAttributes.GENERIC_MAX_HEALTH) * HEALTH_TIMES)
				.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, iron.getBaseValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * DAMAGE_TIMES)
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0);
	}

	/** Rare in the End: one natural try in four goes ahead, on solid ground. */
	public static boolean canSpawnHere(EntityType<ObsidianGolemEntity> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
		return MobEntity.canMobSpawn(type, world, reason, pos, random) && (reason != SpawnReason.NATURAL || random.nextInt(4) == 0);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(1, new MeleeAttackGoal(this, 1.0, true));
		this.goalSelector.add(6, new WanderAroundFarGoal(this, 0.6));
		this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
		this.goalSelector.add(8, new LookAroundGoal(this));
		this.targetSelector.add(1, new RevengeGoal(this));
		this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
		this.targetSelector.add(3, new ActiveTargetGoal<>(this, LivingEntity.class, 5, true, false, ObsidianGolemEntity::prey));
	}

	/** Anything living but armor stands (players are found by the goal before this one). */
	private static boolean prey(LivingEntity entity) {
		return !(entity instanceof ArmorStandEntity) && !(entity instanceof PlayerEntity);
	}

	@Override
	public boolean canTarget(EntityType<?> type) {
		return true;
	}

	@Override
	public boolean canTarget(LivingEntity target) {
		return target != this && super.canTarget(target);
	}

	/** No mending with iron ingots. */
	@Override
	protected ActionResult interactMob(PlayerEntity player, Hand hand) {
		return ActionResult.PASS;
	}

	@Override
	public boolean isDisallowedInPeaceful() {
		return true;
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return !this.isPlayerCreated();
	}

	@Override
	public RegistryKey<LootTable> getLootTableId() {
		return this.getType().getLootTableId();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_IRON_GOLEM_HURT;
	}

	@Override
	public float getSoundPitch() {
		return super.getSoundPitch() * 0.7F;
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.block.BlockState state) {
		this.playSound(SoundEvents.BLOCK_STONE_STEP, 1.0F, 0.6F);
	}

	private static BlockPattern pattern() {
		if (pattern == null) {
			pattern = BlockPatternBuilder.start()
					.aisle("~^~", "###", "~#~")
					.where('^', CachedBlockPosition.matchesBlockState(state -> state != null && (state.isOf(Blocks.CARVED_PUMPKIN) || state.isOf(Blocks.JACK_O_LANTERN))))
					.where('#', CachedBlockPosition.matchesBlockState(BlockStatePredicate.forBlock(Blocks.OBSIDIAN)))
					.where('~', pos -> pos.getBlockState().isAir())
					.build();
		}
		return pattern;
	}

	/** Whether the obsidian T is there under a pumpkin at pos (a dispenser asks before placing one). */
	public static boolean canBuild(net.minecraft.world.WorldView world, BlockPos pos) {
		return pattern().searchAround(world, pos) != null;
	}

	/** A pumpkin just placed at pos: if it tops an obsidian T, the blocks give way to a golem. Whether one was built. */
	public static boolean tryBuild(World world, BlockPos pos) {
		BlockPattern.Result result = pattern().searchAround(world, pos);
		if (result == null) {
			return false;
		}
		ObsidianGolemEntity golem = SevenMobs.OBSIDIAN_GOLEM.create(world);
		if (golem == null) {
			return false;
		}
		golem.setPlayerCreated(true);
		BlockPos at = result.translate(1, 2, 0).getBlockPos();
		CarvedPumpkinBlock.breakPatternBlocks(world, result);
		golem.refreshPositionAndAngles(at.getX() + 0.5, at.getY() + 0.05, at.getZ() + 0.5, 0.0F, 0.0F);
		world.spawnEntity(golem);
		for (ServerPlayerEntity player : world.getNonSpectatingEntities(ServerPlayerEntity.class, golem.getBoundingBox().expand(5.0))) {
			Criteria.SUMMONED_ENTITY.trigger(player, golem);
		}
		CarvedPumpkinBlock.updatePatternBlocks(world, result);
		return true;
	}
}
