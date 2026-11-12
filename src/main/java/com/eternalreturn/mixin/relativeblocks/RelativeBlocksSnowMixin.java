package com.eternalreturn.mixin.relativeblocks;

import com.eternalreturn.blocks.SnowCover;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Olaf's Relatively Placed Blocks with snow logged in a plant or a shared space (SnowCover):
 * <ul>
 * <li>placing: the snow covers the floor of the space, so a click there lands on the snow, not on the ground the plant
 * stands on, and that mod then tried the space above. A click on the top of that snow is taken by it as a click on the
 * ground there, so another small block goes in beside what's in the snow (snow in hand still adds snow);</li>
 * <li>breaking: that mod takes any break of a shared space as breaking what is aimed at in it; aiming at the snow, the
 * break goes on as this mod's snow mining instead (SnowBreakMixin), which takes only the snow.</li>
 * </ul>
 * Applied only when that mod is installed (RelativeBlocksMixinPlugin).
 */
@Mixin(targets = "com.lukeolafp.relativeblocks.blocks.RelativePlacement", remap = false)
public abstract class RelativeBlocksSnowMixin {
	@ModifyVariable(method = "lambda$register$0", at = @At("HEAD"), argsOnly = true, remap = false)
	private static BlockHitResult eternalreturn$throughTheSnow(BlockHitResult hit, @Local(argsOnly = true) PlayerEntity player,
			@Local(argsOnly = true) World world, @Local(argsOnly = true) Hand hand) {
		if (hit.getSide() != Direction.UP || player == null) {
			return hit;
		}
		ItemStack stack = player.getStackInHand(hand);
		if (stack.isOf(Items.SNOW)) {
			return hit;
		}
		BlockPos clicked = hit.getBlockPos();
		BlockState state = world.getBlockState(clicked);
		if (!SnowCover.isFlora(state) || SnowCover.layers(world, clicked, state) == 0 || !SnowCover.aimsSnow(player, world, clicked, state)) {
			return hit;
		}
		return new BlockHitResult(new Vec3d(hit.getPos().x, clicked.getY(), hit.getPos().z), Direction.UP, clicked.down(), false);
	}

	@Inject(method = "breakOneMember", at = @At("HEAD"), cancellable = true, remap = false)
	private static void eternalreturn$snowFirst(World world, PlayerEntity player, BlockPos pos, BlockState state, BlockEntity entity,
			CallbackInfoReturnable<Boolean> cir) {
		if (SnowCover.isSharedSpace(state.getBlock()) && SnowCover.aimsSnow(player, world, pos, state)) {
			cir.setReturnValue(true);
		}
	}
}
