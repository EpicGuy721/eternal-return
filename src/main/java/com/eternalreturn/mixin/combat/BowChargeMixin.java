package com.eternalreturn.mixin.combat;

import com.eternalreturn.items.BowCharge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Quick Charge draws a bow faster (BowCharge). */
@Mixin(BowItem.class)
abstract class BowChargeMixin {
	@WrapOperation(method = "onStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/BowItem;getPullProgress(I)F"))
	private float eternalreturn$quickCharge(int useTicks, Operation<Float> original, ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		return original.call(BowCharge.scaledUseTicks(stack, user, useTicks));
	}
}
