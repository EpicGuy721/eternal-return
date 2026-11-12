package com.eternalreturn.mixin.iris;

import java.util.Set;

import com.eternalreturn.worldgen.ores.OreVariants;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.block.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Shader packs such as Complementary (the owner's) give ores glowing spots, picking the ore's pixels out by colour, and
 * reach this mod's ore variants through the vanilla ore tags. In a pale or coloured host stone (diorite, hardened packed
 * ice, red and hardened sandstone) the stone's own pixels passed that colour test and the whole block glowed. Here those
 * variants get their host stone's shader id instead, so packs draw them as that stone; ores in andesite and granite keep
 * the pack's ore handling. The pack itself is untouched (its license forbids changes). Applied only when Iris is
 * installed and the method is still there (IrisMixinPlugin).
 */
@Mixin(targets = "net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings", remap = false)
public abstract class IrisOreHostMixin {
	@Unique
	private static final Set<String> PLAIN_HOSTS = Set.of("diorite", "hardened_packed_ice", "red_sandstone", "hardened_sandstone");

	@ModifyVariable(method = "setBlockStateIds", at = @At("HEAD"), argsOnly = true, remap = false)
	private Object2IntMap<BlockState> eternalreturn$plainHostOres(Object2IntMap<BlockState> ids) {
		if (ids == null) {
			return null;
		}
		Object2IntOpenHashMap<BlockState> copy = new Object2IntOpenHashMap<>(ids);
		copy.defaultReturnValue(ids.defaultReturnValue());
		for (OreVariants.Variant variant : OreVariants.variants()) {
			if (!PLAIN_HOSTS.contains(variant.host().name())) {
				continue;
			}
			BlockState host = variant.host().block().getDefaultState();
			boolean hostKnown = ids.containsKey(host);
			int hostId = ids.getInt(host);
			for (BlockState state : variant.block().getStateManager().getStates()) {
				if (hostKnown) {
					copy.put(state, hostId);
				} else {
					copy.removeInt(state);
				}
			}
		}
		return copy;
	}
}
