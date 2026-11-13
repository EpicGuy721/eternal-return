package com.eternalreturn.mixin.client;

import com.eternalreturn.client.weather.WindClient;
import net.minecraft.client.particle.CherryLeavesParticle;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Falling cherry petals and maple leaves (which are cherry petals with other sprites) drift with the wind (WindClient). */
@Mixin(CherryLeavesParticle.class)
public abstract class LeafWindMixin extends SpriteBillboardParticle {
	protected LeafWindMixin(ClientWorld world, double x, double y, double z) {
		super(world, x, y, z);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void eternalreturn$drift(CallbackInfo ci) {
		if (!this.dead && !this.onGround) {
			this.move(WindClient.driftX(), 0.0, WindClient.driftZ());
		}
	}
}
