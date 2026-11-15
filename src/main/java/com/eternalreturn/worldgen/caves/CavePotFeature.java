package com.eternalreturn.worldgen.caves;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.config.EternalReturnConfig;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.block.entity.Sherds;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Decorated pots on cave floors (eternalreturn:cave_pot, Eternal Return worlds only, worldgen.cavePots): in ones and
 * twos, out of the sky's sight, standing on solid ground. Half are plain (brick on every side), half carry pottery
 * sherds, each side a random sherd or plain. Half hold a little loot (loot table eternalreturn:chests/cave_pot: coal,
 * torches, string, arrows, bread, iron nuggets, now and then an emerald or a sherd), which spills out when the pot is
 * broken. Last of the underground decoration, so no other feature's place in the order moves.
 */
public class CavePotFeature extends Feature<DefaultFeatureConfig> {
	public static final Feature<DefaultFeatureConfig> FEATURE = Registry.register(Registries.FEATURE, EternalReturn.id("cave_pot"), new CavePotFeature());
	public static final RegistryKey<LootTable> LOOT = RegistryKey.of(RegistryKeys.LOOT_TABLE, EternalReturn.id("chests/cave_pot"));
	public static final float SHERD_CHANCE = 0.5F;
	public static final float LOOT_CHANCE = 0.5F;
	public static final float PAIR_CHANCE = 0.35F;

	public CavePotFeature() {
		super(DefaultFeatureConfig.CODEC);
	}

	public static void register() {
		BiomeModifications.addFeature(com.eternalreturn.worldgen.WorldgenFeatures.overworld().and(context -> EternalReturnConfig.get().worldgen.cavePots),
				GenerationStep.Feature.UNDERGROUND_DECORATION, RegistryKey.of(RegistryKeys.PLACED_FEATURE, EternalReturn.id("cave_pot")));
	}

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		StructureWorldAccess world = context.getWorld();
		Random random = context.getRandom();
		BlockPos origin = context.getOrigin();
		if (!place(world, origin, random)) {
			return false;
		}
		if (random.nextFloat() < PAIR_CHANCE) {
			Direction side = Direction.Type.HORIZONTAL.random(random);
			place(world, origin.offset(side), random);
		}
		return true;
	}

	/** Whether a pot fits here: cave air (or air) out of the sky's sight, on a solid floor. */
	public static boolean fits(StructureWorldAccess world, BlockPos pos) {
		BlockState here = world.getBlockState(pos);
		return here.isAir() && world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP) && !world.isSkyVisible(pos);
	}

	private static boolean place(StructureWorldAccess world, BlockPos pos, Random random) {
		if (!fits(world, pos)) {
			return false;
		}
		BlockState pot = Blocks.DECORATED_POT.getDefaultState().with(net.minecraft.state.property.Properties.HORIZONTAL_FACING, Direction.Type.HORIZONTAL.random(random));
		world.setBlockState(pos, pot, Block.NOTIFY_LISTENERS);
		if (world.getBlockEntity(pos) instanceof DecoratedPotBlockEntity entity) {
			if (random.nextFloat() < SHERD_CHANCE) {
				List<Item> sherds = new ArrayList<>();
				for (RegistryEntry<Item> sherd : Registries.ITEM.iterateEntries(ItemTags.DECORATED_POT_SHERDS)) {
					sherds.add(sherd.value());
				}
				if (!sherds.isEmpty()) {
					ItemStack stack = new ItemStack(Items.DECORATED_POT);
					stack.set(DataComponentTypes.POT_DECORATIONS, new Sherds(side(random, sherds), side(random, sherds), side(random, sherds), side(random, sherds)));
					entity.readFrom(stack);
				}
			}
			if (random.nextFloat() < LOOT_CHANCE) {
				entity.setLootTable(LOOT, random.nextLong());
			}
		}
		return true;
	}

	private static Item side(Random random, List<Item> sherds) {
		return random.nextBoolean() ? sherds.get(random.nextInt(sherds.size())) : Items.BRICK;
	}
}
