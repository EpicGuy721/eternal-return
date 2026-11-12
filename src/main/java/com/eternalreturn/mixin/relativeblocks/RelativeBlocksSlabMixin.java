package com.eternalreturn.mixin.relativeblocks;

import net.minecraft.block.SlabBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Olaf's Relatively Placed Blocks (an optional mod in the owner's pack) puts a slab into a different slab's open half
 * as one of its shared "block cluster" spaces, before the slab is placed. Eternal Return already makes a mixed slab of
 * the two (MixedSlabs), which takes snow, burns, breaks half by half and draws its own outline, none of which a cluster
 * does: so for ordinary (horizontal) slabs Olaf's step is skipped and this mod's mixed slab forms. Its own vertical slabs
 * still pair up its way. Applied only when it is installed (RelativeBlocksMixinPlugin).
 */
@Mixin(targets = "com.lukeolafp.relativeblocks.blocks.MixedSlabs", remap = false)
public abstract class RelativeBlocksSlabMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true, remap = false)
	private static void eternalreturn$ownMixedSlabs(PlayerEntity player, World world, BlockHitResult hit, ItemStack stack, BlockItem item,
			CallbackInfoReturnable<ActionResult> cir) {
		if (item.getBlock() instanceof SlabBlock) {
			cir.setReturnValue(null);
		}
	}
}
