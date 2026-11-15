package com.eternalreturn.worldgen;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.worldgen.carver.DebugTunnelCarver;
import com.eternalreturn.worldgen.caves.CaveSystemCarver;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.carver.Carver;
import net.minecraft.world.gen.carver.CarverConfig;
import net.minecraft.world.gen.carver.ConfiguredCarver;

/**
 * Overworld generation for Eternal Return (vision and status in docs/worldgen.md).
 * Each feature registers here and is switched on or off from the "worldgen" config section.
 */
public final class WorldgenFeatures {
	public static final Carver<CarverConfig> DEBUG_TUNNEL_CARVER = Registry.register(
			Registries.CARVER, EternalReturn.id("debug_tunnel"), new DebugTunnelCarver(CarverConfig.CONFIG_CODEC.codec()));

	/** data/eternalreturn/worldgen/configured_carver/debug_tunnel.json */
	public static final RegistryKey<ConfiguredCarver<?>> DEBUG_TUNNEL = RegistryKey.of(RegistryKeys.CONFIGURED_CARVER, EternalReturn.id("debug_tunnel"));

	/** The cave engine (com.eternalreturn.worldgen.caves); carves only in Eternal Return worlds. */
	public static final Carver<CarverConfig> CAVE_CARVER = Registry.register(
			Registries.CARVER, EternalReturn.id("caves"), new CaveSystemCarver(CarverConfig.CONFIG_CODEC.codec()));

	/** data/eternalreturn/worldgen/configured_carver/caves.json: lava level and the eternalreturn:carvable tag. */
	public static final RegistryKey<ConfiguredCarver<?>> CAVES = RegistryKey.of(RegistryKeys.CONFIGURED_CARVER, EternalReturn.id("caves"));

	private WorldgenFeatures() {
	}

	/**
	 * Carvers are attached to overworld biomes through Fabric's biome modifications. The config is
	 * read when the world's biomes load, so a toggle takes effect on the next start. The cave carver
	 * is attached to every overworld biome and decides per world (and per config) whether to carve;
	 * it is added after the biomes' own carvers, so their random seeds don't move.
	 */
	public static void register() {
		BiomeModifications.addCarver(
				overworld().and(context -> EternalReturnConfig.get().worldgen.debugTunnel),
				GenerationStep.Carver.AIR,
				DEBUG_TUNNEL);
		BiomeModifications.addCarver(overworld(), GenerationStep.Carver.AIR, CAVES);
		// Mushrooms in caves (Eternal Return worlds only: they carry eternalreturn:eternal_return_only), last of the
		// plants in every biome, so no other feature's place in the decoration order moves.
		for (String mushroom : java.util.List.of("cave_brown_mushroom", "cave_red_mushroom")) {
			BiomeModifications.addFeature(overworld().and(context -> EternalReturnConfig.get().worldgen.caveMushrooms),
					GenerationStep.Feature.VEGETAL_DECORATION, RegistryKey.of(RegistryKeys.PLACED_FEATURE, EternalReturn.id(mushroom)));
		}
		// Clutter: boulders (Eternal Return worlds only).
		com.eternalreturn.worldgen.clutter.Clutter.register();
		// The oceans' depth zones and the coasts (Eternal Return worlds only).
		com.eternalreturn.worldgen.ocean.Oceans.register();
		// The magma caves' lava pools (their placed features are in the cave biome, eternalreturn:sub/magma_cave_pools).
		com.eternalreturn.worldgen.caves.MagmaPoolFeature.register();
		com.eternalreturn.worldgen.caves.CaveSurfacePlacement.register();
		// The caves' water: subterranean seas and underground rivers (Eternal Return worlds only), last of the lakes step.
		com.eternalreturn.worldgen.caves.CaveWaterFeature.register();
		// The mossy caves' hanging vines.
		com.eternalreturn.worldgen.caves.HangingVinesFeature.register();
		// Terrain landmarks: arches, spires, pillars, craters, lava flows, volcanoes, glaciers, ice walls (structures).
		com.eternalreturn.worldgen.landmarks.Landmarks.register();
		com.eternalreturn.worldgen.structures.ShipwreckTreasure.register();
		// Biome variants: peaks, edges and rivers (the built-in pack that puts them in their bases' tags).
		com.eternalreturn.worldgen.variants.BiomeVariants.register();
		// Biome tree tables: saplings and generated trees by biome (Eternal Return worlds only).
		com.eternalreturn.worldgen.trees.BiomeTrees.register();
		// Climate rules: deep snow, snow through leaves, thick ice, cold lava crusts, fog tints (Eternal Return worlds only).
		com.eternalreturn.worldgen.climate.Climate.register();
		com.eternalreturn.worldgen.personality.PersonalitySync.register();
		// The foliage blocks' patches and cactus flowers (Eternal Return worlds only), last of the plants.
		com.eternalreturn.worldgen.foliage.FoliagePatches.register();
		// The outer End: islands, megastructures, chorus on the islands (Eternal Return's End only).
		com.eternalreturn.worldgen.end.OuterEnd.register();
	}

	/**
	 * Every overworld biome, the biome variants included. Moderner Beta's list of the biomes a world can produce misses the deep
	 * cold, deep frozen and deep lukewarm oceans its ocean climate step makes (Eternal Return has them), so
	 * those are named outright; they are vanilla overworld biomes anyway, so nothing changes elsewhere.
	 */
	public static java.util.function.Predicate<net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext> overworld() {
		return BiomeSelectors.foundInOverworld().or(com.eternalreturn.worldgen.variants.BiomeVariants.any()).or(BiomeSelectors.includeByKey(
				net.minecraft.world.biome.BiomeKeys.DEEP_COLD_OCEAN, net.minecraft.world.biome.BiomeKeys.DEEP_FROZEN_OCEAN,
				net.minecraft.world.biome.BiomeKeys.DEEP_LUKEWARM_OCEAN));
	}
}
