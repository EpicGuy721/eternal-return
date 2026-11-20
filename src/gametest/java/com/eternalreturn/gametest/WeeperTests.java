package com.eternalreturn.gametest;

import com.eternalreturn.mobs.NewMobs;
import com.eternalreturn.mobs.entity.WeeperEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.SpawnSettings;

/**
 * The weeper: a creeper (health, blast, gunpowder) that spawns as one creeper in ten wherever creepers spawn, and that
 * can't move, and whose fuse goes back to the start, while a player looks right at its eye.
 */
public class WeeperTests implements FabricGameTest {
	/** 16 by 40 blocks of stone floor (at y 1 here: stand on y 2), 14 high. */
	private static final String ARENA = "eternalreturn_test:arena";

	private static int weight(Biome biome, EntityType<?> type) {
		return biome.getSpawnSettings().getSpawnEntries(SpawnGroup.MONSTER).getEntries().stream().filter(e -> e.type == type)
				.mapToInt(e -> e.getWeight().getValue()).sum();
	}

	/** Turns a scripted player to face a point (yaw 0 faces +z). */
	private static void face(ServerPlayerEntity player, Vec3d point) {
		Vec3d to = point.subtract(player.getEyePos());
		float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
		player.setYaw(yaw);
		player.setHeadYaw(yaw);
		player.setPitch(pitch);
	}

	private static void faceAway(ServerPlayerEntity player, Vec3d point) {
		face(player, point);
		player.setYaw(player.getYaw() + 180.0F);
		player.setHeadYaw(player.getYaw());
		player.setPitch(0.0F);
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "weeper")
	public void creeperStatsSpawnsAndGunpowder(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		WeeperEntity weeper = ctx.spawnEntity(NewMobs.WEEPER, new BlockPos(4, 1, 4));
		ctx.assertTrue(weeper.getMaxHealth() == 20.0F, "a creeper's 20 health: " + weeper.getMaxHealth());
		ctx.assertTrue(weeper.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED) == 0.25, "a creeper's speed");
		ctx.assertTrue(weeper.getHeight() == EntityType.CREEPER.getHeight(), "a creeper's size");

		var biomes = world.getRegistryManager().get(RegistryKeys.BIOME);
		for (var key : new net.minecraft.registry.RegistryKey[] {BiomeKeys.PLAINS, BiomeKeys.DESERT, BiomeKeys.DRIPSTONE_CAVES}) {
			@SuppressWarnings("unchecked")
			Biome biome = biomes.get((net.minecraft.registry.RegistryKey<Biome>) key);
			int creepers = weight(biome, EntityType.CREEPER);
			int weepers = weight(biome, NewMobs.WEEPER);
			ctx.assertTrue(weepers > 0 && creepers == 9 * weepers, key.getValue() + ": one weeper in ten creeper spawns, got " + weepers
					+ " weepers to " + creepers + " creepers");
		}
		Biome nether = biomes.get(BiomeKeys.NETHER_WASTES);
		ctx.assertTrue(weight(nether, NewMobs.WEEPER) == 0, "none where creepers don't spawn");
		boolean grouped = biomes.get(BiomeKeys.PLAINS).getSpawnSettings().getSpawnEntries(SpawnGroup.MONSTER).getEntries().stream()
				.filter(e -> e.type == NewMobs.WEEPER).allMatch((SpawnSettings.SpawnEntry e) -> e.minGroupSize == 4 && e.maxGroupSize == 4);
		ctx.assertTrue(grouped, "in a creeper's group sizes");

