package com.eternalreturn.mixin.survival;

import com.eternalreturn.survival.FallingBeehives;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Beehives don't override these: placing one with nothing beside it, and the scheduled tick where it falls (FallingBeehives). */
@Mixin(AbstractBlock.class)
abstract class BeehiveFallMixin {
	@Inject(method = "onBlockAdded", at = @At("HEAD"))
	private void eternalreturn$hivePlaced(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify, CallbackInfo ci) {
		FallingBeehives.scheduleIfLoose(state, world, pos);
	}

	@Inject(method = "scheduledTick", at = @At("HEAD"))
	private void eternalreturn$hiveFalls(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
		FallingBeehives.fall(state, world, pos);
	}
}
