package com.eternalreturn.mobs;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.mobs.entity.EyeballEntity;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.SpawnSettings;

/**
 * The eyeball (EyeballEntity): its entity type, sounds (assets/eternalreturn/sounds.json: vanilla guardian, fizz and
 * slime clips at other pitches), its laser's damage type (data/eternalreturn/damage_type/laser.json), spawn egg and
 * spawns. It spawns where any monster could spawn in the dark (night on the surface, caves at any depth) in every
 * overworld biome but mushroom fields and the deep dark, alone, about as often as an enderman spawns.
 */
public final class Eyeballs {
	/** As wide and tall as the eye itself (10 pixels, a little bigger than a player's head). */
	public static final EntityType<EyeballEntity> EYEBALL = Registry.register(Registries.ENTITY_TYPE, EternalReturn.id("eyeball"),
			EntityType.Builder.<EyeballEntity>create(EyeballEntity::new, SpawnGroup.MONSTER).dimensions(0.625F, 0.625F).eyeHeight(0.3125F)
					.maxTrackingRange(8).build(EternalReturn.id("eyeball").toString()));
	public static final RegistryKey<DamageType> LASER = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, EternalReturn.id("laser"));
	public static final SoundEvent AMBIENT = sound("entity.eyeball.ambient");
	public static final SoundEvent HURT = sound("entity.eyeball.hurt");
	public static final SoundEvent DEATH = sound("entity.eyeball.death");
	public static final SoundEvent CHARGE = sound("entity.eyeball.charge");
	public static final SoundEvent LASER_SOUND = sound("entity.eyeball.laser");
	public static final SoundEvent POP = sound("entity.eyeball.pop");
	/** An enderman's weight (10, beside zombies' 95 and spiders' 100), but alone. */
	public static final int SPAWN_WEIGHT = 10;

	private Eyeballs() {
	}

	private static SoundEvent sound(String name) {
		return Registry.register(Registries.SOUND_EVENT, EternalReturn.id(name), SoundEvent.of(EternalReturn.id(name)));
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(EYEBALL, EyeballEntity.createEyeballAttributes());
		SpawnRestriction.register(EYEBALL, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
		BiomeModifications.create(EternalReturn.id("eyeballs")).add(ModificationPhase.ADDITIONS,
				BiomeSelectors.foundInOverworld().or(BiomeSelectors.tag(BiomeTags.IS_OVERWORLD)).or(com.eternalreturn.worldgen.variants.BiomeVariants.any())
						.and(BiomeSelectors.excludeByKey(BiomeKeys.MUSHROOM_FIELDS, BiomeKeys.DEEP_DARK)),
				context -> context.getSpawnSettings().addSpawn(SpawnGroup.MONSTER, new SpawnSettings.SpawnEntry(EYEBALL, SPAWN_WEIGHT, 1, 1)));
		Item egg = Registry.register(Registries.ITEM, EternalReturn.id("eyeball_spawn_egg"),
				new SpawnEggItem(EYEBALL, 0xE6E2DA, 0x9E2522, new Item.Settings()));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> entries.addAfter(Items.EVOKER_SPAWN_EGG, egg));
	}
}
