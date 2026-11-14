package com.eternalreturn.client;

import com.eternalreturn.worldgen.ores.OreVariants;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.render.RenderLayer;

/**
 * Ore variants (and the ruby and sapphire ores) draw the host stone with the ore overlay on top (models from
 * tools/ores/build_ores.py and tools/gems/build_gems.py); the overlay has transparent pixels, so the blocks render in
 * the cutout layer, like grass blocks.
 */
public final class OreVariantRendering {
	private OreVariantRendering() {
	}

	public static void register() {
		for (OreVariants.Variant variant : OreVariants.variants()) {
			BlockRenderLayerMap.INSTANCE.putBlock(variant.block(), RenderLayer.getCutoutMipped());
		}
		BlockRenderLayerMap.INSTANCE.putBlock(com.eternalreturn.client.compat.ShaderOreFaces.netherRubyOre(), RenderLayer.getCutoutMipped());
		// The plain ruby and sapphire ores are two layers too (tools/gems/build_gems.py).
		for (String gem : new String[]{"ruby_ore", "sapphire_ore"}) {
			net.minecraft.util.Identifier id = com.eternalreturn.EternalReturn.id(gem);
			if (net.minecraft.registry.Registries.BLOCK.containsId(id)) {
				BlockRenderLayerMap.INSTANCE.putBlock(net.minecraft.registry.Registries.BLOCK.get(id), RenderLayer.getCutoutMipped());
			}
		}
	}
}
