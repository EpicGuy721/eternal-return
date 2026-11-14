package com.eternalreturn.client.weather;

import com.eternalreturn.client.WindBlockRenderer;
import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.weather.Wind;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * The wind as a player's game shows it (Wind): its way and strength where the camera is, worked out each tick, for the
 * wind's sounds (WindSounds), falling leaves and petals (LeafWindMixin), Particle Rain's particles (ParticleRainWindMixin)
 * and WindLink (WindLinkCompat), so they all blow the same way as the storms, clouds, rain and snow.
 */
public final class WindClient {
	/** The way the wind blows to (radians, as Wind's), eased with the rain's (ClientWeather) where there are storms. */
	private static float angle;
	/** How hard it blows at the camera, in blocks a tick, and as a share of full; how open the camera is to it. */
	private static float strength;
	private static float level;
	private static float exposure = 1.0F;
	private static double cameraY;

	private WindClient() {
	}

	public static void register() {
		WindBlockRenderer.register();
		WindSounds.register();
		ClientTickEvents.END_CLIENT_TICK.register(WindClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			strength = 0.0F;
			level = 0.0F;
			WindLinkCompat.release();
		});
	}

	private static void tick(MinecraftClient client) {
		ClientWorld world = client.world;
		if (world == null || client.isPaused()) {
			return;
		}
		if (ClientWeather.active(world)) {
			double x = ClientWeather.windX(1.0F);
			double z = ClientWeather.windZ(1.0F);
			if (x * x + z * z > 1.0E-8) {
				angle = (float) Math.atan2(z, x);
			}
		} else {
			angle = Wind.angle(world);
		}
		Vec3d at = client.gameRenderer.getCamera().getPos();
		BlockPos pos = BlockPos.ofFloored(at);
		cameraY = at.y;
		strength = Wind.strength(world, pos, 1.0F);
		level = MathHelper.clamp(strength / Wind.FULL, 0.0F, 1.0F);
		if (world.getTime() % 5L == 0L) {
			exposure += (Wind.exposure(world, pos) - exposure) * 0.5F;
		}
		WindLinkCompat.tick(angle);
		WindSounds.tick(client, world);
	}

	public static float angle() {
		return angle;
	}

	/** How hard the wind blows at the camera, 0 to 1. */
	public static float level() {
		return level;
	}

	/** How open the camera is to the wind, 0 to 1. */
	public static float exposure() {
		return exposure;
	}

	/** How far a falling leaf or petal drifts each tick, east and south. */
	public static double driftX() {
		return EternalReturnConfig.get().weather.windDrift ? MathHelper.cos(angle) * strength * 0.5 : 0.0;
	}

	public static double driftZ() {
		return EternalReturnConfig.get().weather.windDrift ? MathHelper.sin(angle) * strength * 0.5 : 0.0;
	}

	/**
	 * Particle Rain's wind at a spot: the push each tick on its rain, snow and dust, as its own wind would give (about 0.03
	 * to 0.06 a tick), the camera's wind there, stronger above the camera and weaker below as the wind is with height.
	 */
	public static Vector3f particleWind(double y) {
		if (!EternalReturnConfig.get().weather.windDrift) {
			return new Vector3f();
		}
		MinecraftClient client = MinecraftClient.getInstance();
		float height = client.world == null ? 1.0F : Wind.altitude(client.world, y) / Wind.altitude(client.world, cameraY);
		float push = strength * height * 0.4F;
		return new Vector3f(MathHelper.cos(angle) * push, 0.0F, MathHelper.sin(angle) * push);
	}
}
