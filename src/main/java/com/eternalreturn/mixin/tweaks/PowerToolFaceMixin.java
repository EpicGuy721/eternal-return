package com.eternalreturn.mixin.tweaks;

import com.eternalreturn.items.PowerTools;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers which face of a block a player is mining, for the drill's 3x3 square (PowerTools). */
@Mixin(ServerPlayerInteractionManager.class)
abstract class PowerToolFaceMixin {
	@Shadow
	@Final
	protected ServerPlayerEntity player;

	@Inject(method = "processBlockBreakingAction", at = @At("HEAD"))
	private void eternalreturn$miningFace(BlockPos pos, PlayerActionC2SPacket.Action action, Direction direction, int worldHeight, int sequence, CallbackInfo ci) {
		if (action != PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK) {
			PowerTools.mining(this.player, direction);
		}
	}
}
