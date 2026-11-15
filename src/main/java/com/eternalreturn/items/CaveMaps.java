package com.eternalreturn.items;

import com.eternalreturn.EternalReturn;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.map.MapState;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The cave map, drawn the way TheMasterCaver's World (TMCW) draws its cave maps. An empty map and a torch make an empty
 * one (it looks like a normal map); used, it becomes a map of the 128 x 128 blocks round you. As you carry it, it sweeps
 * the columns within REACH blocks of you as a normal map sweeps the surface (a sixteenth of them a tick), and each column
 * is either:
 * <ul>
 * <li>a mapped cave: going down from the column's roof (its highest solid block that isn't wood or leaves, or sea level if
 * that is lower), the first open spot lit to LIT or more by block light, standing on a block that shows on maps, and joined
 * to a light (block tag eternalreturn:cave_map_lights: torches, lanterns, campfires) within TORCH_REACH blocks walking
 * through anything that isn't a full solid block. It is drawn in its floor's map colour (water blue, lava red), and the
 * light itself as a bright yellow dot; plants and other things without a solid shape aren't drawn;</li>
 * <li>a dark cave (the owner's wish beyond TMCW, so the map shows caves still to explore): failing a lit one, the open spot
 * on a floor nearest the holder's height (within DARK_DEPTH) under the roof, drawn in its floor's colour at the darkest
 * shade;</li>
 * <li>or black: solid rock.</li>
 * </ul>
 * Each map pixel takes the commonest colour of the columns under it (a mapped one wins over black more easily), and is
 * shaded as the surface map shades hills: lighter where the cave floor rises toward the north, darker where it falls, with a
 * dither. The ring at the edge of the sweep fills in a checkerboard first, as TMCW's does. What it has drawn stays as you
 * move on. It is vanilla's filled map with a marker on the item (component eternalreturn:cave_map), so copying, locking,
 * zooming and item frames work as for any map (CaveMapColorsMixin swaps in the drawing).
 */
public final class CaveMaps {
	public static final ComponentType<Unit> CAVE_MAP_MARK = Registry.register(Registries.DATA_COMPONENT_TYPE, EternalReturn.id("cave_map"),
			ComponentType.<Unit>builder().codec(Unit.CODEC).packetCodec(PacketCodec.unit(Unit.INSTANCE)).build());
	public static final Item CAVE_MAP = Registry.register(Registries.ITEM, EternalReturn.id("cave_map"), new CaveMapItem(new Item.Settings()));
	public static final TagKey<Block> LIGHTS = TagKey.of(RegistryKeys.BLOCK, EternalReturn.id("cave_map_lights"));
	/** How far round the holder the sweep reaches (TMCW: 32). */
	public static final int REACH = 32;
	/** How far (walking, sideways and up and down added up) a mapped spot may be from a light (TMCW: 8). */
	public static final int TORCH_REACH = 8;
	/** Block light from this up counts as lit (TMCW's threshold). */
	public static final int LIT = 6;
	/** Ticks the lit spots found round a holder are kept before they're looked for again. */
	public static final int REFRESH = 16;

	/** The lit spots joined to a light round each holder, by column (x, z), with their heights. */
	private record Lit(long time, BlockPos centre, Long2ObjectOpenHashMap<IntArrayList> columns) {
	}

	private static final Map<PlayerEntity, Lit> LIT_SPOTS = new WeakHashMap<>();

	private CaveMaps() {
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.addAfter(Items.MAP, CAVE_MAP));
	}

	public static boolean isCaveMap(ItemStack stack) {
		return stack.contains(CAVE_MAP_MARK);
	}

	/** A filled cave map of the area round the player. */
	public static ItemStack create(World world, PlayerEntity player) {
		ItemStack map = FilledMapItem.createMap(world, player.getBlockX(), player.getBlockZ(), (byte) 0, true, false);
		map.set(CAVE_MAP_MARK, Unit.INSTANCE);
		map.set(DataComponentTypes.ITEM_NAME, Text.translatable("item.eternalreturn.filled_cave_map"));
		return map;
	}

	public static class CaveMapItem extends Item {
		public CaveMapItem(Item.Settings settings) {
			super(settings);
		}

		@Override
		public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
			ItemStack stack = user.getStackInHand(hand);
			if (world.isClient) {
				return TypedActionResult.success(stack);
			}
			stack.decrementUnlessCreative(1, user);
			user.incrementStat(Stats.USED.getOrCreateStat(this));
			world.playSoundFromEntity(null, user, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, user.getSoundCategory(), 1.0F, 1.0F);
			ItemStack map = create(world, user);
			if (stack.isEmpty()) {
				return TypedActionResult.consume(map);
			}
			if (!user.getInventory().insertStack(map.copy())) {
				user.dropItem(map, false);
			}
			return TypedActionResult.consume(stack);
		}
	}

	/** Blocks that show on the map (a floor): solid ones with a map colour, and water and lava. */
	static boolean shows(BlockState state, ServerWorld world, BlockPos pos) {
		if (state.getFluidState().isIn(FluidTags.WATER) || state.getFluidState().isIn(FluidTags.LAVA)) {
			return true;
		}
		return state.getMapColor(world, pos) != MapColor.CLEAR && !state.getCollisionShape(world, pos).isEmpty();
	}

	/** Wood and leaves don't make a roof (so trees don't count as cover). */
	private static boolean roofing(BlockState state, ServerWorld world, BlockPos pos) {
		return state.isOpaqueFullCube(world, pos) && !state.isIn(BlockTags.LOGS) && !state.isIn(BlockTags.LEAVES) && !state.isIn(BlockTags.PLANKS);
	}

	/** In place of FilledMapItem.updateColors for a cave map. */
	public static void updateColors(World world, Entity entity, MapState state) {
		if (!(world instanceof ServerWorld server) || world.getRegistryKey() != state.dimension || !(entity instanceof PlayerEntity player)) {
			return;
		}
		Lit lit = LIT_SPOTS.get(player);
		if (lit == null || world.getTime() - lit.time() >= REFRESH || world.getTime() < lit.time()
				|| lit.centre().getSquaredDistance(player.getBlockPos()) > 64) {
			lit = new Lit(world.getTime(), player.getBlockPos(), litSpots(server, player.getBlockPos()));
			LIT_SPOTS.put(player, lit);
		}
		MapState.PlayerUpdateTracker tracker = state.getPlayerSyncData(player);
		tracker.field_131++;
		sweep(server, state, player.getBlockX(), player.getBlockY(), player.getBlockZ(), lit.columns(), tracker.field_131 & 15);
	}

	/**
	 * Every spot joined to a light near this spot: from each light (eternalreturn:cave_map_lights) in the chunks round it, a
	 * walk of TORCH_REACH steps through anything that isn't a full solid block.
	 */
	static Long2ObjectOpenHashMap<IntArrayList> litSpots(ServerWorld world, BlockPos centre) {
		Long2ObjectOpenHashMap<IntArrayList> columns = new Long2ObjectOpenHashMap<>();
		LongOpenHashSet seen = new LongOpenHashSet();
		int chunks = (REACH + TORCH_REACH + 15) >> 4;
		ChunkPos home = new ChunkPos(centre);
		BlockPos.Mutable at = new BlockPos.Mutable();
		BlockPos.Mutable next = new BlockPos.Mutable();
		for (int cx = home.x - chunks; cx <= home.x + chunks; cx++) {
			for (int cz = home.z - chunks; cz <= home.z + chunks; cz++) {
				WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
				if (chunk == null) {
					continue;
				}
				ChunkSection[] sections = chunk.getSectionArray();
				for (int s = 0; s < sections.length; s++) {
					ChunkSection section = sections[s];
					if (section.isEmpty() || !section.hasAny(block -> block.isIn(LIGHTS))) {
						continue;
					}
					int baseY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(s));
					for (int i = 0; i < 4096; i++) {
						int x = i & 15;
						int z = (i >> 4) & 15;
						int y = i >> 8;
						if (!section.getBlockState(x, y, z).isIn(LIGHTS)) {
							continue;
						}
						BlockPos light = new BlockPos(chunk.getPos().getStartX() + x, baseY + y, chunk.getPos().getStartZ() + z);
						walk(world, light, seen, columns, at, next);
					}
				}
			}
		}
		for (IntArrayList heights : columns.values()) {
			heights.sort((a, b) -> Integer.compare(b, a));
		}
		return columns;
	}

	private static void walk(ServerWorld world, BlockPos light, LongOpenHashSet seen, Long2ObjectOpenHashMap<IntArrayList> columns, BlockPos.Mutable at,
			BlockPos.Mutable next) {
		LongOpenHashSet here = new LongOpenHashSet();
		LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
		queue.enqueue(light.asLong());
		here.add(light.asLong());
		while (!queue.isEmpty()) {
			at.set(queue.dequeueLong());
			if (seen.add(at.asLong())) {
				columns.computeIfAbsent(ChunkPos.toLong(at.getX(), at.getZ()), c -> new IntArrayList()).add(at.getY());
			}
			for (Direction side : Direction.values()) {
				next.set(at, side);
				if (light.getManhattanDistance(next) > TORCH_REACH || next.getY() <= world.getBottomY() || next.getY() >= world.getTopY()
						|| !here.add(next.asLong())) {
					continue;
				}
				WorldChunk chunk = world.getChunkManager().getWorldChunk(next.getX() >> 4, next.getZ() >> 4);
				if (chunk != null && !chunk.getBlockState(next).isOpaqueFullCube(world, next)) {
					queue.enqueue(next.asLong());
				}
			}
		}
	}

	/** One pass of the sweep: the map's columns whose x falls on this tick's sixteenth, within REACH of the holder. */
	static void sweep(ServerWorld world, MapState state, int holderX, int holderY, int holderZ, Long2ObjectOpenHashMap<IntArrayList> lit, int phase) {
		int scale = 1 << Math.min(state.scale, 4);
		int px = Math.floorDiv(holderX - state.centerX, scale) + 64;
		int pz = Math.floorDiv(holderZ - state.centerZ, scale) + 64;
		int reach = REACH / scale;
		int outer = (reach + 1) * (reach + 1);
		int inner = state.scale >= 3 ? reach * reach : (reach - 1) * (reach - 1);
		int black = MapColor.BLACK.id;
		// Counted by colour and kind: colour + 64 x (LIT_FLOOR, DARK_FLOOR or LIGHT).
		int[] counts = new int[64 * 3];
		int[] kind = new int[1];
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (int x = px - reach + 1; x < px + reach; x++) {
			if ((x & 15) != phase || x < 0 || x >= 128) {
				continue;
			}
			double previous = 0.0;
			for (int z = pz - reach; z < pz + reach; z++) {
				if (z < -1 || z >= 128) {
					continue;
				}
				boolean checker = ((x + z) & 1) != 0;
				int distance = (x - px) * (x - px) + (z - pz) * (z - pz);
				if (distance > outer) {
					continue;
				}
				int blockX0 = (state.centerX / scale + x - 64) * scale;
				int blockZ0 = (state.centerZ / scale + z - 64) * scale;
				WorldChunk chunk = world.getChunkManager().getWorldChunk(blockX0 >> 4, blockZ0 >> 4);
				if (chunk == null || chunk.isEmpty()) {
					continue;
				}
				java.util.Arrays.fill(counts, 0);
				double height = 0.0;
				boolean mapped = false;
				boolean light = false;
				for (int dx = 0; dx < scale; dx++) {
					for (int dz = 0; dz < scale; dz++) {
						int key = black;
						int y = column(world, chunk, blockX0 + dx, blockZ0 + dz, holderY, lit, at, kind);
						if (y != Integer.MIN_VALUE) {
							key = (kind[0] == LIGHT ? MapColor.YELLOW.id : floorColour(world, at.set(blockX0 + dx, y - 1, blockZ0 + dz)).id) + 64 * kind[0];
							mapped = true;
							light |= kind[0] == LIGHT;
						} else {
							y = world.getBottomY();
						}
						height += (double) y / (scale * scale);
						counts[key]++;
					}
				}
				if (mapped) {
					counts[black] >>= 1;
				}
				// A light anywhere under the pixel shows as its dot; else the commonest.
				int best = light ? MapColor.YELLOW.id + 64 * LIGHT : black;
				for (int c = 0; c < counts.length && !light; c++) {
					if (counts[c] > counts[best]) {
						best = c;
					}
				}
				if (z >= 0 && distance < outer && (distance <= inner || checker)) {
					MapColor.Brightness shade;
					if (best / 64 == LIGHT) {
						shade = MapColor.Brightness.HIGH;
					} else if (best / 64 == DARK_FLOOR) {
						shade = MapColor.Brightness.LOWEST;
					} else {
						double slope = (height - previous) * 4.0 / (scale + 4) + ((checker ? 1 : 0) - 0.5) * 0.4;
						shade = slope > 0.6 ? MapColor.Brightness.HIGH : slope < -0.6 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
					}
					state.putColor(x, z, MapColor.get(best % 64).getRenderColorByte(shade));
				}
				previous = height;
			}
		}
	}

	/** Kinds of mapped spot: a lit floor joined to a light, a floor in the dark, a light (torch, lantern, campfire). */
	static final int LIT_FLOOR = 0;
	static final int DARK_FLOOR = 1;
	static final int LIGHT = 2;
	/** How far above and below the holder the dark caves are looked for. */
	public static final int DARK_DEPTH = 32;

	/**
	 * The height of the mapped spot in this column (at is left on its column), or MIN_VALUE for none; kind[0] says which
	 * kind it is. A lit spot joined to a light wins (the highest under the roof); else the open spot on a floor nearest the
	 * holder's height, within DARK_DEPTH, is a dark one.
	 */
	static int column(ServerWorld world, WorldChunk chunk, int x, int z, int holderY, Long2ObjectOpenHashMap<IntArrayList> lit, BlockPos.Mutable at,
			int[] kind) {
		WorldChunk here = (x >> 4) == chunk.getPos().x && (z >> 4) == chunk.getPos().z ? chunk : world.getChunkManager().getWorldChunk(x >> 4, z >> 4);
		if (here == null) {
			return Integer.MIN_VALUE;
		}
		// The roof: down from the top to the first solid block that isn't wood, but no lower than sea level.
		int floorLimit = world.getSeaLevel() - 1;
		int roof = MathHelper.clamp(here.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x & 15, z & 15), floorLimit, world.getTopY() - 1);
		if (roof > floorLimit) {
			roof--;
		}
		while (roof > floorLimit && !roofing(here.getBlockState(at.set(x, roof, z)), world, at)) {
			roof--;
		}
		IntArrayList heights = lit.get(ChunkPos.toLong(x, z));
		if (heights != null) {
			for (int i = 0; i < heights.size(); i++) {
				int spot = heights.getInt(i);
				if (spot > roof) {
					continue;
				}
				BlockState open = here.getBlockState(at.set(x, spot, z));
				if (world.getLightLevel(LightType.BLOCK, at) < LIT || shows(open, world, at)) {
					continue;
				}
				kind[0] = open.isIn(LIGHTS) ? LIGHT : LIT_FLOOR;
				at.setY(spot - 1);
				if (shows(here.getBlockState(at), world, at)) {
					return spot;
				}
			}
		}
		// No lit cave: the dark one nearest the holder's height.
		int best = Integer.MIN_VALUE;
		int top = Math.min(roof, holderY + DARK_DEPTH);
		int bottom = Math.max(world.getBottomY() + 1, holderY - DARK_DEPTH);
		boolean openShows = shows(here.getBlockState(at.set(x, top, z)), world, at);
		for (int y = top; y > bottom; y--) {
			BlockState open = here.getBlockState(at.set(x, y, z));
			boolean empty = !openShows && open.getCollisionShape(world, at).isEmpty();
			// The block below: the next spot up the loop, so read once.
			openShows = shows(here.getBlockState(at.set(x, y - 1, z)), world, at);
			if (empty && openShows
					&& (best == Integer.MIN_VALUE || Math.abs(y - holderY) < Math.abs(best - holderY))) {
				best = y;
			}
		}
		if (best == Integer.MIN_VALUE) {
			return best;
		}
		kind[0] = here.getBlockState(at.set(x, best, z)).isIn(LIGHTS) ? LIGHT : DARK_FLOOR;
		at.setY(best - 1);
		return best;
	}

	private static MapColor floorColour(ServerWorld world, BlockPos pos) {
		BlockState floor = world.getBlockState(pos);
		if (floor.getFluidState().isIn(FluidTags.WATER)) {
			return MapColor.WATER_BLUE;
		}
		MapColor colour = floor.getMapColor(world, pos);
		return colour == MapColor.CLEAR ? MapColor.STONE_GRAY : colour;
	}
}
