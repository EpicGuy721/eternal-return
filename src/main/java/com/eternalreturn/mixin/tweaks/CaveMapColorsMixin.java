package com.eternalreturn.mixin.tweaks;

import com.eternalreturn.items.CaveMaps;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.map.MapState;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A cave map (one with eternalreturn:cave_level) draws its level instead of the surface (CaveMaps). */
@Mixin(FilledMapItem.class)
abstract class CaveMapColorsMixin {
	@WrapOperation(method = "inventoryTick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/item/FilledMapItem;updateColors(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/item/map/MapState;)V"))
	private void eternalreturn$caveColors(FilledMapItem item, World world, Entity entity, MapState state, Operation<Void> original,
			ItemStack stack, World tickWorld, Entity holder, int slot, boolean selected) {
		Integer level = stack.get(CaveMaps.CAVE_LEVEL);
		if (level == null) {
			original.call(item, world, entity, state);
		} else {
			CaveMaps.updateColors(world, entity, state, level);
		}
	}
}
