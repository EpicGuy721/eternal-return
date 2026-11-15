package com.eternalreturn.blocks;

import com.eternalreturn.EternalReturn;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Terracotta bricks and terracotta tiles (eternalreturn:terracotta_bricks, eternalreturn:red_terracotta_tiles...) in plain
 * terracotta's colour and the 16 dyed ones, and stairs, slabs and walls of terracotta, terracotta bricks and terracotta
 * tiles in every colour (eternalreturn:red_terracotta_stairs, eternalreturn:terracotta_brick_wall...). Each is as hard as
 * terracotta and needs a pickaxe. Four terracotta make four bricks, four bricks four tiles, and the stonecutter cuts any of
 * them. The resources come from tools/blocks/build_blocks.py, whose colour list must match COLORS.
 */
public final class TerracottaBlocks {
	/** One colour of terracotta and everything made from it, in creative-tab order. */
	public record Colour(Block terracotta, Block bricks, Block tiles, List<Block> all) {
	}

	public static final List<Colour> COLORS = new ArrayList<>();

	static {
		List<String> leads = new ArrayList<>();
		leads.add("");
		for (DyeColor color : DyeColor.values()) {
			leads.add(color.getName() + "_");
		}
		for (String lead : leads) {
			Block terracotta = Registries.BLOCK.get(Identifier.ofVanilla(lead + "terracotta"));
			Block bricks = register(lead + "terracotta_bricks", new Block(AbstractBlock.Settings.copy(terracotta)));
			Block tiles = register(lead + "terracotta_tiles", new Block(AbstractBlock.Settings.copy(terracotta)));
			List<Block> all = new ArrayList<>();
			all.addAll(cut(lead + "terracotta", terracotta));
			all.add(bricks);
			all.addAll(cut(lead + "terracotta_brick", bricks));
			all.add(tiles);
			all.addAll(cut(lead + "terracotta_tile", tiles));
			COLORS.add(new Colour(terracotta, bricks, tiles, all));
		}
	}

	private TerracottaBlocks() {
	}

	private static List<Block> cut(String prefix, Block base) {
		Block stairs = register(prefix + "_stairs", new StairsBlock(base.getDefaultState(), AbstractBlock.Settings.copy(base)));
		Block slab = register(prefix + "_slab", new SlabBlock(AbstractBlock.Settings.copy(base)));
		// As vanilla's walls: the full block's settings, made solid.
		Block wall = register(prefix + "_wall", new WallBlock(AbstractBlock.Settings.copy(base).solid()));
		return List.of(stairs, slab, wall);
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COLORED_BLOCKS).register(entries -> {
			for (Colour colour : COLORS) {
				entries.addAfter(colour.terracotta(), colour.all().stream().map(Block::asItem).toArray(Item[]::new));
			}
		});
	}

	private static Block register(String id, Block block) {
		Registry.register(Registries.BLOCK, EternalReturn.id(id), block);
		Registry.register(Registries.ITEM, EternalReturn.id(id), new BlockItem(block, new Item.Settings()));
		return block;
	}
}
