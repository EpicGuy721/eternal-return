package com.eternalreturn.mixin.relativeblocks;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.util.List;
import java.util.Set;

/**
 * Applies the Olaf's Relatively Placed Blocks fixes only when that mod is installed and the method each changes is still
 * there as in 2.0.2 (read from the class before it loads): MixedSlabs.place with five arguments (RelativeBlocksSlabMixin)
 * BlockClusterBlockEntity.setCell with two (RelativeBlocksBareMemberMixin), and RelativePlacement's placing callback
 * (lambda$register$0, four) and breakOneMember (five) (RelativeBlocksSnowMixin). Otherwise that fix is skipped with a warning.
 */
public class RelativeBlocksMixinPlugin implements IMixinConfigPlugin {
	private static final Logger LOGGER = LoggerFactory.getLogger("eternalreturn");

	@Override
	public void onLoad(String mixinPackage) {
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		if (!FabricLoader.getInstance().isModLoaded("relativeblocks")) {
			return false;
		}
		boolean found;
		try {
			ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
			if (mixinClassName.endsWith("SnowMixin")) {
				// Both: the placing callback (its first lambda) and the break callback.
				found = has(node, "lambda$register$0", 4) && has(node, "breakOneMember", 5);
			} else {
				boolean bare = mixinClassName.endsWith("BareMemberMixin");
				found = has(node, bare ? "setCell" : "place", bare ? 2 : 5);
			}
		} catch (Exception e) {
			found = false;
		}
		if (!found) {
			LOGGER.warn("Eternal Return: Olaf's Relatively Placed Blocks has changed ({}), so {}.", targetClassName,
					mixinClassName.endsWith("BareMemberMixin") ? "blocks keep their snowy mark inside its shared spaces"
							: mixinClassName.endsWith("SnowMixin") ? "blocks can't be put into a snowy space, and mining its snow breaks what's in it"
							: "two different slabs make its block cluster instead of this mod's mixed slab");
		}
		return found;
	}

	/** Whether the class has this method with this many arguments. */
	private static boolean has(ClassNode node, String name, int arguments) {
		return node.methods.stream().anyMatch(method -> method.name.equals(name) && Type.getArgumentTypes(method.desc).length == arguments);
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
