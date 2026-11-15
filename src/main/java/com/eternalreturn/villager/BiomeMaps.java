package com.eternalreturn.villager;

import com.eternalreturn.EternalReturn;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.map.MapDecorationTypes;
import net.minecraft.item.map.MapState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.util.math.random.Random;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOffers;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Cartographers sell maps to biomes: one at each level from novice to expert (8, 10, 12 and 14 emeralds, and a compass),
 * each to a biome picked at random from those within SEARCH_RADIUS blocks of the cartographer (sampled every STEP blocks at
 * sea level), other than the one it stands in, each map to a different biome. The search takes about a second in an
 * Eternal Return world, once per 256-block square (remembered after). The map is an explorer map of the nearest
 * spot of that biome with a red X on it, named for the biome ("Badlands Map"); the biome is kept on the map (component
 * eternalreturn:map_biome). Rivers and beaches aren't offered. No biome found: no offer, as a structure map that finds
 * nothing.
 */
public final class BiomeMaps {
	public static final int SEARCH_RADIUS = 2048;
	public static final int STEP = 128;
	/** Searches remembered per world, by the 256-block square the cartographer stands in (a village's share one). */
	private static final Map<String, Map<RegistryKey<Biome>, BlockPos>> SEARCHES = java.util.Collections.synchronizedMap(
			new java.util.LinkedHashMap<>(16, 0.75F, true) {
				@Override
				protected boolean removeEldestEntry(Map.Entry<String, Map<RegistryKey<Biome>, BlockPos>> eldest) {
					return this.size() > 64;
				}
			});
	/** Biomes first met nearer than this are too close to sell a map to. */
	public static final int MIN_DISTANCE = 96;
	public static final ComponentType<Identifier> MAP_BIOME = Registry.register(Registries.DATA_COMPONENT_TYPE, EternalReturn.id("map_biome"),
			ComponentType.<Identifier>builder().codec(Identifier.CODEC).packetCodec(Identifier.PACKET_CODEC).build());
	/** Grid offsets within the search radius, nearest first. */
	private static final List<int[]> OFFSETS = new ArrayList<>();

	static {
		int cells = SEARCH_RADIUS / STEP;
		for (int x = -cells; x <= cells; x++) {
			for (int z = -cells; z <= cells; z++) {
				if (x * x + z * z <= cells * cells) {
					OFFSETS.add(new int[]{x * STEP, z * STEP});
				}
			}
		}
		OFFSETS.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
	}

	private BiomeMaps() {
	}

	/** Emeralds a biome map costs at each cartographer level, 1 to 4 (with a compass). */
	public static final int[] PRICES = {8, 10, 12, 14};

	public static void register() {
	}

	/**
	 * A cartographer reaching a level from novice to expert adds a biome map to his trades (VillagerEntityMixin, after the
	 * level's own trades), always, besides whatever he picked from the pool.
	 */
	public static void levelUp(net.minecraft.entity.passive.VillagerEntity villager) {
		int level = villager.getVillagerData().getLevel();
		if (villager.getWorld().isClient || villager.getVillagerData().getProfession() != VillagerProfession.CARTOGRAPHER || level < 1 || level > PRICES.length) {
			return;
		}
		TradeOffer offer = new Factory(PRICES[level - 1]).create(villager, villager.getRandom());
		if (offer != null) {
			villager.getOffers().add(offer);
		}
	}

	/**
	 * Each biome near this spot (not the one at it, nor rivers, beaches and the biome variants' edges and rivers) and the
	 * nearest sampled spot of it. Sampling a biome is slow in Eternal Return worlds (a millisecond or so: the variants need
	 * the terrain's height), so a search (about 800 samples) is remembered for its 256-block square.
	 */
	public static Map<RegistryKey<Biome>, BlockPos> nearbyBiomes(ServerWorld world, BlockPos home) {
		String key = world.getRegistryKey().getValue() + "/" + world.getSeed() + "/" + (home.getX() >> 8) + "," + (home.getZ() >> 8);
		return new LinkedHashMap<>(SEARCHES.computeIfAbsent(key, k -> search(world, home)));
	}

