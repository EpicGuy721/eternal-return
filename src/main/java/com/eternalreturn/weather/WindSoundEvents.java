package com.eternalreturn.weather;

import com.eternalreturn.EternalReturn;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;

/** The wind's sounds (played by the client's WindSounds; the clips are made by tools/wind/build_wind.py). */
public final class WindSoundEvents {
	public static final SoundEvent BREEZE = sound("ambient.wind.breeze");
	public static final SoundEvent HOWL = sound("ambient.wind.howl");
	public static final SoundEvent GUST = sound("ambient.wind.gust");

	private WindSoundEvents() {
	}

	private static SoundEvent sound(String name) {
		return Registry.register(Registries.SOUND_EVENT, EternalReturn.id(name), SoundEvent.of(EternalReturn.id(name)));
	}

	public static void register() {
	}
}