		LootTable table = world.getServer().getReloadableRegistries().getLootTable(NewMobs.WEEPER.getLootTableId());
		LootContextParameterSet params = new LootContextParameterSet.Builder(world).add(LootContextParameters.THIS_ENTITY, weeper)
				.add(LootContextParameters.ORIGIN, weeper.getPos()).add(LootContextParameters.DAMAGE_SOURCE, world.getDamageSources().generic())
				.build(LootContextTypes.ENTITY);
		int gunpowder = 0;
		for (int i = 0; i < 100; i++) {
			for (ItemStack stack : table.generateLoot(params)) {
				if (stack.isEmpty()) {
					continue;
				}
				ctx.assertTrue(stack.isOf(Items.GUNPOWDER), "only gunpowder, got " + stack);
				ctx.assertTrue(stack.getCount() <= 2, "0 to 2 gunpowder, got " + stack.getCount());
				gunpowder += stack.getCount();
			}
		}
		ctx.assertTrue(gunpowder > 50 && gunpowder < 150, "about one gunpowder a kill: " + gunpowder + " in 100");
		weeper.discard();
		ctx.complete();
	}

	/**
	 * Only a look right at its eye counts: not a look a little to one side of the eye, nor at its body, nor at the back of
	 * its head, nor through a block.
	 */
	@GameTest(templateName = ARENA, batchId = "weeper")
	public void watchedOnlyAtTheEye(TestContext ctx) {
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 4));
		WeeperEntity weeper = ctx.spawnEntity(NewMobs.WEEPER, new BlockPos(8, 2, 12));
		weeper.setAiDisabled(true);
		weeper.setYaw(180.0F);
		weeper.setHeadYaw(180.0F);
		weeper.setBodyYaw(180.0F);
		Vec3d eye = WeeperEntity.eyePoint(weeper);
		ctx.assertTrue(Math.abs(eye.y - weeper.getY() - 1.375) < 0.01 && Math.abs(eye.z - (weeper.getZ() - 0.25)) < 0.01,
				"the eye on the front of the head: " + eye.subtract(weeper.getPos()));
		face(player, eye);
		ctx.assertTrue(WeeperEntity.isWatchedBy(weeper, player), "looking right at the eye");
		face(player, eye.add(0.7, 0.0, 0.0));
		ctx.assertFalse(WeeperEntity.isWatchedBy(weeper, player), "looking 0.7 blocks to the side of the eye");
		face(player, eye.add(0.0, 0.6, 0.0));
		ctx.assertFalse(WeeperEntity.isWatchedBy(weeper, player), "looking over its head");
		face(player, weeper.getBoundingBox().getCenter());
		ctx.assertFalse(WeeperEntity.isWatchedBy(weeper, player), "looking at its body");
		face(player, eye);
		ctx.setBlockState(new BlockPos(8, 3, 8), net.minecraft.block.Blocks.STONE);
		ctx.assertFalse(WeeperEntity.isWatchedBy(weeper, player), "a block between");
		ctx.setBlockState(new BlockPos(8, 3, 8), net.minecraft.block.Blocks.AIR);
		ctx.assertTrue(WeeperEntity.isWatchedBy(weeper, player), "the block gone");
		weeper.setHeadYaw(0.0F);
		face(player, weeper.getPos().add(0.0, 1.375, 0.0));
		ctx.assertFalse(WeeperEntity.isWatchedBy(weeper, player), "looking at the back of its head");
		weeper.discard();
		ctx.complete();
	}

	/**
	 * A player 9 blocks off looking at its eye: it stands where it is, fuse unlit, for three seconds. The player turns
	 * their back: it walks up to them.
	 */
	@GameTest(templateName = ARENA, batchId = "weeper", tickLimit = 400)
	public void freezesWhileWatched(TestContext ctx) {
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 4));
		WeeperEntity weeper = ctx.spawnEntity(NewMobs.WEEPER, new BlockPos(8, 2, 13));
		// Facing the player (monsters spot players only in front of them, VisionCone).
		weeper.setYaw(180.0F);
		weeper.setHeadYaw(180.0F);
		weeper.setBodyYaw(180.0F);
		Vec3d[] start = {weeper.getPos()};
		face(player, WeeperEntity.eyePoint(weeper));
		int[] tick = {0};
		ctx.runAtEveryTick(() -> {
			int t = tick[0]++;
			if (t <= 5) {
				// Its eye where it settles (it may turn its head before the first look lands).
				face(player, WeeperEntity.eyePoint(weeper));
				start[0] = weeper.getPos();
			}
			double moved = Math.hypot(weeper.getX() - start[0].x, weeper.getZ() - start[0].z);
			if (t >= 6 && t <= 60) {
				ctx.assertTrue(weeper.isWatched(), "watched at tick " + t);
				ctx.assertTrue(moved < 0.01, "stands still while watched, moved " + moved + " by tick " + t);
				ctx.assertTrue(weeper.getClientFuseTime(1.0F) <= 0.0F, "no fuse while watched");
			}
			if (t == 60) {
				faceAway(player, WeeperEntity.eyePoint(weeper));
				// Hunting the player (its head may have settled turned aside, where its vision cone misses them).
				weeper.setTarget(player);
			}
			if (t > 62) {
				ctx.assertFalse(weeper.isWatched(), "not watched with the player's back turned");
				if (weeper.squaredDistanceTo(player) < 4.0 * 4.0) {
					weeper.discard();
					ctx.complete();
				}
			}
		});
	}

	/**
	 * Lit and half way through its fuse, it is looked at: the fuse goes back to nothing and stays there (far longer than a
	 * whole fuse). Looked away from, it blows up a whole fuse later.
	 */
	@GameTest(templateName = ARENA, batchId = "weeper_fuse", tickLimit = 300)
	public void fuseResetsWhileWatched(TestContext ctx) {
		// No holes in the arena (the blast has a batch of its own); back on after, as later batches' mobs need it.
		GameRules.BooleanRule griefing = ctx.getWorld().getGameRules().get(GameRules.DO_MOB_GRIEFING);
		griefing.set(false, ctx.getWorld().getServer());
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(8, 2, 4));
		WeeperEntity weeper = ctx.spawnEntity(NewMobs.WEEPER, new BlockPos(8, 2, 16));
		weeper.setAiDisabled(true);
		weeper.setYaw(180.0F);
		weeper.setHeadYaw(180.0F);
		weeper.setBodyYaw(180.0F);
		faceAway(player, WeeperEntity.eyePoint(weeper));
		weeper.ignite();
		int[] tick = {0};
		int[] lookedAway = {-1};
		ctx.runAtEveryTick(() -> {
			int t = tick[0]++;
			if (t == 15) {
				ctx.assertTrue(weeper.getClientFuseTime(1.0F) > 0.3F, "lit and counting: " + weeper.getClientFuseTime(1.0F));
				face(player, WeeperEntity.eyePoint(weeper));
			}
			if (t >= 18 && t <= 90) {
				ctx.assertTrue(!weeper.isRemoved(), "no blast while watched (tick " + t + ")");
				ctx.assertTrue(weeper.getClientFuseTime(1.0F) <= 0.0F, "fuse back at the start while watched: " + weeper.getClientFuseTime(1.0F));
			}
			if (t == 90) {
				faceAway(player, WeeperEntity.eyePoint(weeper));
				lookedAway[0] = t;
			}
			if (lookedAway[0] >= 0 && weeper.isRemoved()) {
				griefing.set(true, ctx.getWorld().getServer());
				int fuse = t - lookedAway[0];
				ctx.assertTrue(fuse >= 28 && fuse <= 34, "a whole fuse after looking away, got " + fuse + " ticks");
				ctx.complete();
			}
		});
	}
}
