package com.eternalreturn.client.weather;

import com.eternalreturn.EternalReturn;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;

/**
 * WindLink (an optional client mod: Euphoria Patches' grass, leaves, vines and fire sway with its wind, and it drives
 * Particle Rain and blows leaves, grass, dust and smoke) has a wind of its own. While it is installed its wind is held
 * to blow the way Eternal Return's does (WindLink's WindField.HEADING_LOCK, its own way of fixing the wind's heading, in
 * radians with the same sense as ours); its strength, gusts and the lie of the land stay its own, and it reads the storms
 * through the sky's rain and thunder darkness (ClientWeather). Reached by reflection: nothing here needs it, and if a
 * later WindLink changes, the log says so once and WindLink keeps its own wind.
 */
public final class WindLinkCompat {
	private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("windlink");
	private static Field headingLock;
	private static boolean failed;
	private static boolean holding;

	private WindLinkCompat() {
	}

	public static boolean installed() {
		return INSTALLED && !failed;
	}

	/** Holds WindLink's wind to this heading (the way the wind blows to). */
	static void tick(float angle) {
		set(angle);
	}

	/** Lets WindLink's wind go its own way again (on leaving a world). */
	static void release() {
		if (holding) {
			set(Float.NaN);
			holding = false;
		}
	}

	private static void set(float angle) {
		if (!INSTALLED || failed) {
			return;
		}
		try {
			if (headingLock == null) {
				headingLock = Class.forName("com.plunderpixels.wind.WindField").getField("HEADING_LOCK");
			}
			headingLock.setFloat(null, angle);
			holding = !Float.isNaN(angle);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			failed = true;
			EternalReturn.LOGGER.warn("Eternal Return: WindLink's wind heading could not be set, so its wind keeps its own way", e);
		}
	}
}
