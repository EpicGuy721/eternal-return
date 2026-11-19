package com.eternalreturn.gametest;

import com.eternalreturn.mobs.SevenMobs;
import com.eternalreturn.mobs.entity.BleeperEntity;
import com.eternalreturn.mobs.entity.SpawnerheadEntity;
import com.eternalreturn.mixin.mobs.MobEntityAccessor;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Box;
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

	/** A spawnerhead that stands still (no goals). */
	static SpawnerheadEntity stillSpawnerhead(TestContext ctx, BlockPos pos) {
		SpawnerheadEntity head = ctx.spawnEntity(SevenMobs.SPAWNERHEAD, pos);
		((MobEntityAccessor) head).eternalreturn$goalSelector().clear(goal -> true);
		((MobEntityAccessor) head).eternalreturn$targetSelector().clear(goal -> true);
		return head;
	}

	/** A player's hit makes it spawn an undead mob (from its tag) beside it, set on that player; at most MAX_NEARBY about. */
	@GameTest(templateName = ARENA, batchId = "spawnerhead", tickLimit = 200)
	public void spawnerheadSummonsUndeadWhenHit(TestContext ctx) {
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 26));
		SpawnerheadEntity head = stillSpawnerhead(ctx, new BlockPos(8, 2, 20));
		Box near = new Box(head.getBlockPos()).expand(6.0);
		ctx.runAtTick(2, () -> {
			ctx.assertTrue(head.damage(ctx.getWorld().getDamageSources().playerAttack(player), 1.0F), "the hit lands");
			List<MobEntity> summoned = ctx.getWorld().getEntitiesByClass(MobEntity.class, near, m -> m.getType().isIn(SpawnerheadEntity.SUMMONS));
			ctx.assertTrue(summoned.size() == 1, "one undead mob beside it, got " + summoned);
			ctx.assertTrue(summoned.get(0).getTarget() == player, "set on the player who hit it");
			// Many more summons than are allowed about at once.
			for (int i = 0; i < 20; i++) {
				head.summon(ctx.getWorld(), player);
			}
			int about = ctx.getWorld().getEntitiesByClass(MobEntity.class, near.expand(12.0), m -> m.getType().isIn(SpawnerheadEntity.SUMMONS)).size();
			ctx.assertTrue(about == SpawnerheadEntity.MAX_NEARBY, SpawnerheadEntity.MAX_NEARBY + " about at most, got " + about);
			ctx.complete();
		});
	}

	/** One time in four, an empty spawner (out of 400 kills, 70 to 130); always some rotten flesh at most 2. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "spawnerhead")
	public void spawnerheadDropsSpawner(TestContext ctx) {
		SpawnerheadEntity head = ctx.spawnEntity(SevenMobs.SPAWNERHEAD, new BlockPos(4, 2, 4));
		int spawners = 0;
		for (int i = 0; i < 400; i++) {
			List<ItemStack> drops = loot(ctx, head, ctx.getWorld().getDamageSources().generic());
			spawners += count(drops, Items.SPAWNER);
			ctx.assertTrue(count(drops, Items.ROTTEN_FLESH) <= 2, "at most 2 rotten flesh");
		}
		ctx.assertTrue(spawners >= 70 && spawners <= 130, "about a quarter drop a spawner: " + spawners + " of 400");
		ctx.complete();
	}
}
