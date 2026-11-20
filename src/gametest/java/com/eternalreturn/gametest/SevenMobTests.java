package com.eternalreturn.gametest;

import com.eternalreturn.mobs.SevenMobs;
import com.eternalreturn.mobs.entity.BleeperEntity;
import com.eternalreturn.mobs.entity.SpawnerheadEntity;
import com.eternalreturn.mobs.entity.ValkyrieEntity;
import com.eternalreturn.mobs.entity.AngelEntity;
import com.eternalreturn.mobs.entity.RobotEntity;
import com.eternalreturn.items.Gems;
import com.eternalreturn.worldgen.terrain.FloatingIslands;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Hand;
import net.minecraft.world.chunk.ChunkStatus;
import java.util.ArrayList;
import java.util.Comparator;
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
	/** Needs an Eternal Return world (GameTestWorld.GENERATED_WORLD_BATCHES). */
	public static final String ISLAND_BATCH = "island_mobs";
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

	/**
	 * Over a player it climbs, holds, and drops onto them with its mace, the drop adding to the blow (more than its
	 * plain swing); then it climbs back.
	 */
	@GameTest(templateName = ARENA, batchId = "valkyrie", tickLimit = 800)
	public void valkyrieDropsOntoPlayers(TestContext ctx) {
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 22));
		ValkyrieEntity valkyrie = ctx.spawnEntity(SevenMobs.VALKYRIE, new BlockPos(8, 5, 14));
		valkyrie.initialize(ctx.getWorld(), ctx.getWorld().getLocalDifficulty(valkyrie.getBlockPos()), net.minecraft.entity.SpawnReason.MOB_SUMMONED, null);
		ctx.assertTrue(valkyrie.getMainHandStack().isOf(Items.MACE), "holding a mace");
		boolean[] wasDiving = {false};
		double[] swept = {0.0, Double.NaN};
		every(ctx, tick -> {
			wasDiving[0] |= valkyrie.isDiving();
			if (!wasDiving[0]) {
				// How far round the player it has gone (radians), before its first drop.
				double angle = Math.atan2(valkyrie.getZ() - player.getZ(), valkyrie.getX() - player.getX());
				if (!Double.isNaN(swept[1])) {
					swept[0] += Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(Math.toDegrees(angle - swept[1])));
				}
				swept[1] = angle;
			}
			if (valkyrie.getSmashes() >= 1) {
				ctx.assertTrue(wasDiving[0], "it dove");
				ctx.assertTrue(swept[0] >= 180.0, "it circled the player before dropping: " + (int) swept[0] + " degrees round");
				ctx.assertTrue(player.getHealth() < player.getMaxHealth() - 7.0F, "the drop hit harder than its plain swing (6): health " + player.getHealth());
				ctx.assertTrue(valkyrie.getHealth() == valkyrie.getMaxHealth(), "no fall damage");
				ctx.complete();
			}
		});
	}

	/** Feathers, 1 to 3; a sapphire one time in 10 (out of 2,000 kills, 140 to 260); its mace one time in 100 (5 to 40). */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "valkyrie")
	public void valkyrieDrops(TestContext ctx) {
		ValkyrieEntity valkyrie = ctx.spawnEntity(SevenMobs.VALKYRIE, new BlockPos(4, 2, 4));
		int maces = 0;
		int sapphires = 0;
		for (int i = 0; i < 2000; i++) {
			List<ItemStack> drops = loot(ctx, valkyrie, ctx.getWorld().getDamageSources().generic());
			int feathers = count(drops, Items.FEATHER);
			ctx.assertTrue(feathers >= 1 && feathers <= 3, "1 to 3 feathers, got " + feathers);
			maces += count(drops, Items.MACE);
			sapphires += count(drops, Gems.SAPPHIRE);
		}
		ctx.assertTrue(sapphires >= 140 && sapphires <= 260, "a sapphire about one time in 10: " + sapphires + " of 2000");
		ctx.assertTrue(maces >= 5 && maces <= 40, "a mace about one time in 100: " + maces + " of 2000");
		ctx.complete();
	}

	static AngelEntity angel(TestContext ctx, BlockPos pos) {
		AngelEntity angel = ctx.spawnEntity(SevenMobs.ANGEL, pos);
		angel.initialize(ctx.getWorld(), ctx.getWorld().getLocalDifficulty(angel.getBlockPos()), net.minecraft.entity.SpawnReason.MOB_SUMMONED, null);
		return angel;
	}

	/**
	 * Its sword: gold, Sharpness 10, Fire Aspect 10, unbreakable. Regeneration I for ever, no particles. It picks nothing up.
	 * Killed, it drops no sword.
	 */
	@GameTest(templateName = ARENA, batchId = "angel", tickLimit = 100)
	public void angelSwordRegenerationAndNoDrops(TestContext ctx) {
		AngelEntity angel = angel(ctx, new BlockPos(8, 2, 20));
		ItemStack sword = angel.getMainHandStack();
		var enchantments = ctx.getWorld().getRegistryManager().get(RegistryKeys.ENCHANTMENT);
		ctx.assertTrue(sword.isOf(Items.GOLDEN_SWORD), "a golden sword");
		ctx.assertTrue(net.minecraft.enchantment.EnchantmentHelper.getLevel(enchantments.entryOf(Enchantments.SHARPNESS), sword) == 10, "Sharpness 10");
		ctx.assertTrue(net.minecraft.enchantment.EnchantmentHelper.getLevel(enchantments.entryOf(Enchantments.FIRE_ASPECT), sword) == 10, "Fire Aspect 10");
		ctx.assertTrue(sword.contains(DataComponentTypes.UNBREAKABLE), "unbreakable");
		ctx.assertFalse(angel.canPickUpLoot(), "picks nothing up");
		ctx.runAtTick(25, () -> {
			var regen = angel.getStatusEffect(StatusEffects.REGENERATION);
			ctx.assertTrue(regen != null && regen.isInfinite() && regen.getAmplifier() == 0, "Regeneration I for ever: " + regen);
			ctx.assertFalse(regen.shouldShowParticles(), "no particles");
			angel.damage(ctx.getWorld().getDamageSources().outOfWorld(), 1000.0F);
		});
		ctx.runAtTick(30, () -> {
			List<ItemEntity> items = ctx.getWorld().getEntitiesByClass(ItemEntity.class, new Box(ctx.getAbsolutePos(BlockPos.ORIGIN)).expand(40.0),
					item -> item.getStack().isOf(Items.GOLDEN_SWORD));
			ctx.assertTrue(items.isEmpty(), "no sword dropped");
			ctx.complete();
		});
	}

	/** Neutral: it leaves a player alone, but fights one who hits it; another angel close by does not join in. */
	@GameTest(templateName = ARENA, batchId = "angel", tickLimit = 200)
	public void angelFightsOnlyWhoeverHitsIt(TestContext ctx) {
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 24));
		AngelEntity hit = angel(ctx, new BlockPos(6, 2, 20));
		AngelEntity other = angel(ctx, new BlockPos(10, 2, 20));
		ctx.runAtTick(40, () -> {
			ctx.assertTrue(hit.getTarget() == null && other.getTarget() == null, "neutral: no target yet");
			ctx.assertFalse(hit.isFlying() && !hit.isHopping() || other.isFlying() && !other.isHopping(), "at peace they walk (but for a rare hop)");
			hit.damage(ctx.getWorld().getDamageSources().playerAttack(player), 1.0F);
		});
		ctx.runAtTick(60, () -> {
			ctx.assertTrue(hit.getTarget() == player, "the angel hit fights back");
			ctx.assertTrue(hit.isFlying(), "and flies to fight");
			ctx.assertTrue(other.getTarget() == null, "the other one does not: " + other.getTarget());
			ctx.complete();
		});
	}

	/** A sapphire given by hand: it takes one, looks at it a moment, then tosses out an enchanted book. */
	@GameTest(templateName = ARENA, batchId = "angel", tickLimit = 200)
	public void angelTradesABookForASapphire(TestContext ctx) {
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 22));
		AngelEntity angel = angel(ctx, new BlockPos(8, 2, 20));
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Gems.SAPPHIRE, 3));
		ctx.runAtTick(2, () -> {
			ctx.assertTrue(angel.interact(player, Hand.MAIN_HAND).isAccepted(), "it takes the sapphire");
			ctx.assertTrue(player.getMainHandStack().getCount() == 2, "one sapphire taken");
			ctx.assertTrue(angel.isAdmiring(), "looking at it");
		});
		every(ctx, tick -> {
			if (tick > AngelEntity.ADMIRE + 10) {
				List<ItemEntity> books = ctx.getWorld().getEntitiesByClass(ItemEntity.class, new Box(angel.getBlockPos()).expand(16.0),
						item -> item.getStack().isOf(Items.ENCHANTED_BOOK) && item.getStack().contains(DataComponentTypes.STORED_ENCHANTMENTS)
								&& !item.getStack().get(DataComponentTypes.STORED_ENCHANTMENTS).isEmpty());
				ctx.assertTrue(books.size() == 1, "one enchanted book, got " + books);
				ctx.assertFalse(angel.isAdmiring(), "done looking");
				ctx.complete();
			}
		});
	}

	/**
	 * The floating islands nearest spawn, decorated for real: the chunk holding each one's middle comes out of its
	 * decoration with valkyries and angels in it (read from the chunk as generated: the test's quick chunk loading can
	 * unload a chunk again at once, which a real world does not do to a chunk a player is near).
	 */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = ISLAND_BATCH, tickLimit = 6000)
	public void islandsHaveValkyriesAndAngels(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		var noise = world.getChunkManager().getNoiseConfig();
		List<FloatingIslands.Island> islands = new ArrayList<>();
		for (int cx = -2; cx < 2; cx++) {
			for (int cz = -2; cz < 2; cz++) {
				islands.addAll(FloatingIslands.inCell(noise, cx, cz));
			}
		}
		islands.sort(Comparator.comparingInt(island -> Math.abs(island.x()) + Math.abs(island.z())));
		List<FloatingIslands.Island> checked = islands.subList(0, Math.min(4, islands.size()));
		ctx.assertTrue(!checked.isEmpty(), "no floating islands near spawn");
		List<String> missing = new ArrayList<>();
		List<String> found = new ArrayList<>();
		for (FloatingIslands.Island island : checked) {
			var chunk = world.getChunk(island.x() >> 4, island.z() >> 4, ChunkStatus.FEATURES, true);
			int valkyries = 0;
			int angels = 0;
			if (chunk instanceof net.minecraft.world.chunk.ProtoChunk proto && !(chunk instanceof net.minecraft.world.chunk.WrapperProtoChunk)) {
				for (var nbt : proto.getEntities()) {
					String id = nbt.getString("id");
					valkyries += id.equals("eternalreturn:valkyrie") ? 1 : 0;
					angels += id.equals("eternalreturn:angel") ? 1 : 0;
				}
			} else {
				Box around = new Box(island.x() - 20, FloatingIslands.LOWEST_BOTTOM, island.z() - 20, island.x() + 20, world.getTopY(), island.z() + 20);
				valkyries = world.getEntitiesByType(SevenMobs.VALKYRIE, around, e -> true).size();
				angels = world.getEntitiesByType(SevenMobs.ANGEL, around, e -> true).size();
			}
			String line = island + ": " + valkyries + " valkyries, " + angels + " angels";
			found.add(line);
			if (valkyries < 1 || angels < 1) {
				missing.add(line);
			}
		}
		com.eternalreturn.EternalReturn.LOGGER.info("[island mobs] {}", found);
		ctx.assertTrue(missing.isEmpty(), "islands without their mobs: " + missing);
		ctx.complete();
	}

	/** Four obsidian blocks in a T with a carved pumpkin on top: the blocks give way to an obsidian golem. */
	@GameTest(templateName = ARENA, batchId = "obsidian_golem", tickLimit = 100)
	public void obsidianGolemIsBuiltLikeAnIronGolem(TestContext ctx) {
		BlockPos base = new BlockPos(8, 2, 20);
		ctx.setBlockState(base, net.minecraft.block.Blocks.OBSIDIAN);
		ctx.setBlockState(base.up(), net.minecraft.block.Blocks.OBSIDIAN);
		ctx.setBlockState(base.up().east(), net.minecraft.block.Blocks.OBSIDIAN);
		ctx.setBlockState(base.up().west(), net.minecraft.block.Blocks.OBSIDIAN);
		ctx.setBlockState(base.up(2), net.minecraft.block.Blocks.CARVED_PUMPKIN);
		ctx.runAtTick(2, () -> {
			ctx.expectEntity(SevenMobs.OBSIDIAN_GOLEM);
			ctx.expectBlock(net.minecraft.block.Blocks.AIR, base);
			ctx.expectBlock(net.minecraft.block.Blocks.AIR, base.up(2));
			ctx.complete();
		});
	}

	/** Five times an iron golem's health, four times its attack. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "obsidian_golem")
	public void obsidianGolemStats(TestContext ctx) {
		var golem = SevenMobs.OBSIDIAN_GOLEM.create(ctx.getWorld());
		var iron = net.minecraft.entity.EntityType.IRON_GOLEM.create(ctx.getWorld());
		ctx.assertTrue(golem.getMaxHealth() == 5.0F * iron.getMaxHealth(), "five times the health: " + golem.getMaxHealth());
		ctx.assertTrue(golem.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ATTACK_DAMAGE)
				== 4.0 * iron.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ATTACK_DAMAGE), "four times the attack");
		ctx.complete();
	}

	/** Hostile to everything: it goes for a cow, and for another obsidian golem. */
	@GameTest(templateName = ARENA, batchId = "obsidian_golem", tickLimit = 300)
	public void obsidianGolemAttacksEverything(TestContext ctx) {
		var golem = ctx.spawnEntity(SevenMobs.OBSIDIAN_GOLEM, new BlockPos(4, 2, 10));
		var cow = ctx.spawnEntity(net.minecraft.entity.EntityType.COW, new BlockPos(4, 2, 14));
		((MobEntityAccessor) cow).eternalreturn$goalSelector().clear(goal -> true);
		var other = ctx.spawnEntity(SevenMobs.OBSIDIAN_GOLEM, new BlockPos(11, 2, 30));
		var third = ctx.spawnEntity(SevenMobs.OBSIDIAN_GOLEM, new BlockPos(11, 2, 34));
		every(ctx, tick -> {
			boolean cowHunted = golem.getTarget() == cow || !cow.isAlive();
			boolean golemHunted = other.getTarget() == third || third.getTarget() == other;
			if (cowHunted && golemHunted) {
				ctx.complete();
			}
		});
	}

	/**
	 * After a player, it casts on the passive mobs round it: two cows turn on the player and butt them; a zombie
	 * near by (a monster) is left alone.
	 */
	@GameTest(templateName = ARENA, batchId = "psyker", tickLimit = 600)
	public void psykerTurnsAnimalsOnThePlayer(TestContext ctx) {
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 24));
		var psyker = ctx.spawnEntity(SevenMobs.PSYKER, new BlockPos(8, 2, 14));
		var cow = ctx.spawnEntity(net.minecraft.entity.EntityType.COW, new BlockPos(6, 2, 18));
		var cow2 = ctx.spawnEntity(net.minecraft.entity.EntityType.COW, new BlockPos(10, 2, 18));
		var zombie = ctx.spawnEntity(net.minecraft.entity.EntityType.ZOMBIE, new BlockPos(8, 2, 10));
		((MobEntityAccessor) zombie).eternalreturn$goalSelector().clear(goal -> true);
		((MobEntityAccessor) zombie).eternalreturn$targetSelector().clear(goal -> true);
		zombie.setAiDisabled(true);
		psyker.setTarget(player);
		every(ctx, tick -> {
			if (psyker.getTarget() == null) {
				psyker.setTarget(player);
			}
			boolean both = com.eternalreturn.mobs.Psyking.targetOf(cow) == player && com.eternalreturn.mobs.Psyking.targetOf(cow2) == player;
			if (both && player.getHealth() < player.getMaxHealth()) {
				ctx.assertFalse(com.eternalreturn.mobs.Psyking.isPsyked(zombie), "a monster is not turned");
				ctx.complete();
			}
		});
	}

	/** No mob can be set on it: an iron golem told to go for it drops it at once. */
	@GameTest(templateName = ARENA, batchId = "psyker", tickLimit = 100)
	public void psykerCannotBeTargetedByMobs(TestContext ctx) {
		var psyker = ctx.spawnEntity(SevenMobs.PSYKER, new BlockPos(8, 2, 30));
		var golem = ctx.spawnEntity(net.minecraft.entity.EntityType.IRON_GOLEM, new BlockPos(8, 2, 34));
		ctx.runAtTick(5, () -> golem.setTarget(psyker));
		ctx.runAtTick(10, () -> {
			ctx.assertTrue(golem.getTarget() != psyker, "the golem dropped it");
			ctx.complete();
		});
	}

	/**
	 * A player close by: up goes its force field. While it is up the robot takes no damage and a player inside is shoved
	 * out; after 5 seconds it falls, and it can't go up again for 15 seconds, however close the player is.
	 */
	@GameTest(templateName = ARENA, batchId = "robot", tickLimit = 300)
	public void robotForceField(TestContext ctx) {
		var robot = ctx.spawnEntity(SevenMobs.ROBOT, new BlockPos(8, 2, 20));
		((MobEntityAccessor) robot).eternalreturn$goalSelector().clear(goal -> true);
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 22));
		int[] fellAt = {-1};
		every(ctx, tick -> {
			if (tick == 5) {
				ctx.assertTrue(robot.isShielded(), "field up with a player 2 blocks off");
				float health = robot.getHealth();
				ctx.assertFalse(robot.damage(ctx.getWorld().getDamageSources().playerAttack(player), 10.0F), "the blow doesn't land");
				ctx.assertTrue(robot.getHealth() == health, "unhurt");
				ctx.assertTrue(player.getVelocity().horizontalLengthSquared() > 0.01, "the player is shoved");
			}
			if (fellAt[0] < 0 && tick > 5 && !robot.isShielded()) {
				fellAt[0] = tick;
				ctx.assertTrue(tick >= RobotEntity.FIELD_TICKS - 5 && tick <= RobotEntity.FIELD_TICKS + 10, "up about 5 seconds, fell at tick " + tick);
				ctx.assertTrue(robot.getFieldCooldown() > 0, "cooling down");
			}
			if (fellAt[0] >= 0 && tick >= fellAt[0] + 60) {
				ctx.assertFalse(robot.isShielded(), "not up again while cooling down");
				ctx.complete();
			}
		});
	}

	/** Neutral: it leaves a player alone, but shoots its blaster at one who hurts it. */
	@GameTest(templateName = ARENA, batchId = "robot", tickLimit = 300)
	public void robotShootsBackWhenHurt(TestContext ctx) {
		var robot = ctx.spawnEntity(SevenMobs.ROBOT, new BlockPos(8, 2, 10));
		robot.initialize(ctx.getWorld(), ctx.getWorld().getLocalDifficulty(robot.getBlockPos()), net.minecraft.entity.SpawnReason.MOB_SUMMONED, null);
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 20));
		ctx.assertTrue(robot.getMainHandStack().isOf(com.eternalreturn.items.LaserBlaster.BLASTER), "holding a blaster");
		every(ctx, tick -> {
			if (tick == 40) {
				ctx.assertTrue(robot.getTarget() == null, "neutral: no target");
				robot.damage(ctx.getWorld().getDamageSources().playerAttack(player), 1.0F);
			}
			if (tick > 40 && !ctx.getWorld().getEntitiesByType(com.eternalreturn.items.LaserBlaster.BOLT, new Box(robot.getBlockPos()).expand(20.0), b -> true).isEmpty()) {
				ctx.assertTrue(robot.getTarget() == player, "after the player who hurt it");
				ctx.complete();
			}
		});
	}

	/** Iron, redstone, gold and copper, every time, and one or two redstone things (repeaters, pistons, rails...). */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "robot")
	public void robotDrops(TestContext ctx) {
		var robot = ctx.spawnEntity(SevenMobs.ROBOT, new BlockPos(4, 2, 4));
		for (int i = 0; i < 20; i++) {
			List<ItemStack> drops = loot(ctx, robot, ctx.getWorld().getDamageSources().generic());
			for (var item : List.of(Items.IRON_INGOT, Items.REDSTONE, Items.GOLD_INGOT, Items.COPPER_INGOT)) {
				ctx.assertTrue(count(drops, item) >= 1, "drops " + item + ": " + drops);
			}
			ctx.assertTrue(drops.size() >= 5, "and a redstone thing or two: " + drops);
		}
		ctx.complete();
	}

	/** A player up on a pillar 6 blocks high: the obsidian golem leaps up after them (and isn't hurt landing). */
	@GameTest(templateName = ARENA, batchId = "obsidian_golem_leap", tickLimit = 400)
	public void obsidianGolemLeapsUpToItsTarget(TestContext ctx) {
		for (int x = 6; x <= 10; x++) {
			for (int z = 26; z <= 30; z++) {
				for (int y = 2; y <= 7; y++) {
					ctx.setBlockState(new BlockPos(x, y, z), net.minecraft.block.Blocks.STONE);
				}
			}
		}
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 8, 28));
		var golem = ctx.spawnEntity(SevenMobs.OBSIDIAN_GOLEM, new BlockPos(8, 2, 18));
		golem.setTarget(player);
		double top = ctx.getAbsolutePos(new BlockPos(8, 8, 28)).getY();
		every(ctx, tick -> {
			if (golem.getTarget() == null) {
				golem.setTarget(player);
			}
			if (tick == 380) {
				ctx.throwGameTestException("leaps " + golem.getLeaps() + ", at y " + (golem.getY() - top) + " from the top, on ground " + golem.isOnGround() + ", target " + golem.getTarget());
			}
			if (golem.getLeaps() >= 1 && golem.isOnGround() && golem.getY() >= top - 0.01) {
				ctx.assertTrue(golem.getHealth() == golem.getMaxHealth(), "unhurt by the landing");
				ctx.complete();
			}
		});
	}

	/** A player's kill: up to a ruby (more with Looting), as the other illagers drop. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "psyker")
	public void psykerDropsRubies(TestContext ctx) {
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(2, 2, 2));
		var psyker = ctx.spawnEntity(SevenMobs.PSYKER, new BlockPos(4, 2, 4));
		ServerWorld world = ctx.getWorld();
		LootTable table = world.getServer().getReloadableRegistries().getLootTable(psyker.getLootTable());
		int rubies = 0;
		for (int i = 0; i < 200; i++) {
			LootContextParameterSet params = new LootContextParameterSet.Builder(world).add(LootContextParameters.THIS_ENTITY, psyker)
					.add(LootContextParameters.ORIGIN, psyker.getPos()).add(LootContextParameters.DAMAGE_SOURCE, world.getDamageSources().playerAttack(player))
					.add(LootContextParameters.LAST_DAMAGE_PLAYER, player).build(LootContextTypes.ENTITY);
			List<ItemStack> drops = table.generateLoot(params);
			ctx.assertTrue(count(drops, Items.EMERALD) == 0, "no emeralds");
			rubies += count(drops, Gems.RUBY);
		}
		ctx.assertTrue(rubies >= 50 && rubies <= 150, "a ruby about every other kill: " + rubies + " of 200");
		ctx.complete();
	}
}
