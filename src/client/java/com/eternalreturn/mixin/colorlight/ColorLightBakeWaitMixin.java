package com.eternalreturn.mixin.colorlight;

import java.lang.reflect.Field;
import java.util.concurrent.locks.ReentrantLock;

import me.mrhikmen.colorlight.client.core.light.engine.ColorLightEngine;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ColorLight (an optional client mod), when a block changes, clears the coloured light around it and fills it in again
 * while holding its lock, but the chunk builders read the colours without waiting for that lock. While it bakes its
 * colours into the blocks (whenever a shader pack is on), any block built in that moment came out with no colour, so
 * placing or breaking a block flashed the lights around it white until those chunks were built again. Here each block
 * waits for an update in progress to finish before reading its colours. Applied only when ColorLight is installed and
 * the method is still there (ColorLightMixinPlugin).
 */
@Mixin(targets = "me.mrhikmen.colorlight.client.core.render.TintedBakedModel$Sampler", remap = false)
public abstract class ColorLightBakeWaitMixin {
	@Unique
	private static Field eternalreturn$lockField;
	@Unique
	private static boolean eternalreturn$broken;

	@Inject(method = "begin", at = @At("HEAD"), remap = false)
	private void eternalreturn$waitForUpdate(ColorLightEngine engine, BlockRenderView view, BlockPos pos, CallbackInfo ci) {
		if (engine == null || eternalreturn$broken) {
			return;
		}
		try {
			if (eternalreturn$lockField == null) {
				Field field = ColorLightEngine.class.getDeclaredField("lock");
				field.setAccessible(true);
				eternalreturn$lockField = field;
			}
			ReentrantLock lock = (ReentrantLock) eternalreturn$lockField.get(engine);
			if (lock.isLocked() && !lock.isHeldByCurrentThread()) {
				lock.lock();
				lock.unlock();
			}
		} catch (ReflectiveOperationException | ClassCastException e) {
			eternalreturn$broken = true;
		}
	}
}
