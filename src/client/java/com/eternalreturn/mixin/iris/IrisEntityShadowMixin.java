package com.eternalreturn.mixin.iris;

import java.lang.reflect.Method;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Iris (an optional client mod) hides the round shadows under mobs and players whenever a shader pack draws sun
 * shadows, which leaves nothing at all underground, where no sun reaches. With this modpack's own pack
 * (shaderpack/EternalReturnBeta) they stay, as in beta. Applied only when Iris is installed and the method is still
 * there (IrisMixinPlugin).
 */
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
public abstract class IrisEntityShadowMixin {
	@Unique
	private static Method eternalreturn$packName;

	@Inject(method = "shouldDisableVanillaEntityShadows", at = @At("HEAD"), cancellable = true, remap = false)
	private void eternalreturn$keepBetaShadows(CallbackInfoReturnable<Boolean> cir) {
		try {
			if (eternalreturn$packName == null) {
				eternalreturn$packName = Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName");
			}
			Object name = eternalreturn$packName.invoke(null);
			if (name != null && name.toString().startsWith("EternalReturnBeta")) {
				cir.setReturnValue(false);
			}
		} catch (ReflectiveOperationException e) {
			// Iris changed: keep its own behaviour.
		}
	}
}
