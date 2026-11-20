package com.eternalreturn.mixin.mobs;

import com.eternalreturn.mobs.entity.ObsidianGolemEntity;
import net.minecraft.block.CarvedPumpkinBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A pumpkin on four obsidian blocks in a T builds an obsidian golem (ObsidianGolemEntity), by hand or from a dispenser. */
@Mixin(CarvedPumpkinBlock.class)
public abstract class CarvedPumpkinObsidianGolemMixin {
	@Inject(method = "trySpawnEntity", at = @At("HEAD"), cancellable = true)
	private void eternalreturn$obsidianGolem(World world, BlockPos pos, CallbackInfo ci) {
		if (ObsidianGolemEntity.tryBuild(world, pos)) {
			ci.cancel();
		}
	}

	@Inject(method = "canDispense", at = @At("RETURN"), cancellable = true)
	private void eternalreturn$obsidianGolemDispense(WorldView world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && ObsidianGolemEntity.canBuild(world, pos)) {
			cir.setReturnValue(true);
		}
	}
}
