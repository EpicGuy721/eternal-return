package com.eternalreturn.mixin.iris;

import com.eternalreturn.worldgen.ores.OreVariants;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RedstoneOreBlock;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Gives this mod's ores the shader id the active pack gives the matching vanilla ore, so packs such as Complementary
 * (the owner's, with Euphoria Patches) give them the vanilla ore's glow and coloured light: every ore variant its
 * vanilla ore's id (redstone lit or unlit as the block is), rubies unlit redstone ore's (red) and sapphires lapis
 * ore's (blue), as no vanilla ore matches them; under Complementary, rubies and sapphires its red and blue emissive
 * blocks' ids instead, so every spot pixel glows. The variants' host stone faces get id 0 (SodiumOreFacesMixin), so only
 * the ore spots glow; the Nether ruby ore is drawn in two layers too, so its red netherrack isn't taken for rubies. A
 * pack that has no id for the vanilla ore leaves ours as they are. The pack itself is
 * untouched (Complementary's license forbids changes). Applied only when Iris is installed and the method is still
 * there (IrisMixinPlugin).
 */
@Mixin(targets = "net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings", remap = false)
public abstract class IrisOreHostMixin {
	@ModifyVariable(method = "setBlockStateIds", at = @At("HEAD"), argsOnly = true, remap = false)
	private Object2IntMap<BlockState> eternalreturn$oreIds(Object2IntMap<BlockState> ids) {
		if (ids == null) {
			return null;
		}
		Object2IntOpenHashMap<BlockState> copy = new Object2IntOpenHashMap<>(ids);
		copy.defaultReturnValue(ids.defaultReturnValue());
		for (OreVariants.Variant variant : OreVariants.variants()) {
			Block vanilla = eternalreturn$vanillaFor(variant.ore().name(), variant.ore().vanilla());
			eternalreturn$copyIds(ids, copy, variant.block(), vanilla);
		}
		// The snow logged in a plant is drawn with the plant's id unless told otherwise (SodiumOreFacesMixin): snow layers' id.
		BlockState snow = Blocks.SNOW.getDefaultState();
		com.eternalreturn.client.compat.ShaderOreFaces.setSnowId(ids.containsKey(snow) ? ids.getInt(snow) : 0);
		eternalreturn$copyIds(ids, copy, eternalreturn$block("ruby_ore"), Blocks.REDSTONE_ORE);
		eternalreturn$copyIds(ids, copy, eternalreturn$block("sapphire_ore"), Blocks.LAPIS_ORE);
		eternalreturn$copyIds(ids, copy, eternalreturn$block("nether_ruby_ore"), Blocks.REDSTONE_ORE);
		// Autumn leaves sway and shade as the pack's birch and oak leaves do.
		eternalreturn$copyIds(ids, copy, eternalreturn$block("golden_birch_leaves"), Blocks.BIRCH_LEAVES);
		eternalreturn$copyIds(ids, copy, eternalreturn$block("red_oak_leaves"), Blocks.OAK_LEAVES);
		if (eternalreturn$packName().contains("Complementary")) {
			// Complementary picks a glowing ore's pixels by colour, and rubies and sapphires fail vanilla ores' tests (the pale
			// ruby highlights fail redstone's, every sapphire pixel lapis's: red equals green): they take its red and blue
			// emissive ids instead, which light every pixel and give red and blue light. Only the spot faces keep the id
			// (SodiumOreFacesMixin), so only the spots glow.
			for (OreVariants.Variant variant : OreVariants.variants()) {
				eternalreturn$setId(copy, variant.block(), eternalreturn$gemId(variant.ore().name()));
			}
			eternalreturn$setId(copy, eternalreturn$block("ruby_ore"), RED_EMISSIVE);
			eternalreturn$setId(copy, eternalreturn$block("nether_ruby_ore"), RED_EMISSIVE);
			eternalreturn$setId(copy, eternalreturn$block("sapphire_ore"), BLUE_EMISSIVE);
			// Light blocks borrow the id of the pack's light block nearest their ColorLight colour.
			com.eternalreturn.client.compat.ShaderLightColors.apply(ids, copy);
		}
		return copy;
	}

	/** Complementary's "Red Emissive Blocks" and "Blue Emissive Blocks" ids (every pixel glows; red and blue light). */
	@Unique
	private static final int RED_EMISSIVE = 21030;
	@Unique
	private static final int BLUE_EMISSIVE = 21044;

	/** Complementary's id for a gem ore's spots, or -1 to keep the vanilla ore's. */
	@Unique
	private static int eternalreturn$gemId(String ore) {
		return switch (ore) {
			case "ruby" -> RED_EMISSIVE;
			case "sapphire" -> BLUE_EMISSIVE;
			default -> -1;
		};
	}

	@Unique
	private static void eternalreturn$setId(Object2IntMap<BlockState> copy, Block block, int id) {
		if (block == null || id < 0) {
			return;
		}
		for (BlockState state : block.getStateManager().getStates()) {
			copy.put(state, id);
		}
	}

	/** The vanilla ore whose shader id an ore of this name borrows. */
	@Unique
	private static Block eternalreturn$vanillaFor(String ore, Block vanilla) {
		return switch (ore) {
			case "ruby" -> Blocks.REDSTONE_ORE;
			case "sapphire" -> Blocks.LAPIS_ORE;
			default -> vanilla;
		};
	}

	/** Gives each state of {@code block} the id of the matching state of {@code vanilla} (lit with lit for redstone). */
	@Unique
	private static void eternalreturn$copyIds(Object2IntMap<BlockState> ids, Object2IntMap<BlockState> copy, Block block, Block vanilla) {
		if (block == null || vanilla == null) {
			return;
		}
		for (BlockState state : block.getStateManager().getStates()) {
			BlockState source = vanilla.getDefaultState();
			if (vanilla == Blocks.REDSTONE_ORE && state.contains(RedstoneOreBlock.LIT)) {
				source = source.with(RedstoneOreBlock.LIT, state.get(RedstoneOreBlock.LIT));
			}
			if (ids.containsKey(source)) {
				copy.put(state, ids.getInt(source));
			}
		}
	}

	@Unique
	private static Block eternalreturn$block(String path) {
		Identifier key = Identifier.of("eternalreturn", path);
		return Registries.BLOCK.containsId(key) ? Registries.BLOCK.get(key) : null;
	}

	/** The shader pack being loaded, or "" if Iris can't say. */
	@Unique
	private static String eternalreturn$packName() {
		try {
			Object name = Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName").invoke(null);
			return name == null ? "" : name.toString();
		} catch (ReflectiveOperationException e) {
			return "";
		}
	}
}
