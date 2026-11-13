package com.eternalreturn.mixin.particlerain;

import com.eternalreturn.client.weather.WindClient;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Particle Rain's rain, snow and dust blow with Eternal Return's wind (WindClient.particleWind) instead of its own, so
 * they go the way the storms, clouds and the storms' own rain and snow do. (With WindLink installed, WindLink drives
 * them instead, and WindLinkCompat holds WindLink's wind to ours.) Applied only when Particle Rain is installed
 * (ParticleRainMixinPlugin).
 */
@Mixin(targets = "pigcart.particlerain.ParticleRain", remap = false)
public abstract class ParticleRainWindMixin {
	@Inject(method = "getWind", at = @At("HEAD"), cancellable = true, remap = false)
	private static void eternalreturn$ourWind(double x, double y, double z, CallbackInfoReturnable<Vector3f> cir) {
		cir.setReturnValue(WindClient.particleWind(y));
	}
}
