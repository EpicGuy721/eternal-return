package com.eternalreturn.mixin.survival;

import com.eternalreturn.survival.FallingBeehives;
import net.minecraft.block.Block;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A falling beehive breaks where it lands (FallingBeehives). */
@Mixin(FallingBlockEntity.class)
abstract class FallingBeehiveLandingMixin {
	@Inject(method = "onDestroyedOnLanding", at = @At("HEAD"))
	private void eternalreturn$hiveLands(Block block, BlockPos pos, CallbackInfo ci) {
		FallingBeehives.land((FallingBlockEntity) (Object) this, pos);
	}
}
