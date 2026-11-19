package com.eternalreturn.mobs;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.mobs.entity.BleeperEntity;
import com.eternalreturn.mobs.entity.SpawnerheadEntity;
import com.eternalreturn.mobs.entity.ValkyrieEntity;
import com.eternalreturn.mobs.entity.AngelEntity;
import com.eternalreturn.mobs.entity.ObsidianGolemEntity;
import com.eternalreturn.mobs.entity.PsykerEntity;
import com.eternalreturn.mobs.entity.RobotEntity;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.SpawnSettings;

/**
 * The seven mobs of the owner's 2026-11-18 list (docs/mobs.md): the Bleeper (a tall blue creeper of the End that blows
 * up without dying), the Spawnerhead (a grimlock with a spawner for a head, which spawns undead when hit), Valkyries and Angels (with the floating islands, IslandMobs), the obsidian golem (built as an iron golem is, hostile to all), the Psyker (an illager that turns animals on you, Psyking) and the Robot (a neutral End walker with a laser blaster and a force field). Kept apart from NewMobs: registration, attributes, spawn rules,
 * natural spawns and spawn eggs.
 */
public final class SevenMobs {
	/** A creeper's width, 2.3 blocks tall. */
	public static final EntityType<BleeperEntity> BLEEPER = type("bleeper",
			EntityType.Builder.<BleeperEntity>create(BleeperEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 2.3F).eyeHeight(1.95F).maxTrackingRange(8));

	/** A zombie's size (the spawner sits where its head would be). */
	public static final EntityType<SpawnerheadEntity> SPAWNERHEAD = type("spawnerhead",
			EntityType.Builder.<SpawnerheadEntity>create(SpawnerheadEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 2.0F).eyeHeight(1.74F).maxTrackingRange(8));

	/** As tall as a small person (1.6 blocks), a vex's slimness. */
	public static final EntityType<ValkyrieEntity> VALKYRIE = type("valkyrie",
			EntityType.Builder.<ValkyrieEntity>create(ValkyrieEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 1.6F).eyeHeight(1.35F).maxTrackingRange(10));
	/** A player's size. */
	public static final EntityType<AngelEntity> ANGEL = type("angel",
			EntityType.Builder.<AngelEntity>create(AngelEntity::new, SpawnGroup.CREATURE).dimensions(0.6F, 1.8F).eyeHeight(1.62F).maxTrackingRange(10));

	/** An iron golem's size. */
	public static final EntityType<ObsidianGolemEntity> OBSIDIAN_GOLEM = type("obsidian_golem",
			EntityType.Builder.<ObsidianGolemEntity>create(ObsidianGolemEntity::new, SpawnGroup.MONSTER).dimensions(1.4F, 2.7F).maxTrackingRange(10));

	/** An illager's size. */
	public static final EntityType<PsykerEntity> PSYKER = type("psyker",
			EntityType.Builder.<PsykerEntity>create(PsykerEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 1.95F).passengerAttachments(2.0F).vehicleAttachment(-0.6F)
					.maxTrackingRange(8));

	/** A little wider than a player, 1.9 blocks tall. */
	public static final EntityType<RobotEntity> ROBOT = type("robot",
			EntityType.Builder.<RobotEntity>create(RobotEntity::new, SpawnGroup.MONSTER).dimensions(0.7F, 1.9F).eyeHeight(1.6F).maxTrackingRange(10));

	private SevenMobs() {
	}

	private static <T extends Entity> EntityType<T> type(String id, EntityType.Builder<T> builder) {
		return Registry.register(Registries.ENTITY_TYPE, EternalReturn.id(id), builder.build(EternalReturn.id(id).toString()));
	}

