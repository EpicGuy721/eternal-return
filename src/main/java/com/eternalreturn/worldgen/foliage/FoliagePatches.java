package com.eternalreturn.worldgen.foliage;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.blocks.CactusArms;
import com.eternalreturn.blocks.Foliage;
import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.worldgen.WorldgenFeatures;
import com.eternalreturn.worldgen.personality.Personality;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The foliage blocks in Eternal Return worlds (Foliage): each biome's patches of wildflowers, clovers, bushes, red
 * shrubs and dry grass, and flowers on top of its cacti, from data/eternalreturn/eternalreturn/foliage.json
 * (hand-written and meant to be tuned: a biome family or biome id to its entries, each a block and how many patches a
 * chunk has, or for the cactus flower the chance each cactus top flowers; "floor", a block tag, keeps it to that ground, as
 * dry grass to sand). Patches are small and few: the foliage is an accent, not a carpet. Peaks, edges and rivers take their base's
 * (by family). With personality rolls on, each patch of land has more or less of each (0.4 to 1.6 times, a rare
 * patch 1.5). Flowerbeds come as 1 to 4, turned any way. The feature runs once a chunk, last of the plants (after the
 * cacti, so it finds them), in Eternal Return worlds only (its placed feature carries eternalreturn:eternal_return_only).
 */
public class FoliagePatches extends Feature<DefaultFeatureConfig> {
	/** The roll's stream for each block's amount. */
	private static final int FOLIAGE = 410;
	/** How far a patch spreads from its middle. */
	private static final int SPREAD = 4;
	/** How high up a log an "on": "logs" entry may grow: the ground's layer and the two above it. */
	private static final int LOG_HEIGHT = 3;

	/** One entry: a block and how many patches a chunk has (or, for the cactus flower, the chance a cactus top flowers). */
	public record Entry(Block block, float amount, int tries, @org.jetbrains.annotations.Nullable net.minecraft.registry.tag.TagKey<Block> floor,
			boolean onLogs) {
	}

	public static final FoliagePatches FEATURE = Registry.register(Registries.FEATURE, EternalReturn.id("foliage_patches"), new FoliagePatches());
	private static volatile Map<String, List<Entry>> table = Map.of();
	/** How many of each block were placed as the world was made (for the tests). */
	public static final Map<Block, AtomicInteger> PLACED = new ConcurrentHashMap<>();

	public FoliagePatches() {
		super(DefaultFeatureConfig.CODEC);
	}

