package com.eternalreturn.weather;

import com.eternalreturn.config.EternalReturnConfig;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.minecraft.block.BlockState;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.GameRules;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * The wind at a spot, as the server and every player's game reckon it alike (docs/weather.md, Wind). Its direction and
 * base strength are the storms' wind in the overworld (LocalWeather; the same each second on both sides); elsewhere, or
 * with vanilla's weather, a wind that wanders with the game time. On top of that it blows in gusts and windier spells
 * (from the game time, so both sides agree without being told), harder as a storm comes near and in one (a blizzard
 * most), harder up high, a little harder by day, over open and high country, and less in woods; each dimension has its
 * own strength (weather.overworldWind, netherWind, endWind). Shelter (exposure) is reckoned apart, as only some things
 * ask it.
 */
public final class Wind {
	/** A strength (blocks a tick) counted as full: a windmill's 15, the loudest wind. */
	public static final float FULL = 0.45F;
	/** The strongest the wind gets, in blocks a tick. */
	public static final float MAX = 0.6F;

	private Wind() {
	}

	/** The way the wind blows to, in radians (0 east, a quarter turn south), as StormField's. */
	public static float angle(World world) {
		StormField field = LocalWeather.field(world);
		if (field != null) {
			return field.windAngle;
		}
		return (float) (noise(world.getTime() / 12000.0 + salt(world)) * 2.0 * MathHelper.TAU);
	}

