package com.eternalreturn.gametest;

import com.eternalreturn.mobs.Eyeballs;
import com.eternalreturn.mobs.entity.EyeballEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;

/** The eyeball: its stats and empty drops, where it spawns, floating, its laser (and hiding from it), burning by day. */
public class EyeballTests implements FabricGameTest {
	private static final String BATCH = "eyeball";
	/** Changes the time and weather: its own batch. */
	private static final String DAYLIGHT_BATCH = "eyeball_daylight";
	/** 16 by 40 blocks of stone floor (at y 1), 14 high. */
	private static final String ARENA = "eternalreturn_test:arena";

	/** 12 health, a 4-damage laser, hovering (no gravity), as big as its eye. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void stats(TestContext ctx) {
		EyeballEntity eyeball = Eyeballs.EYEBALL.create(ctx.getWorld());
		ctx.assertTrue(eyeball.getMaxHealth() == 12.0F, "12 health: " + eyeball.getMaxHealth());
		ctx.assertTrue(eyeball.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) == 4.0, "a 4-damage laser");
		ctx.assertTrue(eyeball.hasNoGravity(), "it floats");
		ctx.assertTrue(eyeball.getWidth() == 0.625F && eyeball.getHeight() == 0.625F, "10 pixels wide and high");
		ctx.assertTrue(Eyeballs.EYEBALL.getSpawnGroup() == SpawnGroup.MONSTER, "a monster");
		ctx.complete();
	}

	/** It drops nothing (only experience). */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void dropsNothing(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		EyeballEntity eyeball = Eyeballs.EYEBALL.create(world);
		eyeball.refreshPositionAndAngles(ctx.getAbsolutePos(new BlockPos(1, 2, 1)), 0.0F, 0.0F);
		LootTable table = world.getServer().getReloadableRegistries().getLootTable(Eyeballs.EYEBALL.getLootTableId());
		LootContextParameterSet params = new LootContextParameterSet.Builder(world).add(LootContextParameters.THIS_ENTITY, eyeball)
				.add(LootContextParameters.ORIGIN, eyeball.getPos()).add(LootContextParameters.DAMAGE_SOURCE, world.getDamageSources().generic())
				.build(LootContextTypes.ENTITY);
		for (int i = 0; i < 20; i++) {
			ctx.assertTrue(table.generateLoot(params).isEmpty(), "no drops");
		}
		ctx.complete();
	}