	public static void register() {
		ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public Identifier getFabricId() {
				return EternalReturn.id("foliage");
			}

			@Override
			public void reload(ResourceManager manager) {
				load(manager);
			}
		});
		// Last of the plants in every biome (after the accents), so no other feature's place in the decoration order moves.
		BiomeModifications.addFeature(WorldgenFeatures.overworld().and(context -> EternalReturnConfig.get().worldgen.foliagePatches),
				GenerationStep.Feature.VEGETAL_DECORATION, RegistryKey.of(RegistryKeys.PLACED_FEATURE, EternalReturn.id("foliage_patches")));
	}

	static void load(ResourceManager manager) {
		Map<String, List<Entry>> loaded = new HashMap<>();
		for (Map.Entry<Identifier, List<Resource>> file : manager.findAllResources("eternalreturn", id -> id.getPath().equals("eternalreturn/foliage.json")).entrySet()) {
			for (Resource resource : file.getValue()) {
				try (Reader reader = resource.getReader()) {
					JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
					for (Map.Entry<String, JsonElement> biome : json.getAsJsonObject("biomes").entrySet()) {
						List<Entry> entries = new ArrayList<>();
						for (JsonElement element : biome.getValue().getAsJsonArray()) {
							JsonObject entry = element.getAsJsonObject();
							Identifier id = Identifier.of(entry.get("block").getAsString());
							if (!Registries.BLOCK.containsId(id)) {
								// "optional": another mod's block (Vanilla Backport's bushy wildflowers), skipped quietly without it.
								if (!entry.has("optional") || !entry.get("optional").getAsBoolean()) {
									EternalReturn.LOGGER.warn("Foliage table: no block {} (biome {})", id, biome.getKey());
								}
								continue;
							}
							Block block = Registries.BLOCK.get(id);
							float amount = entry.get(block == Foliage.CACTUS_FLOWER ? "chance" : "per_chunk").getAsFloat();
							// "on": "logs": grows on the side of a tree trunk or fallen log (Vanilla Backport's shelf mushroom).
							boolean onLogs = entry.has("on") && entry.get("on").getAsString().equals("logs");
							int tries = entry.has("tries") ? entry.get("tries").getAsInt() : onLogs ? 24 : defaultTries(block);
							net.minecraft.registry.tag.TagKey<Block> floor = entry.has("floor")
									? net.minecraft.registry.tag.TagKey.of(RegistryKeys.BLOCK, Identifier.of(entry.get("floor").getAsString().replace("#", ""))) : null;
							entries.add(new Entry(block, amount, tries, floor, onLogs));
						}
						loaded.put(biome.getKey(), List.copyOf(entries));
					}
				} catch (Exception e) {
					EternalReturn.LOGGER.error("Couldn't read the foliage table {}", file.getKey(), e);
				}
			}
		}
		table = Map.copyOf(loaded);
	}

	private static int defaultTries(Block block) {
		if (block instanceof FlowerbedBlock) {
			return 10;
		}
		return block == Foliage.SHORT_DRY_GRASS ? 10 : block == Foliage.TALL_DRY_GRASS ? 5 : 3;
	}

	/** The table as loaded: biome or family id to its entries (for the tests). */
	public static Map<String, List<Entry>> table() {
		return table;
	}

	/** A biome's entries: its family's (a peak, edge or river as its base), else its own; empty for none. */
	public static List<Entry> entriesOf(Identifier biome) {
		List<Entry> list = table.get(Personality.family(biome).toString());
		return list != null ? list : table.getOrDefault(biome.toString(), List.of());
	}

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		StructureWorldAccess world = context.getWorld();
		Random random = context.getRandom();
		ChunkPos chunk = new ChunkPos(context.getOrigin());
		int cx = chunk.getStartX() + 8;
		int cz = chunk.getStartZ() + 8;
		int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, cx, cz);
		RegistryEntry<Biome> biome = world.getBiomeForNoiseGen(BiomeCoords.fromBlock(cx), BiomeCoords.fromBlock(top), BiomeCoords.fromBlock(cz));
		Identifier id = biome.getKey().map(key -> key.getValue()).orElse(null);
		if (id == null) {
			return false;
		}
		List<Entry> entries = entriesOf(id);
		if (entries.isEmpty()) {
			return false;
		}
		Personality.Roll roll = EternalReturnConfig.get().worldgen.personalityRolls ? Personality.at(Personality.salt(world.getSeed()), id, cx, cz) : null;
		boolean placed = false;
		for (Entry entry : entries) {
			float amount = entry.amount();
			if (roll != null) {
				amount *= roll.rare() ? 1.5F : (float) (0.4 + 1.2 * roll.unit(FOLIAGE, Registries.BLOCK.getId(entry.block()).toString()));
			}
			if (entry.block() == Foliage.CACTUS_FLOWER) {
				placed |= this.cactusFlowers(world, random, chunk, amount);
				continue;
			}
			// Whole patches, and one more with the fraction's chance.
			int patches = (int) amount + (random.nextFloat() < amount - (int) amount ? 1 : 0);
			for (int i = 0; i < patches; i++) {
				placed |= this.patch(world, random, chunk.getStartX() + 2 + random.nextInt(12), chunk.getStartZ() + 2 + random.nextInt(12), entry);
			}
		}
		return placed;
	}

	/**
	 * A patch on old wood: tries spots around a middle, each in the open air no more than two blocks above the ground
	 * beside a log (a fallen log on the ground, or the foot of a trunk), facing out from it, at a random stage of growth.
	 * Shelf mushrooms keep to the damp, rotting wood near the ground, not up the trees.
	 */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private boolean onLogs(StructureWorldAccess world, Random random, int x, int z, Entry entry) {
		boolean placed = false;
		List<Direction> sides = new ArrayList<>(4);
		for (int i = 0; i < entry.tries(); i++) {
			int px = x + random.nextInt(SPREAD + 1) - random.nextInt(SPREAD + 1);
			int pz = z + random.nextInt(SPREAD + 1) - random.nextInt(SPREAD + 1);
			int ground = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, px, pz);
			// The lowest open spot up this column, up to two blocks above the ground, with a log beside it.
			BlockPos pos = null;
			for (int dy = 0; dy < LOG_HEIGHT && pos == null; dy++) {
				BlockPos at = new BlockPos(px, ground + random.nextInt(LOG_HEIGHT - dy) + dy, pz);
				if (!world.isAir(at)) {
					continue;
				}
				sides.clear();
				for (Direction side : Direction.Type.HORIZONTAL) {
					if (world.getBlockState(at.offset(side)).isIn(net.minecraft.registry.tag.BlockTags.LOGS)) {
						sides.add(side);
					}
				}
				if (!sides.isEmpty()) {
					pos = at;
				}
			}
			if (pos == null) {
				continue;
			}
			Direction side = sides.get(random.nextInt(sides.size()));
			BlockState state = entry.block().getDefaultState();
			for (net.minecraft.state.property.Property<?> property : state.getProperties()) {
				if (property.getName().equals("facing") && property.getValues().contains(side.getOpposite())) {
					state = state.with((net.minecraft.state.property.Property) property, side.getOpposite());
				} else if (property.getName().equals("age") && property instanceof net.minecraft.state.property.IntProperty age) {
					List<Integer> ages = new ArrayList<>(age.getValues());
					state = state.with(age, ages.get(random.nextInt(ages.size())));
				}
			}
			if (state.canPlaceAt(world, pos)) {
				world.setBlockState(pos, state, Block.NOTIFY_LISTENERS);
				PLACED.computeIfAbsent(entry.block(), block -> new AtomicInteger()).incrementAndGet();
				placed = true;
			}
		}
		return placed;
	}

	/** Another mod's flowerbed (Vanilla Backport's bushy wildflowers and leaf litter, not FlowerbedBlocks): 1 to 4, turned at random. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static BlockState flowerbedLike(BlockState state, Random random) {
		for (net.minecraft.state.property.Property<?> property : state.getProperties()) {
			if ((property.getName().equals("flower_amount") || property.getName().equals("segment_amount")) && property instanceof net.minecraft.state.property.IntProperty amount) {
				int max = amount.getValues().stream().mapToInt(Integer::intValue).max().orElse(1);
				state = state.with(amount, 1 + random.nextInt(max));
			} else if (property.getName().equals("facing") && property.getValues().contains(Direction.NORTH)) {
				state = state.with((net.minecraft.state.property.Property) property, Direction.Type.HORIZONTAL.random(random));
			}
		}
		return state;
	}

	/** One patch: tries spots around a middle, each on the ground there, kept where the block can stand in open air. */
	private boolean patch(StructureWorldAccess world, Random random, int x, int z, Entry entry) {
		if (entry.onLogs()) {
			return this.onLogs(world, random, x, z, entry);
		}
		boolean placed = false;
		for (int i = 0; i < entry.tries(); i++) {
			int px = x + random.nextInt(SPREAD + 1) - random.nextInt(SPREAD + 1);
			int pz = z + random.nextInt(SPREAD + 1) - random.nextInt(SPREAD + 1);
			BlockPos pos = new BlockPos(px, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, px, pz), pz);
			BlockState state = entry.block().getDefaultState();
			if (entry.block() instanceof FlowerbedBlock) {
				state = state.with(FlowerbedBlock.FLOWER_AMOUNT, 1 + random.nextInt(4)).with(FlowerbedBlock.FACING, Direction.Type.HORIZONTAL.random(random));
			} else {
				state = flowerbedLike(state, random);
			}
			if (world.isAir(pos) && world.getFluidState(pos.down()).isEmpty() && (entry.floor() == null || world.getBlockState(pos.down()).isIn(entry.floor()))
					&& state.canPlaceAt(world, pos)) {
				world.setBlockState(pos, state, Block.NOTIFY_LISTENERS);
				PLACED.computeIfAbsent(entry.block(), block -> new AtomicInteger()).incrementAndGet();
				placed = true;
			}
		}
		return placed;
	}

	/** Each cactus top in the chunk (a cactus or cactus arm with open air above) flowers with this chance. */
	private boolean cactusFlowers(StructureWorldAccess world, Random random, ChunkPos chunk, float chance) {
		boolean placed = false;
		BlockState flower = Foliage.CACTUS_FLOWER.getDefaultState();
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int dx = 0; dx < 16; dx++) {
			for (int dz = 0; dz < 16; dz++) {
				int x = chunk.getStartX() + dx;
				int z = chunk.getStartZ() + dz;
				pos.set(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) - 1, z);
				BlockState below = world.getBlockState(pos);
				if (!below.isOf(Blocks.CACTUS) && !CactusArms.isArm(below)) {
					continue;
				}
				pos.move(Direction.UP);
				if (random.nextFloat() < chance && world.isAir(pos) && flower.canPlaceAt(world, pos)) {
					world.setBlockState(pos, flower, Block.NOTIFY_LISTENERS);
					PLACED.computeIfAbsent(Foliage.CACTUS_FLOWER, block -> new AtomicInteger()).incrementAndGet();
					placed = true;
				}
			}
		}
		return placed;
	}
}
