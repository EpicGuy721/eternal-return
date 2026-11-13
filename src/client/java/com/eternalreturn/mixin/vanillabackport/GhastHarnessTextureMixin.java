package com.eternalreturn.mixin.vanillabackport;

import com.eternalreturn.client.VanillaBackportTextures;
import net.minecraft.item.ItemConvertible;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The texture Vanilla Backport draws for a happy ghast's harness comes from the vanilla path when a resource pack has it there
 * (VanillaBackportTextures). Applied only when Vanilla Backport is installed (VanillaBackportMixinPlugin).
 */
@Mixin(targets = "com.blackgear.vanillabackport.client.level.layer.GhastEquipmentManager", remap = false)
public abstract class GhastHarnessTextureMixin {
	@Inject(method = "getTexture", at = @At("RETURN"), cancellable = true, remap = false)
	private static void eternalreturn$vanillaPath(ItemConvertible item, CallbackInfoReturnable<Identifier> cir) {
		Identifier texture = cir.getReturnValue();
		if (texture != null) {
			cir.setReturnValue(VanillaBackportTextures.harness(texture));
		}
	}
}
