package com.eternalreturn.items;

import com.eternalreturn.EternalReturn;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.MapColorComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.map.MapState;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The cave map: an empty map and a torch make one; used, it becomes a map of the 128 x 128 blocks round you (as an
 * empty map does) that draws one layer of blocks, the one at your feet when you used it (its tooltip says which), filling
 * in round you as you carry it like any map. Rock and other solid blocks are drawn dark in their own colour, open space
 * (caves) light blue-grey, water blue, and open space lit by a torch or other light warm cream, with the lights themselves
 * bright (torches yellow, lava red): what you've lit is what you've explored. It is vanilla's filled map with the level kept
 * on the item (component eternalreturn:cave_level), so copying, locking, zooming and item frames work as for any map
 * (CaveMapColorsMixin swaps in the drawing).
 */
public final class CaveMaps {
	public static final ComponentType<Integer> CAVE_LEVEL = Registry.register(Registries.DATA_COMPONENT_TYPE, EternalReturn.id("cave_level"),
			ComponentType.<Integer>builder().codec(Codec.INT).packetCodec(PacketCodecs.VAR_INT).build());
	/** The filled cave map's markings: slate grey, so it tells apart from a normal map. */
	public static final int MARKINGS = 0x4A5263;
	public static final Item CAVE_MAP = Registry.register(Registries.ITEM, EternalReturn.id("cave_map"), new CaveMapItem(new Item.Settings()));

	private CaveMaps() {
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.addAfter(Items.MAP, CAVE_MAP));
	}

	/** A filled cave map of the area round the player, at the level of their feet. */
	public static ItemStack create(World world, PlayerEntity player) {
		ItemStack map = FilledMapItem.createMap(world, player.getBlockX(), player.getBlockZ(), (byte) 0, true, false);
		map.set(CAVE_LEVEL, player.getBlockY());
		map.set(DataComponentTypes.ITEM_NAME, Text.translatable("item.eternalreturn.filled_cave_map"));
		map.set(DataComponentTypes.MAP_COLOR, new MapColorComponent(MARKINGS));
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

	/** Colour of one map pixel: the block at this spot of the level. */
	public static byte colour(ServerWorld world, WorldChunk chunk, BlockPos pos) {
		BlockState state = chunk.getBlockState(pos);
		if (state.getLuminance() > 0) {
			MapColor own = state.getMapColor(world, pos);
			return (own == MapColor.CLEAR ? MapColor.YELLOW : own).getRenderColorByte(MapColor.Brightness.HIGH);
		}
		if (state.getFluidState().isIn(FluidTags.WATER) && !state.isSolidBlock(world, pos)) {
			return MapColor.WATER_BLUE.getRenderColorByte(MapColor.Brightness.NORMAL);
		}
		if (state.isSolidBlock(world, pos) || state.blocksMovement() && !state.isAir()) {
			MapColor own = state.getMapColor(world, pos);
			return (own == MapColor.CLEAR ? MapColor.STONE_GRAY : own).getRenderColorByte(MapColor.Brightness.LOW);
		}
		return world.getLightLevel(LightType.BLOCK, pos) > 0 ? MapColor.PALE_YELLOW.getRenderColorByte(MapColor.Brightness.HIGH)
				: MapColor.LIGHT_BLUE_GRAY.getRenderColorByte(MapColor.Brightness.NORMAL);
	}

	/**
	 * In place of FilledMapItem.updateColors for a cave map: the same sweep round the holder (a sixteenth of the columns each
	 * tick), each pixel the block at the map's level in the middle of the blocks it covers. Unloaded chunks are left alone.
	 */
	public static void updateColors(World world, Entity entity, MapState state, int level) {
		if (!(world instanceof ServerWorld server) || world.getRegistryKey() != state.dimension || !(entity instanceof PlayerEntity player)) {
			return;
		}
		int scale = 1 << state.scale;
		int centreX = state.centerX;
		int centreZ = state.centerZ;
		int px = MathHelper.floor(entity.getX() - centreX) / scale + 64;
		int pz = MathHelper.floor(entity.getZ() - centreZ) / scale + 64;
		int reach = 128 / scale;
		MapState.PlayerUpdateTracker tracker = state.getPlayerSyncData(player);
		tracker.field_131++;
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (int x = px - reach + 1; x < px + reach; x++) {
			if ((x & 15) != (tracker.field_131 & 15) || x < 0 || x >= 128) {
				continue;
			}
			for (int z = pz - reach - 1; z < pz + reach; z++) {
				if (z < 0 || z >= 128 || MathHelper.square(x - px) + MathHelper.square(z - pz) > (reach - 2) * (reach - 2)) {
					continue;
				}
				int blockX = (centreX / scale + x - 64) * scale + scale / 2;
				int blockZ = (centreZ / scale + z - 64) * scale + scale / 2;
				WorldChunk chunk = server.getChunkManager().getWorldChunk(ChunkSectionPos.getSectionCoord(blockX), ChunkSectionPos.getSectionCoord(blockZ));
				if (chunk == null || chunk.isEmpty()) {
					continue;
				}
				state.putColor(x, z, colour(server, chunk, at.set(blockX, level, blockZ)));
			}
		}
	}
}
