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
 * each effect's weather whether it is on as it spawns (three times, with its pos and heightmapPos), as 4.0.3 does (read from the class before it loads); otherwise it is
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
		if (mixinClassName.endsWith("ParticleRainWindMixin")) {
			// Its wind comes from ParticleRain.getWind(x, y, z); without it, its particles keep their own wind.
			try {
				ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
				if (node.methods.stream().anyMatch(method -> method.name.equals("getWind") && method.desc.equals("(DDD)Lorg/joml/Vector3f;"))) {
					return true;
				}
			} catch (Exception ignored) {
			}
			LOGGER.warn("Eternal Return: Particle Rain has changed (no ParticleRain.getWind), so its rain and snow keep their own wind.");
			return false;
		}
		int calls = 0;
		try {
			ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
			boolean fields = node.fields.stream().filter(field -> field.name.equals("pos") || field.name.equals("heightmapPos")).count() == 2;
			for (MethodNode method : fields ? node.methods : List.<MethodNode>of()) {
				for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
					if (insn.getOpcode() == Opcodes.INVOKEVIRTUAL && insn instanceof MethodInsnNode call
							&& call.owner.equals("pigcart/particlerain/config/ParticleData$Weather") && call.name.equals("isCurrent")) {
						calls++;
					}
				}
			}
		} catch (Exception e) {
			calls = 0;
		}
		if (calls < 3) {
			LOGGER.warn("Eternal Return: Particle Rain has changed ({} no longer checks each effect's weather where it spawns), "
					+ "so with storms on its rain and snow are not kept to where the storms are.", targetClassName);
		}
		return calls >= 3;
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
