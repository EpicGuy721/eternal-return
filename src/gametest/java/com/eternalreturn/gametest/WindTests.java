package com.eternalreturn.gametest;

import com.eternalreturn.blocks.WindBlocks;
import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.weather.LocalWeather;
import com.eternalreturn.weather.Storm;
import com.eternalreturn.weather.StormField;
import com.eternalreturn.weather.Wind;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RedstoneLampBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

/**
 * The wind (Wind): gusts, storms, height, dimensions, shelter, and the wind vane's and windmill's signals (WindBlocks).
 * The storms' wind stands still with doWeatherCycle off, as the test server has it: the quick tests turn it on and off
 * again within their one tick; the block test, which waits, has its own batch.
 */
public class WindTests implements FabricGameTest {
	private static final String BATCH = "wind";
	private static final String BLOCKS_BATCH = "wind_blocks";

	private static void weatherCycle(ServerWorld world, boolean on) {
		world.getGameRules().get(GameRules.DO_WEATHER_CYCLE).set(on, world.getServer());
	}

	/** Sets the storms' wind (the test's own: the quick tests set it, measure and finish in one tick). */
	private static StormField wind(ServerWorld world, float angle, float speed) {
		StormField field = LocalWeather.field(world);
		if (field != null) {
			field.windAngle = angle;
			field.windSpeed = speed;
		}
		return field;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void windGustsAndSpells(TestContext ctx) {
		float min = Float.MAX_VALUE;
		float max = 0.0F;
		int gusts = 0;
		boolean gusting = false;
		for (int t = 0; t < 72000; t += 5) {
			float gust = Wind.gustAt(t);
			min = Math.min(min, gust);
			max = Math.max(max, gust);
			if (gust > 1.45F && !gusting) {
				gusts++;
			}
			gusting = gust > 1.45F;
		}
		ctx.assertTrue(min >= 0.6F && max <= 2.9F, "gusts stay within bounds: " + min + " to " + max);
		ctx.assertTrue(min < 0.85F && max > 1.7F, "calm spells and real gusts: " + min + " to " + max);
		ctx.assertTrue(gusts > 30 && gusts < 1500, "gusts come every so often over an hour: " + gusts);
		float step = Math.abs(Wind.gustAt(1000.0) - Wind.gustAt(1001.0));
		ctx.assertTrue(step < 0.15F, "no jumps from tick to tick: " + step);
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, skyAccess = true)
	public void windStrongerInStormsAndHigherUp(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		BlockPos here = ctx.getAbsolutePos(new BlockPos(1, 2, 1));
		if (LocalWeather.field(world) == null) {
			ctx.complete();
			return;
		}
		weatherCycle(world, true);
		Storm storm = null;
		try {
			wind(world, 0.0F, 0.05F);
			float calm = Wind.strength(world, here, 0.0F);
			float high = Wind.strength(world, here.up(150), 0.0F);
			ctx.assertTrue(calm > 0.0F, "the wind blows: " + calm);
			ctx.assertTrue(high > calm * 1.3F, "harder higher up: " + calm + " below, " + high + " 150 blocks up");
			storm = Weathers.rain(world, Vec3d.ofCenter(here), true);
			float stormy = Wind.strength(world, here, 0.0F);
			ctx.assertTrue(stormy > calm * 1.8F, "much harder in a thunderstorm: " + calm + " clear, " + stormy + " in the storm");
			ctx.assertTrue(stormy <= Wind.MAX, "never past its strongest: " + stormy);
			float level = Wind.level(world, here);
			ctx.assertTrue(level > 0.0F && level <= 1.0F, "a share of full: " + level);
		} finally {
			Weathers.dry(world, storm);
			weatherCycle(world, false);
		}
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void windStillWithoutWeatherCycle(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		if (LocalWeather.field(world) == null) {
			ctx.complete();
			return;
		}
		weatherCycle(world, false);
		wind(world, 0.0F, 0.1F);
		ctx.assertTrue(Wind.baseSpeed(world) == 0.0F, "no wind while the weather stands still");
		BlockPos here = ctx.getAbsolutePos(new BlockPos(1, 2, 1));
		BlockState vane = WindBlocks.WIND_VANE.getDefaultState().with(WindBlocks.FACING, Direction.EAST);
		ctx.assertTrue(((WindBlocks.WindBlock) WindBlocks.WIND_VANE).power(world, here, vane) == 0, "a still vane gives no signal");
		ctx.assertTrue(((WindBlocks.WindBlock) WindBlocks.WINDMILL).power(world, here, WindBlocks.WINDMILL.getDefaultState()) == 0,
				"a still windmill gives no signal");
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void windByDimension(TestContext ctx) {
		ServerWorld nether = ctx.getWorld().getServer().getWorld(World.NETHER);
		ServerWorld end = ctx.getWorld().getServer().getWorld(World.END);
		EternalReturnConfig.WeatherTweaks weather = EternalReturnConfig.get().weather;
		ctx.assertTrue(Wind.dimension(ctx.getWorld()) == (float) weather.overworldWind, "the overworld's strength");
		if (nether != null) {
			ctx.assertTrue(Wind.dimension(nether) == (float) weather.netherWind, "the Nether's strength");
			float base = Wind.baseSpeed(nether);
			ctx.assertTrue(base > 0.0F && base <= 0.15F * (float) weather.netherWind + 1.0E-4F, "a lighter wind in the Nether: " + base);
			ctx.assertTrue(Wind.altitude(nether, 200.0) == 1.0F, "no stronger near the Nether's roof");
		}
		if (end != null) {
			ctx.assertTrue(Wind.dimension(end) == (float) weather.endWind, "the End's strength");
			ctx.assertTrue(Wind.daytime(end) == 1.0F, "no day and night in the End");
		}
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, skyAccess = true)
	public void windShelteredBehindWalls(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		if (LocalWeather.field(world) == null) {
			ctx.complete();
			return;
		}
		// The wind blows east, so it comes from the west (lower x): a wall just west of the spot shelters it. In world
		// positions (the middle of the test area, the scan west staying inside it and the gap beyond).
		wind(world, 0.0F, 0.1F);
		BlockPos at = ctx.getAbsolutePos(new BlockPos(4, 2, 4));
		float open = Wind.exposure(world, at);
		for (int y = 0; y <= 2; y++) {
			for (int z = -2; z <= 2; z++) {
				world.setBlockState(at.add(-1, y, z), Blocks.STONE.getDefaultState());
			}
		}
		float sheltered = Wind.exposure(world, at);
		ctx.assertTrue(open > 0.45F, "open to the wind: " + open);
		ctx.assertTrue(sheltered < open - 0.3F, "sheltered behind a wall: " + open + " open, " + sheltered + " behind it");
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BLOCKS_BATCH, skyAccess = true, tickLimit = 400)
	public void windVaneAndWindmillSignals(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		if (LocalWeather.field(world) == null) {
			ctx.complete();
			return;
		}
		weatherCycle(world, true);
		BlockPos vane = new BlockPos(2, 2, 2);
		BlockPos lamp = new BlockPos(2, 2, 3);
		BlockPos mill = new BlockPos(5, 2, 5);
		ctx.setBlockState(vane, WindBlocks.WIND_VANE.getDefaultState().with(WindBlocks.FACING, Direction.EAST));
		ctx.setBlockState(lamp, Blocks.REDSTONE_LAMP);
		ctx.setBlockState(mill, WindBlocks.WINDMILL.getDefaultState().with(WindBlocks.FACING, Direction.NORTH));
		int[] tick = {0};
		ctx.runAtEveryTick(() -> {
			int t = tick[0]++;
			// East: the way the vane's base points (in the world: the test's placement is unrotated in these runs).
			float east = WindBlocks.angleOf(world.getBlockState(ctx.getAbsolutePos(vane)).get(WindBlocks.FACING));
			if (t < 30) {
				wind(world, east, 0.15F);
			} else if (t == 30) {
				int power = world.getBlockState(ctx.getAbsolutePos(vane)).get(WindBlocks.POWER);
				int millPower = world.getBlockState(ctx.getAbsolutePos(mill)).get(WindBlocks.POWER);
				ctx.assertTrue(power >= 14, "the vane gives a full signal with the wind blowing its way: " + power);
				ctx.assertTrue(world.getBlockState(ctx.getAbsolutePos(lamp)).get(RedstoneLampBlock.LIT), "the vane lights a lamp beside it");
				ctx.assertTrue(millPower >= 1, "the windmill gives a signal in the wind: " + millPower);
			} else if (t < 60) {
				wind(world, east + MathHelper.PI, 0.15F);
			} else if (t == 60) {
				int power = world.getBlockState(ctx.getAbsolutePos(vane)).get(WindBlocks.POWER);
				ctx.assertTrue(power == 0, "no signal with the wind blowing the other way: " + power);
			} else if (t < 90) {
				wind(world, east + MathHelper.HALF_PI * 0.5F, 0.15F);
			} else if (t == 90) {
				int power = world.getBlockState(ctx.getAbsolutePos(vane)).get(WindBlocks.POWER);
				ctx.assertTrue(power >= 9 && power <= 12, "a part signal with the wind an eighth turn off: " + power);
				weatherCycle(world, false);
			} else if (t < 120) {
				// With the weather standing still the wind drops.
			} else if (t == 120) {
				int millPower = world.getBlockState(ctx.getAbsolutePos(mill)).get(WindBlocks.POWER);
				ctx.assertTrue(millPower == 0, "no windmill signal without wind: " + millPower);
				ctx.complete();
			}
		});
	}
}
