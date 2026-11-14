package com.eternalreturn.blocks;

import com.eternalreturn.EternalReturn;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Autumn leaves for the golden birch forest and the red oak forest: golden birch leaves and red oak leaves. They are drawn
 * with vanilla's birch and oak leaf textures, tinted gold and red (each block a little lighter or darker by its spot, as
 * autumn trees are never one flat colour), so a resource pack's leaf textures (the owner's Golden Days) apply to them too.
 * They drop vanilla's birch and oak saplings, which grow these trees again in those biomes (their tree tables).
 * Resources from tools/autumn/build_autumn_leaves.py.
 */
public final class AutumnLeaves {
	/** Golden birch leaves' colour: a warm gold, from amber to pale yellow by spot. */
	public static final int GOLD = 0xE8B828;
	public static final int GOLD_LIGHT = 0xF4D650;
	public static final int GOLD_DARK = 0xD49A1C;
	/** Red oak leaves' colour: scarlet, from crimson to orange red by spot. */
	public static final int RED = 0xC8361E;
	public static final int RED_LIGHT = 0xDC5424;
	public static final int RED_DARK = 0xA82418;

	public static final Block GOLDEN_BIRCH_LEAVES = leaves("golden_birch_leaves", Blocks.BIRCH_LEAVES, MapColor.YELLOW);
	public static final Block RED_OAK_LEAVES = leaves("red_oak_leaves", Blocks.OAK_LEAVES, MapColor.RED);

	private AutumnLeaves() {
	}

	public static List<Block> all() {
		return List.of(GOLDEN_BIRCH_LEAVES, RED_OAK_LEAVES);
	}

	/** The colour of these leaves at a spot: one of three shades, picked by the spot so it stays put. */
	public static int colour(Block block, BlockPos pos) {
		boolean gold = block == GOLDEN_BIRCH_LEAVES;
		if (pos == null) {
			return gold ? GOLD : RED;
		}
		long h = net.minecraft.util.math.MathHelper.hashCode(pos.getX(), pos.getY() / 2, pos.getZ());
		int shade = (int) Math.floorMod(h >> 11, 7L);
		if (shade < 2) {
			return gold ? GOLD_LIGHT : RED_LIGHT;
		}
		if (shade < 4) {
			return gold ? GOLD_DARK : RED_DARK;
		}
		return gold ? GOLD : RED;
	}

	private static Block leaves(String name, Block like, MapColor color) {
		Block block = Registry.register(Registries.BLOCK, EternalReturn.id(name), new LeavesBlock(AbstractBlock.Settings.copy(like).mapColor(color)));
		Registry.register(Registries.ITEM, EternalReturn.id(name), new BlockItem(block, new Item.Settings()));
		return block;
	}

	public static void register() {
		for (Block block : all()) {
			FlammableBlockRegistry.getDefaultInstance().add(block, 30, 60);
			CompostingChanceRegistry.INSTANCE.add(block, 0.3F);
		}
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(entries -> {
			entries.addAfter(Items.BIRCH_LEAVES, GOLDEN_BIRCH_LEAVES);
			entries.addAfter(Items.OAK_LEAVES, RED_OAK_LEAVES);
		});
	}
}
