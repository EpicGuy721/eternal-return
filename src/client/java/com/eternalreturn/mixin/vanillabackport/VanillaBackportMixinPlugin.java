package com.eternalreturn.mixin.vanillabackport;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.util.List;
import java.util.Set;

/**
 * Applies GhastHarnessTextureMixin only when Vanilla Backport is installed and its ghast equipment textures still come from
 * one static getTexture method, as in 1.2.2 (read from the class before it loads); otherwise it is skipped with a warning,
 * and the harness keeps Vanilla Backport's own texture whatever the resource packs.
 */
public class VanillaBackportMixinPlugin implements IMixinConfigPlugin {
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
		if (!FabricLoader.getInstance().isModLoaded("vanillabackport")) {
			return false;
		}
		boolean found;
		try {
			ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
			found = node.methods.stream().anyMatch(method -> method.name.equals("getTexture") && (method.access & Opcodes.ACC_STATIC) != 0
					&& method.desc.endsWith(")Lnet/minecraft/class_2960;"));
		} catch (Exception e) {
			found = false;
		}
		if (!found) {
			LOGGER.warn("Eternal Return: Vanilla Backport has changed ({} has no getTexture), so resource packs can't retexture "
					+ "the happy ghast's harness at vanilla's path.", targetClassName);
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
