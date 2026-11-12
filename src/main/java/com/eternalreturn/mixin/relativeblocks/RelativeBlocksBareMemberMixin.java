package com.eternalreturn.mixin.relativeblocks;

import com.eternalreturn.blocks.SnowCover;
import net.minecraft.block.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * What goes into a shared space of Olaf's Relatively Placed Blocks goes in without its snowy mark: the shared space holds
 * the snow itself, on its floor (SnowCover.isSharedSpace), and a plant left alone in it takes that snow back with it
 * (ChunkSnowMixin). So no stale mark is kept inside, to come out as snow that isn't there. Applied only when that mod is
 * installed (RelativeBlocksMixinPlugin).
 */
@Mixin(targets = "com.lukeolafp.relativeblocks.blocks.BlockClusterBlockEntity", remap = false)
public abstract class RelativeBlocksBareMemberMixin {
	@ModifyVariable(method = "setCell", at = @At("HEAD"), argsOnly = true, remap = false)
	private BlockState eternalreturn$bare(BlockState state) {
		return state == null ? null : SnowCover.bare(state);
	}
}
