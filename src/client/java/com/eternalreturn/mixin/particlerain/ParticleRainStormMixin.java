package com.eternalreturn.mixin.particlerain;

import com.eternalreturn.client.weather.ParticleRainCompat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * With storms (ClientWeather), Particle Rain spawns its rain, snow and their drips and splashes only where a storm rains,
 * about as thickly as the storm covers there (ParticleRainCompat), instead of wherever the sky is dark. Each spawn asks
 * VersionUtil.getPrecipitationAt what falls there; outside the storms this answers "nothing". Applied only when Particle
 * Rain is installed (ParticleRainMixinPlugin).
 */
@Mixin(targets = "pigcart.particlerain.ParticleSpawner", remap = false)
public abstract class ParticleRainStormMixin {
	@WrapOperation(method = {"tickSkyFX", "tickSurfaceFX", "tickBlockFX"},
			at = @At(value = "INVOKE", target = "Lpigcart/particlerain/VersionUtil;getPrecipitationAt"), remap = false)
	private static Biome.Precipitation eternalreturn$onlyInStorms(World world, RegistryEntry<Biome> biome, BlockPos pos,
			Operation<Biome.Precipitation> original) {
		Biome.Precipitation precipitation = original.call(world, biome, pos);
		return precipitation != Biome.Precipitation.NONE && !ParticleRainCompat.stormFalls(world, pos) ? Biome.Precipitation.NONE : precipitation;
	}
}
