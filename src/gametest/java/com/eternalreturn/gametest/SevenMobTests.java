package com.eternalreturn.gametest;

import com.eternalreturn.mobs.SevenMobs;
import com.eternalreturn.mobs.entity.BleeperEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.function.Consumer;

/** The seven mobs of SevenMobs, each in a batch of its own (explosions and noise reach neighbouring tests). */
public class SevenMobTests implements FabricGameTest {
	private static final String ARENA = "eternalreturn_test:arena";

	/** All the stacks of one roll of a mob's loot table, killed by the given damage. */
	static List<ItemStack> loot(TestContext ctx, LivingEntity mob, DamageSource source) {
		ServerWorld world = ctx.getWorld();
		LootTable table = world.getServer().getReloadableRegistries().getLootTable(mob.getLootTable());
		LootContextParameterSet params = new LootContextParameterSet.Builder(world).add(LootContextParameters.THIS_ENTITY, mob)
				.add(LootContextParameters.ORIGIN, mob.getPos()).add(LootContextParameters.DAMAGE_SOURCE, source).build(LootContextTypes.ENTITY);
		return table.generateLoot(params);
	}

	static int count(List<ItemStack> stacks, net.minecraft.item.Item item) {
		return stacks.stream().filter(s -> s.isOf(item)).mapToInt(ItemStack::getCount).sum();
	}

	/** Runs check every tick until it completes the test (or the tick limit fails it). */
	static void every(TestContext ctx, Consumer<Integer> check) {
		int[] tick = {0};
		ctx.runAtEveryTick(() -> check.accept(tick[0]++));
	}

	/**
	 * A lit bleeper blows up and lives, unhurt, then rests REST ticks; kept on a burning fuse (as when it closes on a
	 * player), it blows again once rested, and not before.
	 */
	@GameTest(templateName = ARENA, batchId = "bleeper", tickLimit = 400)
	public void bleeperBlowsUpAndLives(TestContext ctx) {
		BleeperEntity bleeper = ctx.spawnEntity(SevenMobs.BLEEPER, new BlockPos(8, 2, 20));
		bleeper.ignite();
		int[] firstAt = {-1};
		every(ctx, tick -> {
			if (bleeper.getBlasts() >= 1) {
				// As the ignite goal does next to a player: it asks for a burning fuse every tick.
				bleeper.setFuseSpeed(1);
			}
			if (bleeper.getBlasts() == 1 && firstAt[0] < 0) {
				firstAt[0] = tick;
				ctx.assertTrue(bleeper.isAlive(), "alive after its blast");
				ctx.assertTrue(bleeper.getHealth() == bleeper.getMaxHealth(), "unhurt by its blast: " + bleeper.getHealth());
				ctx.assertTrue(bleeper.getRest() > 0, "resting after its blast");
			}
			if (bleeper.getBlasts() >= 2) {
				ctx.assertTrue(tick - firstAt[0] >= BleeperEntity.REST, "rested " + BleeperEntity.REST + " ticks first, blew again after " + (tick - firstAt[0]));
				ctx.assertTrue(bleeper.isAlive() && bleeper.getHealth() == bleeper.getMaxHealth(), "still alive and unhurt");
				ctx.complete();
			}
		});
	}

	/** It drops TNT, 1 or 2 (more with Looting). */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "bleeper")
	public void bleeperDropsTnt(TestContext ctx) {
		BleeperEntity bleeper = ctx.spawnEntity(SevenMobs.BLEEPER, new BlockPos(4, 2, 4));
		for (int i = 0; i < 20; i++) {
			int tnt = count(loot(ctx, bleeper, ctx.getWorld().getDamageSources().generic()), Items.TNT);
			ctx.assertTrue(tnt >= 1 && tnt <= 2, "1 or 2 TNT, got " + tnt);
		}
		ctx.complete();
	}
}
