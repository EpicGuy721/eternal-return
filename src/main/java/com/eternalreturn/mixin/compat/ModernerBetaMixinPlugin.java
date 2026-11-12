package com.eternalreturn.mixin.compat;

import com.eternalreturn.compat.ModernerBetaHooks;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies the Moderner Beta hooks only when Moderner Beta is installed and each hook's target method is
 * still there (name, argument count and return type, read from the class before it loads). Moderner Beta
 * is an alpha, so a changed target skips that hook with a warning instead of failing to start; the
 * injectors are also not required (eternalreturn.modernerbeta.mixins.json), and a game test checks that
 * both hooks are applied and run.
 */
public class ModernerBetaMixinPlugin implements IMixinConfigPlugin {
	private static final Logger LOGGER = LoggerFactory.getLogger("eternalreturn");
	/**
	 * Mixin class to {target method name, argument count, return descriptor}. Minecraft classes in the return
	 * descriptors are written in intermediary names (the released jar's), and a name that overrides a Minecraft
	 * method is written as "intermediary name=owner;descriptor"; both are mapped to the running game's names, so
	 * the check holds in the Yarn dev runs and in players' games alike.
	 */
	private static final Map<String, Object[]> TARGETS = Map.ofEntries(
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaSurfaceMixin", new Object[]{"isBlockSuitableForSurface", 1, "Z"}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaSurfaceExtraMixin", new Object[]{"provideSurfaceExtra", 5, "V"}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaHeightMixin", new Object[]{"getHeightConfigAt", 2, "Lmod/bluestaggo/modernerbeta/level/biome/HeightConfig;"}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaSnowMixin", new Object[]{"setFreezeTopLayer", 4, "V"}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaSnowCheckMixin", new Object[]{"shouldSnow", 5, "Z"}),
			// Hot springs: shouldSnow and shouldFreeze, checked by the first (both stand or fall together).
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaCaveBiomeMixin", new Object[]{"apply", 4, null}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaBiomeCacheMixin", new Object[]{"getBiome", 7, "Lnet/minecraft/class_6880;"}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaChunkCacheMixin", new Object[]{"<init>", 4, "V"}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaAuxChunkCacheMixin", new Object[]{"<init>", 4, "V"}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaSurfaceHeightMixin", new Object[]{"method_39900=net.minecraft.class_6568;(II)I", 2, "I"}),
			Map.entry("com.eternalreturn.mixin.compat.ModernerBetaCoastalMixin", new Object[]{"getBiomeBlock", 3, "Lnet/minecraft/class_6880;"}));

	@Override
	public void onLoad(String mixinPackage) {
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		String hook = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
		if (!FabricLoader.getInstance().isModLoaded("moderner_beta")) {
			return false;
		}
		Object[] target = TARGETS.get(mixinClassName);
		boolean found = false;
		try {
			String name = runtimeName((String) target[0]);
			String returns = target[2] == null ? null : runtimeDescriptor((String) target[2]);
			ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
			for (MethodNode method : node.methods) {
				if (method.name.equals(name) && Type.getArgumentTypes(method.desc).length == (int) target[1]
						&& (returns == null || Type.getReturnType(method.desc).getDescriptor().equals(returns))) {
					found = true;
				}
			}
		} catch (Exception e) {
			found = false;
		}
		ModernerBetaHooks.APPLIED.put(hook, found);
		if (!found) {
			String effect = hook.startsWith("ModernerBetaSnow")
					? "Worlds still generate, but snowy biomes lay no snow in plants, slabs, stairs, walls, fences and gates as they are made."
					: hook.equals("ModernerBetaCaveBiomeMixin")
					? "Eternal Return worlds still generate, but ice caves may turn up under warm land and mushroom and magma caves anywhere."
					: hook.equals("ModernerBetaBiomeCacheMixin") || hook.endsWith("ChunkCacheMixin") || hook.equals("ModernerBetaSurfaceHeightMixin")
					? "Eternal Return worlds still generate the same, only more slowly."
					: hook.equals("ModernerBetaHeightMixin")
					? "Eternal Return worlds still generate, but without deep stepped oceans or sinkholes."
					: "Eternal Return worlds still generate, but biome stone may show columns of plain stone under Moderner Beta's bare-rock patches.";
			LOGGER.warn("Eternal Return: Moderner Beta has changed ({} has no {} with {} argument(s)), so the {} hook is off. {} "
							+ "Please report this with your Moderner Beta version.", targetClassName, runtimeName((String) target[0]), target[1], hook, effect);
		}
		return found;
	}

	private static final Pattern INTERMEDIARY_CLASS = Pattern.compile("L(net/minecraft/class_[0-9$_a-z]+);");

	/** A descriptor with its intermediary Minecraft class names mapped to the running game's. */
	private static String runtimeDescriptor(String descriptor) {
		Matcher matcher = INTERMEDIARY_CLASS.matcher(descriptor);
		StringBuilder out = new StringBuilder();
		while (matcher.find()) {
			String mapped = FabricLoader.getInstance().getMappingResolver()
					.mapClassName("intermediary", matcher.group(1).replace('/', '.')).replace('.', '/');
			matcher.appendReplacement(out, Matcher.quoteReplacement("L" + mapped + ";"));
		}
		return matcher.appendTail(out).toString();
	}

	/** A method name, or "intermediary name=owner;descriptor" for one that overrides a Minecraft method, in the running game's names. */
	private static String runtimeName(String name) {
		int equals = name.indexOf('=');
		if (equals < 0) {
			return name;
		}
		int semicolon = name.indexOf(';', equals);
		return FabricLoader.getInstance().getMappingResolver().mapMethodName("intermediary",
				name.substring(equals + 1, semicolon), name.substring(0, equals), name.substring(semicolon + 1));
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
