package com.eternalreturn.client.weather;

import com.eternalreturn.EternalReturn;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Particle Rain (an optional client mod in the owner's pack) draws rain and snow as particles in place of vanilla's sheets.
 * With storms, Eternal Return draws its own sheets (WeatherRenderer), which Particle Rain doesn't know of: so while it is
 * installed the storms' sheets and splashes are left out just as Particle Rain leaves out vanilla's (its "render default
 * rain", "render default snow" and "default splashing" settings, read from its config each frame), and its own particles
 * fall only where a storm rains (ParticleRainStormMixin asks stormFalls). Reached by reflection: nothing here needs it.
 */
public final class ParticleRainCompat {
	private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("particlerain");
	private static final Random RANDOM = Random.create();
	private static Method getConfig;
	private static Field compat;
	private static Field defaultRain;
	private static Field defaultSnow;
	private static Field defaultSplashing;
	private static boolean failed;

	private ParticleRainCompat() {
	}

	/** Whether the storms draw their rain sheets: always, unless Particle Rain draws the rain instead. */
	public static boolean drawRain() {
		return setting(1);
	}

	/** Whether the storms draw their snow sheets. */
	public static boolean drawSnow() {
		return setting(2);
	}

	/** Whether the storms make vanilla's splash particles where rain lands (the sound of rain plays either way). */
	public static boolean splash() {
		return setting(3);
	}

	/**
	 * Whether a Particle Rain particle may spawn here: anywhere without storms; with them, only where a storm rains, about
	 * as often as it covers there (so a storm's edge, or a weak or fading storm, has fewer).
	 */
	public static boolean stormFalls(World world, BlockPos pos) {
		if (!ClientWeather.active(world)) {
			return true;
		}
		float cover = ClientWeather.field().rain(pos.getX() + 0.5, pos.getZ() + 0.5);
		return cover >= 0.02F && RANDOM.nextFloat() < cover;
	}

	/** Particle Rain's setting (1 default rain, 2 default snow, 3 default splashing), or true without Particle Rain. */
	private static boolean setting(int which) {
		if (!INSTALLED || failed) {
			return true;
		}
		try {
			if (getConfig == null) {
				Class<?> manager = Class.forName("pigcart.particlerain.config.ConfigManager");
				Method method = manager.getMethod("getConfig");
				compat = method.getReturnType().getField("compat");
				Class<?> options = compat.getType();
				defaultRain = options.getField("renderDefaultRain");
				defaultSnow = options.getField("renderDefaultSnow");
				defaultSplashing = options.getField("doDefaultSplashing");
				getConfig = method;
			}
			Object config = getConfig.invoke(null);
			Object options = config == null ? null : compat.get(config);
			if (options == null) {
				return true;
			}
			return (which == 1 ? defaultRain : which == 2 ? defaultSnow : defaultSplashing).getBoolean(options);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			failed = true;
			EternalReturn.LOGGER.warn("Eternal Return: Particle Rain's settings could not be read, so storms draw their own rain and snow as well as its particles", e);
			return true;
		}
	}
}
