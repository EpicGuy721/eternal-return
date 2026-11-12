package com.eternalreturn.mixin.particlerain;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.util.List;
import java.util.Set;

/**
 * Applies the Particle Rain fix (ParticleRainStormMixin) only when Particle Rain is installed and its spawner still asks
 * VersionUtil.getPrecipitationAt where to spawn, as 4.0.3 does (read from the class before it loads); otherwise it is
 * skipped with a warning, and with storms on Particle Rain's weather falls wherever the sky is dark.
 */
public class ParticleRainMixinPlugin implements IMixinConfigPlugin {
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
		if (!FabricLoader.getInstance().isModLoaded("particlerain")) {
			return false;
		}
		int calls = 0;
		try {
			ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
			for (MethodNode method : node.methods) {
				for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
					if (insn.getOpcode() == Opcodes.INVOKESTATIC && insn instanceof MethodInsnNode call
							&& call.owner.equals("pigcart/particlerain/VersionUtil") && call.name.equals("getPrecipitationAt")) {
						calls++;
					}
				}
			}
		} catch (Exception e) {
			calls = 0;
		}
		if (calls == 0) {
			LOGGER.warn("Eternal Return: Particle Rain has changed ({} no longer asks VersionUtil.getPrecipitationAt where to spawn), "
					+ "so with storms on its rain and snow are not kept to where the storms are.", targetClassName);
		}
		return calls > 0;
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
