package com.eternalreturn.mixin.particlerain;

import com.eternalreturn.client.weather.ParticleRainCompat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pigcart.particlerain.config.ParticleData;

/**
 * With storms (ClientWeather), Particle Rain's weather effects (rain, snow, their splashes and drips, and the dust it blows
 * where nothing falls, as in a desert) spawn only where a storm is, about as thickly as the storm covers there
 * (ParticleRainCompat), instead of wherever the sky is dark. Each spawn asks its effect's weather whether it is on; for the
 * effects that come with weather this also asks whether a storm covers the spot. Its effects for clear weather, after
 * weather and always (fog) are left alone. Applied only when Particle Rain is installed (ParticleRainMixinPlugin).
 */
@Mixin(targets = "pigcart.particlerain.ParticleSpawner", remap = false)
public abstract class ParticleRainStormMixin {
	/** Where tickSkyFX is trying to spawn. */
	@Shadow(remap = false)
	@Final
	private static BlockPos.Mutable pos;

	/** The ground under where tickSurfaceFX is trying to spawn. */
	@Shadow(remap = false)
	@Final
	private static BlockPos.Mutable heightmapPos;

	@WrapOperation(method = "tickSkyFX", at = @At(value = "INVOKE", target = "Lpigcart/particlerain/config/ParticleData$Weather;isCurrent"), remap = false)
	private static Boolean eternalreturn$skyInStorms(ParticleData.Weather weather, ClientWorld world, Operation<Boolean> original) {
		return original.call(weather, world) && eternalreturn$storm(weather, world, pos);
	}

	@WrapOperation(method = "tickSurfaceFX", at = @At(value = "INVOKE", target = "Lpigcart/particlerain/config/ParticleData$Weather;isCurrent"), remap = false)
	private static Boolean eternalreturn$surfaceInStorms(ParticleData.Weather weather, ClientWorld world, Operation<Boolean> original) {
		return original.call(weather, world) && eternalreturn$storm(weather, world, heightmapPos);
	}

	@WrapOperation(method = "tickBlockFX", at = @At(value = "INVOKE", target = "Lpigcart/particlerain/config/ParticleData$Weather;isCurrent"), remap = false)
	private static Boolean eternalreturn$blockInStorms(ParticleData.Weather weather, ClientWorld world, Operation<Boolean> original,
			@Local(argsOnly = true) BlockPos.Mutable source) {
		return original.call(weather, world) && eternalreturn$storm(weather, world, source);
	}

	/** Whether a storm lets this effect spawn here: always, unless it is one that comes with weather. */
	private static boolean eternalreturn$storm(ParticleData.Weather weather, ClientWorld world, BlockPos at) {
		String name = weather.name();
		boolean withWeather = name.equals("DURING_WEATHER") || name.equals("ONLY_DURING_NORMAL_WEATHER") || name.equals("ONLY_DURING_STORMY_WEATHER");
		return !withWeather || ParticleRainCompat.stormFalls(world, at);
	}
}
