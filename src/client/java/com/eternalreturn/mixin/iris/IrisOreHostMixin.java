package com.eternalreturn.mixin.iris;

import java.lang.reflect.Method;
import java.util.Set;

import com.eternalreturn.worldgen.ores.OreVariants;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Shader packs such as Complementary (the owner's, with Euphoria Patches) give ores glowing spots, picking the ore's
 * pixels out by colour, and reach this mod's ore variants through the vanilla ore tags. That colour test was made for
 * stone and deepslate: in a pale or coloured host stone (diorite, hardened packed ice, red and hardened sandstone) the
 * stone's own pixels passed it and the whole block glowed. Ruby and sapphire ores are in no vanilla ore tag and didn't
 * glow at all.
 *
 * <p>With Euphoria Patches, those ores get its "automatic glowing modded ore" id instead, which glows the pixels that
 * differ from the edge of their texture: our ores draw the host stone and the ore spots as separate layers, so only the
 * spots glow. With another pack the pale-stone variants get their host stone's id (no wrong glow, no glow). Ores in
 * andesite and granite keep the pack's own ore handling. The pack itself is untouched (Complementary's license forbids
 * changes). Applied only when Iris is installed and the method is still there (IrisMixinPlugin).
 */
@Mixin(targets = "net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings", remap = false)
public abstract class IrisOreHostMixin {
	@Unique
	private static final Set<String> PLAIN_HOSTS = Set.of("diorite", "hardened_packed_ice", "red_sandstone", "hardened_sandstone");
	@Unique
	private static final Set<String> GEMS = Set.of("ruby", "sapphire");
	/** Euphoria Patches' block ids for "automatic glowing modded ores" in stone and in netherrack (its block.properties). */
	@Unique
	private static final int EUPHORIA_AUTO_ORE_STONE = 10024;
	@Unique
	private static final int EUPHORIA_AUTO_ORE_NETHERRACK = 10026;

	@ModifyVariable(method = "setBlockStateIds", at = @At("HEAD"), argsOnly = true, remap = false)
	private Object2IntMap<BlockState> eternalreturn$oreIds(Object2IntMap<BlockState> ids) {
		if (ids == null) {
			return null;
		}
		boolean euphoria = eternalreturn$packName().contains("EuphoriaPatches");
		Object2IntOpenHashMap<BlockState> copy = new Object2IntOpenHashMap<>(ids);
		copy.defaultReturnValue(ids.defaultReturnValue());
		for (OreVariants.Variant variant : OreVariants.variants()) {
			boolean paleHost = PLAIN_HOSTS.contains(variant.host().name());
			boolean gem = GEMS.contains(variant.ore().name());
			if (euphoria && (paleHost || gem)) {
				eternalreturn$put(copy, variant.block(), EUPHORIA_AUTO_ORE_STONE);
			} else if (paleHost) {
				BlockState host = variant.host().block().getDefaultState();
				if (ids.containsKey(host)) {
					eternalreturn$put(copy, variant.block(), ids.getInt(host));
				} else {
					for (BlockState state : variant.block().getStateManager().getStates()) {
						copy.removeInt(state);
					}
				}
			}
		}
		if (euphoria) {
			eternalreturn$putById(copy, "ruby_ore", EUPHORIA_AUTO_ORE_STONE);
			eternalreturn$putById(copy, "sapphire_ore", EUPHORIA_AUTO_ORE_STONE);
			eternalreturn$putById(copy, "nether_ruby_ore", EUPHORIA_AUTO_ORE_NETHERRACK);
		}
		return copy;
	}

	@Unique
	private static void eternalreturn$putById(Object2IntMap<BlockState> map, String path, int id) {
		Identifier key = Identifier.of("eternalreturn", path);
		if (Registries.BLOCK.containsId(key)) {
			eternalreturn$put(map, Registries.BLOCK.get(key), id);
		}
	}

	@Unique
	private static void eternalreturn$put(Object2IntMap<BlockState> map, Block block, int id) {
		for (BlockState state : block.getStateManager().getStates()) {
			map.put(state, id);
		}
	}

	/** The shader pack being loaded, or "" if Iris can't say. */
	@Unique
	private static String eternalreturn$packName() {
		try {
			Method method = Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName");
			Object name = method.invoke(null);
			return name == null ? "" : name.toString();
		} catch (ReflectiveOperationException e) {
			return "";
		}
	}
}