	private static Map<RegistryKey<Biome>, BlockPos> search(ServerWorld world, BlockPos home) {
		BiomeSource source = world.getChunkManager().getChunkGenerator().getBiomeSource();
		var sampler = world.getChunkManager().getNoiseConfig().getMultiNoiseSampler();
		int y = BiomeCoords.fromBlock(world.getSeaLevel());
		RegistryEntry<Biome> here = source.getBiome(BiomeCoords.fromBlock(home.getX()), y, BiomeCoords.fromBlock(home.getZ()), sampler);
		Map<RegistryKey<Biome>, BlockPos> found = new LinkedHashMap<>();
		List<RegistryKey<Biome>> tooClose = new ArrayList<>();
		for (int[] offset : OFFSETS) {
			int x = home.getX() + offset[0];
			int z = home.getZ() + offset[1];
			RegistryEntry<Biome> biome = source.getBiome(BiomeCoords.fromBlock(x), y, BiomeCoords.fromBlock(z), sampler);
			Optional<RegistryKey<Biome>> key = biome.getKey();
			if (key.isEmpty() || biome.matchesKey(here.getKey().orElse(null)) || biome.isIn(BiomeTags.IS_RIVER) || biome.isIn(BiomeTags.IS_BEACH)
					|| key.get().getValue().getPath().endsWith("_edge") || key.get().getValue().getPath().endsWith("_river")
					|| found.containsKey(key.get()) || tooClose.contains(key.get())) {
				continue;
			}
			if (offset[0] * offset[0] + offset[1] * offset[1] < MIN_DISTANCE * MIN_DISTANCE) {
				tooClose.add(key.get());
			} else {
				found.put(key.get(), new BlockPos(x, world.getSeaLevel(), z));
			}
		}
		return found;
	}

	/** A map to this biome's spot. */
	public static ItemStack map(ServerWorld world, RegistryKey<Biome> biome, BlockPos at) {
		ItemStack map = FilledMapItem.createMap(world, at.getX(), at.getZ(), (byte) 2, true, true);
		FilledMapItem.fillExplorationMap(world, map);
		MapState.addDecorationsNbt(map, at, "+", MapDecorationTypes.TARGET_X);
		map.set(DataComponentTypes.ITEM_NAME, Text.translatable("filled_map.eternalreturn.biome",
				Text.translatable(Util.createTranslationKey("biome", biome.getValue()))));
		map.set(MAP_BIOME, biome.getValue());
		return map;
	}

	public static final class Factory implements TradeOffers.Factory {
		private final int price;

		public Factory(int price) {
			this.price = price;
		}

		@Override
		public TradeOffer create(Entity entity, Random random) {
			if (!(entity.getWorld() instanceof ServerWorld world)) {
				return null;
			}
			Map<RegistryKey<Biome>, BlockPos> biomes = nearbyBiomes(world, entity.getBlockPos());
			// Not a biome this cartographer already sells a map to.
			if (entity instanceof MerchantEntity merchant) {
				for (TradeOffer offer : merchant.getOffers()) {
					Identifier sold = offer.getSellItem().get(MAP_BIOME);
					if (sold != null) {
						biomes.keySet().removeIf(key -> key.getValue().equals(sold));
					}
				}
			}
			if (biomes.isEmpty()) {
				return null;
			}
			List<RegistryKey<Biome>> keys = new ArrayList<>(biomes.keySet());
			RegistryKey<Biome> biome = keys.get(random.nextInt(keys.size()));
			return new TradeOffer(new TradedItem(Items.EMERALD, this.price), Optional.of(new TradedItem(Items.COMPASS)),
					map(world, biome, biomes.get(biome)), 12, 10, 0.2F);
		}
	}
}
