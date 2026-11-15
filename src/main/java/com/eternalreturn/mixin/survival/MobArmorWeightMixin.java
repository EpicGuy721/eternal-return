package com.eternalreturn.mixin.survival;

import com.eternalreturn.survival.ArmorWeight;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armor weight (ArmorWeight) for mobs wearing armor: slower and steadier, checked twice a second on the server. */
@Mixin(MobEntity.class)
abstract class MobArmorWeightMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void eternalreturn$armorWeight(CallbackInfo ci) {
		MobEntity self = (MobEntity) (Object) this;
		if (!self.getWorld().isClient && (self.age + self.getId()) % 10 == 0) {
			ArmorWeight.update(self);
		}
	}
}
