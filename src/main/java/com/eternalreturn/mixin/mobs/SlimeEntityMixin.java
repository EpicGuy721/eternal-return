package com.eternalreturn.mixin.mobs;

import com.eternalreturn.mobs.Slimes;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bigger slimes (Slimes.maybeGrow), only as big as the space they spawn in allows (Slimes.fitSpace), slimes with a skeleton
 * on top (ZombieHabits), and no slime chunks (mobs.slimeChunks).
 */
@Mixin(SlimeEntity.class)
public abstract class SlimeEntityMixin {
	/** Natural spawns stop before the slime chunk check (swamps come before it, the night rain in SpawnRestrictionMixin). */
	@Inject(method = "canSpawn", cancellable = true, at = @At(value = "NEW", target = "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/ChunkPos;"))
	private static void eternalreturn$noSlimeChunks(net.minecraft.entity.EntityType<SlimeEntity> type, net.minecraft.world.WorldAccess world, SpawnReason reason,
			net.minecraft.util.math.BlockPos pos, net.minecraft.util.math.random.Random random, CallbackInfoReturnable<Boolean> cir) {
		if (!com.eternalreturn.config.EternalReturnConfig.get().mobs.slimeChunks) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "initialize", at = @At("TAIL"))
	private void eternalreturn$bigger(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CallbackInfoReturnable<EntityData> cir) {
		SlimeEntity slime = (SlimeEntity) (Object) this;
		Slimes.maybeGrow(slime, world.getRandom());
		Slimes.fitSpace(slime, world, reason);
		if (slime.getType() == net.minecraft.entity.EntityType.SLIME && slime.getSize() >= 2) {
			com.eternalreturn.mobs.ZombieHabits.trySkeletonRider(slime, world, difficulty, reason, com.eternalreturn.config.EternalReturnConfig.get().mobs.slimeSkeletonChance);
		}
	}
}
