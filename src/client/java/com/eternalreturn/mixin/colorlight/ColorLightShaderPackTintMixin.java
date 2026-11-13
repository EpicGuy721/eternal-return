package com.eternalreturn.mixin.colorlight;

import java.lang.reflect.Field;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ColorLight (an optional client mod) can't run its GPU lighting under an Iris shader pack, so it bakes its light colours
 * into the blocks' own colours instead. Shader packs such as Complementary (the owner's, with its own coloured lighting
 * on) work out what a pixel is from its colour: in tinted light every pixel of a diamond ore read as diamond and the
 * whole block glowed. While a shader pack is on, the blocks keep their own colours and the pack colours the light. With
 * shaders off ColorLight is unchanged. Applied only when ColorLight is installed and the method is still there
 * (ColorLightMixinPlugin).
 */
@Mixin(targets = "me.mrhikmen.colorlight.client.core.render.TintedBakedModel", remap = false)
public abstract class ColorLightShaderPackTintMixin {
	@Unique
	private static Field eternalreturn$shaderPackActive;
	@Unique
	private static boolean eternalreturn$broken;

	/** The per-quad colouring: under a shader pack, keep the quad as it is. */
	@Inject(method = "lambda$emitBlockQuads$0", at = @At("HEAD"), cancellable = true, remap = false)
	private static void eternalreturn$noTintUnderShaders(CallbackInfoReturnable<Boolean> cir) {
		if (eternalreturn$broken) {
			return;
		}
		try {
			if (eternalreturn$shaderPackActive == null) {
				Field field = Class.forName("me.mrhikmen.colorlight.client.core.render.gpu.ColorLightGpu").getDeclaredField("shaderPackActive");
				field.setAccessible(true);
				eternalreturn$shaderPackActive = field;
			}
			if (eternalreturn$shaderPackActive.getBoolean(null)) {
				cir.setReturnValue(true);
			}
		} catch (ReflectiveOperationException e) {
			eternalreturn$broken = true;
		}
	}
}
