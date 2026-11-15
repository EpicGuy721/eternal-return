package com.eternalreturn.items;

import com.eternalreturn.EternalReturn;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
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
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The cave map, after TMCW's cave maps and Cave Survey's: an empty map and a torch make an empty one; used, it becomes a
 * map of the 128 x 128 blocks round you (as an empty map does) that maps the caves you can reach rather than the surface.
 * While you hold it, about every half second it searches the open space joined to where you stand (through air, water and
 * blocks you can walk through, never through rock: what's on the far side of a wall stays blank), up to REACH blocks
 * across and LEVELS up or down, and draws it from above:
 * <ul>
 * <li>a cave's floor in its own block's colour, lighter where it rises above your level and darker where it drops below,
 * so slopes and shafts read; each column shows the layer nearest your height, so caves stacked over each other show the
 * one you're in;</li>
 * <li>the floor dim where no light reaches (block light under LIT), full colour where torches have lit it, so what you've
 * lit up is what you've explored; the lights themselves bright (torches yellow, lava its own red);</li>
 * <li>water blue, and the rock round the open space as a dark outline;</li>
 * <li>open space out under the sky above sea level is left off (as in TMCW), so the surface round a cave mouth isn't mapped.</li>
 * </ul>
 * What it has drawn stays (moving on leaves the map filled in behind you), as a normal map's does. It is vanilla's filled
 * map with a marker on the item (component eternalreturn:cave_map), so it looks like a map, and copying, locking, zooming
 * and item frames work as for any map (CaveMapColorsMixin swaps in the drawing).
 */
public final class CaveMaps {
	public static final ComponentType<Unit> CAVE_MAP_MARK = Registry.register(Registries.DATA_COMPONENT_TYPE, EternalReturn.id("cave_map"),
			ComponentType.<Unit>builder().codec(Unit.CODEC).packetCodec(PacketCodec.unit(Unit.INSTANCE)).build());
	public static final Item CAVE_MAP = Registry.register(Registries.ITEM, EternalReturn.id("cave_map"), new CaveMapItem(new Item.Settings()));
	/** How far round the holder the search goes, sideways and up or down. */
	public static final int REACH = 32;
	public static final int LEVELS = 16;
	/** The most open blocks one search visits. */
	public static final int BUDGET = 60_000;
	/** Block light from this up counts as lit (TMCW's threshold, a little under where monsters stop spawning). */
	public static final int LIT = 6;
	/** Ticks between searches. */
	public static final int INTERVAL = 10;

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

	/** Open space the search goes through: anything without a full collision box (air, water, plants, torches, carpets). */
	static boolean open(BlockState state, ServerWorld world, BlockPos pos) {
		return !state.isOf(net.minecraft.block.Blocks.LAVA) && state.getCollisionShape(world, pos).isEmpty()
				|| state.getFluidState().isIn(FluidTags.WATER) && !state.isSolidBlock(world, pos);
	}

	/**
	 * The column's roof: the highest solid block in it that isn't part of a tree (scanning down from the top), below which
	 * open space counts as cave.
	 */
	static int roof(ServerWorld world, int x, int z) {
		BlockPos.Mutable at = new BlockPos.Mutable(x, world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
		for (; at.getY() > world.getBottomY(); at.move(Direction.DOWN)) {
			BlockState state = world.getBlockState(at);
			if (state.isOpaqueFullCube(world, at) && !state.isIn(BlockTags.LOGS) && !state.isIn(BlockTags.LEAVES)) {
				return at.getY();
			}
		}
		return world.getBottomY();
	}

	/** Whether an open block is cave: below sea level, or under its column's roof. */
	static boolean underground(ServerWorld world, BlockPos pos, it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap roofs) {
		if (pos.getY() < world.getSeaLevel()) {
			return true;
		}
		long column = net.minecraft.util.math.ChunkPos.toLong(pos.getX(), pos.getZ());
		int roof = roofs.computeIfAbsent(column, c -> roof(world, pos.getX(), pos.getZ()));
		return pos.getY() < roof;
	}

	/** In place of FilledMapItem.updateColors for a cave map (every INTERVAL ticks): searches round the holder and draws it. */
	public static void updateColors(World world, Entity entity, MapState state) {
		if (!(world instanceof ServerWorld server) || world.getRegistryKey() != state.dimension || !(entity instanceof PlayerEntity)
				|| (world.getTime() + entity.getId()) % INTERVAL != 0) {
			return;
		}
		draw(server, state, entity.getBlockPos());
	}

	/** One search from this spot, and its drawing. */
	public static void draw(ServerWorld world, MapState state, BlockPos from) {
		int scale = 1 << state.scale;
		int level = from.getY();
		// For each map pixel: the nearest-to-level open cave block found under it (y), and whether any rock bordered the search there.
		int[] best = new int[128 * 128];
		long[] floor = new long[128 * 128];
		boolean[] wall = new boolean[128 * 128];
		java.util.Arrays.fill(best, Integer.MIN_VALUE);
		LongOpenHashSet seen = new LongOpenHashSet();
		it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap roofs = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
		LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
		BlockPos.Mutable at = new BlockPos.Mutable();
		BlockPos.Mutable next = new BlockPos.Mutable();
		BlockPos start = from;
		if (!open(world.getBlockState(start), world, start)) {
			start = start.up();
		}
		queue.enqueue(start.asLong());
		seen.add(start.asLong());
		while (!queue.isEmpty() && seen.size() < BUDGET) {
			at.set(queue.dequeueLong());
			int pixel = pixel(state, scale, at.getX(), at.getZ());
			if (pixel >= 0 && underground(world, at, roofs)) {
				int old = best[pixel];
				if (old == Integer.MIN_VALUE || Math.abs(at.getY() - level) < Math.abs(old - level)) {
					best[pixel] = at.getY();
					floor[pixel] = at.asLong();
				}
			}
			for (Direction side : Direction.values()) {
				next.set(at, side);
				if (Math.abs(next.getX() - from.getX()) > REACH || Math.abs(next.getZ() - from.getZ()) > REACH || Math.abs(next.getY() - level) > LEVELS
						|| !loaded(world, next) || seen.contains(next.asLong())) {
					continue;
				}
				if (open(world.getBlockState(next), world, next)) {
					seen.add(next.asLong());
					queue.enqueue(next.asLong());
				} else if (side.getAxis().isHorizontal()) {
					int beside = pixel(state, scale, next.getX(), next.getZ());
					if (beside >= 0 && underground(world, at, roofs)) {
						wall[beside] = true;
					}
				}
			}
		}
		for (int i = 0; i < best.length; i++) {
			if (best[i] != Integer.MIN_VALUE) {
				state.putColor(i % 128, i / 128, colour(world, BlockPos.fromLong(floor[i]), level));
			} else if (wall[i]) {
				state.putColor(i % 128, i / 128, MapColor.BLACK.getRenderColorByte(MapColor.Brightness.LOW));
			}
		}
	}

	private static boolean loaded(ServerWorld world, BlockPos pos) {
		if (pos.getY() <= world.getBottomY() || pos.getY() >= world.getTopY()) {
			return false;
		}
		WorldChunk chunk = world.getChunkManager().getWorldChunk(ChunkSectionPos.getSectionCoord(pos.getX()), ChunkSectionPos.getSectionCoord(pos.getZ()));
		return chunk != null && !chunk.isEmpty();
	}

	/** The map pixel (x + z * 128) over this block, or -1 off the map. */
	static int pixel(MapState state, int scale, int x, int z) {
		int px = Math.floorDiv(x - state.centerX, scale) + 64;
		int pz = Math.floorDiv(z - state.centerZ, scale) + 64;
		return px < 0 || pz < 0 || px >= 128 || pz >= 128 ? -1 : px + pz * 128;
	}

	/** Colour of an open cave block seen from above: a light, water, or the floor under it, shaded for height and light. */
	public static byte colour(ServerWorld world, BlockPos pos, int level) {
		BlockState state = world.getBlockState(pos);
		boolean lit = world.getLightLevel(LightType.BLOCK, pos) >= LIT;
		if (state.getLuminance() > 0) {
			MapColor own = state.getMapColor(world, pos);
			return (own == MapColor.CLEAR ? MapColor.YELLOW : own).getRenderColorByte(MapColor.Brightness.HIGH);
		}
		if (state.getFluidState().isIn(FluidTags.WATER)) {
			return MapColor.WATER_BLUE.getRenderColorByte(lit ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW);
		}
		BlockPos below = pos.down();
		BlockState ground = world.getBlockState(below);
		if (ground.getLuminance() > 0) {
			MapColor own = ground.getMapColor(world, below);
			return (own == MapColor.CLEAR ? MapColor.YELLOW : own).getRenderColorByte(MapColor.Brightness.HIGH);
		}
		MapColor own = ground.getMapColor(world, below);
		if (own == MapColor.CLEAR) {
			own = MapColor.STONE_GRAY;
		}
		if (!lit) {
			return own.getRenderColorByte(MapColor.Brightness.LOWEST);
		}
		int rise = pos.getY() - level;
		MapColor.Brightness shade = rise >= 2 ? MapColor.Brightness.HIGH : rise <= -2 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
		return own.getRenderColorByte(shade);
	}
}
