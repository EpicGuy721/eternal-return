package com.eternalreturn.mixin.survival;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BeehiveBlockEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** Lets a fallen hive's bees out and hands them back (FallingBeehives). */
@Mixin(BeehiveBlockEntity.class)
public interface BeehiveBlockEntityInvoker {
	@Invoker("tryReleaseBee")
	List<Entity> eternalreturn$releaseBees(BlockState state, BeehiveBlockEntity.BeeState beeState);
}
