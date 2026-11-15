package com.eternalreturn.blocks;

import com.eternalreturn.EternalReturn;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.registry.FuelRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * Bookshelves and ladders of every wood besides oak (eternalreturn:spruce_bookshelf, eternalreturn:maple_ladder...):
 * each bookshelf powers an enchanting table and drops three books as vanilla's does, each ladder climbs as vanilla's. Their
 * recipes take their own wood's planks: six planks and three books for a bookshelf, six sticks round a plank for 16
 * ladders (vanilla's two now take oak planks, and vanilla's ladder makes 16 too). Crimson and warped ones don't burn.
 * The resources come from tools/blocks/build_blocks.py, whose wood list must match WOODS.
 */
public final class WoodVariants {
	/** Wood -> the planks whose colour and sound its blocks take; must match build_blocks.py's WOODS. */
	private static final String[] WOODS = {"spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "crimson", "warped", "maple", "pale_oak",
			"azalea"};
	private static final List<String> NETHER = List.of("crimson", "warped");

	public static final List<Block> BOOKSHELVES = new ArrayList<>();
	public static final List<Block> LADDERS = new ArrayList<>();

	static {
		for (String wood : WOODS) {
			Block planks = Registries.BLOCK.get(wood.equals("maple") || wood.equals("pale_oak") || wood.equals("azalea")
					? EternalReturn.id(wood + "_planks") : net.minecraft.util.Identifier.ofVanilla(wood + "_planks"));
			MapColor colour = planks.getDefaultMapColor();
			AbstractBlock.Settings shelf = AbstractBlock.Settings.copy(Blocks.BOOKSHELF).mapColor(colour);
			AbstractBlock.Settings ladder = AbstractBlock.Settings.copy(Blocks.LADDER).mapColor(colour);
			if (NETHER.contains(wood)) {
				shelf.sounds(BlockSoundGroup.NETHER_WOOD);
			}
			BOOKSHELVES.add(register(wood + "_bookshelf", new Block(shelf)));
			LADDERS.add(register(wood + "_ladder", new LadderBlock(ladder)));
		}
	}

	private WoodVariants() {
	}

	public static void register() {
		for (int i = 0; i < WOODS.length; i++) {
			if (!NETHER.contains(WOODS[i])) {
				// Vanilla's bookshelf: catches 30, burns 20; both burn 300 ticks in a furnace, as vanilla's do.
				FlammableBlockRegistry.getDefaultInstance().add(BOOKSHELVES.get(i), 30, 20);
				FuelRegistry.INSTANCE.add(BOOKSHELVES.get(i), 300);
				FuelRegistry.INSTANCE.add(LADDERS.get(i), 300);
			}
		}
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries -> {
			entries.addAfter(Items.BOOKSHELF, BOOKSHELVES.stream().map(Block::asItem).toArray(Item[]::new));
			entries.addAfter(Items.LADDER, LADDERS.stream().map(Block::asItem).toArray(Item[]::new));
		});
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.BUILDING_BLOCKS).register(entries ->
				entries.addAfter(Items.BOOKSHELF, BOOKSHELVES.stream().map(Block::asItem).toArray(Item[]::new)));
	}

	private static Block register(String id, Block block) {
		Registry.register(Registries.BLOCK, EternalReturn.id(id), block);
		Registry.register(Registries.ITEM, EternalReturn.id(id), new BlockItem(block, new Item.Settings()));
		return block;
	}
}
