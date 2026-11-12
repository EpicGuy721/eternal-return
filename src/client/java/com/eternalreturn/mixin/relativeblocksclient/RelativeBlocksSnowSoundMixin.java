package com.eternalreturn.mixin.relativeblocksclient;

import com.eternalreturn.blocks.SnowCover;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldEvents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mining the snow in a shared space of Olaf's Relatively Placed Blocks sounds and crumbles as snow. That mod leaves every
 * break of a shared space to the server (its client mixin returns at the head of breakBlock), and the server sends the
 * sound of a break to everyone but the player who broke it, whose own game plays it as it breaks the block: so the
 * player heard nothing. Here, before that mod's hook (an earlier priority), the snow's break is played in the player's
 * own game. Applied only when that mod is installed (RelativeBlocksClientMixinPlugin).
 */
@Mixin(value = ClientPlayerInteractionManager.class, priority = 900)
public abstract class RelativeBlocksSnowSoundMixin {
	@Shadow
	@Final
	private MinecraftClient client;

	@Inject(method = "breakBlock", at = @At("HEAD"))
	private void eternalreturn$snowSounds(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (this.client.world == null || this.client.player == null) {
			return;
		}
		BlockState state = this.client.world.getBlockState(pos);
		int layers = SnowCover.layers(this.client.world, pos, state);
		if (layers > 0 && SnowCover.isSharedSpace(state.getBlock()) && SnowCover.aimsSnow(this.client.player, this.client.world, pos, state)) {
			this.client.world.syncWorldEvent(this.client.player, WorldEvents.BLOCK_BROKEN, pos, Block.getRawIdFromState(SnowCover.asSnowLayer(layers)));
		}
	}
}
