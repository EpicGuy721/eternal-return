package com.eternalreturn.mixin.client;

import net.minecraft.client.option.GameOptions;
import net.minecraft.sound.SoundCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dev checks only: with -Deternalreturn.muted (set by build.gradle for -PhiddenWindow and -Pmuted runs), the game plays at
 * master volume 0, so a scripted or test client is never heard. Only the volume the sound system reads is changed: the
 * stored setting (and options.txt, shared with the owner's own play runs) keeps its value. Without the setting nothing changes.
 */
@Mixin(GameOptions.class)
public abstract class MutedTestRunMixin {
	private static final boolean MUTED = Boolean.getBoolean("eternalreturn.muted");

	@Inject(method = "getSoundVolume", at = @At("HEAD"), cancellable = true)
	private void eternalreturn$muted(SoundCategory category, CallbackInfoReturnable<Float> cir) {
		if (MUTED && category == SoundCategory.MASTER) {
			cir.setReturnValue(0.0F);
		}
	}
}
