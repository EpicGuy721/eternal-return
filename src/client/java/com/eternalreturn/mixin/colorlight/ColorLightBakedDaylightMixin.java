package com.eternalreturn.mixin.colorlight;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ColorLight (an optional client mod), when it bakes its colours into the blocks (whenever a shader pack is on, since its
 * GPU lighting can't run then), fades a light's colour out by the daylight on each face, so every torch is white in the
 * open by day. The owner wants torches coloured by day, as ColorLightShaderMixin gives the GPU lighting. Here the colour
 * fades by how much of the brightness at that face comes from the sky rather than the torch, on beta's light table (as
 * Nostalgic Tweaks and the Eternal Return Beta shader pack draw it): whole where torchlight is as bright as daylight (in
 * the dark, underground, at night and right by a torch), fading out across the open ground around it by day. Applied
 * only when ColorLight is installed and the method is still there (ColorLightMixinPlugin).
 */
@Mixin(targets = "me.mrhikmen.colorlight.client.core.light.engine.ColorLightEngine", remap = false)
public abstract class ColorLightBakedDaylightMixin {
	@Inject(method = "getDaylightFactor", at = @At("HEAD"), cancellable = true, remap = false)
	private void eternalreturn$skyShare(BlockPos pos, CallbackInfoReturnable<Float> cir) {
		ClientWorld world = MinecraftClient.getInstance().world;
		if (world == null) {
			return;
		}
		float block = eternalreturn$beta(world.getLightLevel(LightType.BLOCK, pos), false);
		float sky = eternalreturn$beta(world.getLightLevel(LightType.SKY, pos), true);
		cir.setReturnValue(block >= sky ? 0.0F : 1.0F - block / sky);
		int bl = world.getLightLevel(LightType.BLOCK, pos);
	}

	/** Nostalgic Tweaks' old-lighting brightness for a light level (round-robin relight on), as lib/light.glsl. */
	@Unique
	private static float eternalreturn$beta(int level, boolean sky) {
		float k;
		if (sky) {
			k = level >= 14 ? 0.0F : 2.6F;
		} else if (level <= 4) {
			k = 3.0F;
		} else if (level >= 14) {
			k = 1.8F;
		} else if (level == 13) {
			k = 2.7F;
		} else if (level == 12) {
			k = 3.0F;
		} else {
			k = 3.4F;
		}
		float x = 1.0F - level / 15.0F;
		return (1.0F - x) / (x * k + 1.0F) * 0.95F + 0.05F;
	}
}
