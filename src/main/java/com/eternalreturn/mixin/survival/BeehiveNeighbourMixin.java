package com.eternalreturn.mixin.survival;

import com.eternalreturn.survival.FallingBeehives;
import net.minecraft.block.BeehiveBlock;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A neighbour of a beehive changed: it falls if nothing is left beside it (FallingBeehives). */
@Mixin(BeehiveBlock.class)
abstract class BeehiveNeighbourMixin {
	@Inject(method = "getStateForNeighborUpdate", at = @At("HEAD"))
	private void eternalreturn$hiveNeighbour(BlockState state, Direction direction, BlockState neighborState, WorldAccess world, BlockPos pos, BlockPos neighborPos,
			CallbackInfoReturnable<BlockState> cir) {
		FallingBeehives.scheduleIfLoose(state, world, pos);
	}
}