	/** It is among the monsters of overworld biomes (plains, a cave biome), but not of mushroom fields. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void spawnsInTheOverworld(TestContext ctx) {
		var biomes = ctx.getWorld().getRegistryManager().get(RegistryKeys.BIOME);
		ctx.assertTrue(spawns(biomes.get(BiomeKeys.PLAINS)), "spawns in plains");
		ctx.assertTrue(spawns(biomes.get(BiomeKeys.DRIPSTONE_CAVES)), "spawns in dripstone caves");
		ctx.assertTrue(!spawns(biomes.get(BiomeKeys.MUSHROOM_FIELDS)), "not in mushroom fields");
		ctx.assertTrue(!spawns(biomes.get(BiomeKeys.NETHER_WASTES)), "not in the Nether");
		ctx.complete();
	}

	private static boolean spawns(Biome biome) {
		return biome.getSpawnSettings().getSpawnEntries(SpawnGroup.MONSTER).getEntries().stream().anyMatch(entry -> entry.type == Eyeballs.EYEBALL);
	}

	/** Put down on the floor (and its gravity turned on, as a summon command does), it rises off it: it floats, never walks. */
	@GameTest(templateName = ARENA, batchId = BATCH, tickLimit = 300)
	public void floatsUp(TestContext ctx) {
		EyeballEntity eyeball = ctx.spawnEntity(Eyeballs.EYEBALL, new BlockPos(8, 2, 20));
		eyeball.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 1000));
		// As a summon command without NoGravity in its data leaves it: it floats anyway.
		eyeball.setNoGravity(false);
		double floor = ctx.getAbsolutePos(new BlockPos(8, 2, 20)).getY();
		waitFor(ctx, 280, () -> eyeball.getY() > floor + 0.8 && !eyeball.isOnGround() && eyeball.hasNoGravity(),
				() -> "floated up off the floor: " + (eyeball.getY() - floor));
	}

	/** In sight and in range: the beam locks on, and after its charge it hurts. */
	@GameTest(templateName = ARENA, batchId = BATCH, tickLimit = 300)
	public void laserHurts(TestContext ctx) {
		EyeballEntity eyeball = hovering(ctx, new BlockPos(8, 3, 4));
		ZombieEntity husk = target(ctx, new BlockPos(8, 2, 14));
		eyeball.setTarget(husk);
		float health = husk.getHealth();
		boolean[] locked = {false};
		ctx.runAtEveryTick(() -> locked[0] |= eyeball.hasBeamTarget());
		ctx.runAtTick(20 + EyeballEntity.CHARGE + 20, () -> {
			ctx.assertTrue(locked[0], "the beam locked on");
			ctx.assertTrue(husk.getHealth() <= health - 3.5F, "and hit for 4 (less the husk's armour): " + husk.getHealth() + " of " + health);
			ctx.killAllEntities();
			ctx.complete();
		});
	}

	/** Behind a wall: no beam, no harm. Out of range (more than 16 blocks): no beam either. */
	@GameTest(templateName = ARENA, batchId = BATCH, tickLimit = 300)
	public void hidingBreaksTheBeam(TestContext ctx) {
		EyeballEntity eyeball = hovering(ctx, new BlockPos(8, 3, 4));
		ZombieEntity near = target(ctx, new BlockPos(8, 2, 14));
		ZombieEntity far = target(ctx, new BlockPos(8, 2, 30));
		ctx.assertTrue(eyeball.lasers(near), "it would laser a target 10 blocks off in sight");
		ctx.assertTrue(!eyeball.lasers(far), "not one 26 blocks off");
		for (int x = 0; x < 16; x++) {
			for (int y = 1; y < 14; y++) {
				ctx.setBlockState(x, y, 10, Blocks.OBSIDIAN);
			}
		}
		eyeball.setTarget(near);
		float health = near.getHealth();
		boolean[] beam = {false};
		ctx.runAtEveryTick(() -> beam[0] |= eyeball.hasBeamTarget());
		ctx.runAtTick(20 + EyeballEntity.CHARGE + 20, () -> {
			ctx.assertTrue(!beam[0], "no beam at a hidden target");
			ctx.assertTrue(near.getHealth() == health, "and no harm");
			ctx.killAllEntities();
			ctx.complete();
		});
	}

	/** Under the open sky by day it catches fire, as a zombie does. */
	@GameTest(templateName = ARENA, batchId = DAYLIGHT_BATCH, skyAccess = true, tickLimit = 200)
	public void burnsInDaylight(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		world.setTimeOfDay(6000);
		world.setWeather(6000, 0, false, false);
		EyeballEntity eyeball = hovering(ctx, new BlockPos(8, 4, 20));
		eyeball.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 1000));
		// A zombie's chance: a few in a hundred each tick in full sun.
		waitFor(ctx, 180, eyeball::isOnFire, () -> "on fire in the sun");
	}

	/** Completes the test once done holds (within limit ticks), else fails with the message. */
	private static void waitFor(TestContext ctx, int limit, java.util.function.BooleanSupplier done, java.util.function.Supplier<String> message) {
		int[] ticks = {0};
		boolean[] over = {false};
		ctx.runAtEveryTick(() -> {
			if (over[0]) {
				return;
			}
			if (done.getAsBoolean()) {
				over[0] = true;
				ctx.killAllEntities();
				ctx.complete();
			} else if (++ticks[0] >= limit) {
				over[0] = true;
				ctx.throwGameTestException(message.get());
			}
		});
	}

	/** An eyeball that stays where it is put (its wandering cleared, no speed), unhurt by any sunshine on the test grid. */
	private static EyeballEntity hovering(TestContext ctx, BlockPos pos) {
		EyeballEntity eyeball = ctx.spawnEntity(Eyeballs.EYEBALL, pos);
		eyeball.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 1000));
		((com.eternalreturn.mixin.mobs.MobEntityAccessor) eyeball).eternalreturn$goalSelector()
				.clear(goal -> goal.getControls().contains(net.minecraft.entity.ai.goal.Goal.Control.MOVE)
						&& !goal.getControls().contains(net.minecraft.entity.ai.goal.Goal.Control.LOOK));
		// The laser goal steers it too: no speed, so it stays put.
		eyeball.getAttributeInstance(EntityAttributes.GENERIC_FLYING_SPEED).setBaseValue(0.0);
		eyeball.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(0.0);
		return eyeball;
	}

	/** A husk (it doesn't burn under the sky), standing still. */
	private static ZombieEntity target(TestContext ctx, BlockPos pos) {
		ZombieEntity husk = ctx.spawnEntity(EntityType.HUSK, pos);
		husk.setAiDisabled(true);
		return husk;
	}
}
