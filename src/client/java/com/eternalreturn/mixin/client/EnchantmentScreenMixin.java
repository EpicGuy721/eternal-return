package com.eternalreturn.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.EnchantmentScreen;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The enchanting table's screen without experience: this pack has none, so no option is greyed out for want of levels, and
 * the green experience orbs and level numbers beside the options, and the "Level Requirement" and "N Enchantment Levels"
 * lines of their tooltips, are gone (the lapis line stays). Every hook is require = 0: purely cosmetic, so a conflicting
 * UI mod can't crash the game over it.
 */
@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin {
	private static final Set<String> EXPERIENCE_LINES = Set.of("container.enchant.level.requirement", "container.enchant.level.one",
			"container.enchant.level.many");

	/**
	 * The screen greys out options and shows "Level Requirement" based on the player's level: present the player as always
	 * qualifying. Both owners are listed because the field is read through a ClientPlayerEntity reference.
	 */
	@ModifyExpressionValue(method = {"drawBackground", "render"},
			at = {
					@At(value = "FIELD", target = "Lnet/minecraft/client/network/ClientPlayerEntity;experienceLevel:I"),
					@At(value = "FIELD", target = "Lnet/minecraft/entity/player/PlayerEntity;experienceLevel:I")
			},
			require = 0)
	private int eternalreturn$alwaysQualifies(int original) {
		return Integer.MAX_VALUE;
	}

	/** The experience orbs (the only 16 x 16 sprites drawn there; the option slots are 108 x 19). */
	@WrapOperation(method = "drawBackground", require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lnet/minecraft/util/Identifier;IIII)V"))
	private void eternalreturn$noOrbs(DrawContext context, Identifier texture, int x, int y, int width, int height, Operation<Void> original) {
		if (width != 16 || height != 16) {
			original.call(context, texture, x, y, width, height);
		}
	}

	/** The level number at the right of each option. */
	@WrapOperation(method = "drawBackground", require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)I"))
	private int eternalreturn$noLevelNumber(DrawContext context, TextRenderer renderer, String text, int x, int y, int color, Operation<Integer> original) {
		return x;
	}

	/** The tooltip's experience lines. */
	@ModifyArg(method = "render", index = 1, require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTooltip(Lnet/minecraft/client/font/TextRenderer;Ljava/util/List;II)V"))
	private List<Text> eternalreturn$noExperienceLines(List<Text> lines) {
		List<Text> kept = new ArrayList<>();
		for (Text line : lines) {
			if (!(line.getContent() instanceof TranslatableTextContent content && EXPERIENCE_LINES.contains(content.getKey()))) {
				kept.add(line);
			}
		}
		return kept;
	}
}
