package com.eternalreturn.gametest;

import com.eternalreturn.mobs.NewMobs;
import com.eternalreturn.mobs.UnicornSquids;
import com.eternalreturn.mobs.entity.UnicornSquidEntity;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.DyeItem;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;

/**
 * The unicorn squid: it swims in the air and never sinks or runs out of breath; hurt, it squirts rainbow ink and
 * darts away; it drops one dye; it spawns in groups of 2 to 4 between y 200 and 260, no more once 8 are about, and
 * a player far below it doesn't make it despawn.
 */
public class UnicornSquidTests implements FabricGameTest {
	private static final String BATCH = "unicorn_squid";
	/** 16 by 40 blocks of stone floor (at y 1 here: stand on y 2), 14 high. */
	private static final String ARENA = "eternalreturn_test:arena";

	private static UnicornSquidEntity squid(TestContext ctx, BlockPos rel) {
		ServerWorld world = ctx.getWorld();
		UnicornSquidEntity squid = ctx.spawnEntity(NewMobs.UNICORN_SQUID, rel);
		squid.initialize(world, world.getLocalDifficulty(squid.getBlockPos()), SpawnReason.SPAWN_EGG, null);
		return squid;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, skyAccess = true, tickLimit = 200)
	public void swimsInTheAirWithoutSinking(TestContext ctx) {
		UnicornSquidEntity squid = squid(ctx, new BlockPos(4, 3, 4));
		double startY = squid.getY();
		double[] lowest = {startY};
		ctx.runAtEveryTick(() -> lowest[0] = Math.min(lowest[0], squid.getY()));
		ctx.runAtTick(120, () -> {
			ctx.assertTrue(squid.isAlive(), "still alive in the air");
			ctx.assertTrue(squid.getHealth() == squid.getMaxHealth(), "not hurt (no drowning, no fall): " + squid.getHealth());
			ctx.assertTrue(squid.getAir() == squid.getMaxAir(), "never short of breath: " + squid.getAir());
			ctx.assertTrue(lowest[0] > startY - 0.5, "never sank: lowest " + lowest[0] + " from " + startY);
			ctx.assertTrue(squid.getY() > startY + 1.0, "rose away from the ground below: " + squid.getY() + " from " + startY);
			ctx.assertTrue(squid.tentacleAngle >= 0.0F, "tentacles pulse");
			ctx.complete();
		});
	}

	@GameTest(templateName = ARENA, batchId = BATCH, skyAccess = true, tickLimit = 200)
	public void hurtItSquirtsRainbowInkAndFlees(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 18));
		UnicornSquidEntity squid = squid(ctx, new BlockPos(8, 6, 21));
		ctx.assertTrue(squid.getInkParticle() == UnicornSquids.RAINBOW_INK, "rainbow ink, not black");
		double before = squid.distanceTo(player);
		ctx.runAtTick(5, () -> squid.damage(world.getDamageSources().playerAttack(player), 1.0F));
		ctx.runAtTick(45, () -> {
			ctx.assertTrue(squid.getAttacker() == player, "knows who hurt it");
			double after = squid.distanceTo(player);
			ctx.assertTrue(after > before + 3.0, "darted away: " + before + " -> " + after);
			ctx.assertTrue(squid.getTarget() == null, "passive: never targets anyone");
			ctx.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, skyAccess = true)
	public void dropsOneDye(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(1, 1, 1));
		UnicornSquidEntity squid = squid(ctx, new BlockPos(4, 2, 4));
		ctx.runAtTick(2, () -> squid.damage(world.getDamageSources().playerAttack(player), 100.0F));
		ctx.runAtTick(10, () -> {
			Box area = new Box(ctx.getAbsolutePos(BlockPos.ORIGIN)).expand(12.0);
			List<ItemEntity> drops = world.getEntitiesByClass(ItemEntity.class, area, item -> true);
			int dyes = drops.stream().filter(item -> item.getStack().getItem() instanceof DyeItem).mapToInt(item -> item.getStack().getCount()).sum();
			ctx.assertTrue(dyes == 1, "one dye: " + dyes);
			ctx.assertTrue(drops.size() == 1, "nothing else: " + drops.size() + " stacks");
			drops.forEach(ItemEntity::discard);
			ctx.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 600)
	public void spawnsHighInTheSkyInGroups(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(4, 1, 4));
		ChunkPos centre = new ChunkPos(player.getBlockPos());
		// The spawner only picks spots in chunks that tick entities, 24 to 64 blocks off: keep those loaded (and later
		// let go of only those this test forced: the test areas' own chunks are forced too).
		List<ChunkPos> forced = new ArrayList<>();
		for (int x = -5; x <= 5; x++) {
			for (int z = -5; z <= 5; z++) {
				ChunkPos pos = new ChunkPos(centre.x + x, centre.z + z);
				if (!world.getForcedChunks().contains(pos.toLong())) {
					world.setChunkForced(pos.x, pos.z, true);
					forced.add(pos);
				}
			}
		}
		List<UnicornSquidEntity> all = new ArrayList<>();
		boolean[] done = {false};
		ctx.runAtEveryTick(() -> {
			if (done[0]) {
				return;
			}
			List<UnicornSquidEntity> group = UnicornSquids.trySpawn(world, player, world.random);
			if (group.isEmpty() && all.isEmpty()) {
				return; // the chunks are still loading
			}
			done[0] = true;
			try {
				ctx.assertTrue(group.size() >= 2 && group.size() <= 4, "a group of 2 to 4: " + group.size());
				all.addAll(group);
				// (Other tests' squids nearby count too.)
				Box around = new Box(player.getX() - 128, world.getBottomY(), player.getZ() - 128, player.getX() + 128, world.getTopY(), player.getZ() + 128);
				for (int i = 0; i < 10 && world.getEntitiesByClass(UnicornSquidEntity.class, around, e -> true).size() < UnicornSquids.MAX_NEARBY; i++) {
					List<UnicornSquidEntity> more = UnicornSquids.trySpawn(world, player, world.random);
					ctx.assertTrue(!more.isEmpty(), "more groups come while fewer than 8 are about");
					all.addAll(more);
				}
				ctx.assertTrue(UnicornSquids.trySpawn(world, player, world.random).isEmpty(), "none once 8 or more are about");
				for (UnicornSquidEntity squid : all) {
					double dx = squid.getX() - player.getX();
					double dz = squid.getZ() - player.getZ();
					double across = Math.sqrt(dx * dx + dz * dz);
					ctx.assertTrue(squid.getY() >= UnicornSquids.MIN_Y - 2 && squid.getY() <= UnicornSquids.MAX_Y + 2, "high in the sky: y " + squid.getY());
					ctx.assertTrue(across > 18.0 && across < 70.0, "24 to 64 blocks off across: " + across);
				}
				// A player 300 blocks below doesn't make it despawn (only distance across counts).
				UnicornSquidEntity above = UnicornSquids.spawnAt(world, player.getBlockPos().withY(250), SpawnReason.NATURAL);
				ctx.assertTrue(above != null, "room straight above the player");
				all.add(above);
				above.checkDespawn();
				ctx.assertTrue(!above.isRemoved(), "a squid straight above a player far below stays");
				ctx.complete();
			} finally {
				all.forEach(UnicornSquidEntity::discard);
				forced.forEach(pos -> world.setChunkForced(pos.x, pos.z, false));
			}
		});
	}
}