	/** The wind's base strength here, in blocks a tick, before gusts, storms and the lie of the land: 0 where it stands still. */
	public static float baseSpeed(World world) {
		StormField field = LocalWeather.field(world);
		float speed;
		if (field != null) {
			// With doWeatherCycle off the wind stands still (players' games are told so: LocalWeather.send).
			if (world instanceof ServerWorld && !world.getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE)) {
				return 0.0F;
			}
			speed = field.windSpeed;
		} else {
			speed = (float) (0.05 + 0.1 * noise(world.getTime() / 2400.0 + salt(world) + 17.3));
		}
		return speed * dimension(world);
	}

	/** This dimension's wind strength (the weather settings). */
	public static float dimension(World world) {
		EternalReturnConfig.WeatherTweaks weather = EternalReturnConfig.get().weather;
		if (world.getRegistryKey() == World.NETHER) {
			return (float) weather.netherWind;
		}
		if (world.getRegistryKey() == World.END) {
			return (float) weather.endWind;
		}
		return (float) weather.overworldWind;
	}

	/**
	 * How gusty it is now: windier and calmer spells a few minutes long (0.8 to 1.4 times), short gusts every so often (up
	 * to twice as strong) and a little flutter. The same on the server and in every game, from the game time.
	 */
	public static float gust(World world, float tickDelta) {
		return gustAt(world.getTime() + tickDelta + salt(world) * 1000.0);
	}

	/** How gusty it is at a time, in ticks. */
	public static float gustAt(double t) {
		double spell = 0.8 + 0.6 * noise(t / 6000.0 + 3.1);
		double g = noise(t / 70.0 + 9.7);
		double bump = Math.max(0.0, (g - 0.55) / 0.45);
		double flutter = noise(t / 13.0 + 1.3);
		return (float) (spell * (0.88 + 0.24 * flutter) * (1.0 + bump * bump));
	}

	/** How much a coming or present storm stirs the wind here (1 none; up to 2.2 in a thunderstorm, more in a blizzard). */
	public static float storm(World world, BlockPos pos) {
		StormField field = LocalWeather.field(world);
		double x = pos.getX() + 0.5;
		double z = pos.getZ() + 0.5;
		float stir;
		if (field != null) {
			stir = 1.0F + 0.6F * field.darkness(x, z) + 0.6F * field.thunderDarkness(x, z);
		} else {
			stir = 1.0F + 0.6F * world.getRainGradient(1.0F) + 0.6F * world.getThunderGradient(1.0F);
		}
		if (LocalWeather.blizzardAt(world, pos)) {
			stir *= 1.4F;
		}
		return stir;
	}

	/** Harder up high (in dimensions with a sky): 0.7 times well below the sea, 1 at sea level, up to 1.8 high up. */
	public static float altitude(World world, double y) {
		if (!world.getDimension().hasSkyLight() || world.getDimension().hasCeiling()) {
			return 1.0F;
		}
		return MathHelper.clamp(1.0F + (float) (y - world.getSeaLevel()) / 100.0F, 0.7F, 1.8F);
	}

	/** A little windier by day (1.05 at noon) than by night (0.75 at midnight), where there are days. */
	public static float daytime(World world) {
		if (world.getDimension().hasFixedTime()) {
			return 1.0F;
		}
		float sun = MathHelper.cos(world.getSkyAngle(1.0F) * MathHelper.TAU);
		return 0.9F + 0.15F * sun;
	}

	/** Open and high country is windier, woods calmer. */
	public static float country(RegistryEntry<Biome> biome) {
		if (biome.isIn(BiomeTags.IS_OCEAN) || biome.isIn(BiomeTags.IS_BEACH) || biome.isIn(BiomeTags.IS_MOUNTAIN)) {
			return 1.25F;
		}
		if (biome.isIn(BiomeTags.IS_FOREST) || biome.isIn(BiomeTags.IS_JUNGLE) || biome.isIn(BiomeTags.IS_TAIGA)
				|| biome.isIn(ConventionalBiomeTags.IS_SWAMP)) {
			return 0.8F;
		}
		if (biome.isIn(ConventionalBiomeTags.IS_PLAINS) || biome.isIn(BiomeTags.IS_SAVANNA) || biome.isIn(BiomeTags.IS_BADLANDS)
				|| biome.isIn(ConventionalBiomeTags.IS_DESERT) || biome.isIn(ConventionalBiomeTags.IS_SNOWY)) {
			return 1.1F;
		}
		return 1.0F;
	}

	/** How hard the wind blows at a spot, in blocks a tick (0 to MAX), shelter aside. */
	public static float strength(World world, BlockPos pos, float tickDelta) {
		float base = baseSpeed(world);
		if (base <= 0.0F) {
			return 0.0F;
		}
		float strength = base * gust(world, tickDelta) * storm(world, pos) * altitude(world, pos.getY()) * daytime(world)
				* country(world.getBiome(pos));
		return Math.min(strength, MAX);
	}

	/** The wind's strength here as a share of full, 0 to 1, shelter aside. */
	public static float level(World world, BlockPos pos) {
		return MathHelper.clamp(strength(world, pos, 0.0F) / FULL, 0.0F, 1.0F);
	}

	/**
	 * How open a spot is to the wind, 0 (shut in) to 1: half from how much sky it sees (the sky light here and two blocks
	 * round), half from how far the air upwind is clear of solid blocks (out to six blocks).
	 */
	public static float exposure(World world, BlockPos pos) {
		float sky = world.getLightLevel(LightType.SKY, pos);
		for (int i = 0; i < 4; i++) {
			int dx = i == 0 ? 2 : i == 1 ? -2 : 0;
			int dz = i == 2 ? 2 : i == 3 ? -2 : 0;
			sky += world.getLightLevel(LightType.SKY, pos.add(dx, 0, dz));
		}
		sky /= 5.0F * 15.0F;
		float angle = angle(world) + MathHelper.PI;
		double stepX = MathHelper.cos(angle);
		double stepZ = MathHelper.sin(angle);
		int open = 0;
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (int i = 1; i <= 6; i++) {
			at.set(pos.getX() + 0.5 + stepX * i, pos.getY() + 0.5, pos.getZ() + 0.5 + stepZ * i);
			BlockState state = world.getBlockState(at);
			if (state.isOpaqueFullCube(world, at)) {
				break;
			}
			open++;
		}
		return 0.5F * sky + 0.5F * open / 6.0F;
	}

	/** A spread of numbers for each dimension, so the wind there wanders its own way. */
	private static double salt(World world) {
		return (world.getRegistryKey().getValue().hashCode() & 0xFFFF) / 97.0;
	}

	/** Smooth noise, 0 to 1, along one line. */
	static double noise(double t) {
		double floor = Math.floor(t);
		double f = t - floor;
		long i = (long) floor;
		double u = f * f * (3.0 - 2.0 * f);
		return MathHelper.lerp(u, hash(i), hash(i + 1));
	}

	private static double hash(long n) {
		long h = n * 0x9E3779B97F4A7C15L;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return (h >>> 11) * 0x1.0p-53;
	}
}
