package com.eternalreturn.client.weather;

import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.weather.Wind;
import com.eternalreturn.weather.WindSoundEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/**
 * The wind heard (weather.windSounds), kept quiet and occasional: a soft breeze that rises and falls with the gusts once
 * the wind is up (none in calm weather), a howl over it only when the wind is strong (in a storm, high up, in a
 * blizzard), and now and then a gust from upwind as a strong one picks up. All quieter where the camera is
 * sheltered (indoors, in woods, behind a wall, underground) and under water, at the Weather volume. The clips are made
 * by tools/wind/build_wind.py.
 */
public final class WindSounds {
	private static final SoundEvent BREEZE = WindSoundEvents.BREEZE;
	private static final SoundEvent HOWL = WindSoundEvents.HOWL;
	private static final SoundEvent GUST = WindSoundEvents.GUST;
	private static final Random RANDOM = Random.create();
	private static Loop breeze;
	private static Loop howl;
	private static float breezeVolume;
	private static float howlVolume;
	private static float lastGust;
	private static int gustCooldown;

	private WindSounds() {
	}

	static void register() {
	}

	static void tick(MinecraftClient client, ClientWorld world) {
		boolean on = EternalReturnConfig.get().weather.windSounds && client.player != null;
		float shelter = WindClient.exposure() * (client.player != null && client.player.isSubmergedInWater() ? 0.2F : 1.0F);
		float level = WindClient.level();
		float gust = Wind.gust(world, 1.0F);
		// The breeze only once the wind is properly up, and then mostly in its gusts (silent in the lulls between); the howl
		// only in real storms. Both kept low: they're a background to the game's own sounds, not over them.
		float swell = MathHelper.clamp((gust - 0.95F) / 0.6F, 0.0F, 1.0F);
		breezeVolume = on ? MathHelper.clamp((level - 0.3F) * 0.5F, 0.0F, 0.15F) * swell * shelter : 0.0F;
		howlVolume = on ? MathHelper.clamp((level - 0.75F) * 0.8F, 0.0F, 0.2F) * shelter : 0.0F;
		breeze = keep(client, breeze, BREEZE, breezeVolume, 0.9F + 0.15F * (gust - 1.0F));
		howl = keep(client, howl, HOWL, howlVolume, 0.85F + 0.2F * level);
		// A gust picking up, where the wind is up and the camera is in it: heard from upwind.
		if (gustCooldown > 0) {
			gustCooldown--;
		} else if (on && gust > 1.6F && lastGust <= 1.6F && level * shelter > 0.35F) {
			Vec3d at = client.gameRenderer.getCamera().getPos();
			float from = WindClient.angle() + MathHelper.PI;
			double x = at.x + MathHelper.cos(from) * 6.0;
			double z = at.z + MathHelper.sin(from) * 6.0;
			client.getSoundManager().play(new PositionedSoundInstance(GUST, SoundCategory.WEATHER,
					MathHelper.clamp(level * shelter * 0.45F, 0.05F, 0.3F), 0.85F + RANDOM.nextFloat() * 0.3F, RANDOM, x, at.y + 2.0, z));
			gustCooldown = 200 + RANDOM.nextInt(200);
		}
		lastGust = gust;
	}

	/** Keeps a loop playing while it should be heard, starting it again if it stopped. */
	private static Loop keep(MinecraftClient client, Loop loop, SoundEvent event, float volume, float pitch) {
		if (loop != null && (loop.isDone() || !client.getSoundManager().isPlaying(loop)) && loop.age > 40) {
			loop.finish();
			loop = null;
		}
		if (loop == null && volume > 0.01F) {
			loop = new Loop(event);
			client.getSoundManager().play(loop);
		}
		if (loop != null) {
			loop.target = volume;
			loop.targetPitch = pitch;
		}
		return loop;
	}

	/** A loop that follows the camera at no distance, easing to the volume it is given; it stops itself once silent. */
	private static final class Loop extends MovingSoundInstance {
		float target;
		float targetPitch = 1.0F;
		int age;

		Loop(SoundEvent event) {
			super(event, SoundCategory.WEATHER, SoundInstance.createRandom());
			this.repeat = true;
			this.repeatDelay = 0;
			this.volume = 0.01F;
			this.relative = true;
			this.attenuationType = SoundInstance.AttenuationType.NONE;
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}

		@Override
		public void tick() {
			this.age++;
			this.volume += MathHelper.clamp(this.target - this.volume, -0.01F, 0.01F);
			this.pitch += (this.targetPitch - this.pitch) * 0.05F;
			if (this.volume <= 0.005F && this.target <= 0.005F && this.age > 20) {
				this.setDone();
			}
		}

		void finish() {
			this.setDone();
		}
	}
}
