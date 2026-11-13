package com.eternalreturn.client.compat;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

import com.eternalreturn.worldgen.ores.OreVariants;
import net.minecraft.block.Block;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.Identifier;

/**
 * Shader packs (through Iris) give each block one id, and packs such as Complementary pick out a glowing ore's pixels
 * by colour. This mod's ore variants draw two layers, the host stone and the ore spots (tools/ores/build_ores.py), so
 * the pack also looked at the stone and lit speckled stones such as andesite and diorite. SodiumOreFacesMixin asks Iris
 * to give the stone faces id 0 (an ordinary block, which Complementary also leaves out of its coloured light) while the
 * spot faces keep the ore's id, its glow and its light. Iris's own per-face override is reached by reflection.
 */
public final class ShaderOreFaces {
	private static Set<Block> twoLayer;
	private static Method override;
	private static Method restore;
	private static boolean broken;

	private ShaderOreFaces() {
	}

	public static boolean isTwoLayer(Block block) {
		Set<Block> blocks = twoLayer;
		if (blocks == null) {
			blocks = new HashSet<>();
			for (OreVariants.Variant variant : OreVariants.variants()) {
				blocks.add(variant.block());
			}
			blocks.add(netherRubyOre());
			twoLayer = blocks;
		}
		return blocks.contains(block);
	}

	/** The Nether ruby ore, also two layers (netherrack with the ruby overlay, tools/gems/build_gems.py). */
	public static Block netherRubyOre() {
		return com.eternalreturn.items.Gems.NETHER_RUBY_ORE;
	}

	/** Whether a face draws an ore's spots (the overlay textures), rather than its host stone. */
	public static boolean isOreSpots(Sprite sprite) {
		if (sprite == null) {
			return false;
		}
		Identifier id = sprite.getContents().getId();
		return id.getNamespace().equals("eternalreturn") && id.getPath().startsWith("block/ore_overlay/");
	}

	/** Faces written from now on get this shader id (Iris's VertexEncoderInterface.overrideBlock). */
	public static void override(Object renderer, int id) {
		call(renderer, true, id);
	}

	/** Faces written from now on get the block's own shader id again. */
	public static void restore(Object renderer) {
		call(renderer, false, 0);
	}

	private static void call(Object renderer, boolean set, int id) {
		if (broken) {
			return;
		}
		try {
			if (override == null) {
				Class<?> encoder = Class.forName("net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface");
				override = encoder.getMethod("overrideBlock", int.class);
				restore = encoder.getMethod("restoreBlock");
			}
			if (!override.getDeclaringClass().isInstance(renderer)) {
				return;
			}
			if (set) {
				override.invoke(renderer, id);
			} else {
				restore.invoke(renderer);
			}
		} catch (ReflectiveOperationException e) {
			broken = true;
		}
	}
}
