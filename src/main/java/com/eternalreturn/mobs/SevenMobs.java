package com.eternalreturn.mobs;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.mobs.entity.BleeperEntity;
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
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.SpawnSettings;

/**
 * The seven mobs of the owner's 2026-11-18 list (docs/mobs.md): the Bleeper (a tall blue creeper of the End that blows
 * up without dying), and the others as they come. Kept apart from NewMobs: registration, attributes, spawn rules,
 * natural spawns and spawn eggs.
 */
public final class SevenMobs {
	/** A creeper's width, 2.3 blocks tall. */
	public static final EntityType<BleeperEntity> BLEEPER = type("bleeper",
			EntityType.Builder.<BleeperEntity>create(BleeperEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 2.3F).eyeHeight(1.95F).maxTrackingRange(8));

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

		// Uncommon in the End: in ones and twos, a fifth of endermen's weight (10, in fours).
		BiomeModifications.create(EternalReturn.id("end_bleepers")).add(ModificationPhase.ADDITIONS, BiomeSelectors.foundInTheEnd(),
				context -> context.getSpawnSettings().addSpawn(SpawnGroup.MONSTER, new SpawnSettings.SpawnEntry(BLEEPER, 2, 1, 2)));

		Item bleeper = egg("bleeper", BLEEPER, 0x2B456C, 0x0C1119);
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> {
			entries.addAfter(Items.CREEPER_SPAWN_EGG, bleeper);
		});
	}
}
