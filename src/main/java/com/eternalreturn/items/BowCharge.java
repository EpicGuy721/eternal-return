package com.eternalreturn.items;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

/**
 * Quick Charge on a bow: it draws as much faster as a crossbow loads (a second's draw, a quarter shorter per level as
 * the crossbow's 1.25 seconds are, BowChargeMixin; Quick Charge V draws at once). Multishot and Piercing need nothing
 * here: vanilla's bow already reads them from the weapon once the enchantments can go on it
 * (tools/enchantments/build_enchantments.py).
 */
public final class BowCharge {
	private BowCharge() {
	}

	/** Ticks a full draw of this bow takes (20 without Quick Charge; at least 1). */
	public static float drawTicks(ItemStack bow, LivingEntity user) {
		float seconds = EnchantmentHelper.getCrossbowChargeTime(bow, user, 1.0F);
		return Math.max(1.0F, seconds * 20.0F);
	}

	/** The ticks the bow has been drawn for, scaled so that vanilla's 20-tick pull reads a full draw at drawTicks. */
	public static int scaledUseTicks(ItemStack bow, LivingEntity user, int useTicks) {
		float draw = drawTicks(bow, user);
		return draw >= 20.0F ? useTicks : Math.round(useTicks * 20.0F / draw);
	}
}