	private static Item egg(String id, EntityType<? extends MobEntity> type, int primary, int secondary) {
		return Registry.register(Registries.ITEM, EternalReturn.id(id + "_spawn_egg"), new SpawnEggItem(type, primary, secondary, new Item.Settings()));
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(BLEEPER, BleeperEntity.createBleeperAttributes());
		SpawnRestriction.register(BLEEPER, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
		FabricDefaultAttributeRegistry.register(SPAWNERHEAD, SpawnerheadEntity.createSpawnerheadAttributes());
		FabricDefaultAttributeRegistry.register(VALKYRIE, ValkyrieEntity.createValkyrieAttributes());
		FabricDefaultAttributeRegistry.register(ANGEL, AngelEntity.createAngelAttributes());
		FabricDefaultAttributeRegistry.register(OBSIDIAN_GOLEM, ObsidianGolemEntity.createObsidianGolemAttributes());
		SpawnRestriction.register(OBSIDIAN_GOLEM, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ObsidianGolemEntity::canSpawnHere);
		FabricDefaultAttributeRegistry.register(PSYKER, PsykerEntity.createPsykerAttributes());
		SpawnRestriction.register(PSYKER, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
		Psyking.register();
		FabricDefaultAttributeRegistry.register(ROBOT, RobotEntity.createRobotAttributes());
		SpawnRestriction.register(ROBOT, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MobEntity::canMobSpawn);
		SpawnRestriction.register(SPAWNERHEAD, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, SpawnerheadEntity::canSpawnHere);

		// Uncommon in the End: in ones and twos, a fifth of endermen's weight (10, in fours).
		BiomeModifications.create(EternalReturn.id("end_bleepers")).add(ModificationPhase.ADDITIONS, BiomeSelectors.foundInTheEnd(),
				context -> context.getSpawnSettings().addSpawn(SpawnGroup.MONSTER, new SpawnSettings.SpawnEntry(BLEEPER, 2, 1, 2)));

		// Rare, alone: deep underground (SpawnerheadEntity.canSpawnHere: below y 0, in the dark), a tenth of the grimlocks' weight
		// (30); and in the End, half the bleepers' weight.
		BiomeModifications.create(EternalReturn.id("spawnerheads")).add(ModificationPhase.ADDITIONS,
				BiomeSelectors.foundInOverworld().or(BiomeSelectors.tag(BiomeTags.IS_OVERWORLD)).or(com.eternalreturn.worldgen.variants.BiomeVariants.any()),
				context -> context.getSpawnSettings().addSpawn(SpawnGroup.MONSTER, new SpawnSettings.SpawnEntry(SPAWNERHEAD, 3, 1, 1)));
		BiomeModifications.create(EternalReturn.id("end_spawnerheads")).add(ModificationPhase.ADDITIONS, BiomeSelectors.foundInTheEnd(),
				context -> context.getSpawnSettings().addSpawn(SpawnGroup.MONSTER, new SpawnSettings.SpawnEntry(SPAWNERHEAD, 1, 1, 1)));

		// Rare in the End: alone, a small weight (ObsidianGolemEntity.canSpawnHere passes one try in four).
		BiomeModifications.create(EternalReturn.id("end_obsidian_golems")).add(ModificationPhase.ADDITIONS, BiomeSelectors.foundInTheEnd(),
				context -> context.getSpawnSettings().addSpawn(SpawnGroup.MONSTER, new SpawnSettings.SpawnEntry(OBSIDIAN_GOLEM, 1, 1, 1)));

		// Rare in the dark, alone: a small weight beside the overworld monsters' (zombies and skeletons 100 each).
		BiomeModifications.create(EternalReturn.id("psykers")).add(ModificationPhase.ADDITIONS,
				BiomeSelectors.foundInOverworld().or(com.eternalreturn.worldgen.variants.BiomeVariants.any()).and(context -> !context.getBiome().getSpawnSettings().getSpawnEntries(SpawnGroup.MONSTER).isEmpty()),
				context -> context.getSpawnSettings().addSpawn(SpawnGroup.MONSTER, new SpawnSettings.SpawnEntry(PSYKER, 2, 1, 1)));

		// Uncommon in the End: in ones and twos, as often as bleepers.
		BiomeModifications.create(EternalReturn.id("end_robots")).add(ModificationPhase.ADDITIONS, BiomeSelectors.foundInTheEnd(),
				context -> context.getSpawnSettings().addSpawn(SpawnGroup.MONSTER, new SpawnSettings.SpawnEntry(ROBOT, 2, 1, 2)));

		Item bleeper = egg("bleeper", BLEEPER, 0x2B456C, 0x0C1119);
		Item spawnerhead = egg("spawnerhead", SPAWNERHEAD, 0x6E7172, 0x1F2A33);
		Item valkyrie = egg("valkyrie", VALKYRIE, 0xD9DCDF, 0xB8952B);
		Item angel = egg("angel", ANGEL, 0xECEDEF, 0xD3B13E);
		Item obsidianGolem = egg("obsidian_golem", OBSIDIAN_GOLEM, 0x14101C, 0x6B3FA0);
		Item psyker = egg("psyker", PSYKER, 0x33214F, 0x838D8F);
		Item robot = egg("robot", ROBOT, 0x6A7177, 0xF0B640);
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> {
			entries.addAfter(Items.CREEPER_SPAWN_EGG, bleeper);
			entries.addAfter(Items.ZOMBIE_SPAWN_EGG, spawnerhead);
			entries.addAfter(Items.VEX_SPAWN_EGG, valkyrie);
			entries.addAfter(Items.ALLAY_SPAWN_EGG, angel);
			entries.addAfter(Items.IRON_GOLEM_SPAWN_EGG, obsidianGolem);
			entries.addAfter(Items.EVOKER_SPAWN_EGG, psyker);
			entries.addAfter(Items.ENDERMITE_SPAWN_EGG, robot);
		});
	}
}
