package com.eternalreturn.mixin.iris;

import java.util.List;
import java.util.Set;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/** Applies the shader-pack ore fixes (IrisOreHostMixin, SodiumOreFacesMixin) only when Iris (and Sodium) are installed and still have the methods they change. */
public class IrisMixinPlugin implements IMixinConfigPlugin {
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
		if (!FabricLoader.getInstance().isModLoaded("iris")) {
			return false;
		}
		if (mixinClassName.endsWith("SodiumOreFacesMixin")) {
			return FabricLoader.getInstance().isModLoaded("sodium")
					&& has(targetClassName, "renderModel", null) && has(targetClassName, "bufferQuad", null);
		}
		return has(targetClassName, "setBlockStateIds", "(Lit/unimi/dsi/fastutil/objects/Object2IntMap;)V");
	}

	/** Whether the class still has the method (with this descriptor, unless null); warns if not. */
	private static boolean has(String targetClassName, String name, String desc) {
		boolean found;
		try {
			ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
			found = node.methods.stream().anyMatch(m -> m.name.equals(name) && (desc == null || m.desc.equals(desc)));
		} catch (Exception e) {
			found = false;
		}
		if (!found) {
			LOGGER.warn("Eternal Return: Iris or Sodium has changed ({} has no {}), so shader packs may not light this mod's "
					+ "ores as they do vanilla's.", targetClassName, name);
		}
		return found;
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
