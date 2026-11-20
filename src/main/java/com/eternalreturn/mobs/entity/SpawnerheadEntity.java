package com.eternalreturn.mobs.entity;

import com.eternalreturn.EternalReturn;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldEvents;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Spawnerhead: a grimlock (blind, smelling and hearing its way, shunning light) with a monster spawner for a head.
 * Each hit it takes from a mob or player (a shot counts) makes it spawn one undead mob, picked at random from the entity
 * tag eternalreturn:spawnerhead_summons, beside it with a spawner's puff of flame, and set on whoever hit it; at most
 * one every SUMMON_COOLDOWN ticks, and not while MAX_NEARBY of its summons are still about. One time in four it drops
 * an empty spawner (loot table eternalreturn:entities/spawnerhead). Rare, alone: deep underground (below y 0, in the
 * dark) and in the End.
 */
public class SpawnerheadEntity extends GrimlockEntity {
	public static final TagKey<EntityType<?>> SUMMONS = TagKey.of(RegistryKeys.ENTITY_TYPE, EternalReturn.id("spawnerhead_summons"));
	public static final int SUMMON_COOLDOWN = 10;
	public static final int MAX_NEARBY = 6;
	private static final String SUMMONED = "eternalreturn_spawnerhead_summon";
	private int lastSummon = -1000;

	public SpawnerheadEntity(EntityType<? extends ZombieEntity> type, World world) {
		super(type, world);
	}

	public static DefaultAttributeContainer.Builder createSpawnerheadAttributes() {
		return createGrimlockAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 40.0).add(EntityAttributes.GENERIC_ARMOR, 4.0);
	}

	/** Dark, and deep (below y 0) or in the End. */
	public static boolean canSpawnHere(EntityType<SpawnerheadEntity> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
		boolean place = pos.getY() < 0 || world.toServerWorld().getRegistryKey() == World.END || reason != SpawnReason.NATURAL;
		return place && HostileEntity.canSpawnInDark(type, world, reason, pos, random);
	}

	@Override
	public boolean damage(DamageSource source, float amount) {
		boolean hurt = super.damage(source, amount);
		if (hurt && this.getWorld() instanceof ServerWorld world && this.isAlive() && source.getAttacker() instanceof LivingEntity attacker
				&& attacker != this && this.age - this.lastSummon >= SUMMON_COOLDOWN) {
			this.lastSummon = this.age;
			this.summon(world, attacker);
		}
		return hurt;
	}

	/** One undead mob from the tag, beside it, after whoever hit it; null if none could be put down (or too many are about). */
	@Nullable
	public MobEntity summon(ServerWorld world, @Nullable LivingEntity attacker) {
		List<MobEntity> about = world.getEntitiesByClass(MobEntity.class, new Box(this.getBlockPos()).expand(16.0),
				mob -> mob.isAlive() && mob.getCommandTags().contains(SUMMONED));
		if (about.size() >= MAX_NEARBY) {
			return null;
		}
		List<RegistryEntry<EntityType<?>>> kinds = Registries.ENTITY_TYPE.getEntryList(SUMMONS).map(list -> list.stream().toList()).orElse(List.of());
		if (kinds.isEmpty()) {
			return null;
		}
		EntityType<?> kind = kinds.get(this.random.nextInt(kinds.size())).value();
		for (int tries = 0; tries < 10; tries++) {
			BlockPos pos = this.getBlockPos().add(this.random.nextInt(5) - 2, this.random.nextInt(3) - 1, this.random.nextInt(5) - 2);
			if (!world.getBlockState(pos.down()).isSolidBlock(world, pos.down()) || !world.isSpaceEmpty(kind.getSpawnBox(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) {
				continue;
			}
			if (!(kind.create(world) instanceof MobEntity mob)) {
				return null;
			}
			mob.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.random.nextFloat() * 360.0F, 0.0F);
			mob.initialize(world, world.getLocalDifficulty(pos), SpawnReason.MOB_SUMMONED, null);
			mob.addCommandTag(SUMMONED);
			if (attacker != null && !(attacker instanceof PlayerEntity player && (player.isCreative() || player.isSpectator()))) {
				mob.setTarget(attacker);
			}
			world.spawnEntityAndPassengers(mob);
			world.syncWorldEvent(WorldEvents.SPAWNER_SPAWNS_MOB, pos, 0);
			world.playSound(null, pos, net.minecraft.sound.SoundEvents.BLOCK_TRIAL_SPAWNER_SPAWN_MOB, this.getSoundCategory(), 1.0F, 0.8F + this.random.nextFloat() * 0.4F);
			mob.playSpawnEffects();
			return mob;
		}
		return null;
	}

	@Override
	public RegistryKey<LootTable> getLootTableId() {
		return this.getType().getLootTableId();
	}
}
