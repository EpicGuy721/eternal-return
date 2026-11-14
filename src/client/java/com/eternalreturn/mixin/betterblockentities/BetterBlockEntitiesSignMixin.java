package com.eternalreturn.mixin.betterblockentities;

import com.eternalreturn.blocks.InvisibleSigns;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Better Block Entities (an optional client mod in the owner's pack) draws still signs into the world's terrain instead of
 * through the sign renderer, where this mod leaves out an invisible sign's board (InvisibleSigns, SignRendererMixin): the
 * board showed. An invisible sign is kept out of its terrain drawing (it then finds no block entity there to draw), so it
 * goes through the sign renderer, which draws only its text. Applied only when that mod is installed
 * (BetterBlockEntitiesMixinPlugin).
 */
@Mixin(targets = "betterblockentities.client.chunk.pipeline.BBEBlockRenderer", remap = false)
public abstract class BetterBlockEntitiesSignMixin {
	@ModifyExpressionValue(method = "emitBlockModel",
			at = @At(value = "INVOKE", target = "Lbetterblockentities/client/chunk/pipeline/BBEBlockRenderer;tryGetBlockEntity"), remap = false)
	private BlockEntity eternalreturn$noInvisibleSigns(BlockEntity entity) {
		return InvisibleSigns.isInvisible(entity) ? null : entity;
	}
}
