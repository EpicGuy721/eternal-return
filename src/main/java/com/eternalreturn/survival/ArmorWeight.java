package com.eternalreturn.survival;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.config.EternalReturnConfig;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import java.util.Map;

/**
 * Armor weight (survival.armorWeight): each armor material has a weight, the share of walking speed a
 * full set of it takes away, split over the pieces (helmet 15%, chestplate 40%, leggings 30%, boots 15%
 * of the set's weight). A full diamond set takes 30%, as much as Slowness II; netherite and iron 15%
 * (Slowness I); gold 20%; chainmail 8%; leather and turtle 3%. Weightless on a piece makes it weigh
 * nothing. Applied to players and to mobs wearing armor (not horses, whose armor is their own) as one speed modifier,
 * updated when their armor changes. Weight also steadies: knockback is cut by the same share as the speed (a full
 * diamond set takes 30% off it), on top of netherite's own knockback resistance (survival.armorWeightKnockback).
 */
public final class ArmorWeight {
	public static final Identifier MODIFIER_ID = EternalReturn.id("armor_weight");
	public static final Identifier KNOCKBACK_ID = EternalReturn.id("armor_weight_knockback");
	public static final Identifier WEIGHTLESS = EternalReturn.id("weightless");
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private ArmorWeight() {
	}

	/** The share of a full set's weight each piece carries. */
	static double share(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD, FEET -> 0.15;
			case CHEST -> 0.40;
			case LEGS -> 0.30;
			default -> 0.0;
		};
	}

	/** How much walking speed this piece takes away (0.06 = 6%), or 0 for anything that isn't armor or is Weightless. */
	public static double weight(ItemStack stack) {
		if (!(stack.getItem() instanceof ArmorItem armor) || isWeightless(stack)) {
			return 0.0;
		}
		Map<String, Double> sets = EternalReturnConfig.get().survival.armorWeight;
		String material = armor.getMaterial().getKey().map(key -> key.getValue().toString()).orElse("");
		// Curse of Heaviness (Curses) doubles a piece's weight.
		double heavy = com.eternalreturn.logic.Curses.has(stack, com.eternalreturn.logic.Curses.HEAVINESS) ? 2.0 : 1.0;
		return sets.getOrDefault(material, 0.0) * share(armor.getSlotType()) * heavy;
	}

	public static boolean isWeightless(ItemStack stack) {
		ItemEnchantmentsComponent enchantments = stack.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
		return enchantments.getEnchantments().stream().anyMatch(entry -> entry.matchesId(WEIGHTLESS));
	}

	public static double total(LivingEntity entity) {
		if (entity instanceof AbstractHorseEntity) {
			return 0.0;
		}
		double total = 0.0;
		for (EquipmentSlot slot : SLOTS) {
			total += weight(entity.getEquippedStack(slot));
		}
		return Math.min(total, 0.9);
	}

	/** Server side, each tick for players, every few for mobs: brings the speed and knockback modifiers in line with the armor worn. */
	public static void update(LivingEntity entity) {
		double weight = total(entity);
		set(entity.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED), MODIFIER_ID, -weight, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		double steady = EternalReturnConfig.get().survival.armorWeightKnockback ? weight : 0.0;
		set(entity.getAttributeInstance(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE), KNOCKBACK_ID, steady, EntityAttributeModifier.Operation.ADD_VALUE);
	}

	private static void set(EntityAttributeInstance attribute, Identifier id, double value, EntityAttributeModifier.Operation operation) {
		if (attribute == null) {
			return;
		}
		EntityAttributeModifier current = attribute.getModifier(id);
		if (current != null && current.value() == value) {
			return;
		}
		if (current != null) {
			attribute.removeModifier(id);
		}
		if (value != 0.0) {
			attribute.addTemporaryModifier(new EntityAttributeModifier(id, value, operation));
		}
	}
}
